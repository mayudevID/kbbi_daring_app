package com.mayudev.kbbidaring.dictionary

import com.mayudev.kbbidaring.model.MainModel
import com.mayudev.kbbidaring.room.Kosakata

/** Creates an immutable archive snapshot before work is dispatched to the database thread. */
class ArchivePersistence(private val insert: (Kosakata) -> Unit) {
    fun snapshot(result: MainModel): Kosakata = Kosakata(
        id = 0,
        vocab = result.originalQuery,
        lema = result.canonicalHeadword,
        arti = result.arti.toList()
    )

    fun save(snapshot: Kosakata) = insert(snapshot)
}
