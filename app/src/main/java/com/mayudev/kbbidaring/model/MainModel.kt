package com.mayudev.kbbidaring.model

/**
 * Hasil kamus yang digunakan aplikasi, terpisah dari bentuk JSON API dan entity Room.
 *
 * @property originalQuery Teks yang dicari pengguna dan digunakan pada tampilan arsip.
 * @property slug Slug respons kata yang dipakai untuk mengidentifikasi halaman API.
 * @property lema Representasi suku kata bila tersedia, dengan headword sebagai fallback.
 * @property arti Daftar definisi berformat tampilan dengan urutan API dipertahankan.
 * @property correction Koreksi opsional yang telah lolos validasi domain.
 * @property canonicalHeadword Bentuk kanonis kata untuk pengarsipan dan relasi model.
 */
data class MainModel(
    val originalQuery: String,
    val slug: String,
    val lema: String,
    val arti: List<String>,
    val correction: DictionaryCorrection? = null,
    val canonicalHeadword: String = lema
)

/** Koreksi kata terstruktur yang dikenali aplikasi. */
data class DictionaryCorrection(
    /** Jenis koreksi: nilai kontrak API yang didukung mapper. */
    val type: String,
    /** Bentuk query yang dikoreksi. */
    val input: String,
    /** Bentuk kata kanonis yang disarankan API. */
    val canonical: String
)
