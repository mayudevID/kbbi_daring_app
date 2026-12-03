# Startup dan lifecycle Android

## Urutan startup

```mermaid
sequenceDiagram
    participant OS as Android
    participant App as KbbiDaringApplication
    participant Splash as SplashScreen
    participant Main as MainActivity
    participant Nav as NavHostFragment
    participant Dict as DictionaryFragment
    OS->>App: Membuat Application yang terdaftar di Manifest
    App->>App: Hilt menyiapkan akar dependency graph
    OS->>Splash: Membuka Activity launcher
    Splash->>Splash: Inflate ActivitySplashScreenBinding
    Splash-->>Main: Handler menjadwalkan Intent setelah 1.500 ms
    Splash->>Splash: finish() setelah startActivity
    OS->>Main: Membuat Activity utama
    Main->>Nav: Memuat activity_main.xml dan navigation graph
    Nav->>Dict: Membuat start destination
```

`KbbiDaringApplication` didaftarkan melalui `android:name` di manifest. `@HiltAndroidApp` menghasilkan integrasi graph untuk proses aplikasi. Application hidup lebih lama daripada Activity, tetapi tidak memegang binding atau state tampilan.

`SplashScreen.onCreate()` meng-inflate ViewBinding lokal, mengatur status bar, kemudian menggunakan `Handler().postDelayed` selama 1.500 ms. Intent eksplisit membuka `MainActivity`; `finish()` menghapus SplashScreen dari back stack. Callback Handler tidak dibatalkan secara eksplisit bila Activity dihancurkan lebih awal, sehingga jangan menganggap SplashScreen menyimpan atau memulihkan penundaan lintas proses.

`MainActivity` mengikat layout yang hanya berisi `FragmentContainerView` dengan `NavHostFragment`, dan menyembunyikan ActionBar. `app:defaultNavHost="true"` membuat host navigasi menerima perilaku tombol kembali sistem. MainActivity tidak mengelola query kamus.

## Activity, Fragment, dan Fragment View

Activity dan Fragment memiliki lifecycle sendiri. Fragment dapat tetap berada pada back stack saat View-nya dihancurkan. Karena itu referensi ke widget harus dibatasi pada Fragment View Lifecycle.

```mermaid
stateDiagram-v2
    [*] --> FragmentCreated
    FragmentCreated --> ViewCreated: onCreateView / onViewCreated
    ViewCreated --> Started: onStart
    Started --> Resumed: onResume
    Resumed --> Started: onPause
    Started --> ViewStopped: onStop
    ViewStopped --> Started: view dibuat/ditampilkan kembali
    ViewStopped --> ViewDestroyed: onDestroyView
    ViewDestroyed --> ViewCreated: Fragment masih ada di back stack
    ViewDestroyed --> FragmentDestroyed: onDestroy
```

Ketiga Fragment mengisi nullable backing property `_binding` pada `onViewCreated()` dan memakai getter non-null `binding` saat view masih ada. `onDestroyView()` melepas adapter/listener/dialog yang menyimpan referensi widget lalu mengatur binding menjadi `null`. Ini mencegah ViewModel atau adapter mempertahankan hierarki view yang sudah dihancurkan.

## Lifecycle-aware observation

- `viewLifecycleOwner` mewakili lifecycle view Fragment, bukan seluruh umur objek Fragment.
- `viewLifecycleOwner.lifecycleScope` membatalkan child coroutine ketika lifecycle view dihancurkan.
- `repeatOnLifecycle(Lifecycle.State.STARTED)` menunda koleksi StateFlow dan event ketika view tidak terlihat pada state STARTED, membatalkan blok koleksi saat turun di bawah state tersebut, lalu menjalankannya lagi ketika kembali STARTED.
- LiveData yang diamati memakai `viewLifecycleOwner` otomatis aktif hanya selama owner aktif dan melepas observer setelah view dihancurkan.
- `onResume()` pada DictionaryFragment membaca state ViewModel terbaru untuk merender ulang setelah layar kembali interaktif. `onStop()` menutup dialog yang menggunakan context view.

`onViewCreated()` adalah tempat binding sudah tersedia dan listener/observer dapat dipasang. `onDestroyView()` adalah batas cleanup view; `onDestroy()` tidak digunakan untuk menggantikan cleanup itu.

## ViewModel dan konfigurasi

ViewModel yang diperoleh lewat `by viewModels()` biasanya bertahan saat Activity atau view dibuat ulang karena perubahan konfigurasi. `viewModelScope` mengikuti umur ViewModel dan dibatalkan ketika ViewModel benar-benar dibersihkan. Ini memberi kesempatan melanjutkan state selama rotasi, tetapi tidak menyimpan state secara permanen.

Argumen `archiveId` disediakan oleh Navigation dan record detail dibaca kembali dari Room. Setelah process death, Navigation dapat memulihkan argumen sesuai mekanisme framework, tetapi kode tidak memakai `SavedStateHandle` untuk menyimpan state query. Jangan mengasumsikan query, event Channel, Job jaringan, atau state sementara bertahan setelah proses dihentikan.

Adapter, listener TextWatcher, dan dialog adalah resource view. Repository, Room, dan ViewModel memiliki umur yang berbeda; memisahkan kepemilikan ini menghindari kebocoran Activity/Fragment.
