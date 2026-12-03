package com.mayudev.kbbidaring

import com.mayudev.kbbidaring.dictionary.DictionaryInput
import com.mayudev.kbbidaring.dictionary.InputValidation
import com.mayudev.kbbidaring.dictionary.QueryValidationError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * Memverifikasi aturan validasi query dan slug sebelum permintaan mencapai repository.
 */
class DictionaryInputTest {
    /**
     * Input whitespace ditolak sebagai BLANK.
     *
     * Arrange: Siapkan teks berisi spasi, tab, dan baris baru.
     * Act: Jalankan validasi.
     * Assert: Hasil Invalid membawa alasan BLANK.
     */
    @Test
    fun rejectsBlankInput() {
        assertEquals(
            InputValidation.Invalid(QueryValidationError.BLANK),
            DictionaryInput.validate(" \t\n ")
        )
    }

    /**
     * Query dipangkas, bentuk asli mempertahankan kapitalisasi, dan normalisasi tidak mengikuti locale perangkat.
     *
     * Arrange: Simpan locale lalu gunakan locale Turki.
     * Act: Validasi kata berhuruf kapital.
     * Assert: originalQuery tetap kapital dan normalizedQuery memakai Locale.ROOT; locale dipulihkan pada finally.
     */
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

    /**
     * Batas 64 code point diterima dan input 65 code point ditolak.
     *
     * Arrange: Buat input sepanjang 64 dan 65 karakter ASCII.
     * Act: Validasi keduanya.
     * Assert: Input pertama valid dan kedua beralasan TOO_LONG.
     */
    @Test
    fun acceptsMaximumLengthAndRejectsLongerInput() {
        assertTrue(DictionaryInput.validate("a".repeat(64)) is InputValidation.Valid)
        assertEquals(
            InputValidation.Invalid(QueryValidationError.TOO_LONG),
            DictionaryInput.validate("a".repeat(65))
        )
    }

    /**
     * Panjang dihitung dengan Unicode code point, sedangkan frasa dan tanda hubung dipertahankan.
     *
     * Arrange: Siapkan frasa dan emoji.
     * Act: Validasi frasa dan input emoji tepat pada batas serta melewati batas.
     * Assert: Normalisasi menjaga tanda hubung dan emoji dihitung per code point.
     */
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

    /**
     * Slug hanya dipangkas dan di-lowercase tanpa menghapus tanda baca.
     *
     * Arrange: Siapkan kapital, spasi, tanda baca, nilai kosong, dan slug panjang.
     * Act: Normalisasi setiap slug.
     * Assert: Hanya slug kosong atau lebih dari batas yang menghasilkan null.
     */
    @Test
    fun returnedSlugIsTrimmedAndCaseNormalizedWithoutSlugifyingPunctuation() {
        assertEquals("kata-kata khusus", DictionaryInput.normalizeSlug(" Kata-Kata Khusus "))
        assertEquals("a/b?c", DictionaryInput.normalizeSlug("A/B?C"))
        assertEquals(null, DictionaryInput.normalizeSlug(" "))
        assertEquals(null, DictionaryInput.normalizeSlug("x".repeat(65)))
    }
}
