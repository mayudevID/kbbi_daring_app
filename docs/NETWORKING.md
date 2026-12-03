# Integrasi jaringan

## Konstruksi dependency

`NetworkModule` menyediakan dependency pada `SingletonComponent`: OkHttpClient, Retrofit, ApiEndpoint, dan RateLimitCooldown diberi `@Singleton`. `@ApplicationContext` menyuplai Context aplikasi ke provider client, sehingga cache tidak memakai Context Activity.

`ApiConfiguration` menetapkan base URL `https://kamusdaring.web.id/v1/`. Cache memakai direktori `cacheDir/kamus-daring-http` dengan kapasitas `10 * 1024 * 1024` byte (10 MiB). `OkHttpClient` memakai connection timeout 10 detik, read timeout 15 detik, dan call timeout 20 detik. Interceptor mengatur header `User-Agent: KBBI-Daring-Android` pada setiap request.

Retrofit memakai converter Gson dan client OkHttp tersebut. `ApiEndpoint.getWord()` mendeklarasikan `GET words/{slug}` dengan `@Path`; `searchWords()` mendeklarasikan `GET search` dengan query `q`, `limit`, serta cursor opsional. Retrofit menghasilkan implementasi interface pada runtime.

## Bentuk data

Response JSON diparsing ke DTO `WordResponseDto`, `SearchResponseDto`, dan tipe turunannya. Properti DTO nullable dan default null karena Gson tidak memeriksa nullability Kotlin. Repository memeriksa status HTTP, body, kode error, dan kandidat; `DictionaryMapper` baru mengubah DTO yang memenuhi field wajib menjadi `MainModel`. DTO bukan entity Room dan bukan model UI yang langsung disimpan.

## Cache dan respons

OkHttp cache diserahkan saat client dibuat. Server dapat memberi cache header/ETag; OkHttp menangani revalidation kondisional sesuai aturan protokol dan cache. Repository tetap mengklasifikasikan response yang diterima. Status 304 tanpa body hasil yang dapat digunakan diperlakukan sebagai `InvalidResponse`, bukan sukses kosong. Test MockWebServer memeriksa request ETag serta cache yang tetap terikat pada URL record.

## Klasifikasi error repository

| Kondisi aktual | State hasil |
| --- | --- |
| 2xx dengan body dan pemetaan valid | `Success` |
| 2xx tanpa body atau DTO tidak memenuhi syarat | `InvalidResponse` |
| 304 tanpa payload usable | `InvalidResponse` |
| 400 | `ValidationError(BAD_REQUEST)` |
| 404 dengan kode API `not_found` pada lookup kata | Cari saran; hasil kandidat menjadi `Suggestions` atau `NotFound` |
| 404 dengan body/kode lain | `InvalidResponse` |
| 429 | `RateLimited` dan catat header Retry-After |
| 500–599 | `ServerError` dengan status code |
| Status HTTP lain | `HttpError` |
| `IOException` | `NetworkError` |
| Error parsing JSON atau exception lain | `InvalidResponse` |

Error body diparsing secara defensif untuk kode `not_found`; kegagalan membaca body menghasilkan null sehingga tidak memicu fallback yang salah. Pesan mentah server tidak langsung ditampilkan ke UI.

## Pembatalan

Endpoint Retrofit mengembalikan `Call<T>`. Extension suspend `awaitResponse()` mendaftarkan `invokeOnCancellation { cancel() }`, menjalankan request melalui `enqueue`, lalu melanjutkan continuation pada callback bila continuation masih aktif. Kegagalan callback diteruskan sebagai exception. Repository menangkap error operasional, tetapi meneruskan `CancellationException` agar `viewModelScope` dapat berhenti secara normal.
