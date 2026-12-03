# State dan event

## Jenis observable yang digunakan

| API | Karakteristik | Penggunaan pada proyek |
| --- | --- | --- |
| `Flow<T>` | Aliran coroutine yang biasanya dijalankan ketika dikoleksi. | Query Room di `KosakataDao` dan pengamatan record per ID. |
| `StateFlow<T>` | Flow hot yang menyimpan nilai terkini dan selalu memiliki state awal. | `DictionaryViewModel.state` untuk `DictionarySearchState`. |
| `MutableStateFlow<T>` | Sisi tulis StateFlow untuk pemilik state. | State kamus dan ID record terpilih pada detail. |
| `LiveData<T>` | Observable lifecycle-aware Android. | Daftar arsip serta record detail yang diamati Fragment. |
| `Channel<T>` | Antrian komunikasi coroutine; kapasitasnya menentukan buffering. | Event snackbar hasil simpan/hapus. |
| `receiveAsFlow()` | View Flow atas receive channel untuk dikoleksi coroutine. | Properti `events` kedua ViewModel event. |

## Pencarian

`DictionaryViewModel` menjadi satu-satunya pemilik `MutableStateFlow<DictionarySearchState>`. UI menerima `asStateFlow()` read-only. State menggambarkan kondisi yang perlu dirender ulang: `Idle`, `Loading`, `Success`, `Suggestions`, `NotFound`, `ValidationError`, `NetworkError`, `RateLimited`, `ServerError`, `InvalidResponse`, atau `HttpError`.

```mermaid
stateDiagram-v2
    [*] --> Idle
    Idle --> Loading: query valid
    Idle --> ValidationError: input invalid
    Loading --> Success: DTO berhasil dipetakan
    Loading --> Suggestions: 404 not_found lalu kandidat tersedia
    Loading --> NotFound: kata dan saran tidak ditemukan
    Loading --> ValidationError: HTTP 400
    Loading --> NetworkError: IOException
    Loading --> RateLimited: HTTP 429 / cooldown aktif
    Loading --> ServerError: HTTP 5xx
    Loading --> InvalidResponse: payload rusak / pemetaan gagal
    Loading --> HttpError: status lain
    Loading --> Loading: query baru; Job lama dibatalkan
    Success --> Idle: clear
    Suggestions --> Loading: pilih saran
    ValidationError --> Idle: clear
```

Satu state baru menggantikan state lama. Perubahan Activity/Fragment karena konfigurasi biasanya mempertahankan instance ViewModel, sehingga nilai StateFlow saat ini dapat dirender kembali. State tidak disimpan ke disk dan tidak dijamin bertahan process death.

## Pengendalian request

`viewModelScope` menjalankan lookup dan operasi arsip terkait ViewModel. `currentJob` menyimpan job lookup; `activeKey` mendeteksi request identik yang masih berjalan; `lastKey` membatasi pengulangan hasil tertentu yang sudah selesai. Metode publik pencarian dan reset memakai `@Synchronized`, sedangkan callback hasil masuk pada monitor ViewModel yang sama.

Setiap pencarian baru menaikkan `generation`. Job lama dibatalkan dan request baru menerima nomor generasi yang ditangkap. Saat hasil tiba, hanya nomor yang sama dengan `generation` saat ini dapat menulis state. Ini melengkapi pembatalan Coroutine untuk menghindari state lama menang dalam race respons.

## Arsip dan detail

- `KosakataViewModel.allKosakata` menunjuk langsung ke `repository.observeAll()`. Tidak ada salinan list state kedua. Observer Fragment memakai `viewLifecycleOwner`.
- Penghapusan memakai `viewModelScope`. Setelah repository berhasil, ViewModel mengirim `ArchiveEvent.Deleted`; exception biasa menghasilkan `DeleteFailed`, sedangkan `CancellationException` dilempar ulang.
- `VocabDetailViewModel` menyimpan `MutableStateFlow<Int?>`. `filterNotNull()` mencegah query sebelum ID diberikan; `flatMapLatest()` mengganti Flow record ketika ID berubah; `asLiveData()` menyediakan output Android lifecycle-aware.
- Nilai `null` dari Room bermakna baris tidak tersedia, misalnya record dihapus saat layar detail terbuka. Fragment menampilkan status hilang.

## State UI dan event UI

StateFlow/LiveData mewakili kondisi yang dapat dirender kembali. Event Channel mewakili feedback singkat setelah mutasi, seperti Snackbar. Channel dibuat dengan `Channel.BUFFERED`, sehingga producer dapat mengirim sementara consumer belum langsung menerima. `receiveAsFlow()` mengonsumsi elemen channel; event tidak menjadi history state dan tidak dijamin tepat sekali melewati rotasi, beberapa collector, atau process death. UI memasang collector event di `repeatOnLifecycle(STARTED)`.

`viewLifecycleOwner.lifecycleScope` membatalkan koleksi ketika view dihancurkan. `repeatOnLifecycle` menghentikan blok koleksi di bawah STARTED dan memulainya lagi ketika lifecycle kembali aktif. LiveData otomatis mengaitkan observer dengan owner yang sama.
