package se.yourcompany.miljonaren.tv

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import se.yourcompany.miljonaren.data.repository.GamePreferences
import se.yourcompany.miljonaren.data.repository.SharedPreferencesFlaggedQuestionStore
import se.yourcompany.miljonaren.domain.model.FlaggedQuestion

@RunWith(AndroidJUnit4::class)
class SettingsPreferencesStoreTest {
    private fun isolatedContext(base: Context, testName: String) = object : ContextWrapper(base) {
        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences =
            base.getSharedPreferences(testName, mode)
    }

    @Test
    fun gamePreferences_roundTripAllSettings() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val testName = "game_settings_test_${UUID.randomUUID()}"
        val context = isolatedContext(base, testName)
        try {
            val preferences = GamePreferences(context)
            preferences.historyLimit = 25
            preferences.soundEnabled = false
            preferences.musicEnabled = false
            preferences.lastPlayerNames = listOf("Anna", "Bengt")
            preferences.lastRoundCount = 10
            preferences.lastTimerEnabled = true
            preferences.lastThemeId = "general"
            preferences.knownPlayerNames = listOf("Anna", "Bengt", "Cilla")

            val reloaded = GamePreferences(context)
            assertEquals(25, reloaded.historyLimit)
            assertFalse(reloaded.soundEnabled)
            assertFalse(reloaded.musicEnabled)
            assertEquals(listOf("Anna", "Bengt"), reloaded.lastPlayerNames)
            assertEquals(10, reloaded.lastRoundCount)
            assertTrue(reloaded.lastTimerEnabled)
            assertEquals("general", reloaded.lastThemeId)
            assertEquals(listOf("Anna", "Bengt", "Cilla"), reloaded.knownPlayerNames)
        } finally {
            base.deleteSharedPreferences(testName)
        }
    }

    @Test
    fun flaggedQuestionStore_deduplicatesAndRoundTrips() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val testName = "flagged_questions_test_${UUID.randomUUID()}"
        val context = isolatedContext(base, testName)
        try {
            val first = FlaggedQuestion("q001", "Geografi", "Vad är huvudstaden i Sverige?", 1_000L)
            val second = FlaggedQuestion("q002", "Allmänt", "Hur många dagar har ett skottår?", 2_000L)
            val store = SharedPreferencesFlaggedQuestionStore(context)
            store.flaggedQuestions = listOf(first, second, first.copy(flaggedAtEpochMs = 3_000L))
            assertEquals(listOf(first, second), store.flaggedQuestions)

            val reloaded = SharedPreferencesFlaggedQuestionStore(context)
            assertEquals(listOf(first, second), reloaded.flaggedQuestions)
            reloaded.flaggedQuestions = emptyList()
            assertTrue(SharedPreferencesFlaggedQuestionStore(context).flaggedQuestions.isEmpty())
        } finally {
            base.deleteSharedPreferences(testName)
        }
    }
}
