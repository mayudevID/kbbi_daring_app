package com.mayudev.kbbidaring

import com.mayudev.kbbidaring.dictionary.ArchivePersistence
import com.mayudev.kbbidaring.dictionary.DictionaryMapper
import com.mayudev.kbbidaring.model.MainModel
import com.mayudev.kbbidaring.retrofit.dto.WordResponseDto
import com.mayudev.kbbidaring.room.Converters
import com.mayudev.kbbidaring.room.Kosakata
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Memverifikasi kesesuaian snapshot arsip dan TypeConverter dengan bentuk data yang tersimpan.
 */
class ArchiveCompatibilityTest {
    /**
     * Snapshot mempertahankan query, lema kanonis, urutan definisi, dan salinan independen.
     *
     * Arrange: Hasil kamus memakai daftar definisi mutable.
     * Act: Buat snapshot lalu kosongkan daftar sumber.
     * Assert: Field arsip dan urutan tetap benar serta daftar snapshot bukan objek sumber.
     */
    @Test
    fun archiveSnapshotPreservesQueryCanonicalLemmaOrderedDefinitionsAndCopiesList() {
        val sourceMeanings = mutableListOf("1. Nomina — makna satu", "2. makna dua")
        val result = MainModel("apotik", "apotek", "apotek", sourceMeanings)
        val persistence = ArchivePersistence()

        val saved = persistence.snapshot(result)
        sourceMeanings.clear()

        assertEquals("apotik", saved.vocab)
        assertEquals("apotek", saved.lema)
        assertEquals(listOf("1. Nomina — makna satu", "2. makna dua"), saved.arti)
        assertNotSame(sourceMeanings, saved.arti)
    }

    /**
     * Payload koreksi API yang direkam dapat dipetakan lalu diarsipkan.
     *
     * Arrange: Parse fixture kata nonbaku dan petakan query asal.
     * Act: Bentuk snapshot dari model hasil.
     * Assert: Query asal, lema kanonis, dan definisi tersimpan sesuai model.
     */
    @Test
    fun archiveSnapshotCanBeCreatedFromCapturedCorrectedApiResponse() {
        val dto = Gson().fromJson(DictionaryTestFixtures.apotikWord, WordResponseDto::class.java)
        val result = checkNotNull(DictionaryMapper.map(dto, "apotik"))
        val snapshot = ArchivePersistence().snapshot(result)

        assertEquals("apotik", snapshot.vocab)
        assertEquals("apotek", snapshot.lema)
        assertEquals(result.arti, snapshot.arti)
    }

    /**
     * Serialisasi Gson dan pembacaan balik tidak mengubah urutan definisi.
     *
     * Arrange: Siapkan dua definisi berurutan.
     * Act: Konversi list ke JSON lalu kembali.
     * Assert: List sama dengan urutan awal dan JSON berbentuk array yang diharapkan.
     */
    @Test
    fun roomConverterPreservesOrderingAcrossSerialization() {
        val converter = Converters()
        val meanings = listOf("makna pertama", "makna kedua")

        val json = converter.listToJsonString(meanings)
        assertEquals(meanings, converter.jsonStringToList(json))
        assertTrue(json.startsWith("[\"makna pertama\",\"makna kedua\"]"))
    }

    /**
     * JSON array arsip lama tetap dapat dibaca converter.
     *
     * Arrange: Siapkan string JSON lama dengan dua arti.
     * Act: Baca string melalui TypeConverter.
     * Assert: Kedua arti kembali dalam urutan yang sama.
     */
    @Test
    fun roomConverterReadsRepresentativeLegacyArchiveJson() {
        val legacy = """["arti lama satu","arti lama dua"]"""
        assertEquals(listOf("arti lama satu", "arti lama dua"), Converters().jsonStringToList(legacy))
    }
}
