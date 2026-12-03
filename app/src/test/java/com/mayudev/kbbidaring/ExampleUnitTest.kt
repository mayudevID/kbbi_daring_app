package com.mayudev.kbbidaring

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Contoh minimal test JVM host yang menunjukkan assertion dasar JUnit 4.
 */
class ExampleUnitTest {
    /**
     * Contoh assertion aritmetika pada JVM host.
     *
     * Arrange: Siapkan ekspresi penjumlahan tetap.
     * Act: Evaluasi ekspresi.
     * Assert: Nilainya sama dengan empat.
     */
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }
}
