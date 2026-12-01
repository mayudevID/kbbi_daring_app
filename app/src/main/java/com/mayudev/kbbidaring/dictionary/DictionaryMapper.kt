package com.mayudev.kbbidaring.dictionary

import com.mayudev.kbbidaring.model.DictionaryCorrection
import com.mayudev.kbbidaring.model.MainModel
import com.mayudev.kbbidaring.retrofit.dto.CorrectionDto
import com.mayudev.kbbidaring.retrofit.dto.SenseDto
import com.mayudev.kbbidaring.retrofit.dto.WordResponseDto

object DictionaryMapper {
    private val correctionTypes = setOf("nonstandard", "typo", "derived")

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

    private fun CorrectionDto?.toApplicationCorrection(): DictionaryCorrection? {
        val correction = this ?: return null
        val type = correction.type.cleanOrNull()?.takeIf { it in correctionTypes } ?: return null
        val input = correction.input.cleanOrNull() ?: return null
        val canonical = correction.canonical.cleanOrNull() ?: return null
        return DictionaryCorrection(type, input, canonical)
    }

    private fun String?.cleanOrNull(): String? = this?.trim()?.takeIf { it.isNotEmpty() }
}
