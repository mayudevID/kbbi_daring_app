package com.mayudev.kbbidaring.model

/** Application-facing dictionary result, independent of the remote JSON shape. */
data class MainModel(
    val originalQuery: String,
    val slug: String,
    val lema: String,
    val arti: List<String>,
    val correction: DictionaryCorrection? = null,
    val canonicalHeadword: String = lema
)

data class DictionaryCorrection(
    val type: String,
    val input: String,
    val canonical: String
)
