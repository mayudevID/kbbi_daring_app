package com.mayudev.kbbidaring

import com.mayudev.kbbidaring.dictionary.DictionaryInput
import com.mayudev.kbbidaring.dictionary.InputValidation
import com.mayudev.kbbidaring.dictionary.QueryValidationError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class DictionaryInputTest {
    @Test
    fun rejectsBlankInput() {
        assertEquals(
            InputValidation.Invalid(QueryValidationError.BLANK),
            DictionaryInput.validate(" \t\n ")
        )
    }

    @Test
    fun trimsButPreservesOriginalCaseAndNormalizesWithoutDefaultLocale() {
        val previousLocale = Locale.getDefault()
        try {
            Locale.setDefault(Locale("tr", "TR"))
            val result = DictionaryInput.validate("  INDONESIA  ") as InputValidation.Valid
            assertEquals("INDONESIA", result.input.originalQuery)
            assertEquals("indonesia", result.input.normalizedQuery)
        } finally {
            Locale.setDefault(previousLocale)
        }
    }

    @Test
    fun acceptsMaximumLengthAndRejectsLongerInput() {
        assertTrue(DictionaryInput.validate("a".repeat(64)) is InputValidation.Valid)
        assertEquals(
            InputValidation.Invalid(QueryValidationError.TOO_LONG),
            DictionaryInput.validate("a".repeat(65))
        )
    }

    @Test
    fun countsUnicodeCodePointsAndKeepsPhrasesAndHyphens() {
        val phrase = DictionaryInput.validate("  Ibu-Bapak dan anak  ") as InputValidation.Valid
        assertEquals("Ibu-Bapak dan anak", phrase.input.originalQuery)
        assertEquals("ibu-bapak dan anak", phrase.input.normalizedQuery)
        assertTrue(DictionaryInput.validate("🧡".repeat(64)) is InputValidation.Valid)
        assertEquals(
            InputValidation.Invalid(QueryValidationError.TOO_LONG),
            DictionaryInput.validate("🧡".repeat(65))
        )
    }

    @Test
    fun returnedSlugIsTrimmedAndCaseNormalizedWithoutSlugifyingPunctuation() {
        assertEquals("kata-kata khusus", DictionaryInput.normalizeSlug(" Kata-Kata Khusus "))
        assertEquals("a/b?c", DictionaryInput.normalizeSlug("A/B?C"))
        assertEquals(null, DictionaryInput.normalizeSlug(" "))
        assertEquals(null, DictionaryInput.normalizeSlug("x".repeat(65)))
    }
}
