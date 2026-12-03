# Arsitektur KBBI Daring

Dokumen ini menjelaskan susunan aplikasi yang ada pada source saat ini. Aplikasi memakai MVVM dengan repository untuk memisahkan akses data. Ini bukan implementasi Clean Architecture berlapis lengkap: aturan pencarian berada pada package `dictionary`, tetapi belum ada modul atau boundary domain terpisah.

## Gambaran umum

`KbbiDaringApplication` memulai graph Hilt. `SplashScreen` tetap menjadi Activity launcher yang membuka `MainActivity`. Activity utama menampilkan satu `NavHostFragment`; tiga layar utama berupa Fragment dengan ViewBinding dan ViewModel masing-masing.

```mermaid
flowchart TD
    App[KbbiDaringApplication] --> Hilt[Hilt SingletonComponent]
    Splash[SplashScreen Activity] --> Main[MainActivity]
    Main --> Nav[NavHostFragment]
    Nav --> Dict[DictionaryFragment]
    Nav --> Archive[ListArchiveFragment]
    Nav --> Detail[VocabDetailFragment]
    Dict --> DVM[DictionaryViewModel]
    DVM --> DRepo[DictionaryRepository]
    DVM --> Input[DictionaryInput]
    DRepo --> Mapper[DictionaryMapper]
    DRepo --> Endpoint[ApiEndpoint]
    Endpoint --> Retrofit[Retrofit / OkHttp]
    DVM --> ARepo[ArchiveRepository]
    Archive --> KVM[KosakataViewModel]
    Detail --> VVM[VocabDetailViewModel]
    KVM --> ARepo
    VVM --> ARepo
    ARepo --> RoomRepo[RoomArchiveRepository]
    RoomRepo --> Persistence[ArchivePersistence]
    RoomRepo --> DAO[KosakataDao]
    DAO --> DB[KosakataDB]
```

Garis dari setiap ViewModel ke dependency-nya berarti pemanggilan API pada runtime. Hilt merakit dependency constructor dan provider; layar tidak membuat database atau Retrofit sendiri.

## Paket dan tanggung jawab

| Area | Tanggung jawab | Contoh |
| --- | --- | --- |
| Presentasi | Menangani input, lifecycle view, rendering, snackbar, dialog, dan navigasi. | [DictionaryFragment](../app/src/main/java/com/mayudev/kbbidaring/DictionaryFragment.kt), [ListArchiveFragment](../app/src/main/java/com/mayudev/kbbidaring/ListArchiveFragment.kt), [VocabDetailFragment](../app/src/main/java/com/mayudev/kbbidaring/VocabDetailFragment.kt) |
| ViewModel | Memiliki state pencarian, memanggil repository, dan menghasilkan event UI. | [viewmodel](../app/src/main/java/com/mayudev/kbbidaring/viewmodel/DictionaryViewModel.kt) |
| Logika kamus | Memvalidasi input, memetakan DTO, mengklasifikasikan HTTP, dan mengelola cooldown. | [dictionary](../app/src/main/java/com/mayudev/kbbidaring/dictionary/DictionaryInput.kt) |
| Repository kamus | Mengubah callback Retrofit menjadi operasi suspend dan state domain. | [DictionaryRepository](../app/src/main/java/com/mayudev/kbbidaring/dictionary/DictionaryRepository.kt) |
| Repository arsip | Menyediakan kontrak arsip dan mendelegasikan ke Room. | [archive](../app/src/main/java/com/mayudev/kbbidaring/archive/ArchiveRepository.kt) |
| Jaringan | Mengonfigurasi Retrofit/OkHttp, endpoint, dan DTO JSON. | [retrofit](../app/src/main/java/com/mayudev/kbbidaring/retrofit/ApiConfiguration.kt) |
| Persistence | Menyimpan entity `Kosakata`, query Flow, dan JSON arti. | [room](../app/src/main/java/com/mayudev/kbbidaring/room/KosakataDB.kt) |
| Wiring | Menyediakan instance dan binding interface melalui Hilt. | [di](../app/src/main/java/com/mayudev/kbbidaring/di/NetworkModule.kt) |

## Pola MVVM yang digunakan

- Fragment adalah lapisan presentasi. Ia menerjemahkan klik dan teks menjadi pemanggilan ViewModel, lalu merender `StateFlow` atau `LiveData`.
- ViewModel menyimpan state yang berhubungan dengan layar dan memakai `viewModelScope` untuk operasi asinkron.
- Repository memisahkan pemanggil UI dari Retrofit atau DAO. Untuk arsip, konsumen bergantung pada interface `ArchiveRepository`; untuk kamus, `DictionaryRepository` adalah kelas konkret yang disuntikkan.
- DTO, model domain `MainModel`, dan entity Room `Kosakata` memiliki tujuan berbeda. Mapper dan `ArchivePersistence` melakukan transformasi di antara bentuk-bentuk tersebut.

MVVM mengatur hubungan antara view, state pemilik layar, dan akses data. Repository Pattern mengelompokkan akses data. Dependency Injection menyuplai objek. Ketiganya saling melengkapi, tetapi tidak dengan sendirinya membuat proyek mengikuti Clean Architecture.

## Kepemilikan state

`DictionaryViewModel` memiliki satu `MutableStateFlow<DictionarySearchState>` dan mengekspos `StateFlow` read-only. Event penyimpanan memakai `Channel.BUFFERED` dan `receiveAsFlow()`. `KosakataViewModel` meneruskan `LiveData` repository tanpa membuat list observable kedua. `VocabDetailViewModel` mengamati Flow database untuk ID terpilih lalu mengeksposnya sebagai LiveData.

StateFlow mengingat nilai terkini selama instance ViewModel hidup. LiveData/Flow database dapat memuat ulang data persisten. Channel event bukan penyimpanan persisten dan tidak menjamin pengiriman tepat satu kali melintasi penghentian proses atau seluruh kemungkinan lifecycle.

## Batas saat ini

- MainActivity hanya menginisialisasi host navigasi; SplashScreen masih Activity terpisah.
- Validasi dan lookup API berada di package aplikasi `dictionary`, bukan modul domain Gradle terpisah.
- Cache HTTP berada pada OkHttp. Arsip berada pada Room. Tidak ada cache repository kamus buatan sendiri.
- Entity arsip memakai schema Room versi 1 dan database `kosakata542.db`; implementasi dokumentasi tidak mengubah bentuk atau migrasinya.
- Hilt memakai Dagger sebagai mesin dependency injection di balik komponen dan code generation. Kelas yang tidak memiliki scope eksplisit tidak boleh dianggap singleton.
