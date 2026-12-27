package com.techno.whiteboard

import android.content.Context
import android.view.LayoutInflater
import android.widget.Button
import android.widget.ProgressBar
import androidx.appcompat.view.ContextThemeWrapper
import androidx.appcompat.widget.SwitchCompat
import com.techno.whiteboard.update.AppUpdateManager
import com.techno.whiteboard.update.UpdateCheckResult
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppUpdateManagerTest {

    @After
    fun tearDown() {
        AppUpdateManager.testJsonFetcher = null
    }

    @Test
    fun parseVersionJson_andVersionComparison() {
        val json = """
            {
              "versionCode": 2,
              "versionName": "1.0.1",
              "apkUrl": "https://github.com/badrinath8/TechnoBoard-with-3d-models/releases/download/v1.0.1/TechnoBoard-v1.0.1-release.apk",
              "releaseNotes": "OTA update & bug fixes"
            }
        """.trimIndent()

        val parsed = AppUpdateManager.parseVersionJson(json)
        assertNotNull(parsed)
        assertEquals(2, parsed!!.versionCode)
        assertEquals("1.0.1", parsed.versionName)
        assertEquals("OTA update & bug fixes", parsed.releaseNotes)

        assertTrue(AppUpdateManager.isUpdateAvailable(parsed, currentVersionCode = 1, currentVersionName = "1.0.0"))
        assertFalse(AppUpdateManager.isUpdateAvailable(parsed, currentVersionCode = 2, currentVersionName = "1.0.1"))
        assertFalse(AppUpdateManager.isUpdateAvailable(parsed, currentVersionCode = 3, currentVersionName = "1.1.0"))
        assertTrue(AppUpdateManager.isUpdateAvailable(parsed, currentVersionCode = 2, currentVersionName = "1.0.0"))
    }

    @Test
    fun startupPrompt_laterSnooze_waitsUntilNextDay_andCapsAtTwoPerWeek() {
        val ctx = RuntimeEnvironment.getApplication()
        val prefs = ctx.getSharedPreferences("test_update_cadence", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val day1 = 1_700_000_000_000L
        assertTrue(AppUpdateManager.shouldShowStartupPrompt(2, prefs, day1))

        // First "Later" click -> muted for rest of Day 1
        AppUpdateManager.recordLaterClicked(prefs, day1)
        assertFalse(AppUpdateManager.shouldShowStartupPrompt(2, prefs, day1 + 8L * 60 * 60 * 1000))

        // Next day (25h later) -> shows again
        val day2 = day1 + 25L * 60 * 60 * 1000
        assertTrue(AppUpdateManager.shouldShowStartupPrompt(2, prefs, day2))

        // Second "Later" click within the same week -> reaches 2x/week limit
        AppUpdateManager.recordLaterClicked(prefs, day2)
        assertFalse(AppUpdateManager.shouldShowStartupPrompt(2, prefs, day2 + 25L * 60 * 60 * 1000))
        assertFalse(AppUpdateManager.shouldShowStartupPrompt(2, prefs, day1 + 6L * 24 * 60 * 60 * 1000))

        // Once 7 days elapse from first prompt -> eligible again
        val nextWeek = day1 + 7L * 24 * 60 * 60 * 1000 + 60_000L
        assertTrue(AppUpdateManager.shouldShowStartupPrompt(2, prefs, nextWeek))
    }

    @Test
    fun startupPrompt_skipVersion_suppressesCurrentButAllowsNewerVersion() {
        val ctx = RuntimeEnvironment.getApplication()
        val prefs = ctx.getSharedPreferences("test_update_skip", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val t0 = 1_700_000_000_000L
        AppUpdateManager.recordSkipVersion(prefs, 2)

        assertFalse(AppUpdateManager.shouldShowStartupPrompt(2, prefs, t0))
        assertFalse(AppUpdateManager.shouldShowStartupPrompt(2, prefs, t0 + 30L * 24 * 60 * 60 * 1000))

        // A brand-new release (versionCode 3) must prompt again
        assertTrue(AppUpdateManager.shouldShowStartupPrompt(3, prefs, t0))
    }

    @Test
    fun checkForUpdate_usesFetcher_andClassifiesAvailableVsUpToDate() = runBlocking {
        AppUpdateManager.testJsonFetcher = {
            """
            {
              "versionCode": 5,
              "versionName": "1.2.0",
              "apkUrl": "https://example.com/app-release.apk",
              "releaseNotes": "Release notes"
            }
            """.trimIndent()
        }

        val available = AppUpdateManager.checkForUpdate(currentVersionCode = 1, currentVersionName = "1.0.0")
        assertTrue(available is UpdateCheckResult.Available)
        assertEquals("1.2.0", (available as UpdateCheckResult.Available).info.versionName)

        val upToDate = AppUpdateManager.checkForUpdate(currentVersionCode = 5, currentVersionName = "1.2.0")
        assertTrue(upToDate is UpdateCheckResult.UpToDate)
    }

    @Test
    fun settingsAndUpdateDialogs_inflateRequiredControls() {
        val baseContext = RuntimeEnvironment.getApplication()
        val themedContext = ContextThemeWrapper(baseContext, R.style.Theme_TechnoWhiteboard)
        val inflater = LayoutInflater.from(themedContext)

        val settingsRoot = inflater.inflate(R.layout.dialog_settings, null)
        assertNotNull(settingsRoot.findViewById(R.id.llCatUpdate))
        assertNotNull(settingsRoot.findViewById(R.id.panelUpdate))
        assertNotNull(settingsRoot.findViewById<Button>(R.id.btnCheckForUpdate))
        assertNotNull(settingsRoot.findViewById<SwitchCompat>(R.id.swAutoCheckUpdates))

        val updateRoot = inflater.inflate(R.layout.dialog_app_update, null)
        assertNotNull(updateRoot.findViewById<android.view.View>(R.id.llUpdateNotesCards))
        assertNotNull(updateRoot.findViewById<android.widget.TextView>(R.id.tvUpdateProgressPercent))
        assertNotNull(updateRoot.findViewById<Button>(R.id.btnUpdateSkip))
        assertNotNull(updateRoot.findViewById<Button>(R.id.btnUpdateLater))
        assertNotNull(updateRoot.findViewById<Button>(R.id.btnUpdateDownload))
        assertNotNull(updateRoot.findViewById<ProgressBar>(R.id.progressUpdateDownload))
        assertNotNull(updateRoot.findViewById<Button>(R.id.btnUpdateInstallNow))
    }

    @Test
    fun parseVersionJson_respectsBetaChannelSelection() {
        val json = """
            {
              "versionCode": 5,
              "versionName": "1.1.3",
              "apkUrl": "https://example.com/stable.apk",
              "releaseNotes": "Stable release",
              "beta": {
                "versionCode": 6,
                "versionName": "1.2.0-beta1",
                "apkUrl": "https://example.com/beta.apk",
                "releaseNotes": "Beta preview"
              }
            }
        """.trimIndent()

        val stableOnly = AppUpdateManager.parseVersionJson(json, includeBeta = false)
        assertNotNull(stableOnly)
        assertEquals(5, stableOnly!!.versionCode)
        assertEquals(false, stableOnly.isBeta)

        val withBeta = AppUpdateManager.parseVersionJson(json, includeBeta = true)
        assertNotNull(withBeta)
        assertEquals(6, withBeta!!.versionCode)
        assertEquals("1.2.0-beta1", withBeta.versionName)
        assertEquals(true, withBeta.isBeta)

        // When stable is newer than beta, prefer stable even if beta is enabled
        val newerStable = json
            .replace("\"versionCode\": 5", "\"versionCode\": 8")
            .replace("\"versionName\": \"1.1.3\"", "\"versionName\": \"1.3.0\"")
        val picked = AppUpdateManager.parseVersionJson(newerStable, includeBeta = true)
        assertEquals(8, picked!!.versionCode)
        assertEquals(false, picked.isBeta)
    }
}
