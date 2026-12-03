# Panduan dari Flutter ke Android native

Konsep Flutter dapat membantu memahami aplikasi ini, tetapi pasangan pada tabel adalah perbandingan fungsi, bukan padanan satu-ke-satu. Android memberi tanggung jawab langsung pada platform lifecycle, resource, dan thread.

| Flutter | Android native pada proyek | Persamaan dan perbedaan |
| --- | --- | --- |
| Widget-based screen | Activity/Fragment dan layout XML | Keduanya membentuk UI; Android memisahkan host Activity, tujuan Fragment, dan hierarki resource XML. |
| Widget lifecycle | Activity Lifecycle dan Fragment View Lifecycle | Flutter membangun ulang widget tree melalui lifecycle framework. Fragment dapat tetap ada setelah view dihancurkan, sehingga binding harus dibersihkan di `onDestroyView()`. |
| `BuildContext` | Context Android | Keduanya memberi akses ke resource/framework, tetapi Activity Context dapat menahan window. Dependency berumur aplikasi memakai Application Context. |
| State management | ViewModel, StateFlow, dan LiveData | Keduanya menyuplai state ke UI. ViewModel mengikuti lifecycle AndroidX dan dapat bertahan pada perubahan konfigurasi; ia bukan penyimpanan setelah process death. |
| Stream | Kotlin Flow / StateFlow | Flow coroutine dapat cold dan dijalankan saat dikoleksi; StateFlow hot menyimpan nilai terkini. Lifecycle koleksi perlu diatur dengan `repeatOnLifecycle`. |
| `Future` / `async` | Suspend function dan Coroutine | Keduanya mendukung kerja asinkron, tetapi suspend function berjalan dalam CoroutineScope dan pembatalannya kooperatif. Fungsi `suspend` sendiri tidak menentukan dispatcher. |
| `StreamBuilder` | Collector Flow atau observer LiveData | Fragment mengoleksi StateFlow pada lifecycle STARTED; LiveData dapat dipasangkan dengan LifecycleOwner. |
| `Navigator` | NavController dan Navigation Component | Keduanya mengelola perpindahan layar. Di sini destination utama adalah Fragment pada satu NavHost Activity; SplashScreen masih Activity tersendiri. |
| Named route arguments | Safe Args | Safe Args menghasilkan Directions/Args bertipe dari navigation graph, misalnya integer `archiveId`; bukan string route bebas. |
| Provider/service locator | Hilt Dependency Injection | Consumer menerima dependency dari constructor/provider. Hilt/Dagger menghasilkan graph saat build; scope perlu dibaca dari anotasinya. |
| `ListView.builder` | RecyclerView dan Adapter/ViewHolder | Keduanya mendaur ulang tampilan list; Adapter Android mengikat item pada ViewHolder dan perlu menghormati posisi holder terbaru. |
| Dio/http package | Retrofit dan OkHttp | Retrofit memetakan interface endpoint dan DTO; OkHttp menjalankan transport, timeout, interceptor, dan cache. |
| SQLite plugin | Room Database, Entity, dan DAO | Room menghasilkan query/database dari anotasi, mengawasi perubahan Flow/LiveData, dan memakai TypeConverter untuk `List<String>`. |
| Dart model | Kotlin data class/DTO/Entity | Mirip sebagai struktur data, tetapi DTO jaringan, model domain, dan entity database di proyek punya tujuan terpisah. |
| Exception/network result | Sealed DictionarySearchState | State bertipe memisahkan sukses, loading, saran, validasi, rate limit, dan kegagalan yang berbeda. |
| `dispose()` pada widget | `onDestroyView()` dan LifecycleScope | Listener, adapter, dialog, dan binding view dilepas sesuai umur Fragment View. Coroutine lifecycle-aware dibatalkan oleh scope pemiliknya. |
| Dart unit test | JUnit JVM unit test | Test lokal memeriksa Kotlin tanpa Android runtime, biasanya menggunakan mock untuk dependency. |
| Mockito/mocktail | Mockito Core, Inline, Mockito-Kotlin | Stub mengatur hasil mock; verify memeriksa interaksi. Inline mendukung mocking kelas final Kotlin pada konfigurasi ini. |
| Flutter integration test | Android instrumentation test | Berjalan di emulator/perangkat dengan Android runtime. Mengompilasi APK instrumentation belum berarti test berhasil dijalankan. |
| `pubspec.yaml` | Gradle plugins dan dependencies | Gradle membangun variant Android serta menjalankan Kapt, Safe Args, lint, test, dan packaging. |

## Membaca state pencarian dengan kacamata Flutter

Pada [DictionaryFragment](../app/src/main/java/com/mayudev/kbbidaring/DictionaryFragment.kt), event tombol memanggil `DictionaryViewModel.search()`. ViewModel menerbitkan `DictionarySearchState` ke StateFlow. Fragment mengoleksinya saat lifecycle view `STARTED` lalu memperbarui binding. Secara fungsi mirip pemisahan state dan rendering di Flutter, tetapi lifecycle collector Android harus mengikuti `viewLifecycleOwner` agar tidak menyimpan view yang telah dihancurkan.

## Dependency dan data lokal

`DictionaryViewModel` menerima `DictionaryRepository` dan `ArchiveRepository` melalui constructor yang dikelola Hilt. Untuk test, repository dapat diganti mock. Arsip diambil melalui `ArchiveRepository`, lalu Room mengirim emisi baru ketika tabel berubah. Mengubah state tombol tidak berarti menulis Room; mutasi terjadi di fungsi suspend repository.

## Navigasi dan argumen

Graph pada [main_navigation.xml](../app/src/main/res/navigation/main_navigation.xml) mendefinisikan destination dan tipe argumen. Adapter arsip meneruskan entity yang dipilih ke Fragment; Fragment memanggil Directions dengan ID integer. Detail membaca ulang record berdasarkan ID, sehingga argumen navigasi tidak menjadi salinan data detail.

## Sumber contoh

- Startup: [SplashScreen.kt](../app/src/main/java/com/mayudev/kbbidaring/SplashScreen.kt), [MainActivity.kt](../app/src/main/java/com/mayudev/kbbidaring/MainActivity.kt).
- Search/state: [DictionaryViewModel.kt](../app/src/main/java/com/mayudev/kbbidaring/viewmodel/DictionaryViewModel.kt), [DictionarySearchState.kt](../app/src/main/java/com/mayudev/kbbidaring/dictionary/DictionarySearchState.kt).
- Dependency: [NetworkModule.kt](../app/src/main/java/com/mayudev/kbbidaring/di/NetworkModule.kt), [RepositoryModule.kt](../app/src/main/java/com/mayudev/kbbidaring/di/RepositoryModule.kt).
- Persistensi: [KosakataDao.kt](../app/src/main/java/com/mayudev/kbbidaring/room/KosakataDao.kt), [RoomArchiveRepository.kt](../app/src/main/java/com/mayudev/kbbidaring/archive/RoomArchiveRepository.kt).
- Test: [DictionaryRepositoryTest.kt](../app/src/test/java/com/mayudev/kbbidaring/DictionaryRepositoryTest.kt), [NavigationGraphTest.kt](../app/src/androidTest/java/com/mayudev/kbbidaring/NavigationGraphTest.kt).
