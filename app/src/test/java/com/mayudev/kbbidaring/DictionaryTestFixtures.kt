package com.mayudev.kbbidaring

internal object DictionaryTestFixtures {
    val apotekWord: String by lazy { resource("word-apotek.json") }
    val apotikWord: String by lazy { resource("word-apotik.json") }
    val apotikSearch: String by lazy { resource("search-apotik.json") }

    fun word(slug: String, headword: String, definition: String = "makna") =
        """{"data":{"slug":"$slug","headword":"$headword","senses":[{"number":1,"wordClass":"Nomina","domain":null,"definition":"$definition","examples":[]}]}}"""

    fun error(code: String) = """{"error":{"code":"$code","message":"pesan"}}"""

    private fun resource(name: String): String {
        val path = "/com/mayudev/kbbidaring/$name"
        return checkNotNull(javaClass.getResourceAsStream(path)) { "Missing test fixture: $path" }
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
    }
}
