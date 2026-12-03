# Konsep Android pada proyek ini

Dokumen ini menghubungkan konsep yang tampak di source dengan tujuannya. Path di kolom terakhir menunjuk contoh kode nyata.

| Konsep | Pengertian, tujuan, dan pertimbangan di aplikasi | Contoh source |
| --- | --- | --- |
| Application | Objek tingkat proses yang dibuat sebelum Activity. Di sini menjadi akar Hilt, bukan pemilik state layar. | [KbbiDaringApplication.kt](../app/src/main/java/com/mayudev/kbbidaring/KbbiDaringApplication.kt), [Manifest](../app/src/main/AndroidManifest.xml) |
| Activity | Komponen Android yang menyediakan window dan host lifecycle. SplashScreen menampilkan pembuka; MainActivity menjadi host utama. | [SplashScreen.kt](../app/src/main/java/com/mayudev/kbbidaring/SplashScreen.kt), [MainActivity.kt](../app/src/main/java/com/mayudev/kbbidaring/MainActivity.kt) |
| Fragment | Tujuan UI yang dapat masuk/keluar dari back stack tanpa Activity baru. Ia mempunyai lifecycle sendiri dan lifecycle terpisah untuk view. | [DictionaryFragment.kt](../app/src/main/java/com/mayudev/kbbidaring/DictionaryFragment.kt) |
| Android Lifecycle | Status naik/turun yang dipakai untuk mengikat observer dan pekerjaan UI ke komponen yang aktif. `repeatOnLifecycle(STARTED)` menangguhkan kolektor saat view tidak aktif. | [DictionaryFragment.kt](../app/src/main/java/com/mayudev/kbbidaring/DictionaryFragment.kt) |
| Fragment View Lifecycle | View bisa dihancurkan sementara Fragment tetap hidup. Binding, adapter, dialog, dan listener harus dilepas di `onDestroyView()`. | [ListArchiveFragment.kt](../app/src/main/java/com/mayudev/kbbidaring/ListArchiveFragment.kt) |
| Intent | Pesan Android untuk meminta komponen lain dijalankan. SplashScreen memakai Intent eksplisit untuk membuka MainActivity. | [SplashScreen.kt](../app/src/main/java/com/mayudev/kbbidaring/SplashScreen.kt) |
| ViewBinding | Kelas compile-time yang memberi referensi bertipe ke view XML. Binding Fragment dibatasi pada lifecycle view dan dikosongkan pada cleanup. | [VocabDetailFragment.kt](../app/src/main/java/com/mayudev/kbbidaring/VocabDetailFragment.kt) |
| RecyclerView | Kontainer daftar yang membuat ulang sedikit view item saat scroll. | [fragment_archive.xml](../app/src/main/res/layout/fragment_archive.xml) |
| Adapter | Menghubungkan model data dengan item view; `onCreateViewHolder`, `onBindViewHolder`, dan `getItemCount` membentuk siklus daftar. | [ListArchiveAdapter.kt](../app/src/main/java/com/mayudev/kbbidaring/adapter/ListArchiveAdapter.kt) |
| ViewHolder | Menyimpan view/binding satu row untuk dipakai ulang RecyclerView. | [ListResultAdapter.kt](../app/src/main/java/com/mayudev/kbbidaring/adapter/ListResultAdapter.kt) |
| MVVM | Memisahkan rendering Fragment dari state/aksi ViewModel dan akses data repository. | [DictionaryViewModel.kt](../app/src/main/java/com/mayudev/kbbidaring/viewmodel/DictionaryViewModel.kt) |
| ViewModel | Menyimpan state terkait layar melintasi perubahan konfigurasi dan menyediakan scope coroutine. Ia tidak otomatis persisten setelah process death. | [KosakataViewModel.kt](../app/src/main/java/com/mayudev/kbbidaring/viewmodel/KosakataViewModel.kt) |
| Repository Pattern | Memusatkan akses API atau Room agar consumer tidak bergantung pada detail transport/database. | [ArchiveRepository.kt](../app/src/main/java/com/mayudev/kbbidaring/archive/ArchiveRepository.kt) |
| Dependency Injection | Mengalirkan dependency melalui constructor/provider, mengurangi pembuatan objek manual pada consumer. | [RepositoryModule.kt](../app/src/main/java/com/mayudev/kbbidaring/di/RepositoryModule.kt) |
| Hilt | Integrasi DI Android yang menetapkan komponen dan mendukung Activity, Fragment, serta ViewModel. | [NetworkModule.kt](../app/src/main/java/com/mayudev/kbbidaring/di/NetworkModule.kt) |
| Dagger | Mesin DI compile-time yang dipakai Hilt untuk memvalidasi graph dan menghasilkan wiring. Tidak ada container Dagger manual terpisah pada aplikasi. | [DatabaseModule.kt](../app/src/main/java/com/mayudev/kbbidaring/di/DatabaseModule.kt) |
| Constructor injection | Cara membuat dependency terlihat sebagai parameter constructor, sehingga kelas dapat diuji dengan objek pengganti. | [RoomArchiveRepository.kt](../app/src/main/java/com/mayudev/kbbidaring/archive/RoomArchiveRepository.kt) |
| Navigation Component | Mengatur host, destination, action, dan back stack antar Fragment. | [main_navigation.xml](../app/src/main/res/navigation/main_navigation.xml) |
| Safe Args | Plugin yang membuat Directions/Args bertipe dari graph sehingga argument navigasi tidak perlu dirakit sebagai key string manual pada alur produksi. | [ListArchiveFragment.kt](../app/src/main/java/com/mayudev/kbbidaring/ListArchiveFragment.kt) |
| Coroutine | Eksekusi terstruktur untuk menunggu operasi tanpa memblokir thread pemanggil. | [DictionaryRepository.kt](../app/src/main/java/com/mayudev/kbbidaring/dictionary/DictionaryRepository.kt) |
| CoroutineScope | Batas umur coroutine. `viewModelScope` dibatalkan bersama ViewModel; `lifecycleScope` mengikuti lifecycle view. | [DictionaryFragment.kt](../app/src/main/java/com/mayudev/kbbidaring/DictionaryFragment.kt) |
| Dispatcher | Menentukan konteks eksekusi coroutine. Test mengganti Main dengan dispatcher uji; kode repository sendiri tidak memanggil `withContext(IO)` secara eksplisit. | [MainDispatcherRule.kt](../app/src/test/java/com/mayudev/kbbidaring/MainDispatcherRule.kt) |
| Job | Handle untuk pekerjaan coroutine aktif; `cancel()` meminta pembatalan kooperatif. | [DictionaryViewModel.kt](../app/src/main/java/com/mayudev/kbbidaring/viewmodel/DictionaryViewModel.kt) |
| Suspend function | Fungsi yang dapat menangguhkan coroutine, bukan memblokir thread hanya karena ditandai `suspend`. | [KosakataDao.kt](../app/src/main/java/com/mayudev/kbbidaring/room/KosakataDao.kt) |
| Flow | API coroutine untuk rangkaian nilai seperti query database yang berubah. | [KosakataDao.kt](../app/src/main/java/com/mayudev/kbbidaring/room/KosakataDao.kt) |
| StateFlow | Flow hot dengan nilai terkini untuk state yang perlu dirender ulang. | [DictionarySearchState.kt](../app/src/main/java/com/mayudev/kbbidaring/dictionary/DictionarySearchState.kt) |
| MutableStateFlow | Varian tulis yang disimpan pemilik state; UI mendapat antarmuka read-only. | [DictionaryViewModel.kt](../app/src/main/java/com/mayudev/kbbidaring/viewmodel/DictionaryViewModel.kt) |
| LiveData | Observable Android yang dapat terikat pada LifecycleOwner. | [KosakataViewModel.kt](../app/src/main/java/com/mayudev/kbbidaring/viewmodel/KosakataViewModel.kt) |
| Channel | Sarana mengirim nilai antar-coroutine dengan kapasitas buffer tertentu. Event UI tidak disimpan sebagai history persisten. | [KosakataViewModel.kt](../app/src/main/java/com/mayudev/kbbidaring/viewmodel/KosakataViewModel.kt) |
| Sealed class | Hierarki state/event tertutup yang memungkinkan `when` memeriksa semua varian yang dikenal. | [DictionarySearchState.kt](../app/src/main/java/com/mayudev/kbbidaring/dictionary/DictionarySearchState.kt) |
| Data class | Tipe data yang menghasilkan equality/copy/destructuring berdasarkan property constructor. | [MainModel.kt](../app/src/main/java/com/mayudev/kbbidaring/model/MainModel.kt) |
| Synchronization | `@Synchronized` mengunci monitor instance untuk bagian kritis dalam proses ini. Ia membantu mengurutkan perubahan job/kunci/generasi, tetapi bukan penyimpanan lintas proses. | [RateLimitCooldown.kt](../app/src/main/java/com/mayudev/kbbidaring/dictionary/RateLimitCooldown.kt) |
| Retrofit | Membuat client dari interface endpoint beranotasi dan mengubah response ke DTO. | [ApiEndpoint.kt](../app/src/main/java/com/mayudev/kbbidaring/retrofit/ApiEndpoint.kt) |
| OkHttp | Melakukan transport HTTP, timeout, interceptor, dan cache. | [ApiConfiguration.kt](../app/src/main/java/com/mayudev/kbbidaring/retrofit/ApiConfiguration.kt) |
| Gson | Mengubah JSON dan DTO serta dipakai TypeConverter untuk list string. | [Converters.kt](../app/src/main/java/com/mayudev/kbbidaring/room/Converters.kt) |
| Room | Abstraksi SQLite Android yang menghasilkan database/DAO dan mengobservasi query. | [KosakataDB.kt](../app/src/main/java/com/mayudev/kbbidaring/room/KosakataDB.kt) |
| Entity | Representasi tabel dan kolom Room. | [Kosakata.kt](../app/src/main/java/com/mayudev/kbbidaring/room/Kosakata.kt) |
| DAO | Kontrak query database yang implementasinya dibuat Room. | [KosakataDao.kt](../app/src/main/java/com/mayudev/kbbidaring/room/KosakataDao.kt) |
| TypeConverter | Mengubah tipe Kotlin yang tidak menjadi kolom SQLite langsung menjadi format kolom yang disimpan. | [Converters.kt](../app/src/main/java/com/mayudev/kbbidaring/room/Converters.kt) |
| JUnit | Framework test yang menyediakan `@Test`, assertion, dan rule pada suite ini. | [DictionaryInputTest.kt](../app/src/test/java/com/mayudev/kbbidaring/DictionaryInputTest.kt) |
| Mockito | Membuat mock, menyiapkan hasil, dan memverifikasi interaksi dependency. Mockito Inline membantu kasus kelas final Kotlin. | [DictionaryViewModelTest.kt](../app/src/test/java/com/mayudev/kbbidaring/DictionaryViewModelTest.kt) |
| MockWebServer | Server HTTP lokal untuk menguji request Retrofit/OkHttp dan respons terkontrol. | [DictionaryRepositoryTest.kt](../app/src/test/java/com/mayudev/kbbidaring/DictionaryRepositoryTest.kt) |
| Unit test | Memeriksa aturan/kelas terisolasi di JVM tanpa Android runtime. | [DictionaryMapperTest.kt](../app/src/test/java/com/mayudev/kbbidaring/DictionaryMapperTest.kt) |
| Instrumentation test | Menjalankan test dengan Android runtime, Context, Room, dan resource di emulator/perangkat. | [KosakataDaoIntegrationTest.kt](../app/src/androidTest/java/com/mayudev/kbbidaring/KosakataDaoIntegrationTest.kt) |
| Gradle | Mengorkestrasi plugin, variant, dependency, kompilasi, test, lint, dan packaging. | [app/build.gradle](../app/build.gradle) |
| Kapt | Menjalankan annotation processor Kotlin seperti compiler Hilt dan Room pada build ini. | [app/build.gradle](../app/build.gradle) |
| Annotation processing | Membaca anotasi compile-time untuk menghasilkan adapter/graph terstruktur; Room juga mengekspor schema. Kode generated tidak diedit manual. | [KosakataDB.kt](../app/src/main/java/com/mayudev/kbbidaring/room/KosakataDB.kt) |

### Catatan eksekusi asinkron

`suspend` sendiri tidak memilih dispatcher. DAO memakai fungsi suspend/Flow Room dan Retrofit Call dijembatani callback ke continuation. Test dan komponen Android mengatur scope/dispatcher sesuai kebutuhan. Jangan menyimpulkan semua fungsi suspend otomatis berjalan di thread IO atau semua Flow otomatis mengoleksi tanpa collector.
