package com.mayudev.kbbidaring

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * JUnit TestRule yang mengganti Dispatchers.Main dengan TestDispatcher selama test berjalan.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    /** Dispatcher virtual yang menggantikan Main selama test. */
    val dispatcher: TestDispatcher = StandardTestDispatcher()
) : TestWatcher() {

/**
 * Memasang TestDispatcher sebagai Dispatchers.Main sebelum metode test dijalankan.
 */
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

/**
 * Memulihkan Dispatchers.Main setelah test agar dispatcher global tidak bocor ke test berikutnya.
 */
    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
