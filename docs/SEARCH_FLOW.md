# Alur pencarian kamus

## Alur normal

```mermaid
sequenceDiagram
    actor Pengguna
    participant Fragment as DictionaryFragment
    participant VM as DictionaryViewModel
    participant Input as DictionaryInput
    participant Repo as DictionaryRepository
    participant API as ApiEndpoint / Retrofit
    participant Mapper as DictionaryMapper

    Pengguna->>Fragment: Mengetik query lalu mengetuk Cari
    Fragment->>Fragment: Menyembunyikan keyboard
    Fragment->>VM: search(rawInput)
    VM->>Input: validate(rawInput)
    Input-->>VM: SearchInput atau alasan invalid
    VM->>VM: Cek activeKey / lastKey
    VM->>VM: Naikkan generation, batalkan Job lama, terbitkan Loading
    VM->>Repo: search(input)
    Repo->>Repo: Cek cooldown HTTP 429
    Repo->>API: GET words/{normalizedQuery}
    API-->>Repo: Response<WordResponseDto>
    Repo->>Mapper: map(body, originalQuery)
    Mapper-->>Repo: MainModel atau null
    Repo-->>VM: DictionarySearchState
    VM->>VM: Pastikan requestGeneration masih aktif
    VM-->>Fragment: StateFlow mengirim state terbaru
    Fragment->>Fragment: render(state)
```

## Tahap dan invariant

1. Tombol Cari mengambil teks apa adanya. TextWatcher tidak mencari otomatis; ia hanya meminta reset bila input dikosongkan setelah state non-Idle. Keyboard disembunyikan oleh Fragment sebelum `search()` dipanggil.
2. `DictionaryInput.validate()` memangkas spasi tepi, membuat bentuk lowercase memakai `Locale.ROOT`, dan membatasi panjang ke 64 Unicode code point. `originalQuery` tetap mempertahankan kapitalisasi hasil trim. Kode tidak menerapkan whitelist karakter.
3. `DictionaryViewModel` menangani input invalid tanpa memanggil repository. Kunci `query:<normalized>` menahan permintaan yang sama saat aktif. `lastKey` menahan lagi hasil Success, Suggestions, atau NotFound yang sudah selesai sampai state direset atau query berubah.
4. `launchSearch()` menaikkan `generation`, membatalkan Job sebelumnya, menyimpan kunci, lalu menerbitkan `Loading`. Semua state pencarian dimiliki ViewModel, bukan Fragment.
5. Repository memeriksa cooldown terlebih dahulu. Jika jeda masih aktif, ia mengembalikan `RateLimited` tanpa request jaringan.
6. Lookup tepat memakai `GET words/{slug}`. Untuk 404, repository hanya melakukan fallback jika body error dapat dibaca dan `error.code` persis `not_found`. Fallback meminta `GET search?q=...&limit=5`; kandidat yang slug atau headword-nya kosong/tidak valid dibuang.
7. `DictionaryMapper` mengubah DTO nullable menjadi `MainModel` hanya jika payload kata, headword, slug, dan sedikitnya satu definisi valid tersedia. Urutan sense dari API dipertahankan.
8. ViewModel hanya menerapkan respons bila nomor generasi request masih sama. Pembatalan Call jaringan menghemat kerja, sedangkan pemeriksaan generasi mencegah respons usang menimpa state terbaru jika pembatalan tiba setelah callback mulai selesai.
9. Fragment mengoleksi state melalui `repeatOnLifecycle(STARTED)` dan memetakan state ke loading, hasil, saran, validasi, atau pesan error.

## Cabang hasil dan error

```mermaid
flowchart TD
    Input[Input pengguna] --> Validate{Valid?}
    Validate -->|Tidak| Invalid[ValidationError; tanpa request]
    Validate -->|Ya| Cooldown{Cooldown aktif?}
    Cooldown -->|Ya| Limited[RateLimited]
    Cooldown -->|Tidak| Word[GET words/slug]
    Word -->|2xx + DTO valid| Success[Success / MainModel]
    Word -->|2xx tanpa body / pemetaan gagal / JSON rusak| InvalidResp[InvalidResponse]
    Word -->|400| BadRequest[ValidationError BAD_REQUEST]
    Word -->|404 dengan kode bukan not_found| InvalidResp
    Word -->|404 not_found| Search[GET search, limit 5]
    Search -->|Kandidat valid| Suggestions[Suggestions]
    Search -->|Data kosong| NotFound[NotFound]
    Search -->|429| Limited
    Search -->|5xx| Server[ServerError]
    Search -->|Status lain| Http[HttpError]
    Word -->|429| Limited
    Word -->|5xx| Server
    Word -->|IOException| Network[NetworkError]
    StartNew[Query baru / clear] --> Cancel[Batalkan Job lama dan naikkan generation]
    Cancel --> Stale[Hasil lama tidak boleh mengubah state]
```

## Rate limit dan pembatalan

`RateLimitCooldown` menerima `Retry-After` dalam detik atau tanggal HTTP GMT. Header kosong/tidak valid memakai fallback 60 detik; nilai dibatasi antara satu detik dan 24 jam. Cooldown dibagi per instance, dan Hilt memberikan instance scoped singleton. Deadline memakai jam monotonic; state ini hilang saat proses aplikasi dihentikan.

Adapter `Call.awaitResponse()` memakai `suspendCancellableCoroutine`. Pembatalan continuation memanggil `Call.cancel()`. Callback mengirim response/error hanya jika continuation masih aktif. `DictionaryRepository.lookup()` meneruskan `CancellationException`, bukan mengubahnya menjadi `NetworkError`; `DictionaryViewModel` mengakhiri job yang dibatalkan dan menjaga state terbaru lewat generation.

Saran dipilih lewat dialog. Pilihan mengirim query asal dan slug ke `selectSuggestion()`, lalu repository memvalidasi slug sebelum membentuk path request. Slug dinormalisasi dengan trim/lowercase dan batas code point; tanda baca tidak dihapus oleh validator.
