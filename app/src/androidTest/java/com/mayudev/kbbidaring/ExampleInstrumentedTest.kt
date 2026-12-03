package com.mayudev.kbbidaring

import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4

import org.junit.Test
import org.junit.runner.RunWith

import org.junit.Assert.*

/**
 * Contoh instrumentation test yang berjalan pada perangkat atau emulator Android.
 */
@RunWith(AndroidJUnit4::class)
class ExampleInstrumentedTest {
    /**
     * Memastikan InstrumentationRegistry memberikan package context aplikasi yang sedang diuji.
     *
     * Arrange: Minta Instrumentation untuk target app.
     * Act: Baca packageName dari context tersebut.
     * Assert: Package name sama dengan applicationId yang diharapkan.
     */
    @Test
    fun useAppContext() {
        // Ambil context aplikasi target yang sedang dijalankan oleh instrumentation.
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.mayudev.kbbidaring", appContext.packageName)
    }
}
