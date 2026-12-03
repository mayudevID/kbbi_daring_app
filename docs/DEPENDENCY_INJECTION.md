# Dependency Injection dengan Hilt dan Dagger

## Konsep pada proyek

Dependency Injection (DI) berarti objek menerima dependency yang dibutuhkan, bukan membuat seluruh dependency sendiri. Ini menerapkan Inversion of Control: pembuatan dan penyambungan objek diserahkan kepada container. DI memudahkan konsumen bergantung pada kontrak, dan test dapat mengganti dependency dengan mock.

Hilt menyediakan integrasi Android di atas Dagger. Dagger adalah mesin compile-time yang menghasilkan kode graph; Hilt menambahkan komponen dan aturan lifecycle Android. Keduanya bukan dua implementasi DI terpisah yang berjalan berdampingan di aplikasi ini.

`@HiltAndroidApp` pada [KbbiDaringApplication](../app/src/main/java/com/mayudev/kbbidaring/KbbiDaringApplication.kt) membuat akar graph. `@AndroidEntryPoint` dipakai oleh MainActivity dan tiga Fragment. `@HiltViewModel` bersama `@Inject constructor` mendaftarkan ViewModel untuk factory Hilt. `@Inject` pada constructor memberi tahu Dagger bagaimana membangun kelas konkret.

`@Module` mengelompokkan deklarasi pembuatan dependency, `@InstallIn(SingletonComponent::class)` memasangnya pada komponen umur aplikasi, `@Provides` membuat nilai dari fungsi provider, dan `@Binds` menghubungkan interface ke implementasi yang constructor-nya dapat dibuat Dagger. `@ApplicationContext` memilih Context aplikasi agar dependency berumur panjang tidak menyimpan Activity.

## Graph yang digunakan

```mermaid
flowchart TD
    App[KbbiDaringApplication / SingletonComponent]
    App -->|@Provides @Singleton| Client[OkHttpClient]
    Client -->|@Provides @Singleton| Retrofit[Retrofit]
    Retrofit -->|@Provides @Singleton| Endpoint[ApiEndpoint]
    App -->|@Provides @Singleton| Cooldown[RateLimitCooldown]
    Endpoint --> DictionaryRepo[DictionaryRepository @Inject, tanpa scope]
    Cooldown --> DictionaryRepo
    App -->|@Provides @Singleton| DB[KosakataDB]
    DB -->|@Provides tanpa scope| DAO[KosakataDao]
    DAO --> RoomRepo[RoomArchiveRepository @Singleton]
    Persistence[ArchivePersistence @Inject, tanpa scope] --> RoomRepo
    RoomRepo -->|@Binds @Singleton| Contract[ArchiveRepository]
    Contract --> DVM[DictionaryViewModel]
    Contract --> KVM[KosakataViewModel]
    Contract --> VVM[VocabDetailViewModel]
    DictionaryRepo --> DVM
```

## Provider dan scope aktual

| Jenis binding | Deklarasi | Implementasi/nilai | Scope | Konsumen utama |
| --- | --- | --- | --- | --- |
| HTTP client | `NetworkModule.provideOkHttpClient` | OkHttp dengan cache dan timeout dari `ApiConfiguration` | `@Singleton` | Retrofit |
| Retrofit | `NetworkModule.provideRetrofit` | Retrofit dengan base URL dan converter Gson | `@Singleton` | ApiEndpoint |
| API endpoint | `NetworkModule.provideApiEndpoint` | Implementasi proxy Retrofit untuk `ApiEndpoint` | `@Singleton` | DictionaryRepository |
| Cooldown | `NetworkModule.provideRateLimitCooldown` | `RateLimitCooldown` | `@Singleton` | DictionaryRepository |
| Database | `DatabaseModule.provideKosakataDatabase` | Room `KosakataDB` dengan nama `kosakata542.db` | `@Singleton` | DAO provider |
| DAO | `DatabaseModule.provideKosakataDao` | `database.kosakataDB()` | Tidak diberi scope provider | RoomArchiveRepository melalui kontrak |
| Kontrak arsip | `RepositoryModule.bindArchiveRepository` | `RoomArchiveRepository` | `@Singleton` pada binding | Tiga ViewModel |
| DictionaryRepository | Constructor `@Inject` | `DictionaryRepository` | Tidak diberi scope | DictionaryViewModel |
| ArchivePersistence | Constructor `@Inject` | `ArchivePersistence` | Tidak diberi scope | RoomArchiveRepository |
| ViewModel | `@HiltViewModel` dan constructor `@Inject` | ViewModel masing-masing layar | Dikelola factory/lifecycle ViewModel AndroidX | Fragment terkait |

Scope pada binding DAO tidak boleh disimpulkan dari database yang diambilnya: provider DAO sendiri tidak diberi `@Singleton`. Hilt tetap memasok database yang sama karena provider database memang scoped.

## Constructor injection dan binding interface

`DictionaryRepository` meminta `ApiEndpoint` dan `RateLimitCooldown` di constructor. `RoomArchiveRepository` meminta `KosakataDao` dan `ArchivePersistence`. ViewModel meminta repository langsung. Modul `RepositoryModule` menggunakan `@Binds` sehingga ViewModel memakai `ArchiveRepository`, sedangkan test dapat memakai Mockito mock dari interface tersebut.

Hilt/Dagger memeriksa graph dan menghasilkan factory/component saat proses build melalui compiler Kapt. Berkas generated tidak diedit manual. Jika dependency constructor baru ditambahkan, graph harus memiliki constructor `@Inject` atau provider yang cocok.
