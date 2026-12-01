# Phase 1 — Kamus Daring API Migration & Reliability Hardening

Implementation report — 2026-12-01

## 1. Executive summary

Dictionary lookup now uses the Kamus Daring API with typed remote DTOs, validated input, ordered sense mapping, controlled suggestions, explicit network/error states, request cancellation, rate-limit cooldown, and OkHttp's HTTP cache. Corrected words retain the submitted query and canonical headword in the existing archive columns. The Room entity, database version, converter, and database filename were not changed.

Local JVM verification passes: 39 tests, 0 failures, 0 errors, 0 skipped. The two documented API URLs were manually checked with read-only GET requests. This report does not claim device, minified release, or production validation.

## 2. Baseline commit

- Branch: `master`
- Baseline: `2ffc2fc2bce0c9b0c6d2eef901a509f9504d0d3d` (`2ffc2fc update name`)
- App ID: `com.mayudev.kbbidaring`
- Build baseline: Gradle 8.2 wrapper, Android Gradle Plugin 8.2.1, Kotlin 1.7.10, JUnit 4.13.2.

The checkout already contained IDE changes under `.idea` (some staged and some unstaged). Those changes were preserved and excluded from the migration commit.

## 3. Pre-implementation findings

- `ApiService.endpoint` built a new Retrofit instance on every access and used `https://kbbi-api-zhirrr.vercel.app/api/`.
- `ApiEndpoint` called the legacy `kbbi?text=` route and decoded directly into the old two-field `MainModel`.
- `MainActivity` lowercased input using the device locale, left unsuccessful HTTP responses loading, treated every transport failure as “not found,” logged raw exception text, and read mutable Android views and a shared meanings list from an asynchronous archive write.
- The UI rendered only the legacy meanings list and had no correction or suggestion state.
- The archive contract is `Kosakata(id, vocab, lema, arti)` in Room database version 1, file `kosakata542.db`; archived detail navigation uses `VOCAB`, `LEMA`, and `ARTI` extras.
- Active legacy references before editing were the Retrofit base URL, README attribution, and `API by Zhirrr` in the information dialog. No other source references were found.
- Baseline `bash gradlew :app:testDebugUnitTest` compiled production Kotlin but failed compiling the existing unit test because it imported `org.junit.jupiter.api.Test`, which is not provided by the configured JUnit 4 dependency. Room also emitted its existing schema-export-directory warning.
- The tracked `gradlew` initially had mode `100644`, so direct `./gradlew` execution failed with “permission denied.” Its executable bit is now set so the required wrapper command runs directly.

## 4. Legacy-to-new API contract comparison

| Concern | Legacy integration | Kamus Daring integration |
|---|---|---|
| Base URL | `https://kbbi-api-zhirrr.vercel.app/api/` | `https://kamusdaring.web.id/v1/` |
| Word lookup | `GET kbbi?text={query}` | `GET words/{slug}` |
| Search | Not present | `GET search?q={query}&limit={limit}&cursor={cursor}` |
| Word payload | Direct `{lema, arti}` model | `{data: {slug, headword, senses, correction, ...}}` |
| Search payload | Not present | Ranked `data` results plus `pagination` metadata |
| Error handling | HTTP failure paths were not handled | Structured error parsing when valid; status-specific states otherwise |
| Auth | Legacy behavior | No key, account, or auth header required |

The OpenAPI document declares a server URL ending in `/v1` and paths that also begin with `/v1`, which would compose to duplicate path segments. The required public URLs and Retrofit layout are unambiguous in practice: the app uses the `/v1/` base URL with relative `words/{slug}` and `search` paths. Manual GETs to `/v1/words/apotek`, `/v1/words/apotik`, and `/v1/search?q=apotik&limit=5` returned HTTP 200. The observed word response included the documented nullable metadata and ordered senses; `apotik` included a `nonstandard` correction to `apotek`. Responses included `Cache-Control`, `ETag`, and `RateLimit-Remaining` headers.

## 5. Architecture and implementation decisions

- `ApiService` owns one lazily initialized Retrofit service and OkHttp client. Its endpoint is injectable into `DictionaryRepository`; an internal builder supports local HTTP-client tests.
- `DictionaryInput` trims input, applies `Locale.ROOT` lowercase normalization, counts Unicode code points against the 64-character limit, and retains the trimmed original query. It does not slugify spaces or punctuation.
- `DictionaryDtos` models remote JSON separately from application-facing `MainModel`. All Gson DTO fields are nullable because Gson does not enforce Kotlin nullability.
- `DictionaryMapper` validates required word data and maps each valid sense in source order. It includes number, word-class/domain labels, and nonblank examples in the same meaning strings used by online and archived screens. The result's displayed `lema` uses API `syllables` when present; `canonicalHeadword` retains `headword` for archive storage.
- `DictionaryRepository` owns HTTP mapping, the single controlled search fallback, structured error parsing, and cooldown updates.
- `DictionarySearchController` owns state transitions, duplicate in-flight suppression, cancellation, clearing, and stale-response rejection. Activities retain the existing XML/Activity architecture.
- `ArchivePersistence` creates a copied `Kosakata` snapshot on the main thread before the database write is dispatched.

## 6. Updated endpoints and networking

- `GET https://kamusdaring.web.id/v1/words/{slug}` is called with a Retrofit `@Path` parameter.
- `GET https://kamusdaring.web.id/v1/search` uses `q`, a fixed suggestion limit of 5 (below the documented maximum of 50), and a null cursor. The app does not fetch later pages.
- Retrofit and OkHttp are reused for the process lifetime. Timeouts are 10 seconds connect, 15 seconds read, and 20 seconds per call.
- OkHttp uses a 10 MiB cache in the app cache directory. Server cache directives and ETags are honored; OkHttp performs conditional revalidation and restores a cached representation for a valid 304. No manual `If-None-Match` header or separate app cache is used.
- HTTPS certificate validation remains at OkHttp defaults. The client sends `User-Agent: KBBI-Daring-Android`; it has no logging interceptor or auth headers.

## 7. DTO and mapper design

Typed DTOs cover `data`, all requested word metadata, sense fields/examples, relations, rhymes, correction, search results, pagination, and structured errors. Every wire property uses `@SerializedName`; unknown additional JSON fields are ignored by Gson. Word mapping rejects absent slug/headword, absent senses, and entries with no valid definitions. Optional metadata and malformed optional correction objects do not crash mapping. Search preview text is only shown as a labeled preview and is never mapped as a definition.

## 8. Search and correction handling

The controller exposes idle, loading, success, suggestions, not-found, validation, network, rate-limit, server, invalid-response, and generic HTTP states. Search fallback runs once only when word lookup returns HTTP 404 with structured code `not_found`. It requests at most five results, never selects one automatically, and resolves a user's selection through the word endpoint using the returned slug.

The original submitted query is separate from the canonical API headword. Known `nonstandard`, `typo`, and `derived` corrections are displayed in Indonesian only when the API supplies valid correction fields. The result's `lema` display uses syllabification such as `a·po·tek`; corrected archive records retain `apotik` as `vocab` and canonical `apotek` as `lema`.

## 9. Error handling

- 400: input-related validation state.
- 404 with `not_found`: one search fallback; empty results become not-found. Malformed/unrecognized 404 bodies become invalid-response and do not trigger fallback.
- 429: rate-limited state. `Retry-After` accepts delta seconds or HTTP date; missing/invalid values use a conservative 60-second cooldown. Repeated requests during cooldown are blocked.
- 5xx: service error, distinct from missing words.
- Network I/O and timeout: network error.
- Malformed JSON, missing required response content, empty successful body, or an unpaired 304: invalid-response state.
- Other HTTP status: safe generic error.

Raw error bodies, exception messages, and server details are not displayed. Cancellation is ignored by the state controller rather than shown as a network failure.

## 10. Rate limiting and caching

The docs specify 60 requests per minute per IP, `Retry-After` on 429, `RateLimit-Remaining`, and public `max-age=86400` responses with ETags. The implementation suppresses duplicate in-flight and completed successful/not-found searches, cancels obsolete calls, performs no keystroke search, caps fallback at one page of five results, and applies a shared in-process cooldown after 429. It does not prefetch dictionary entries or promise offline dictionary access.

MockWebServer tests verified a conditional request carrying the cached ETag, OkHttp's combined cached response after 304, and isolation between different word URLs. The API's `RateLimit-Remaining` header is not surfaced to users because it does not change request behavior.

## 11. Archive compatibility and data integrity

- `Kosakata`, `KosakataDao`, `Converters`, and `KosakataDB` were not modified.
- Room remains schema version 1 and keeps the `kosakata542.db` filename; no migration or destructive fallback was added.
- The archive snapshot copies the ordered meanings before asynchronous persistence. The IO operation does not read Android views or the live search result list.
- Archive success is shown only after the insert returns; write exceptions show a localized failure message.
- Existing archive list/detail behavior and Intent extra names remain unchanged. Corrected results use the existing `vocab` and `lema` columns without schema changes.
- Local converter tests cover ordered serialization and representative legacy JSON. They do not open a device's existing database file.

## 12. Release minification considerations

Release minification remains enabled. Narrow rules retain generic signatures, runtime annotations, and serialized DTO fields for Retrofit/Gson reflection. The release/R8 task was not executed, so minified runtime behavior remains unverified.

## 13. Modified files and purposes

- `app/src/main/java/com/mayudev/kbbidaring/retrofit/ApiService.kt`, `ApiEndpoint.kt`, and `retrofit/dto/DictionaryDtos.kt`: singleton HTTP client, new endpoints, remote schemas.
- `dictionary/DictionaryInput.kt`, `DictionaryMapper.kt`, `DictionaryRepository.kt`, `DictionarySearchController.kt`, `DictionarySearchState.kt`, and `RateLimitCooldown.kt`: validation, mapping, network outcomes, state/concurrency, and 429 cooldown.
- `model/MainModel.kt` and `dictionary/ArchivePersistence.kt`: app-facing result with original/canonical values and immutable Room snapshots.
- `MainActivity.kt`, `activity_main.xml`, and `strings.xml`: state rendering, corrections, suggestions, retry/error messages, archive outcome, and attribution.
- `app/proguard-rules.pro`: narrow Retrofit/Gson reflection rules.
- `app/build.gradle`: local MockWebServer test dependency.
- `app/src/test/.../ExampleUnitTest.kt`: JUnit 4 annotation correction.
- `app/src/test/.../DictionaryInputTest.kt`, `DictionaryMapperTest.kt`, `DictionaryRepositoryTest.kt`, `DictionarySearchControllerTest.kt`, `ArchiveCompatibilityTest.kt`, and `DictionaryTestFixtures.kt`: deterministic local coverage.
- `app/src/test/resources/com/mayudev/kbbidaring/{word-apotek,word-apotik,search-apotik}.json`: captured public API response fixtures.
- `README.md`: updated Kamus Daring attribution and KBBI data ownership.
- `gradlew`: executable bit enabled because the baseline wrapper was not directly runnable.
- `KAMUS_DARING_API_MIGRATION_REPORT.md`: this report.

## 14. Unit test scenarios and results

`./gradlew :app:testDebugUnitTest` passed: **39 tests, 0 failures, 0 errors, 0 skipped**.

Coverage includes blank/trim/case/length/Unicode input; path and query encoding; captured word and search response parsing; optional and unknown fields; ordered multiple senses and examples; missing/empty/malformed content; all correction types; direct success and 404 fallback; empty and ambiguous suggestions plus selected slug lookup; 400/404/429/500/503/other statuses; malformed error JSON; network disconnect and timeout; 304 without cache; loading/success/error, duplicate requests, clearing, cancellation and out-of-order searches; archive snapshots, write success/failure, converter ordering, legacy JSON; and ETag revalidation/cache key association.

All automated HTTP cases use a local MockWebServer. Automated tests make no requests to the production API.

## 15. Executed validation commands and actual outputs

- Baseline `./gradlew --version`: failed with permission denied because `gradlew` was mode `100644`; executable mode was then enabled.
- Baseline `bash gradlew :app:testDebugUnitTest`: failed at `compileDebugUnitTestKotlin` with unresolved `org.junit.jupiter.api` and `Test` in `ExampleUnitTest.kt`.
- After setting the wrapper executable bit, `./gradlew --version`: Gradle 8.2, JVM 17.0.14.
- `./gradlew :app:testDebugUnitTest`: **BUILD SUCCESSFUL**; production and test Kotlin compilation completed; 39 tests passed.
- `git diff --check`: passed with no output.
- Repository scan for `kbbi-api-zhirrr.vercel.app`, `API by Zhirrr`, and `Zhirrr`, excluding this report's historical comparison: no active source, README, manifest, or user-facing attribution references found.
- Room source review/diff: no Room schema/entity/DAO/converter/database file changes; version and database identity remain as recorded above.
- Manual read-only contract inspection: word lookup for `apotek`, word lookup for `apotik`, and search for `apotik` all returned HTTP 200. This was limited manual verification, not automated testing.

## 16. Remaining risks and limitations

- Android screen rendering, dialog behavior, Activity lifecycle on a device, and archive access against a real pre-existing database were not device-tested.
- R8/minified release execution was not run; the keep rules were reviewed statically.
- The OpenAPI server/path duplication is a documentation ambiguity; direct public URLs were manually verified and implementation uses the required `/v1/` base with relative paths.
- API content may change. Optional fields are tolerated, while malformed required word data intentionally fails as an unexpected response.
- The HTTP cache supports server-directed reuse/revalidation, not offline dictionary browsing.

## 17. Final acceptance-criteria status

- **Implemented and JVM verified:** new word/search API integration, response mapping, correction display, bounded manual suggestions, explicit errors, cancellation/stale-result protection, cooldown, cache revalidation, archive snapshot integrity, JUnit 4 test setup, and updated attribution.
- **Preserved:** app ID/version/minimum/target SDK, XML Activity architecture, archive Intent extras, Room schema version 1, database filename, stored vocabulary shape, and release minification setting.
- **Manual API contract verified:** required `/v1/words/{slug}` and `/v1/search` URLs returned representative documented responses.
- **Not claimed as verified:** physical/emulator UI behavior, real-device archive compatibility, or production/minified release behavior.

Implementation scope is complete for this phase; the unverified runtime items above require later device/release validation.
