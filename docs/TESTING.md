# Panduan test

## Lapisan test

JVM unit test berjalan pada mesin pengembangan dan menguji aturan Kotlin tanpa perangkat Android. Instrumentation test dikemas sebagai APK test dan berjalan pada Android runtime melalui AndroidJUnitRunner; test ini dapat menggunakan Context platform, SQLite/Room Android, dan resource aplikasi. Kompilasi test instrumentation tidak membuktikan bahwa test telah berjalan.

Suite saat ini berisi 56 metode test JVM dan 4 metode instrumentation. Jumlah tersebut dihitung dari anotasi test di source, bukan ukuran line coverage. Test JVM memakai JUnit 4. Mockito Core, Mockito Inline, dan Mockito-Kotlin menyediakan mock Kotlin; Inline memungkinkan Mockito menangani kelas final Kotlin pada test yang menggunakannya. `whenever` menyiapkan perilaku, `verify` memeriksa interaksi, `verifyNoInteractions` memeriksa batas isolasi, dan `thenThrow` mensimulasikan kegagalan.

## Inventaris test JVM

| Berkas | Tanggung jawab |
| --- | --- |
| [ArchiveCompatibilityTest.kt](../app/src/test/java/com/mayudev/kbbidaring/ArchiveCompatibilityTest.kt) | Snapshot arsip, koreksi hasil API, urutan JSON Gson, dan pembacaan format arti lama. |
| [DictionaryInputTest.kt](../app/src/test/java/com/mayudev/kbbidaring/DictionaryInputTest.kt) | Input kosong, trim/case/Locale.ROOT, batas 64 code point, emoji/frasa, dan slug. |
| [DictionaryMapperTest.kt](../app/src/test/java/com/mayudev/kbbidaring/DictionaryMapperTest.kt) | Pemetaan fixture, koreksi, format sense, field wajib, dan JSON malformasi. |
| [DictionaryRepositoryTest.kt](../app/src/test/java/com/mayudev/kbbidaring/DictionaryRepositoryTest.kt) | HTTP nyata melalui MockWebServer: endpoint, fallback, status, rate limit, timeout, pembatalan, encoding, User-Agent, dan ETag/cache. |
| [DictionaryTestFixtures.kt](../app/src/test/java/com/mayudev/kbbidaring/DictionaryTestFixtures.kt) | Membaca payload JSON uji dan membangun respons kata/error ringkas. |
| [DictionaryViewModelNetworkTest.kt](../app/src/test/java/com/mayudev/kbbidaring/DictionaryViewModelNetworkTest.kt) | Alur Search ViewModel ke repository/Retrofit, deduplikasi, clear, latest request, dan 503. |
| [DictionaryViewModelTest.kt](../app/src/test/java/com/mayudev/kbbidaring/DictionaryViewModelTest.kt) | State, input invalid, deduplikasi, saran, pembatalan, dan event simpan dengan repository mock. |
| [ExampleUnitTest.kt](../app/src/test/java/com/mayudev/kbbidaring/ExampleUnitTest.kt) | Contoh assertion aritmetika dasar pada JVM host. |
| [KosakataViewModelTest.kt](../app/src/test/java/com/mayudev/kbbidaring/KosakataViewModelTest.kt) | Emisi LiveData serta event penghapusan sukses/gagal. |
| [MainDispatcherRule.kt](../app/src/test/java/com/mayudev/kbbidaring/MainDispatcherRule.kt) | Mengganti Dispatchers.Main dengan TestDispatcher selama metode test. |
| [RoomArchiveRepositoryTest.kt](../app/src/test/java/com/mayudev/kbbidaring/RoomArchiveRepositoryTest.kt) | Mapping dan delegasi DAO, record hilang, serta propagasi exception. |

File JSON di `app/src/test/resources` merupakan input fixture, tidak memiliki komentar Kotlin dan tidak diedit.

## Coroutine dan LiveData

`kotlinx-coroutines-test` menyediakan `runTest`, `StandardTestDispatcher`, `UnconfinedTestDispatcher`, `advanceUntilIdle()`, dan scheduler virtual. `MainDispatcherRule` mengganti `Dispatchers.Main` pada awal test dan memulihkannya setelahnya. Test ViewModel yang memakai `runTest` mengendalikan coroutine tanpa menunggu waktu nyata. Test jaringan memakai `runBlocking` karena request HTTP benar-benar diproses oleh MockWebServer; delay dan timeout pada test tersebut adalah waktu jaringan lokal.

`InstantTaskExecutorRule` membuat task Architecture Components berjalan langsung/deterministik pada test LiveData. Observer di `KosakataViewModelTest` dipasang dengan `observeForever()` lalu dilepas secara eksplisit. Observer pada aplikasi produksi tetap memakai owner view Fragment.

## MockWebServer

`DictionaryRepositoryTest` membuat server lokal pada setup dan mematikannya saat teardown. Respons masuk antrean dengan status, header, body, keterlambatan, atau kebijakan socket. Test membaca request yang benar-benar diterima untuk memastikan path, query, encoding, User-Agent, header `If-None-Match`, tidak adanya fallback, serta pembatalan. Timeout dan cache diuji dengan konfigurasi OkHttp langsung. Ini memeriksa integrasi Retrofit/OkHttp lokal, bukan ketersediaan layanan production.

## Instrumentation

| Berkas | Tanggung jawab | Runtime terkini |
| --- | --- | --- |
| [ExampleInstrumentedTest.kt](../app/src/androidTest/java/com/mayudev/kbbidaring/ExampleInstrumentedTest.kt) | Mengambil target Context dan memeriksa nama paket aplikasi. | APK test berhasil dikompilasi; runtime perlu perangkat/emulator. |
| [KosakataDaoIntegrationTest.kt](../app/src/androidTest/java/com/mayudev/kbbidaring/KosakataDaoIntegrationTest.kt) | CRUD dan Flow pada Room in-memory; membuka DB berkas lalu memastikan row versi 1 dan JSON legacy dapat dibaca. | APK test berhasil dikompilasi; belum dieksekusi tanpa perangkat. |
| [NavigationGraphTest.kt](../app/src/androidTest/java/com/mayudev/kbbidaring/NavigationGraphTest.kt) | Memeriksa start destination, action, archiveId, saved state, dan back stack lewat TestNavHostController. | APK test berhasil dikompilasi; belum dieksekusi tanpa perangkat. |

Instrumentation memakai AndroidJUnitRunner dan `ApplicationProvider` untuk Context. Database in-memory ditutup pada teardown. Test database berkas menggunakan nama unik, menutup koneksi saat mengubah row legacy, membuka ulang melalui Room, dan menghapus berkas pada blok finally. Navigation test menggunakan `TestNavHostController`; ia tidak meluncurkan UI Fragment penuh atau membuktikan alur sentuh perangkat.

## Perintah

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebugAndroidTest
./gradlew assembleRelease
adb devices -l
./gradlew connectedDebugAndroidTest
```

Perintah connected hanya dapat dijalankan bila perangkat atau emulator kompatibel terdaftar. `assembleDebugAndroidTest` membuktikan kompilasi/pengemasan source test, bukan eksekusi. Android Lint adalah pemeriksaan statis Android yang tersedia melalui Gradle. Sonar tidak ditambahkan sebagai dependency; tool IDE yang tidak tersedia tidak boleh dilaporkan sebagai lulus.
