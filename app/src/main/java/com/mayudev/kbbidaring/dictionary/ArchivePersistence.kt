package com.mayudev.kbbidaring.dictionary

import com.mayudev.kbbidaring.model.MainModel
import com.mayudev.kbbidaring.room.Kosakata
import javax.inject.Inject

/** Creates an immutable archive snapshot before work is dispatched to the database thread. */
class ArchivePersistence @Inject constructor() {
    fun snapshot(result: MainModel): Kosakata = Kosakata(
        id = 0,
        vocab = result.originalQuery,
        lema = result.canonicalHeadword,
        arti = result.arti.toList()
    )
}
