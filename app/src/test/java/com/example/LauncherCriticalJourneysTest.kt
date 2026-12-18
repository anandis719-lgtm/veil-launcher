package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.example.core.ComponentToggleResult
import com.example.core.LauncherVisibilityManager
import com.example.core.PinSecurityHelper
import com.example.data.VeilLauncherSettingsStore
import com.example.model.AccentPalette
import com.example.model.AppRef
import com.example.model.BuiltInWidgetType
import com.example.model.FontChoice
import com.example.model.HomeItem
import com.example.model.LauncherSettings
import com.example.model.SecretGestureOption
import com.example.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LauncherCriticalJourneysTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        LauncherVisibilityManager.showLauncherIcon(context)
        LauncherVisibilityManager.ensureHomeActivityEnabled(context)
    }

    @Test
    fun `initial manifest registers both HomeActivity and AppIconActivity enabled`() {
        val state = LauncherVisibilityManager.inspectState(context)
        assertFalse("AppIconActivity should start visible", state.isAppIconHidden)
        assertTrue("AppIconActivity should appear in LAUNCHER query", state.isAppIconInDrawerQuery)
        assertTrue("HomeActivity must be enabled", state.isHomeActivityEnabled)
        assertTrue("HomeActivity must appear in HOME query", state.isHomeInHomeQuery)
    }

    @Test
    fun `hiding launcher icon requires default launcher role when enforced`() {
        val result = LauncherVisibilityManager.hideLauncherIcon(
            context = context,
            requireDefaultLauncher = true,
            defaultLauncherCheck = { false }
        )
        assertTrue(result is ComponentToggleResult.RequiresDefaultLauncher)
        val state = LauncherVisibilityManager.inspectState(context)
        assertFalse("Icon must remain visible when not default launcher", state.isAppIconHidden)
        assertTrue("Icon must still appear in LAUNCHER query", state.isAppIconInDrawerQuery)
    }

    @Test
    fun `hide and restore AppIconActivity keeps HomeActivity enabled at all times`() {
        val hideResult = LauncherVisibilityManager.hideLauncherIcon(
            context = context,
            requireDefaultLauncher = true,
            defaultLauncherCheck = { true }
        )
        assertTrue("Hide should succeed and verify state", hideResult is ComponentToggleResult.Success)

        val hiddenState = (hideResult as ComponentToggleResult.Success).state
        assertTrue("AppIconActivity must be disabled", hiddenState.isAppIconHidden)
        assertFalse("AppIconActivity must disappear from LAUNCHER drawer query", hiddenState.isAppIconInDrawerQuery)
        assertTrue("HomeActivity MUST stay enabled when icon is hidden", hiddenState.isHomeActivityEnabled)
        assertTrue("HomeActivity MUST stay resolvable via HOME query", hiddenState.isHomeInHomeQuery)

        // Verify Home intent still resolves to HomeActivity
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolvedHome = context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        assertEquals(HomeActivity::class.java.name, resolvedHome?.activityInfo?.name)

        // Verify LAUNCHER intent no longer lists AppIconActivity
        val launcherIntent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setPackage(context.packageName)
        val launcherMatches = context.packageManager.queryIntentActivities(launcherIntent, 0)
        assertTrue("No LAUNCHER activities should be returned when icon is hidden", launcherMatches.isEmpty())

        // Restore app icon
        val showResult = LauncherVisibilityManager.showLauncherIcon(context)
        assertTrue("Show should succeed and verify state", showResult is ComponentToggleResult.Success)

        val restoredState = (showResult as ComponentToggleResult.Success).state
        assertFalse("AppIconActivity must be enabled again", restoredState.isAppIconHidden)
        assertTrue("AppIconActivity must reappear in LAUNCHER query", restoredState.isAppIconInDrawerQuery)
        assertTrue("HomeActivity remains enabled", restoredState.isHomeActivityEnabled)
    }

    @Test
    fun `ensureHomeActivityEnabled recovers if HomeActivity was disabled`() {
        val homeComp = LauncherVisibilityManager.homeComponent(context)
        context.packageManager.setComponentEnabledSetting(
            homeComp,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
        LauncherVisibilityManager.ensureHomeActivityEnabled(context)
        val state = LauncherVisibilityManager.inspectState(context)
        assertTrue("Self-healing must re-enable HomeActivity", state.isHomeActivityEnabled)
    }

    @Test
    fun `PIN hashing verifies matching PIN and rejects wrong PIN`() {
        val (salt, hash) = PinSecurityHelper.hashPin("4829")
        assertTrue(PinSecurityHelper.verifyPin("4829", salt, hash))
        assertFalse(PinSecurityHelper.verifyPin("0000", salt, hash))
        assertFalse(PinSecurityHelper.verifyPin("4829", "", hash))
    }

    @Test
    fun `settings JSON backup roundtrip preserves layout, folders, hidden apps, and theme`() {
        val original = LauncherSettings(
            themeMode = ThemeMode.LIGHT,
            accentPalette = AccentPalette.EMERALD_MINT,
            fontChoice = FontChoice.JETBRAINS_MONO,
            secretGesture = SecretGestureOption.TWO_FINGER_SWIPE_UP,
            secretSearchCode = "#veil99",
            gridColumns = 5,
            gridRows = 6,
            hiddenPackages = setOf("com.example.secret", "com.example.work"),
            dockApps = listOf(AppRef("com.android.dialer", "DialerActivity")),
            homeItems = listOf(
                HomeItem.FolderItem(
                    id = "f1",
                    name = "Work",
                    apps = listOf(AppRef("com.example.mail", "Main")),
                    page = 0,
                    row = 1,
                    col = 0
                ),
                HomeItem.WidgetItem(
                    id = "w1",
                    appWidgetId = -1,
                    providerPackage = context.packageName,
                    providerClass = "builtin",
                    label = "Clock",
                    builtInType = BuiltInWidgetType.CLOCK_DATE,
                    page = 0,
                    row = 0,
                    col = 0,
                    colSpan = 5,
                    rowSpan = 1
                )
            ),
            hasSeededDefaults = true
        )

        val backupJson = VeilLauncherSettingsStore.toJson(original, includeSecurity = false)
        val parsed = VeilLauncherSettingsStore.fromJson(backupJson).getOrThrow()

        assertEquals(ThemeMode.LIGHT, parsed.themeMode)
        assertEquals(AccentPalette.EMERALD_MINT, parsed.accentPalette)
        assertEquals(FontChoice.JETBRAINS_MONO, parsed.fontChoice)
        assertEquals(SecretGestureOption.TWO_FINGER_SWIPE_UP, parsed.secretGesture)
        assertEquals("#veil99", parsed.secretSearchCode)
        assertEquals(5, parsed.gridColumns)
        assertEquals(6, parsed.gridRows)
        assertEquals(setOf("com.example.secret", "com.example.work"), parsed.hiddenPackages)
        assertEquals(1, parsed.dockApps.size)
        assertEquals(2, parsed.homeItems.size)
        assertFalse("Backup export must not include PIN secrets", parsed.secretPinEnabled)
    }
}
