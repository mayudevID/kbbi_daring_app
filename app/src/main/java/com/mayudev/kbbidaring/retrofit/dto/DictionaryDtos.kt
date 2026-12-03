package com.mayudev.kbbidaring.retrofit.dto

import com.google.gson.annotations.SerializedName

/**
 * DTO untuk respons endpoint kata. Field nullable sengaja mengakomodasi JSON
 * parsial karena Gson tidak menegakkan nullability Kotlin; [DictionaryMapper]
 * kemudian memvalidasi field yang wajib sebelum membuat model aplikasi.
 *
 * @property data Payload kata utama bila tersedia.
 * @property links Tautan metadata API yang belum dipakai layar.
 * @property meta Metadata respons tambahan yang belum dipakai pemetaan.
 *
 * @constructor Membungkus field root pada JSON respons detail kata.
 */
data class WordResponseDto(
    @SerializedName("data") val data: WordDataDto? = null,
    @SerializedName("links") val links: Map<String, Any?>? = null,
    @SerializedName("meta") val meta: Map<String, Any?>? = null
)

/**
 * Field data kata dari JSON API sebelum validasi/pemetaan domain.
 *
 * @property slug Slug kata untuk endpoint detail.
 * @property headword Bentuk utama kata.
 * @property syllables Pemenggalan/suku kata untuk tampilan lema.
 * @property pronunciation Pelafalan opsional.
 * @property etymology Keterangan asal-usul kata yang saat ini tidak ditampilkan.
 * @property root Kata dasar opsional.
 * @property wordClasses Daftar kelas kata yang dikirim API.
 * @property domains Daftar ranah penggunaan kata.
 * @property registers Ragam atau register bahasa.
 * @property originLanguages Bahasa asal yang dicatat API.
 * @property senses Daftar definisi dengan urutan dari server.
 * @property relations Relasi ke kata lain yang tersedia sebagai metadata.
 * @property rhymes Data rima yang belum digunakan layar.
 * @property correction Koreksi query opsional.
 */
data class WordDataDto(
    @SerializedName("slug") val slug: String? = null,
    @SerializedName("headword") val headword: String? = null,
    @SerializedName("syllables") val syllables: String? = null,
    @SerializedName("pronunciation") val pronunciation: String? = null,
    @SerializedName("etymology") val etymology: String? = null,
    @SerializedName("root") val root: RootDto? = null,
    @SerializedName("wordClasses") val wordClasses: List<String?>? = null,
    @SerializedName("domains") val domains: List<String?>? = null,
    @SerializedName("registers") val registers: List<String?>? = null,
    @SerializedName("originLanguages") val originLanguages: List<String?>? = null,
    @SerializedName("senses") val senses: List<SenseDto?>? = null,
    @SerializedName("relations") val relations: List<RelationDto?>? = null,
    @SerializedName("rhymes") val rhymes: List<RhymeDto?>? = null,
    @SerializedName("correction") val correction: CorrectionDto? = null
)

/** Informasi kata dasar yang dapat disertakan API. */
data class RootDto(
    /** Slug kata dasar bila API menyediakan akar kata. */
    @SerializedName("slug") val slug: String? = null,
    /** Bentuk kata dasar untuk metadata leksikal. */
    @SerializedName("word") val word: String? = null
)

/**
 * Satu makna beserta label dan contoh opsional dari respons kata.
 * @property number Nomor urut sense bila tersedia.
 * @property wordClass Kelas kata untuk label definisi.
 * @property domain Ranah penggunaan untuk label definisi.
 * @property definition Teks definisi yang diperlukan mapper.
 * @property examples Contoh pemakaian opsional.
 */
data class SenseDto(
    @SerializedName("number") val number: Int? = null,
    @SerializedName("wordClass") val wordClass: String? = null,
    @SerializedName("domain") val domain: String? = null,
    @SerializedName("definition") val definition: String? = null,
    @SerializedName("examples") val examples: List<String?>? = null
)

/**
 * Relasi antarkata yang tersedia di DTO meskipun belum dipakai UI.
 * @property slug Slug kata terkait.
 * @property word Bentuk kata terkait.
 * @property relation Jenis hubungan leksikal.
 */
data class RelationDto(
    @SerializedName("slug") val slug: String? = null,
    @SerializedName("word") val word: String? = null,
    @SerializedName("relation") val relation: String? = null
)

/**
 * Informasi rima yang disediakan API sebagai metadata kata.
 * @property slug Slug kata berima.
 * @property headword Headword kata berima.
 * @property syllables Pemenggalan suku kata kata berima.
 */
data class RhymeDto(
    @SerializedName("slug") val slug: String? = null,
    @SerializedName("headword") val headword: String? = null,
    @SerializedName("syllables") val syllables: String? = null
)

/**
 * Koreksi query dari API; mapper menerima hanya jenis dan field lengkap yang dikenal.
 * @property type Jenis koreksi yang diklasifikasikan mapper.
 * @property input Teks asal yang dikirim pengguna.
 * @property canonical Bentuk kata kanonis yang disarankan.
 */
data class CorrectionDto(
    @SerializedName("type") val type: String? = null,
    @SerializedName("input") val input: String? = null,
    @SerializedName("canonical") val canonical: String? = null
)

/**
 * Respons daftar kandidat dan metadata pagination endpoint pencarian.
 * @property data Kandidat saran yang mungkin berisi elemen null.
 * @property pagination Metadata halaman dari API.
 * @property meta Metadata tambahan yang belum dikonsumsi alur saat ini.
 */
data class SearchResponseDto(
    @SerializedName("data") val data: List<SearchResultDto?>? = null,
    @SerializedName("pagination") val pagination: SearchPaginationDto? = null,
    @SerializedName("meta") val meta: Map<String, Any?>? = null
)

/**
 * Kandidat individual yang dapat ditampilkan sebagai pilihan saran.
 * @property slug Path lookup untuk kandidat.
 * @property headword Kata yang ditampilkan.
 * @property syllables Pemenggalan kata bila tersedia.
 * @property match Jenis kecocokan API bila tersedia.
 * @property note Catatan singkat tentang kandidat.
 * @property preview Cuplikan definisi opsional.
 */
data class SearchResultDto(
    @SerializedName("slug") val slug: String? = null,
    @SerializedName("headword") val headword: String? = null,
    @SerializedName("syllables") val syllables: String? = null,
    @SerializedName("match") val match: String? = null,
    @SerializedName("note") val note: String? = null,
    @SerializedName("preview") val preview: String? = null
)

/**
 * Metadata pagination API; alur saat ini meminta satu halaman saja.
 * @property limit Batas hasil halaman.
 * @property offset Posisi halaman bila API mengirimnya.
 * @property returned Jumlah kandidat yang dikembalikan.
 * @property hasMore Penanda apakah server memiliki halaman berikutnya.
 * @property nextCursor Kursor untuk halaman berikutnya.
 * @property maxDepth Batas kedalaman pencarian dari API.
 */
data class SearchPaginationDto(
    @SerializedName("limit") val limit: Int? = null,
    @SerializedName("offset") val offset: Int? = null,
    @SerializedName("returned") val returned: Int? = null,
    @SerializedName("hasMore") val hasMore: Boolean? = null,
    @SerializedName("nextCursor") val nextCursor: String? = null,
    @SerializedName("maxDepth") val maxDepth: Int? = null
)

/**
 * Bentuk pembungkus error yang diparsing untuk membedakan kode 404.
 * @property error Data kode/pesan error bila tersedia.
 * @property docs Tautan dokumentasi terkait error.
 */
data class ApiErrorResponseDto(
    @SerializedName("error") val error: ApiErrorDto? = null,
    @SerializedName("docs") val docs: String? = null
)

/**
 * Kode dan pesan error yang mungkin dikirim server.
 * @property code Kode mesin yang dipakai repository untuk klasifikasi.
 * @property message Pesan teks server, tidak langsung ditampilkan ke UI.
 */
data class ApiErrorDto(
    @SerializedName("code") val code: String? = null,
    @SerializedName("message") val message: String? = null
)
