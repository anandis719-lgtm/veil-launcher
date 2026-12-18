package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.LauncherRoleManager
import com.example.core.UninstallProtectionManager
import com.example.ui.LauncherViewModel
import com.example.ui.settings.SettingsDashboardScreen
import com.example.ui.theme.VeilLauncherTheme

/**
 * Normal MAIN + LAUNCHER app icon entry point.
 * Can be independently enabled or disabled via PackageManager.setComponentEnabledSetting()
 * without affecting HomeActivity.
 */
class AppIconActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    private val requestDefaultHomeLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            viewModel.refreshSystemState()
        }

    private val deviceAdminLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            viewModel.refreshSystemState()
        }

    private val photoPickerLauncher =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) viewModel.importCustomWallpaper(uri)
        }

    private val exportBackupLauncher =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            if (uri != null) viewModel.exportBackup(this, uri)
        }

    private val importBackupLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.importBackup(this, uri)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        com.example.ads.StartIoAdManager.showSplashIfEnabled(this, savedInstanceState)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val componentState by viewModel.componentState.collectAsStateWithLifecycle()
            val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
            val externalPacks by viewModel.externalIconPacks.collectAsStateWithLifecycle()

            VeilLauncherTheme(
                themeMode = settings.themeMode,
                accentPalette = settings.accentPalette,
                fontChoice = settings.fontChoice
            ) {
                SettingsDashboardScreen(
                    settings = settings,
                    componentState = componentState,
                    installedApps = installedApps,
                    externalPacks = externalPacks,
                    notices = viewModel.notices,
                    showBackArrow = false,
                    onBack = { finish() },
                    onOpenHomeScreen = {
                        startActivity(
                            Intent(this, HomeActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                            }
                        )
                    },
                    onRequestDefaultLauncher = {
                        runCatching {
                            requestDefaultHomeLauncher.launch(
                                LauncherRoleManager.createRequestDefaultLauncherIntent(this)
                            )
                        }
                    },
                    onSelectLauncherStyle = viewModel::applyLauncherStylePreset,
                    onAutoHideWhenDefaultChange = viewModel::updateAutoHideWhenDefault,
                    onHideLauncherIcon = viewModel::hideLauncherIcon,
                    onShowLauncherIcon = viewModel::showLauncherIcon,
                    onRequestUninstallProtection = {
                        runCatching {
                            deviceAdminLauncher.launch(
                                UninstallProtectionManager.createActivateAdminIntent(this)
                            )
                        }
                    },
                    onDisableUninstallProtection = viewModel::disableUninstallProtection,
                    onUnlockAndOpenAppInfo = viewModel::unlockAndOpenOwnAppInfo,
                    onVerifyPin = viewModel::verifyPin,
                    onSavePin = viewModel::setPin,
                    onRemovePin = viewModel::removePin,
                    onSecretGestureChange = viewModel::updateSecretGesture,
                    onSecretSearchCodeChange = viewModel::updateSecretSearchCode,
                    onSelectWallpaper = viewModel::updateWallpaper,
                    onPickCustomPhoto = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onWallpaperDimChange = viewModel::updateWallpaperDim,
                    onGridDimensionsChange = viewModel::updateGridDimensions,
                    onGridSpacingChange = viewModel::updateGridSpacing,
                    onDockSizeChange = viewModel::updateDockSize,
                    onShowSearchBarChange = viewModel::updateShowSearchBar,
                    onShowIconLabelsChange = viewModel::updateShowIconLabels,
                    onThemeModeChange = viewModel::updateThemeMode,
                    onAccentChange = viewModel::updateAccentPalette,
                    onFontChange = viewModel::updateFontChoice,
                    onIconSizeChange = viewModel::updateIconSize,
                    onIconShapeChange = viewModel::updateIconShape,
                    onIconPackChange = viewModel::updateIconPack,
                    onDrawerSortChange = viewModel::updateDrawerSort,
                    onShowCategoriesChange = viewModel::updateShowDrawerCategories,
                    onUnhideApp = viewModel::unhideAppFromDrawer,
                    onExportBackup = { exportBackupLauncher.launch("veil-launcher-backup.json") },
                    onImportBackup = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                    onResetLayout = viewModel::resetLayoutToDefaults
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSystemState()
        com.example.ads.StartIoAdManager.refreshDailyQuota(this)
        com.example.ads.StartIoAdManager.preloadAppOpenInterstitial(this)
        com.example.ads.StartIoAdManager.loadNativeAd(this, forceReload = false)
    }
}
