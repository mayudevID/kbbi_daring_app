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

/**
 * Memverifikasi pemetaan DTO nullable menjadi model domain dan penolakan payload tidak lengkap.
 */
class DictionaryMapperTest {
    private val gson = Gson()

    /**
     * Fixture kata baku menghasilkan model dengan metadata utama yang benar.
     *
     * Arrange: Parse fixture apotek dengan data kata dan metadata opsional.
     * Act: Petakan DTO memakai query apotek.
     * Assert: Headword, lema, slug, query, definisi, dan koreksi sesuai fixture.
     */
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

    /**
     * Koreksi nonbaku tidak mengganti query asli pengguna.
     *
     * Arrange: Parse fixture apotik dengan bentuk kanonis apotek.
     * Act: Petakan memakai query apotik.
     * Assert: Query tetap apotik, lema terformat, dan koreksi menunjuk apotek.
     */
    @Test
    fun mapsCapturedNonstandardCorrectionAndKeepsQuerySeparateFromLemma() {
        val dto = gson.fromJson(DictionaryTestFixtures.apotikWord, WordResponseDto::class.java)
        val model = DictionaryMapper.map(dto, "apotik")

        assertEquals("apotik", model?.originalQuery)
        assertEquals("a·po·tek", model?.lema)
        assertEquals("apotek", model?.canonicalHeadword)
        assertEquals(DictionaryCorrection("nonstandard", "apotik", "apotek"), model?.correction)
    }

    /**
     * Urutan makna API dipertahankan ketika label dan contoh digabung ke teks.
     *
     * Arrange: Parse dua sense dengan metadata, contoh nullable, serta field asing.
     * Act: Petakan DTO.
     * Assert: Definisi tetap berurutan dan hanya nilai valid yang masuk format.
     */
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

    /**
     * Mapper menerima jenis koreksi yang didukung dan mengabaikan bentuk tidak lengkap atau asing.
     *
     * Arrange: Siapkan variasi nonstandard, typo, derived, field kosong, dan jenis tak dikenal.
     * Act: Petakan setiap variasi.
     * Assert: Jenis dikenal muncul; koreksi lain menjadi null tanpa menggagalkan kata.
     */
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

    /**
     * Data tanpa field wajib atau definisi valid ditolak.
     *
     * Arrange: Siapkan JSON tanpa data, sense, definisi, atau slug valid.
     * Act: Parse dan petakan setiap DTO.
     * Assert: Semua hasil pemetaan null.
     */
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

    /**
     * JSON rusak gagal saat parsing sebelum fungsi mapper dipanggil.
     *
     * Arrange: Siapkan teks JSON tidak valid.
     * Act: Parse ke WordResponseDto.
     * Assert: JsonSyntaxException dilempar sesuai ekspektasi.
     */
    @Test(expected = JsonSyntaxException::class)
    fun malformedJsonFailsBeforeMapping() {
        gson.fromJson("{bad json", WordResponseDto::class.java)
    }
}
