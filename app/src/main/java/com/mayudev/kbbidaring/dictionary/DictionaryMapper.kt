package com.mayudev.kbbidaring.dictionary

import com.mayudev.kbbidaring.model.DictionaryCorrection
import com.mayudev.kbbidaring.model.MainModel
import com.mayudev.kbbidaring.retrofit.dto.CorrectionDto
import com.mayudev.kbbidaring.retrofit.dto.SenseDto
import com.mayudev.kbbidaring.retrofit.dto.WordResponseDto

/** Mengubah DTO API yang nullable menjadi model hasil aplikasi yang tervalidasi. */
object DictionaryMapper {
    /** Jenis koreksi yang dikenali oleh kontrak aplikasi. */
    private val correctionTypes = setOf("nonstandard", "typo", "derived")

    /**
     * Memvalidasi field wajib, membersihkan metadata, menjaga urutan makna,
     * lalu membentuk model yang tidak terikat pada bentuk JSON.
     *
     * @param response DTO hasil endpoint kata.
     * @param originalQuery Query yang dimasukkan pengguna untuk dipertahankan.
     * @return Model domain jika data wajib dan sedikitnya satu makna tersedia;
     *         selain itu `null` agar repository dapat melaporkan respons invalid.
     */
    fun map(response: WordResponseDto, originalQuery: String): MainModel? {
        val data = response.data ?: return null
        val headword = data.headword.cleanOrNull() ?: return null
        val slug = data.slug.cleanOrNull() ?: return null
        val meanings = data.senses.orEmpty()
            .filterNotNull()
            .mapNotNull(::mapSense)
        if (meanings.isEmpty()) return null

        return MainModel(
            originalQuery = originalQuery,
            slug = slug,
            lema = data.syllables.cleanOrNull() ?: headword,
            arti = meanings.toList(),
            correction = data.correction.toApplicationCorrection(),
            canonicalHeadword = headword
        )
    }

    /**
     * Membentuk satu definisi dengan label, nomor, dan contoh yang tersedia.
     *
     * @param sense DTO satu sense dari respons API.
     * @return Teks definisi yang telah dirangkai, atau null jika definisi wajib kosong.
     */
    private fun mapSense(sense: SenseDto): String? {
        val definition = sense.definition.cleanOrNull() ?: return null
        val labels = listOfNotNull(sense.wordClass.cleanOrNull(), sense.domain.cleanOrNull())
        val examples = sense.examples.orEmpty().mapNotNull { it.cleanOrNull() }

        return buildString {
            sense.number?.takeIf { it > 0 }?.let { append(it).append(". ") }
            if (labels.isNotEmpty()) append(labels.joinToString(" · ")).append(" — ")
            append(definition)
            if (examples.isNotEmpty()) append("\nContoh: ").append(examples.joinToString("; "))
        }
    }

    /**
     * Mengubah koreksi API hanya jika seluruh field wajib dan jenisnya dikenali.
     *
     * @receiver DTO koreksi nullable dari API.
     * @return Model koreksi aplikasi, atau null bila tidak lengkap/tidak dikenal.
     */
    private fun CorrectionDto?.toApplicationCorrection(): DictionaryCorrection? {
        val correction = this ?: return null
        val type = correction.type.cleanOrNull()?.takeIf { it in correctionTypes } ?: return null
        val input = correction.input.cleanOrNull() ?: return null
        val canonical = correction.canonical.cleanOrNull() ?: return null
        return DictionaryCorrection(type, input, canonical)
    }

    /**
     * Menghapus spasi tepi dan mengubah string kosong menjadi null.
     *
     * @receiver Teks nullable dari JSON.
     * @return Teks bersih, atau null bila nilai tidak tersedia.
     */
    private fun String?.cleanOrNull(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
}
