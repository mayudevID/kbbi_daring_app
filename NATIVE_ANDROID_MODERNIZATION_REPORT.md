# Native Android Modernization Report

## Executive summary

The app now uses Hilt for application dependency injection, a single-activity Navigation Component host for the dictionary/archive/detail screens, and constructor-injected ViewModels for search and archive state. Room operations run asynchronously through an archive repository. The existing XML screen content, API contract, archive table shape, database filename, and converter remain in place.

The implementation and local build gates are complete. Device-level navigation, Room instrumentation, and visual regression checks remain unverified because no Android device or emulator is attached.

## Baseline and initial assessment

- Repository: `kbbi_daring_app`
- Branch: `master`
- Baseline commit: `73ba41412ce0fcb3ae8b3d8724152bd7ac16273a`
- Initial worktree: clean
- Toolchain: Groovy Gradle, AGP 8.2.1, Kotlin 1.7.10, Gradle 8.2, compile SDK 34, target SDK 33, min SDK 21, Java 8 bytecode.

### Original navigation and ownership

SplashScreen launched MainActivity. MainActivity constructed ApiService, DictionaryRepository, DictionarySearchController, and archive persistence itself; it owned a manually scoped coroutine job and search UI state. MainActivity opened ListArchiveActivity with an Intent. The archive Activity loaded a mutable LiveData list through KosakataViewModel, which accessed the Room singleton directly. Its insert/delete DAO calls were synchronous and the database enabled `allowMainThreadQueries()`. Archive selection copied vocab, lemma, and definitions into Intent extras for VocabDetailActivity.

```mermaid
flowchart TD
    Splash[SplashScreen Activity] --> Main[MainActivity]
    Main --> Controller[DictionarySearchController]
    Controller --> DictionaryRepo[DictionaryRepository]
    DictionaryRepo --> Api[Retrofit ApiEndpoint]
    Main --> ArchivePersistence[ArchivePersistence]
    ArchivePersistence --> ManualDB[Manually constructed Room database]
    Main -->|Intent| Archive[ListArchiveActivity]
    Archive --> ArchiveVM[KosakataViewModel]
    ArchiveVM --> StaticDB[Static Room singleton]
    StaticDB --> Dao[KosakataDao]
    Archive -->|Intent extras: vocab, lemma, meanings| Detail[VocabDetailActivity]
```

The build already included Navigation Component and View Binding dependencies, but navigation was still Activity/Intent based. JUnit 4 and MockWebServer covered the existing Kotlin code. The instrumented example imported JUnit Jupiter despite the JUnit 4 setup and asserted an outdated package name.

The database was Room version 1, named `kosakata542.db`, with one `Kosakata` entity (`id`, `vocab`, `lema`, `arti`) and a Gson list converter. This work does not change the schema or version.

## Updated architecture

```mermaid
flowchart TD
    Splash[SplashScreen Activity] --> Main[MainActivity / NavHostFragment]
    Main --> Dictionary[DictionaryFragment]
    Main --> Archive[ListArchiveFragment]
    Archive --> Detail[VocabDetailFragment]
    Dictionary --> DictionaryVM[DictionaryViewModel]
    DictionaryVM --> DictionaryRepo[DictionaryRepository]
    DictionaryRepo --> Endpoint[ApiEndpoint]
    Endpoint --> Retrofit[Retrofit / OkHttp]
    DictionaryVM --> ArchiveRepo[ArchiveRepository]
    Archive --> ArchiveVM[KosakataViewModel]
    Detail --> DetailVM[VocabDetailViewModel]
    ArchiveVM --> ArchiveRepo
    DetailVM --> ArchiveRepo
    ArchiveRepo --> Dao[KosakataDao]
    Dao --> DB[KosakataDB]
```

MainActivity now only hosts the NavHostFragment. The dictionary search StateFlow has one owner: DictionaryViewModel. The archive list remains LiveData; no duplicate observable copy was added. Fragment collectors use the view lifecycle, and all fragments release View Binding, adapters, listeners, or dialogs when their views stop or are destroyed.

## Hilt dependency graph

`KbbiDaringApplication` is annotated with `@HiltAndroidApp` and is registered in the manifest. MainActivity and the three destination fragments use `@AndroidEntryPoint`. Hilt ViewModels use constructor injection.

| Binding | Scope | Responsibility |
| --- | --- | --- |
| `OkHttpClient` | Singleton | Existing 10 MiB cache, 10 s connect, 15 s read, 20 s call timeouts, and `KBBI-Daring-Android` User-Agent. |
| `Retrofit` | Singleton | Existing API base URL and Gson converter. |
| `ApiEndpoint` | Singleton | Retrofit service used by DictionaryRepository. |
| `RateLimitCooldown` | Singleton | Preserves process-wide Retry-After cooldown behavior without a static service locator. |
| `KosakataDB` | Singleton | Room database opened under the existing `kosakata542.db` filename. |
| `KosakataDao` | Database owned | DAO from the process database. |
| `ArchiveRepository` | Singleton binding | Binds to RoomArchiveRepository for archive observe, save, delete, and detail lookup. |

DictionaryRepository uses constructor injection for ApiEndpoint and RateLimitCooldown. RoomArchiveRepository uses constructor injection for KosakataDao and the stateless ArchivePersistence mapper. No UI component constructs Retrofit, Room, or repositories.

## MVVM and archive behavior

- DictionaryViewModel now contains the existing validated search, duplicate suppression, request cancellation, latest-request-wins generation guard, suggestion selection, and DictionarySearchState behavior. It uses `viewModelScope`, exposes immutable StateFlow, and rethrows coroutine cancellation instead of converting it to an error state.
- Archive ViewModel receives ArchiveRepository by constructor injection and exposes repository LiveData directly as immutable LiveData. Delete feedback is emitted only after a successful suspend DAO operation; failures produce an error event.
- Dictionary archive writes go through ArchiveRepository and suspend DAO insertion. The confirmation event follows a successful write; exceptions produce a failure event.
- VocabDetailViewModel observes a record by its existing integer database ID. If another operation removes the row, the detail fragment shows an unavailable-entry message instead of displaying stale or fabricated data.
- Room reads use Flow and writes use suspend functions. `allowMainThreadQueries()` and the duplicate manual database singleton were removed. Archive listing is explicitly ordered by ascending existing row ID, matching SQLite’s prior rowid scan order while making it deterministic.

## Navigation graph

`app/src/main/res/navigation/main_navigation.xml` starts at DictionaryFragment and defines transitions to ListArchiveFragment and VocabDetailFragment. Safe Args generates the detail action and passes only `archiveId: Int`. The default NavHost owns system back behavior; screen back controls pop the same back stack. Launch-single-top and current-destination checks prevent repeated taps from stacking duplicate archive/detail screens.

SplashScreen remains the launcher Activity and continues to launch MainActivity after its existing delay. ListArchiveActivity and VocabDetailActivity were removed from source and the manifest. The three existing screen layouts were retained as fragment layouts; the new activity layout contains only the NavHostFragment.

## Database compatibility and rollback

- Database filename remains `kosakata542.db`.
- Room version remains 1; entity, primary key, table columns, converter, and stored JSON format are unchanged.
- No destructive migration or data rewrite was introduced.
- `app/schemas/com.mayudev.kbbidaring.room.KosakataDB/1.json` records the current version 1 schema for future migrations.
- Forward upgrade uses the same Room schema and opens existing data through the new repository. Rolling back to the previous app remains compatible because the stored schema did not change.
- A file-backed version 1 legacy-record test and in-memory DAO CRUD/observable-order test were added. Both compile into the Android test APK; they were not executed because no device/emulator was available.

## Mockito and test coverage

Mockito Core 4.11.0, Mockito Inline 4.11.0, Mockito-Kotlin 4.1.0, Coroutines Test 1.7.3, and Architecture Core Testing 2.2.0 were added alongside the existing JUnit 4 and MockWebServer setup. Mockito Inline supports mocking the existing final repository class. MockWebServer continues to cover real Retrofit/OkHttp behavior.

- Existing baseline unit tests: 39.
- Current JVM unit tests: 56 passed, 0 failed, 0 skipped.
- Mockito ViewModel/repository tests: 16, covering search state and interactions, validation, duplicate suppression, suggestions, archive success/failure, LiveData updates, deletion failure, mapping, DAO delegation, missing records, and exception propagation.
- MockWebServer tests retain API response, fallback, Retry-After, cache, encoding, and timeout coverage; new checks cover cancellation and configured User-Agent/timeouts.
- Instrumented tests compile: 4 test methods across navigation graph, in-memory/file-backed Room, and application package checks. Runtime execution remains pending.

## Dependency changes

| Dependency/tool | Version | Reason |
| --- | --- | --- |
| Hilt Gradle plugin/runtime/compiler | 2.48.1 | Dagger-based DI compatible with the existing Kotlin 1.7.10 and AGP 8.2.1 setup; Kapt retained. |
| Navigation Safe Args plugin | 2.7.6 | Matches the existing Navigation Component version and provides typed archive ID arguments. |
| Lifecycle ViewModel/LiveData KTX | 2.6.2 | Lifecycle-aware ViewModel scope and Flow-to-LiveData support. |
| OkHttp | 3.14.9 | Explicit API dependency aligned with existing MockWebServer and Retrofit 2.9.0. |
| Mockito / Inline / Mockito-Kotlin | 4.11.0 / 4.11.0 / 4.1.0 | JUnit 4 compatible isolated mocks while preserving Java 8 compatibility. |
| Coroutines Test / Architecture Core Testing | 1.7.3 / 2.2.0 | Deterministic dispatcher control and LiveData test scheduling. |
| Navigation Testing / Room Testing | 2.7.6 / 2.6.1 | Instrumented graph and database integration tests. |

No AGP, Kotlin, Gradle, SDK, Retrofit, Room, or Kapt-to-KSP migration was performed. Versions were selected to fit the current toolchain and existing network/test dependencies rather than to follow lint’s “newer version available” suggestions.

## Validation results

### Baseline

| Command | Result |
| --- | --- |
| `./gradlew clean assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest assembleRelease` | Failed at `:app:compileDebugAndroidTestKotlin`: the existing ExampleInstrumentedTest imported `org.junit.jupiter.api.Test` and could not resolve JUnit Jupiter. |
| `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleRelease` | Passed; 39 unit tests and 36 lint warnings in the recorded baseline. |

### Final

| Command | Result |
| --- | --- |
| `./gradlew clean assembleDebug testDebugUnitTest lintDebug assembleDebugAndroidTest assembleRelease` | **Passed**; all 134 tasks completed. Debug, unit tests, lint, Android test APK assembly, minified release, Hilt, Room, and Safe Args generation succeeded. |
| `./gradlew :app:testDebugUnitTest` | **Passed**; 56 tests, 0 failures, 0 skipped. |
| `./gradlew :app:assembleDebugAndroidTest` | **Passed**; navigation and Room instrumentation sources compile and package. |
| `git diff --check` | **Passed**. |
| `adb devices -l` | No devices or emulators attached; `connectedDebugAndroidTest` was not run. |
| SonarLint/SonarQube for IDE | Not available in this command-line environment; no Sonar analysis was run. |

`lintDebug` passed with 43 warnings and 0 errors. Warnings include existing target-SDK/resource/vector/overdraw notices, version-availability advice, and the Kapt performance advisory. Kapt is retained to match the explicit migration constraints. No Android Lint errors were reported.

## Changed, added, and removed files

### Modified

- `build.gradle`
- `app/build.gradle`
- `app/src/androidTest/java/com/mayudev/kbbidaring/ExampleInstrumentedTest.kt`
- `app/src/main/AndroidManifest.xml`
- `app/src/main/java/com/mayudev/kbbidaring/MainActivity.kt`
- `app/src/main/java/com/mayudev/kbbidaring/adapter/ListArchiveAdapter.kt`
- `app/src/main/java/com/mayudev/kbbidaring/dictionary/ArchivePersistence.kt`
- `app/src/main/java/com/mayudev/kbbidaring/dictionary/DictionaryRepository.kt`
- `app/src/main/java/com/mayudev/kbbidaring/dictionary/RateLimitCooldown.kt`
- `app/src/main/java/com/mayudev/kbbidaring/room/KosakataDB.kt`
- `app/src/main/java/com/mayudev/kbbidaring/room/KosakataDao.kt`
- `app/src/main/java/com/mayudev/kbbidaring/viewmodel/KosakataViewModel.kt`
- `app/src/main/res/layout/activity_main.xml`
- `app/src/main/res/values/strings.xml`
- `app/src/test/java/com/mayudev/kbbidaring/ArchiveCompatibilityTest.kt`
- `app/src/test/java/com/mayudev/kbbidaring/DictionaryRepositoryTest.kt`

### Added

- `NATIVE_ANDROID_MODERNIZATION_REPORT.md`
- `app/schemas/com.mayudev.kbbidaring.room.KosakataDB/1.json`
- `app/src/androidTest/java/com/mayudev/kbbidaring/KosakataDaoIntegrationTest.kt`
- `app/src/androidTest/java/com/mayudev/kbbidaring/NavigationGraphTest.kt`
- `app/src/main/java/com/mayudev/kbbidaring/KbbiDaringApplication.kt`
- `app/src/main/java/com/mayudev/kbbidaring/DictionaryFragment.kt`
- `app/src/main/java/com/mayudev/kbbidaring/ListArchiveFragment.kt`
- `app/src/main/java/com/mayudev/kbbidaring/VocabDetailFragment.kt`
- `app/src/main/java/com/mayudev/kbbidaring/archive/ArchiveRepository.kt`
- `app/src/main/java/com/mayudev/kbbidaring/archive/RoomArchiveRepository.kt`
- `app/src/main/java/com/mayudev/kbbidaring/di/DatabaseModule.kt`
- `app/src/main/java/com/mayudev/kbbidaring/di/NetworkModule.kt`
- `app/src/main/java/com/mayudev/kbbidaring/di/RepositoryModule.kt`
- `app/src/main/java/com/mayudev/kbbidaring/retrofit/ApiConfiguration.kt`
- `app/src/main/java/com/mayudev/kbbidaring/viewmodel/DictionaryViewModel.kt`
- `app/src/main/java/com/mayudev/kbbidaring/viewmodel/VocabDetailViewModel.kt`
- `app/src/main/res/layout/fragment_archive.xml`
- `app/src/main/res/layout/fragment_dictionary.xml`
- `app/src/main/res/layout/fragment_vocab_detail.xml`
- `app/src/main/res/navigation/main_navigation.xml`
- `app/src/test/java/com/mayudev/kbbidaring/DictionaryViewModelNetworkTest.kt`
- `app/src/test/java/com/mayudev/kbbidaring/DictionaryViewModelTest.kt`
- `app/src/test/java/com/mayudev/kbbidaring/KosakataViewModelTest.kt`
- `app/src/test/java/com/mayudev/kbbidaring/MainDispatcherRule.kt`
- `app/src/test/java/com/mayudev/kbbidaring/RoomArchiveRepositoryTest.kt`

### Removed or replaced

- `app/src/main/java/com/mayudev/kbbidaring/ListArchiveActivity.kt`
- `app/src/main/java/com/mayudev/kbbidaring/VocabDetailActivity.kt`
- `app/src/main/java/com/mayudev/kbbidaring/dictionary/DictionarySearchController.kt` (search state/behavior moved into DictionaryViewModel)
- `app/src/main/java/com/mayudev/kbbidaring/retrofit/ApiService.kt` (replaced by ApiConfiguration and Hilt providers)
- `app/src/main/res/layout/activity_list_archive.xml` (moved to fragment_archive.xml)
- `app/src/main/res/layout/activity_vocab_detail.xml` (moved to fragment_vocab_detail.xml)
- `app/src/test/java/com/mayudev/kbbidaring/DictionarySearchControllerTest.kt` (network coverage moved to DictionaryViewModelNetworkTest.kt)

## Known limitations and risks

- Android instrumented tests have only been compiled. Room runtime compatibility, actual NavController restoration, Hilt startup on-device, and all back-stack scenarios remain unexecuted.
- No visual screenshot or touch-flow comparison was possible. The existing XML screen contents were retained, and only their ownership/layout containers changed.
- Sonar analysis was unavailable.
- Future Room schema changes must include a forward migration and keep the exported schema history; this change intentionally does not add a migration because the version 1 schema is unchanged.

## Acceptance checklist

- [x] Hilt is configured and used by production components and ViewModels.
- [x] Network and Room dependencies have application/database ownership and appropriate singleton scopes.
- [x] ViewModels use constructor injection.
- [x] Dictionary and archive state follow MVVM through repositories.
- [x] UI no longer constructs repositories, Retrofit services, or Room databases.
- [x] Production Room access no longer requires main-thread queries.
- [x] Main screens use NavHostFragment, NavController, XML layouts, and View Binding.
- [~] Back stack, restoration, and missing-record handling are implemented and tested in source; Android runtime execution is unavailable here.
- [x] Mockito is used in 16 meaningful unit tests.
- [x] Existing JUnit 4 and MockWebServer suites pass.
- [~] Version 1 schema and converter compatibility are preserved; file-backed instrumentation is compiled but not executed.
- [~] Existing XML and screen behavior are retained; visual/device regression proof remains outstanding.
- [x] Baseline and final validation are recorded accurately.
- [x] No unrelated source changes were introduced.

## Final implementation status

**Code implementation complete; overall acceptance verification is partial** until the instrumented Room/navigation tests and visual smoke flows run on an Android device or emulator.
