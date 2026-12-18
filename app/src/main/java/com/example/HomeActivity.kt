package com.example

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ads.StartIoAdManager
import com.example.core.LauncherRoleManager
import com.example.core.LauncherVisibilityManager
import com.example.core.UninstallProtectionManager
import com.example.ui.LauncherViewModel
import com.example.ui.home.HomeScreen
import com.example.ui.theme.VeilLauncherTheme

class HomeActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()

    private lateinit var appWidgetManager: AppWidgetManager
    private lateinit var appWidgetHost: AppWidgetHost
    private var installedProviders by mutableStateOf<List<AppWidgetProviderInfo>>(emptyList())
    private var homeResetSignal by mutableIntStateOf(0)

    private var pendingWidgetProvider: AppWidgetProviderInfo? = null
    private var pendingWidgetId: Int = -1
    private var pendingWidgetPage: Int = 0

    private val requestDefaultHomeLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            viewModel.refreshSystemState()
        }

    private val deviceAdminLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            viewModel.refreshSystemState()
        }

    private val bindWidgetLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val widgetId = pendingWidgetId
            val provider = pendingWidgetProvider
            if (result.resultCode == RESULT_OK && widgetId > 0 && provider != null) {
                configureOrCommitWidget(widgetId, provider, pendingWidgetPage)
            } else {
                if (widgetId > 0) appWidgetHost.deleteAppWidgetId(widgetId)
                clearPendingWidget()
            }
        }

    private val configureWidgetLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val widgetId = pendingWidgetId
            val provider = pendingWidgetProvider
            if (result.resultCode == RESULT_OK && widgetId > 0 && provider != null) {
                commitBoundWidget(widgetId, provider, pendingWidgetPage)
            } else {
                if (widgetId > 0) appWidgetHost.deleteAppWidgetId(widgetId)
            }
            clearPendingWidget()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LauncherVisibilityManager.ensureHomeActivityEnabled(this)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        appWidgetManager = AppWidgetManager.getInstance(this)
        appWidgetHost = AppWidgetHost(this, APPWIDGET_HOST_ID)
        refreshInstalledWidgets()

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
            val componentState by viewModel.componentState.collectAsStateWithLifecycle()

            VeilLauncherTheme(
                themeMode = settings.themeMode,
                accentPalette = settings.accentPalette,
                fontChoice = settings.fontChoice
            ) {
                HomeScreen(
                    settings = settings,
                    installedApps = installedApps,
                    componentState = componentState,
                    appsRepository = viewModel.appsRepository,
                    appWidgetHost = appWidgetHost,
                    appWidgetManager = appWidgetManager,
                    installedWidgetProviders = installedProviders,
                    notices = viewModel.notices,
                    homeResetSignal = homeResetSignal,
                    onLaunchApp = { packageName, activityName ->
                        StartIoAdManager.maybeShowPacedAppOpenAdThenLaunch(
                            activity = this@HomeActivity,
                            targetPackageName = packageName
                        ) {
                            viewModel.launchApp(packageName, activityName)
                        }
                    },
                    onPinToHome = viewModel::pinAppToHome,
                    onPinToDock = viewModel::pinAppToDock,
                    onRemoveFromDock = viewModel::removeFromDock,
                    onRenameShortcut = viewModel::renameHomeShortcut,
                    onConvertShortcutToFolder = { itemId, folderName ->
                        viewModel.groupShortcutIntoNewFolder(itemId, folderName, null)
                    },
                    onCreateFolderWithApp = { name, app, page ->
                        viewModel.createFolder(name, app.toAppRef(), null, page)
                    },
                    onAddAppToFolder = viewModel::addAppToFolder,
                    onRemoveAppFromFolder = viewModel::removeAppFromFolder,
                    onRenameFolder = viewModel::renameFolder,
                    onMoveItemToPage = viewModel::moveHomeItemToPage,
                    onRemoveHomeItem = { itemId ->
                        viewModel.removeHomeItem(itemId) { deletedWidgetId ->
                            runCatching { appWidgetHost.deleteAppWidgetId(deletedWidgetId) }
                        }
                    },
                    onAddBuiltInWidget = viewModel::addBuiltInWidget,
                    onRequestBindSystemWidget = { provider, page ->
                        startBindSystemWidget(provider, page)
                    },
                    onResizeWidget = viewModel::resizeWidget,
                    onAddPage = viewModel::addHomePage,
                    onHideAppFromDrawer = viewModel::hideAppFromDrawer,
                    onSortChange = viewModel::updateDrawerSort,
                    onOpenAppInfo = viewModel::openAppInfo,
                    onUninstallApp = viewModel::requestUninstall,
                    onRequestDefaultLauncher = {
                        runCatching {
                            requestDefaultHomeLauncher.launch(
                                LauncherRoleManager.createRequestDefaultLauncherIntent(this)
                            )
                        }
                    },
                    onRequestUninstallProtection = {
                        runCatching {
                            deviceAdminLauncher.launch(
                                UninstallProtectionManager.createActivateAdminIntent(this)
                            )
                        }
                    },
                    onVerifyPin = viewModel::verifyPin,
                    onEmergencyResetPin = viewModel::removePin,
                    onOpenSettings = {
                        startActivity(Intent(this, SettingsActivity::class.java))
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        runCatching { appWidgetHost.startListening() }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSystemState()
        viewModel.appsRepository.refreshApps()
        refreshInstalledWidgets()
        StartIoAdManager.refreshDailyQuota(this)
        StartIoAdManager.preloadAppOpenInterstitial(this)
        StartIoAdManager.loadNativeAd(this, forceReload = false)
    }

    override fun onStop() {
        super.onStop()
        runCatching { appWidgetHost.stopListening() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        homeResetSignal++
    }

    private fun refreshInstalledWidgets() {
        installedProviders = runCatching {
            appWidgetManager.installedProviders
        }.getOrDefault(emptyList())
    }

    private fun startBindSystemWidget(provider: AppWidgetProviderInfo, page: Int) {
        val widgetId = runCatching { appWidgetHost.allocateAppWidgetId() }.getOrElse { return }
        pendingWidgetId = widgetId
        pendingWidgetProvider = provider
        pendingWidgetPage = page

        val allowed = runCatching {
            appWidgetManager.bindAppWidgetIdIfAllowed(widgetId, provider.profile, provider.provider, null)
        }.getOrDefault(false)

        if (allowed) {
            configureOrCommitWidget(widgetId, provider, page)
        } else {
            val bindIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.provider)
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, provider.profile)
            }
            bindWidgetLauncher.launch(bindIntent)
        }
    }

    private fun configureOrCommitWidget(
        widgetId: Int,
        provider: AppWidgetProviderInfo,
        page: Int
    ) {
        val configureComponent = provider.configure
        if (configureComponent != null) {
            val configIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
                component = configureComponent
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            }
            val launched = runCatching {
                configureWidgetLauncher.launch(configIntent)
                true
            }.getOrDefault(false)
            if (!launched) {
                commitBoundWidget(widgetId, provider, page)
                clearPendingWidget()
            }
        } else {
            commitBoundWidget(widgetId, provider, page)
            clearPendingWidget()
        }
    }

    private fun commitBoundWidget(
        widgetId: Int,
        provider: AppWidgetProviderInfo,
        page: Int
    ) {
        val label = runCatching { provider.loadLabel(packageManager) }.getOrDefault("Widget")
        val rowSpan = ((provider.minHeight / 72).coerceIn(1, 3))
        viewModel.addSystemWidget(
            appWidgetId = widgetId,
            providerPackage = provider.provider.packageName,
            providerClass = provider.provider.className,
            label = label,
            colSpan = viewModel.settings.value.gridColumns,
            rowSpan = rowSpan,
            page = page
        )
    }

    private fun clearPendingWidget() {
        pendingWidgetId = -1
        pendingWidgetProvider = null
    }

    companion object {
        private const val APPWIDGET_HOST_ID = 1024
    }
}
