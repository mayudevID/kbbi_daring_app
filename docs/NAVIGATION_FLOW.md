# Navigation Component dan Safe Args

## Host dan graph

`SplashScreen` adalah Activity launcher dan membuka `MainActivity` melalui Intent eksplisit. `MainActivity` menggunakan [activity_main.xml](../app/src/main/res/layout/activity_main.xml), yang berisi `FragmentContainerView` dengan nama `NavHostFragment`, `defaultNavHost=true`, dan graph [main_navigation.xml](../app/src/main/res/navigation/main_navigation.xml).

Graph menetapkan `DictionaryFragment` sebagai start destination. Dengan demikian aplikasi memiliki satu Activity utama untuk layar kamus/arsip/detail, tetapi keseluruhan aplikasi tetap memiliki Activity SplashScreen terpisah.

```mermaid
flowchart LR
    Splash[SplashScreen Activity] -->|Intent; setelah 1.500 ms| Main[MainActivity]
    Main --> Host[NavHostFragment]
    Host --> Dict[DictionaryFragment<br/>start destination]
    Dict -->|action_dictionaryFragment_to_archiveFragment<br/>launchSingleTop| Archive[ListArchiveFragment]
    Archive -->|action_archiveFragment_to_vocabDetailFragment<br/>archiveId: Int| Detail[VocabDetailFragment]
    Detail -->|popBackStack / sistem kembali| Archive
    Archive -->|popBackStack / sistem kembali| Dict
```

## Destination dan argumen

| Destination | ID graph | Tujuan |
| --- | --- | --- |
| `DictionaryFragment` | `dictionaryFragment` | Start destination dan pencarian kata. |
| `ListArchiveFragment` | `archiveFragment` | Menampilkan daftar arsip tersimpan. |
| `VocabDetailFragment` | `vocabDetailFragment` | Membaca satu record arsip berdasarkan ID. |

Action detail mendeklarasikan `archiveId` sebagai `integer`. Plugin Safe Args menghasilkan `DictionaryFragmentDirections`, `ListArchiveFragmentDirections`, dan `VocabDetailFragmentArgs`. Fragment memakai Directions untuk membentuk action bertipe, lalu detail membaca `archiveId` melalui `fromBundle(requireArguments())`. Kode tidak mengirim salinan definisi sebagai argument; database adalah sumber detail.

`NavController.currentDestination` diperiksa sebelum navigasi dari tombol arsip dan pilihan row. Pengecekan ini mencegah aksi berulang ketika destination sudah berpindah. Kedua action memakai `launchSingleTop=true`, yang mencegah instance destination yang sama ditambahkan di atas dirinya dalam kondisi terkait.

## Back stack

Tombol kembali layar arsip dan detail memanggil `popBackStack()`. Host yang `defaultNavHost` juga menangani tombol kembali sistem. Alur normal detail → arsip → kamus mengikuti entry yang sudah ada pada back stack. `SplashScreen.finish()` menutup Activity splash setelah MainActivity dibuka, sehingga splash bukan tujuan kembali dari aplikasi utama.

## Bukti test

`NavigationGraphTest` menggunakan `TestNavHostController` untuk memeriksa start destination, action, argumen ID, pemulihan state, dan dua pemanggilan `popBackStack()`. Test ini merupakan instrumentation test: source dan APK-nya dapat dikompilasi tanpa membuktikan runtime pada perangkat. Hasil eksekusi perangkat dicatat terpisah pada [Testing](TESTING.md) dan laporan fase.
