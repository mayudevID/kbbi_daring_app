# Arsip dan Room Database

## Bentuk penyimpanan

`KosakataDB` adalah deklarasi abstrak `RoomDatabase` dengan schema versi 1 dan satu entity, [Kosakata](../app/src/main/java/com/mayudev/kbbidaring/room/Kosakata.kt). Hilt membukanya dengan nama berkas `kosakata542.db`. Entity memiliki primary key integer `id` auto-generate, serta kolom `vocab`, `lema`, dan `arti`. `Converters` mengubah `List<String>` menjadi JSON menggunakan Gson dan membacanya kembali dengan urutan array yang sama.

DAO mengamati daftar dengan `SELECT * FROM kosakata ORDER BY id ASC`, mengamati detail dengan `WHERE id = :id LIMIT 1`, dan memiliki fungsi suspend untuk insert/delete. Room menghasilkan implementasi DAO/database dan mengirim emisi baru pada Flow observasi saat tabel berubah.

```mermaid
flowchart LR
    DVM[DictionaryViewModel]
    KVM[KosakataViewModel]
    VVM[VocabDetailViewModel]
    Contract[ArchiveRepository]
    Impl[RoomArchiveRepository]
    Snapshot[ArchivePersistence]
    DAO[KosakataDao]
    DB[KosakataDB]
    Entity[Kosakata entity]
    DVM --> Contract
    KVM --> Contract
    VVM --> Contract
    Contract -. Hilt @Binds .-> Impl
    Impl --> Snapshot
    Impl --> DAO
    DAO --> DB
    DB --> Entity
```

`ArchiveRepository` memisahkan consumer dari Room. `RoomArchiveRepository` mengubah Flow daftar ke LiveData dengan `asLiveData()`, meneruskan Flow record, dan mendelegasikan write suspend. `ArchivePersistence.snapshot()` membentuk entity baru dengan ID nol agar Room mengisi key, menyimpan query asli sebagai `vocab`, headword kanonis sebagai `lema`, dan salinan daftar definisi sebagai `arti`.

## Penyimpanan hasil

```mermaid
sequenceDiagram
    participant UI as DictionaryFragment
    participant VM as DictionaryViewModel
    participant Repo as RoomArchiveRepository
    participant Mapper as ArchivePersistence
    participant DAO as KosakataDao
    UI->>VM: saveCurrentResult()
    VM->>Repo: save(MainModel)
    Repo->>Mapper: snapshot(result)
    Mapper-->>Repo: Kosakata(id=0, vocab, lema, arti copy)
    Repo->>DAO: addKosakata(entity) suspend
    DAO-->>Repo: insert selesai
    Repo-->>VM: selesai
    VM-->>UI: DictionaryEvent.Archived
```

Event sukses diterbitkan setelah DAO selesai. Exception database merambat ke ViewModel lalu menghasilkan `ArchiveFailed`. Pembatalan Coroutine tetap diteruskan sebagai pembatalan.

## Membaca daftar dan detail

```mermaid
sequenceDiagram
    participant UI as ListArchiveFragment
    participant VM as KosakataViewModel
    participant Repo as RoomArchiveRepository
    participant DAO as KosakataDao
    participant Room as KosakataDB
    UI->>VM: observe allKosakata dengan viewLifecycleOwner
    VM->>Repo: observeAll()
    Repo->>DAO: getKosakata() Flow
    DAO->>Room: SELECT * ORDER BY id ASC
    Room-->>UI: LiveData daftar terbaru
```

```mermaid
sequenceDiagram
    participant UI as VocabDetailFragment
    participant VM as VocabDetailViewModel
    participant Repo as RoomArchiveRepository
    participant DAO as KosakataDao
    UI->>UI: Baca archiveId melalui Safe Args
    UI->>VM: loadRecord(id)
    VM->>Repo: observeRecord(id)
    Repo->>DAO: observeKosakata(id)
    DAO->>DAO: SELECT ... WHERE id = :id LIMIT 1
    DAO-->>VM: Flow<Kosakata?>
    VM-->>UI: LiveData record atau null
    UI->>UI: Render detail atau status tidak tersedia
```

## Penghapusan

```mermaid
sequenceDiagram
    participant UI as ListArchiveFragment
    participant VM as KosakataViewModel
    participant Repo as RoomArchiveRepository
    participant DAO as KosakataDao
    UI->>VM: deleteData(record)
    VM->>Repo: delete(record) dalam viewModelScope
    Repo->>DAO: deleteKosakata(record) suspend
    DAO-->>Repo: selesai / exception
    Repo-->>VM: hasil operasi
    VM-->>UI: ArchiveEvent.Deleted atau DeleteFailed
    DAO-->>UI: Emisi Flow daftar baru melalui LiveData
```

Detail menggunakan key stabil, bukan snapshot teks di Navigation argument. Jika baris hilang, Room mengirim null dan UI menampilkan string `archive_entry_missing`; aplikasi tidak membuat fallback data.

## Kompatibilitas schema

Nama database, versi `1`, nama tabel default `kosakata`, primary key, kolom, dan bentuk JSON daftar string dipertahankan. Room schema ter-export di `app/schemas/com.mayudev.kbbidaring.room.KosakataDB/1.json` merekam bentuk versi tersebut dan tidak diubah dalam fase dokumentasi. Skema JSON ini dipakai sebagai bukti kontrak versi untuk migrasi berikutnya; fase ini tidak menambahkan migrasi atau mengubah data tersimpan.
