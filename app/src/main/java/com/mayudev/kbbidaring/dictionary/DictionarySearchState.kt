package com.mayudev.kbbidaring.dictionary

import com.mayudev.kbbidaring.model.MainModel

/**
 * State persisten yang menjelaskan posisi pencarian saat ini untuk UI.
 * ViewModel menerbitkan tepat satu varian pada satu waktu; Fragment memilih
 * indikator, hasil, saran, atau pesan berdasarkan jenis state tersebut.
 */
sealed class DictionarySearchState {
    /** Belum ada pencarian aktif atau state baru saja direset. */
    object Idle : DictionarySearchState()
    /** Permintaan dimulai dan menunggu hasil untuk query ini. */
    data class Loading(val originalQuery: String) : DictionarySearchState()
    /** Lookup berhasil dipetakan menjadi model aplikasi. */
    data class Success(val result: MainModel) : DictionarySearchState()
    /** Lookup tepat tidak menemukan kata, tetapi pencarian saran menemukan kandidat. */
    data class Suggestions(
        /** Query asli yang harus dipertahankan saat pengguna memilih kandidat. */
        val originalQuery: String,
        /** Kandidat yang berasal dari endpoint pencarian. */
        val results: List<DictionarySuggestion>
    ) : DictionarySearchState()
    /** Tidak ada kata tepat maupun kandidat saran yang dapat dipakai. */
    data class NotFound(val originalQuery: String) : DictionarySearchState()
    /** Query lokal atau permintaan ditolak validasi. */
    data class ValidationError(val reason: QueryValidationError) : DictionarySearchState()
    /** Kegagalan koneksi atau I/O saat mengakses layanan. */
    data class NetworkError(val originalQuery: String) : DictionarySearchState()
    /** Server menolak sementara; berisi perkiraan detik sampai permintaan boleh dicoba. */
    data class RateLimited(val originalQuery: String, val retryAfterSeconds: Long) : DictionarySearchState()
    /** Server mengembalikan status 5xx yang disimpan untuk ditampilkan sebagai error server. */
    data class ServerError(val originalQuery: String, val statusCode: Int) : DictionarySearchState()
    /** Respons sukses tidak dapat dipetakan atau JSON tidak sesuai data wajib. */
    data class InvalidResponse(val originalQuery: String) : DictionarySearchState()
    /** Status HTTP lain yang tidak memiliki perlakuan khusus. */
    data class HttpError(val originalQuery: String) : DictionarySearchState()
}

/** Kandidat kata yang dapat dipilih setelah pencarian tepat tidak berhasil. */
data class DictionarySuggestion(
    /** Slug yang dikirim kembali sebagai path lookup saat dipilih. */
    val slug: String,
    /** Bentuk kata yang ditampilkan kepada pengguna. */
    val headword: String,
    /** Informasi jenis kecocokan bila API menyediakannya. */
    val match: String?,
    /** Catatan API yang ditampilkan di dialog saran bila tersedia. */
    val note: String?,
    /** Cuplikan definisi opsional untuk membantu pemilihan. */
    val preview: String?
)
