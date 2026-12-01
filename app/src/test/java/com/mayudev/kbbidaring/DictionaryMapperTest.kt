package com.mayudev.kbbidaring

import com.google.gson.Gson
import com.google.gson.JsonSyntaxException
import com.mayudev.kbbidaring.dictionary.DictionaryMapper
import com.mayudev.kbbidaring.model.DictionaryCorrection
import com.mayudev.kbbidaring.retrofit.dto.CorrectionDto
import com.mayudev.kbbidaring.retrofit.dto.WordResponseDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DictionaryMapperTest {
    private val gson = Gson()

    @Test
    fun mapsCapturedStandardWordAndOptionalMetadata() {
        val dto = gson.fromJson(DictionaryTestFixtures.apotekWord, WordResponseDto::class.java)
        val model = DictionaryMapper.map(dto, "apotek")

        assertNotNull(model)
        assertEquals("a·po·tek", model?.lema)
        assertEquals("apotek", model?.canonicalHeadword)
        assertEquals("apotek", model?.slug)
        assertEquals("apotek", model?.originalQuery)
        assertEquals(1, model?.arti?.size)
        assertTrue(model?.arti?.first()?.contains("Nomina / Kata Benda") == true)
        assertNull(model?.correction)
        assertEquals("apotek", dto.data?.headword)
        assertEquals(4, dto.data?.relations?.size)
        assertTrue(dto.data?.rhymes?.isNotEmpty() == true)
    }

    @Test
    fun mapsCapturedNonstandardCorrectionAndKeepsQuerySeparateFromLemma() {
        val dto = gson.fromJson(DictionaryTestFixtures.apotikWord, WordResponseDto::class.java)
        val model = DictionaryMapper.map(dto, "apotik")

        assertEquals("apotik", model?.originalQuery)
        assertEquals("a·po·tek", model?.lema)
        assertEquals("apotek", model?.canonicalHeadword)
        assertEquals(DictionaryCorrection("nonstandard", "apotik", "apotek"), model?.correction)
    }

    @Test
    fun preservesSenseOrderAndFormatsClassDomainAndExamples() {
        val json = """{"data":{"slug":"kata","headword":"kata","senses":[
            {"number":2,"wordClass":"Nomina","domain":"Linguistik","definition":"makna kedua","examples":["contoh dua",null,""]},
            {"number":1,"wordClass":null,"domain":null,"definition":"makna pertama","examples":[]}]
        },"unknown":{"extra":true}}"""
        val dto = gson.fromJson(json, WordResponseDto::class.java)
        val model = DictionaryMapper.map(dto, "kata")

        assertEquals(2, model?.arti?.size)
        assertTrue(model?.arti?.get(0)?.startsWith("2. Nomina · Linguistik — makna kedua") == true)
        assertTrue(model?.arti?.get(0)?.endsWith("Contoh: contoh dua") == true)
        assertTrue(model?.arti?.get(1)?.startsWith("1. makna pertama") == true)
    }

    @Test
    fun mapsAllDocumentedCorrectionTypesAndIgnoresUnknownCorrectionShape() {
        val base = gson.fromJson(DictionaryTestFixtures.apotekWord, WordResponseDto::class.java)
        listOf("nonstandard", "typo", "derived").forEach { type ->
            val corrected = base.copy(data = base.data?.copy(
                correction = CorrectionDto(type, "asal", "apotek")
            ))
            assertEquals(type, DictionaryMapper.map(corrected, "asal")?.correction?.type)
        }
        val incomplete = base.copy(data = base.data?.copy(
            correction = CorrectionDto("typo", "asal", null)
        ))
        assertNull(DictionaryMapper.map(incomplete, "asal")?.correction)
        val unknown = base.copy(data = base.data?.copy(
            correction = CorrectionDto("other", "asal", "apotek")
        ))
        assertNull(DictionaryMapper.map(unknown, "asal")?.correction)
    }

    @Test
    fun rejectsMissingRequiredDataAndEmptyOrInvalidSenses() {
        assertNull(DictionaryMapper.map(gson.fromJson("{}", WordResponseDto::class.java), "x"))
        assertNull(DictionaryMapper.map(
            gson.fromJson("""{"data":{"slug":"x","headword":"x","senses":[]}}""", WordResponseDto::class.java),
            "x"
        ))
        assertNull(DictionaryMapper.map(
            gson.fromJson("""{"data":{"slug":"x","headword":"x","senses":[{"definition":" "}]}}""", WordResponseDto::class.java),
            "x"
        ))
        assertNull(DictionaryMapper.map(
            gson.fromJson("""{"data":{"slug":" ","headword":"x","senses":[{"definition":"makna"}]}}""", WordResponseDto::class.java),
            "x"
        ))
    }

    @Test(expected = JsonSyntaxException::class)
    fun malformedJsonFailsBeforeMapping() {
        gson.fromJson("{bad json", WordResponseDto::class.java)
    }
}
