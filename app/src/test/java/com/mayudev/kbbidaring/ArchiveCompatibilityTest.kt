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
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ArchiveCompatibilityTest {
    @Test
    fun archiveSnapshotPreservesQueryCanonicalLemmaOrderedDefinitionsAndCopiesList() {
        val sourceMeanings = mutableListOf("1. Nomina — makna satu", "2. makna dua")
        val result = MainModel("apotik", "apotek", "apotek", sourceMeanings)
        var saved: Kosakata? = null
        val persistence = ArchivePersistence { saved = it }

        val snapshot = persistence.snapshot(result)
        sourceMeanings.clear()
        persistence.save(snapshot)

        assertEquals("apotik", saved?.vocab)
        assertEquals("apotek", saved?.lema)
        assertEquals(listOf("1. Nomina — makna satu", "2. makna dua"), saved?.arti)
        assertNotSame(sourceMeanings, saved?.arti)
    }

    @Test
    fun archiveSnapshotCanBeCreatedFromCapturedCorrectedApiResponse() {
        val dto = Gson().fromJson(DictionaryTestFixtures.apotikWord, WordResponseDto::class.java)
        val result = checkNotNull(DictionaryMapper.map(dto, "apotik"))
        val snapshot = ArchivePersistence {}.snapshot(result)

        assertEquals("apotik", snapshot.vocab)
        assertEquals("apotek", snapshot.lema)
        assertEquals(result.arti, snapshot.arti)
    }

    @Test
    fun writerFailurePropagatesSoUiCannotReportFalseArchiveSuccess() {
        val persistence = ArchivePersistence { throw IllegalStateException("database unavailable") }
        val snapshot = persistence.snapshot(MainModel("kata", "kata", "kata", listOf("makna")))

        assertThrows(IllegalStateException::class.java) { persistence.save(snapshot) }
    }

    @Test
    fun roomConverterPreservesOrderingAcrossSerialization() {
        val converter = Converters()
        val meanings = listOf("makna pertama", "makna kedua")

        val json = converter.listToJsonString(meanings)
        assertEquals(meanings, converter.jsonStringToList(json))
        assertTrue(json.startsWith("[\"makna pertama\",\"makna kedua\"]"))
    }

    @Test
    fun roomConverterReadsRepresentativeLegacyArchiveJson() {
        val legacy = """["arti lama satu","arti lama dua"]"""
        assertEquals(listOf("arti lama satu", "arti lama dua"), Converters().jsonStringToList(legacy))
    }
}
