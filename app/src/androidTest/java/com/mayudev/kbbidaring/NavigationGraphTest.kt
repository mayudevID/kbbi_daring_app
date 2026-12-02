package com.mayudev.kbbidaring

import android.content.Context
import android.os.Bundle
import androidx.navigation.testing.TestNavHostController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.mayudev.kbbidaring.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationGraphTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun archiveDetailBackStackArgumentsAndSavedStateAreRestored() {
        val controller = TestNavHostController(context)
        controller.setGraph(R.navigation.main_navigation)
        assertEquals(R.id.dictionaryFragment, controller.currentDestination?.id)

        controller.navigate(R.id.action_dictionaryFragment_to_archiveFragment)
        assertEquals(R.id.archiveFragment, controller.currentDestination?.id)

        controller.navigate(
            R.id.action_archiveFragment_to_vocabDetailFragment,
            Bundle().apply { putInt("archiveId", 31) }
        )
        assertEquals(R.id.vocabDetailFragment, controller.currentDestination?.id)
        assertEquals(31, controller.currentBackStackEntry?.arguments?.getInt("archiveId"))

        val restored = TestNavHostController(context).apply {
            restoreState(controller.saveState())
            setGraph(R.navigation.main_navigation)
        }
        assertEquals(R.id.vocabDetailFragment, restored.currentDestination?.id)
        assertEquals(31, restored.currentBackStackEntry?.arguments?.getInt("archiveId"))

        assertTrue(restored.popBackStack())
        assertEquals(R.id.archiveFragment, restored.currentDestination?.id)
        assertTrue(restored.popBackStack())
        assertEquals(R.id.dictionaryFragment, restored.currentDestination?.id)
    }
}
