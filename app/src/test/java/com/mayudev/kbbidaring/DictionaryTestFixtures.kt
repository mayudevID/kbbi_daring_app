package com.mayudev.kbbidaring

/**
 * Fixture bersama untuk payload API terekam dan respons JSON sederhana buatan test.
 */
internal object DictionaryTestFixtures {
    /** Payload terekam untuk kata baku apotek. */
    val apotekWord: String by lazy { resource("word-apotek.json") }
    /** Payload terekam untuk query tidak baku apotik beserta koreksinya. */
    val apotikWord: String by lazy { resource("word-apotik.json") }
    /** Payload pencarian kandidat yang digunakan pada skenario fallback saran. */
    val apotikSearch: String by lazy { resource("search-apotik.json") }

/**
 * Menyusun respons kata minimal agar skenario dapat menentukan slug, headword, dan definisi.
 */
    fun word(slug: String, headword: String, definition: String = "makna") =
        """{"data":{"slug":"$slug","headword":"$headword","senses":[{"number":1,"wordClass":"Nomina","domain":null,"definition":"$definition","examples":[]}]}}"""

/**
 * Menyusun respons error API dengan kode yang dipilih test.
 */
    fun error(code: String) = """{"error":{"code":"$code","message":"pesan"}}"""

/**
 * Membaca fixture dari resources JVM dan gagal jelas bila file tidak ditemukan.
 */
    private fun resource(name: String): String {
        val path = "/com/mayudev/kbbidaring/$name"
        return checkNotNull(javaClass.getResourceAsStream(path)) { "Missing test fixture: $path" }
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
    }
}
