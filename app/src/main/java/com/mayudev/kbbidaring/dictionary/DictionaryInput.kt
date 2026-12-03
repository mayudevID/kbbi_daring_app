package com.mayudev.kbbidaring.dictionary

import java.util.Locale

/** Query yang menyimpan bentuk untuk tampilan sekaligus bentuk untuk API. */
data class SearchInput(
    /** Teks yang sudah di-trim tetapi mempertahankan kapitalisasi pengguna. */
    val originalQuery: String,
    /** Query yang dinormalisasi dengan Locale.ROOT untuk pencarian konsisten. */
    val normalizedQuery: String
)

/** Alasan validasi query ditolak sebelum repository dipanggil. */
enum class QueryValidationError {
    /** Input kosong setelah spasi tepi dihapus. */
    BLANK,
    /** Jumlah code point melampaui [DictionaryInput.MAX_LENGTH]. */
    TOO_LONG,
    /** Server menolak request sebagai bad request dengan status HTTP 400. */
    BAD_REQUEST
}

/** Hasil validasi input yang membedakan nilai valid dari alasan penolakan. */
sealed class InputValidation {
    /** Query telah dinormalisasi dan siap diproses. */
    data class Valid(val input: SearchInput) : InputValidation()
    /** Query tidak dapat dipakai; [reason] menjadi state yang ditampilkan UI. */
    data class Invalid(val reason: QueryValidationError) : InputValidation()
}

/** Validasi query dan slug pada batas antara UI, repository, dan API. */
object DictionaryInput {
    /** Batas panjang query berdasarkan Unicode code point. */
    const val MAX_LENGTH = 64

    /**
     * Memangkas spasi, membuat bentuk lowercase yang tidak bergantung locale,
     * lalu membatasi panjang berdasarkan code point Unicode.
     *
     * @param input Teks mentah yang diketik pengguna.
     * @return Bentuk [InputValidation.Valid] atau alasan kegagalan yang eksplisit.
     */
    fun validate(input: String): InputValidation {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return InputValidation.Invalid(QueryValidationError.BLANK)

        val normalized = trimmed.lowercase(Locale.ROOT)
        if (normalized.codePointCount(0, normalized.length) > MAX_LENGTH) {
            return InputValidation.Invalid(QueryValidationError.TOO_LONG)
        }
        return InputValidation.Valid(SearchInput(trimmed, normalized))
    }

    /**
     * Menormalkan slug hasil API sebelum slug dipakai sebagai parameter path.
     * Tanda baca tidak diubah atau dihapus; fungsi hanya memangkas dan
     * menurunkan kapitalisasi lalu memeriksa kosong dan batas panjang.
     *
     * @param slug Nilai slug dari hasil saran API.
     * @return Slug normal bila valid, atau `null` bila tidak layak dipakai.
     */
    fun normalizeSlug(slug: String): String? {
        val normalized = slug.trim().lowercase(Locale.ROOT)
        if (normalized.isEmpty() || normalized.codePointCount(0, normalized.length) > MAX_LENGTH) return null
        return normalized
    }
}
