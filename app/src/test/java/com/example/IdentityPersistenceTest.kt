package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.AaiyraRepository
import com.example.data.local.AaiyraDatabase
import com.example.model.VoiceSettings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class IdentityPersistenceTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun customAssistantAndUserNames_persistAcrossDatabaseReopenAndPreserveSessions() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "identity_persist_restart_test.db"
        context.deleteDatabase(dbName)

        val dbFirstRun = Room.databaseBuilder(context, AaiyraDatabase::class.java, dbName)
            .addMigrations(AaiyraDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        try {
            val repoFirstRun = AaiyraRepository(dbFirstRun)
            repoFirstRun.ensureLocalDefaults().getOrThrow()
            repoFirstRun.updateVoiceSettings(
                VoiceSettings(
                    assistantName = "Friday",
                    userPreferredName = "Ali",
                    wakePhrase = "Hey Jarvis",
                    languageMode = "english",
                )
            ).getOrThrow()
            val sessionId = repoFirstRun.createSession("Morning Briefing", "voice").getOrThrow()
            repoFirstRun.appendMessage(
                sessionId = sessionId,
                sender = "user",
                text = "Friday, schedule my tasks",
                modelUsed = null,
                latencyMs = 0L,
                voiceInput = true,
                sessionMode = "voice",
            ).getOrThrow()
        } finally {
            dbFirstRun.close()
        }

        // Simulate full app restart with a fresh Room database & repository instance
        val dbRestarted = Room.databaseBuilder(context, AaiyraDatabase::class.java, dbName)
            .addMigrations(AaiyraDatabase.MIGRATION_1_2)
            .allowMainThreadQueries()
            .build()
        try {
            val repoRestarted = AaiyraRepository(dbRestarted)
            val loadedSettings = repoRestarted.observeVoiceSettings().first()
            assertEquals("Friday", loadedSettings.assistantName)
            assertEquals("Ali", loadedSettings.userPreferredName)
            assertEquals("Hey Jarvis", loadedSettings.wakePhrase)

            val sessions = repoRestarted.observeSessions().first()
            assertEquals(1, sessions.size)
            assertEquals("Friday, schedule my tasks", sessions.first().lastMessagePreview)
        } finally {
            dbRestarted.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun migration1To2_preservesExistingSettingsAndBackfillsIdentityDefaults() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "identity_migration_v1_v2_test.db"
        context.deleteDatabase(dbName)

        val callback = object : SupportSQLiteOpenHelper.Callback(1) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS voice_settings (
                        id TEXT NOT NULL PRIMARY KEY,
                        wakeWordEnabled INTEGER NOT NULL,
                        wakePhrase TEXT NOT NULL,
                        autoListenLoop INTEGER NOT NULL,
                        voiceSpeed REAL NOT NULL,
                        voicePitch REAL NOT NULL,
                        voiceProfile TEXT NOT NULL,
                        speakingStyle TEXT NOT NULL,
                        languageMode TEXT NOT NULL,
                        personaPrompt TEXT NOT NULL,
                        preferredModel TEXT NOT NULL,
                        updatedAtMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO voice_settings (
                        id, wakeWordEnabled, wakePhrase, autoListenLoop,
                        voiceSpeed, voicePitch, voiceProfile, speakingStyle,
                        languageMode, personaPrompt, preferredModel, updatedAtMs
                    ) VALUES (
                        'default', 1, 'Hey Custom', 1,
                        1.0, 1.08, 'female_warm', 'warm',
                        'auto', 'Be helpful.', 'gemini-4-hydrogen', 1000
                    )
                    """.trimIndent()
                )
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build()
        )
        try {
            val db = helper.writableDatabase
            AaiyraDatabase.MIGRATION_1_2.migrate(db)
            val cursor = db.query("SELECT assistantName, userPreferredName, wakePhrase FROM voice_settings WHERE id = 'default'")
            cursor.use {
                assertTrue(it.moveToFirst())
                assertEquals("Aaiyra", it.getString(0))
                assertEquals("", it.getString(1))
                assertEquals("Hey Custom", it.getString(2))
            }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun settingsScreen_savesPersonalizedIdentityAndUpdatesLiveDashboardImmediately() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        try {
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("nav_voice_settings").performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("assistant_name_input").performScrollTo().performTextReplacement("Friday")
            composeRule.onNodeWithTag("user_name_input").performScrollTo().performTextReplacement("Ali")
            composeRule.onNodeWithTag("wake_phrase_input").performScrollTo().performTextReplacement("Hey Jarvis")
            composeRule.onNodeWithTag("save_identity_button").performScrollTo().performClick()
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("identity_saved_message").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag("preview_greeting_button").performScrollTo().performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("personalized_greeting_preview").performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithText("Hello Ali, I'm Friday", substring = true).assertIsDisplayed()

            // Navigate back to Live tab and confirm assistant identity updated immediately
            composeRule.onNodeWithTag("nav_live_voice").performClick()
            composeRule.waitForIdle()
            composeRule.waitUntil(timeoutMillis = 5_000L) {
                try {
                    composeRule.onNodeWithText("FRIDAY LIVE").assertIsDisplayed()
                    true
                } catch (_: AssertionError) {
                    false
                }
            }
            composeRule.onNodeWithText("FRIDAY LIVE").assertIsDisplayed()
            composeRule.onNodeWithText("Calling you Ali", substring = true).assertIsDisplayed()
        } finally {
            runBlocking {
                AaiyraRepository(context).updateVoiceSettings(VoiceSettings())
            }
        }
    }
}
