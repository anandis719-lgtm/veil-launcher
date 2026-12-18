package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.VeilLauncherApp
import com.example.core.ComponentToggleResult
import com.example.core.LauncherComponentState
import com.example.core.LauncherVisibilityManager
import com.example.core.PinSecurityHelper
import com.example.model.AccentPalette
import com.example.model.AppRef
import com.example.model.BuiltInIconPack
import com.example.model.BuiltInWidgetType
import com.example.model.DrawerSortOption
import com.example.model.ExternalIconPackInfo
import com.example.model.FontChoice
import com.example.model.GridSpacingOption
import com.example.model.HomeItem
import com.example.model.IconShapeOption
import com.example.model.InstalledAppInfo
import com.example.model.LauncherSettings
import com.example.model.LauncherStylePreset
import com.example.model.SecretGestureOption
import com.example.model.ThemeMode
import com.example.model.WallpaperOption
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

sealed interface UiNotice {
    data class Info(val message: String) : UiNotice
    data class Error(val message: String) : UiNotice
    data object RequiresDefaultForHide : UiNotice
    data object PromptUninstallProtection : UiNotice
}

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as VeilLauncherApp
    val settingsStore = app.settingsStore
    val appsRepository = app.appsRepository
    private val iconPackManager = app.iconPackManager

    val settings: StateFlow<LauncherSettings> = settingsStore.settings
    val installedApps: StateFlow<List<InstalledAppInfo>> = appsRepository.apps

    private val _componentState = MutableStateFlow(LauncherVisibilityManager.inspectState(application))
    val componentState: StateFlow<LauncherComponentState> = _componentState.asStateFlow()

    private val _externalIconPacks = MutableStateFlow<List<ExternalIconPackInfo>>(emptyList())
    val externalIconPacks: StateFlow<List<ExternalIconPackInfo>> = _externalIconPacks.asStateFlow()

    private val _notices = MutableSharedFlow<UiNotice>(extraBufferCapacity = 8)
    val notices: SharedFlow<UiNotice> = _notices.asSharedFlow()

    private var hasPromptedUninstallProtection = false
    private var lastPinVerifiedAtMs = -1L
    private val pinGateWindowMs = 15_000L

    private fun isPinGateOpen(): Boolean {
        val cur = settings.value
        if (!cur.secretPinEnabled) return true
        if (lastPinVerifiedAtMs < 0L) return false
        return SystemClock.elapsedRealtime() - lastPinVerifiedAtMs <= pinGateWindowMs
    }

    init {
        viewModelScope.launch {
            settingsStore.reloadImmediate()
            val apps = withContext(Dispatchers.IO) {
                appsRepository.refreshAppsSync()
            }
            settingsStore.seedInitialLayoutIfNeeded(apps)
            refreshSystemState()
        }
    }

    fun refreshSystemState() {
        val ctx = getApplication<Application>()
        LauncherVisibilityManager.ensureHomeActivityEnabled(ctx)
        val inspected = LauncherVisibilityManager.inspectState(ctx)
        _componentState.value = inspected
        viewModelScope.launch(Dispatchers.IO) {
            _externalIconPacks.value = iconPackManager.discoverExternalIconPacks()
            val currentSettings = settingsStore.reloadImmediate()

            if (inspected.isDefaultLauncher &&
                currentSettings.autoHideWhenDefault &&
                !inspected.isAppIconHidden
            ) {
                when (val result = LauncherVisibilityManager.hideLauncherIcon(ctx, requireDefaultLauncher = true)) {
                    is ComponentToggleResult.Success -> {
                        _componentState.value = result.state
                        settingsStore.setLauncherIconHiddenPref(true)
                        _notices.tryEmit(
                            UiNotice.Info(
                                "Default launcher active — app icon hidden automatically. Use your Secret Gesture or code to open Settings."
                            )
                        )
                        if (!result.state.isUninstallProtectionActive && !hasPromptedUninstallProtection) {
                            hasPromptedUninstallProtection = true
                            _notices.tryEmit(UiNotice.PromptUninstallProtection)
                        }
                    }
                    is ComponentToggleResult.VerificationFailed -> {
                        _componentState.value = result.state
                        settingsStore.setLauncherIconHiddenPref(result.state.isAppIconHidden)
                    }
                    is ComponentToggleResult.RequiresDefaultLauncher -> Unit
                }
            } else {
                if (currentSettings.isLauncherIconHiddenPref != inspected.isAppIconHidden) {
                    // Keep persisted hide preference aligned with actual verified OS component state
                    settingsStore.setLauncherIconHiddenPref(inspected.isAppIconHidden)
                }
                if (inspected.isDefaultLauncher &&
                    inspected.isAppIconHidden &&
                    !inspected.isUninstallProtectionActive &&
                    !hasPromptedUninstallProtection
                ) {
                    hasPromptedUninstallProtection = true
                    _notices.tryEmit(UiNotice.PromptUninstallProtection)
                }
            }
        }
    }

    fun updateAutoHideWhenDefault(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.update { it.copy(autoHideWhenDefault = enabled) }
            if (enabled) {
                val ctx = getApplication<Application>()
                val state = LauncherVisibilityManager.inspectState(ctx)
                if (state.isDefaultLauncher && !state.isAppIconHidden) {
                    hideLauncherIcon()
                }
            }
        }
    }

    fun launchApp(packageName: String, activityName: String) {
        val launched = appsRepository.launchApp(packageName, activityName)
        if (launched) {
            viewModelScope.launch {
                settingsStore.recordAppLaunch("$packageName/$activityName")
            }
        } else {
            _notices.tryEmit(UiNotice.Error("Unable to open this application."))
        }
    }

    fun openAppInfo(packageName: String) {
        if (!isPinGateOpen()) {
            _notices.tryEmit(UiNotice.Error("App Info is locked. Enter your Secret PIN first."))
            return
        }
        appsRepository.openAppInfo(packageName)
    }

    fun requestUninstall(packageName: String) {
        if (!isPinGateOpen()) {
            _notices.tryEmit(UiNotice.Error("Uninstall is locked. Enter your Secret PIN first."))
            return
        }
        val allowed = appsRepository.requestUninstall(packageName)
        if (!allowed) {
            _notices.tryEmit(
                UiNotice.Error("Uninstall blocked: Veil Launcher is protected while Default or Hidden.")
            )
        }
    }

    fun disableUninstallProtection() {
        if (!isPinGateOpen()) {
            _notices.tryEmit(UiNotice.Error("Unlock with your Secret PIN first."))
            return
        }
        val ctx = getApplication<Application>()
        val removed = com.example.core.UninstallProtectionManager.deactivateUninstallProtection(ctx)
        _componentState.value = LauncherVisibilityManager.inspectState(ctx)
        if (removed) {
            _notices.tryEmit(UiNotice.Info("OS Uninstall Protection disabled."))
        } else {
            _notices.tryEmit(UiNotice.Error("Could not disable Device Admin protection."))
        }
    }

    fun unlockAndOpenOwnAppInfo() {
        if (!isPinGateOpen()) {
            _notices.tryEmit(UiNotice.Error("App Info is locked. Enter your Secret PIN first."))
            return
        }
        val ctx = getApplication<Application>()
        com.example.core.UninstallProtectionManager.deactivateUninstallProtection(ctx)
        _componentState.value = LauncherVisibilityManager.inspectState(ctx)
        appsRepository.openAppInfo(ctx.packageName)
    }

    fun hideLauncherIcon() {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            when (val result = LauncherVisibilityManager.hideLauncherIcon(ctx, requireDefaultLauncher = true)) {
                is ComponentToggleResult.Success -> {
                    _componentState.value = result.state
                    settingsStore.setLauncherIconHiddenPref(true)
                    _notices.tryEmit(
                        UiNotice.Info("Verified: App icon hidden from drawer. Home launcher remains active.")
                    )
                    if (!result.state.isUninstallProtectionActive && !hasPromptedUninstallProtection) {
                        hasPromptedUninstallProtection = true
                        _notices.tryEmit(UiNotice.PromptUninstallProtection)
                    }
                }
                is ComponentToggleResult.RequiresDefaultLauncher -> {
                    _componentState.value = result.state
                    _notices.tryEmit(UiNotice.RequiresDefaultForHide)
                }
                is ComponentToggleResult.VerificationFailed -> {
                    _componentState.value = result.state
                    settingsStore.setLauncherIconHiddenPref(result.state.isAppIconHidden)
                    _notices.tryEmit(UiNotice.Error("Verification failed: ${result.reason}"))
                }
            }
        }
    }

    fun showLauncherIcon() {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            when (val result = LauncherVisibilityManager.showLauncherIcon(ctx)) {
                is ComponentToggleResult.Success -> {
                    _componentState.value = result.state
                    // Turn off autoHideWhenDefault so manual restore stays visible until re-enabled
                    settingsStore.update {
                        it.copy(
                            isLauncherIconHiddenPref = false,
                            autoHideWhenDefault = false
                        )
                    }
                    _notices.tryEmit(
                        UiNotice.Info("Verified: Launcher app icon restored to the app drawer.")
                    )
                }
                is ComponentToggleResult.VerificationFailed -> {
                    _componentState.value = result.state
                    _notices.tryEmit(UiNotice.Error("Could not verify restore: ${result.reason}"))
                }
                is ComponentToggleResult.RequiresDefaultLauncher -> Unit
            }
        }
    }

    fun setPin(pin: String, hint: String) {
        viewModelScope.launch {
            settingsStore.setPin(pin, hint)
            _notices.tryEmit(UiNotice.Info("Secret PIN enabled."))
        }
    }

    fun removePin() {
        viewModelScope.launch {
            settingsStore.disablePin()
            lastPinVerifiedAtMs = -1L
            _notices.tryEmit(UiNotice.Info("Secret PIN disabled."))
        }
    }

    fun verifyPin(pin: String): Boolean {
        val cur = settings.value
        if (!cur.secretPinEnabled) return true
        val ok = PinSecurityHelper.verifyPin(pin, cur.secretPinSalt, cur.secretPinHash)
        if (ok) lastPinVerifiedAtMs = SystemClock.elapsedRealtime()
        return ok
    }

    fun updateSecretGesture(gesture: SecretGestureOption) {
        viewModelScope.launch { settingsStore.update { it.copy(secretGesture = gesture) } }
    }

    fun updateSecretSearchCode(code: String) {
        val clean = code.trim().ifBlank { "*#8345#" }
        viewModelScope.launch { settingsStore.update { it.copy(secretSearchCode = clean) } }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsStore.update { it.copy(themeMode = mode) } }
    }

    fun applyLauncherStylePreset(preset: LauncherStylePreset) {
        viewModelScope.launch {
            settingsStore.update { cur ->
                when (preset) {
                    LauncherStylePreset.STOCK_PHONE -> cur.copy(
                        launcherStyle = preset,
                        iconShape = IconShapeOption.CIRCLE,
                        selectedIconPackId = BuiltInIconPack.SYSTEM.id,
                        wallpaperDimAlpha = 0.10f,
                        showSearchBar = true,
                        showIconLabels = true
                    )
                    LauncherStylePreset.MODERN_GLASS -> cur.copy(
                        launcherStyle = preset,
                        iconShape = IconShapeOption.SQUIRCLE,
                        wallpaper = if (cur.wallpaper == WallpaperOption.SYSTEM_WALLPAPER) WallpaperOption.AURORA else cur.wallpaper,
                        wallpaperDimAlpha = 0.22f,
                        showSearchBar = true,
                        showIconLabels = true
                    )
                    LauncherStylePreset.ONEPLUS -> cur.copy(
                        launcherStyle = preset,
                        accentPalette = AccentPalette.ONEPLUS_RED,
                        themeMode = ThemeMode.DARK,
                        iconShape = IconShapeOption.SQUIRCLE,
                        selectedIconPackId = BuiltInIconPack.SYSTEM.id,
                        wallpaperDimAlpha = 0.22f,
                        showSearchBar = true,
                        showIconLabels = true
                    )
                }
            }
            _notices.tryEmit(UiNotice.Info("${preset.label} UI applied."))
        }
    }

    fun updateShowSuggestedApps(show: Boolean) {
        viewModelScope.launch { settingsStore.update { it.copy(showSuggestedAppsInDrawer = show) } }
    }

    fun updateAccentPalette(palette: AccentPalette) {
        viewModelScope.launch { settingsStore.update { it.copy(accentPalette = palette) } }
    }

    fun updateFontChoice(choice: FontChoice) {
        viewModelScope.launch { settingsStore.update { it.copy(fontChoice = choice) } }
    }

    fun updateIconSize(dp: Int) {
        viewModelScope.launch { settingsStore.update { it.copy(iconSizeDp = dp.coerceIn(42, 70)) } }
    }

    fun updateIconShape(shape: IconShapeOption) {
        viewModelScope.launch { settingsStore.update { it.copy(iconShape = shape) } }
    }

    fun updateIconPack(packId: String) {
        viewModelScope.launch { settingsStore.update { it.copy(selectedIconPackId = packId) } }
    }

    fun updateGridDimensions(columns: Int, rows: Int) {
        viewModelScope.launch {
            settingsStore.update {
                it.copy(
                    gridColumns = columns.coerceIn(4, 6),
                    gridRows = rows.coerceIn(4, 7)
                )
            }
        }
    }

    fun updateGridSpacing(spacing: GridSpacingOption) {
        viewModelScope.launch { settingsStore.update { it.copy(gridSpacing = spacing) } }
    }

    fun updateDockSize(size: Int) {
        viewModelScope.launch {
            settingsStore.update { cur ->
                val clamped = size.coerceIn(3, 5)
                cur.copy(
                    dockSize = clamped,
                    dockApps = cur.dockApps.take(clamped)
                )
            }
        }
    }

    fun updateShowSearchBar(show: Boolean) {
        viewModelScope.launch { settingsStore.update { it.copy(showSearchBar = show) } }
    }

    fun updateShowIconLabels(show: Boolean) {
        viewModelScope.launch { settingsStore.update { it.copy(showIconLabels = show) } }
    }

    fun updateShowDrawerCategories(show: Boolean) {
        viewModelScope.launch { settingsStore.update { it.copy(showDrawerCategories = show) } }
    }

    fun updateDrawerSort(sort: DrawerSortOption) {
        viewModelScope.launch { settingsStore.update { it.copy(drawerSort = sort) } }
    }

    fun updateWallpaper(option: WallpaperOption) {
        viewModelScope.launch { settingsStore.update { it.copy(wallpaper = option) } }
    }

    fun updateWallpaperDim(alpha: Float) {
        viewModelScope.launch { settingsStore.update { it.copy(wallpaperDimAlpha = alpha.coerceIn(0f, 0.75f)) } }
    }

    fun importCustomWallpaper(uri: Uri) {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val savedPath = runCatching {
                val dest = File(ctx.filesDir, "custom_wallpaper.jpg")
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
                dest.absolutePath
            }.getOrNull()

            if (savedPath != null) {
                settingsStore.update {
                    it.copy(
                        wallpaper = WallpaperOption.CUSTOM_IMAGE,
                        customWallpaperPath = savedPath
                    )
                }
                _notices.tryEmit(UiNotice.Info("Custom wallpaper applied."))
            } else {
                _notices.tryEmit(UiNotice.Error("Could not read selected image."))
            }
        }
    }

    fun hideAppFromDrawer(packageName: String) {
        viewModelScope.launch {
            settingsStore.update {
                it.copy(hiddenPackages = it.hiddenPackages + packageName)
            }
            _notices.tryEmit(UiNotice.Info("App hidden from drawer. Manage in Settings > Hidden Apps."))
        }
    }

    fun unhideAppFromDrawer(packageName: String) {
        viewModelScope.launch {
            settingsStore.update {
                it.copy(hiddenPackages = it.hiddenPackages - packageName)
            }
        }
    }

    fun pinAppToHome(appInfo: InstalledAppInfo, page: Int = 0) {
        viewModelScope.launch {
            settingsStore.update { cur ->
                val targetPage = page.coerceIn(0, (cur.pageCount - 1).coerceAtLeast(0))
                val nextSlot = findFreeSlot(cur, targetPage)
                val newItem = HomeItem.AppShortcut(
                    id = UUID.randomUUID().toString(),
                    appRef = appInfo.toAppRef(),
                    page = nextSlot.first,
                    row = nextSlot.second,
                    col = nextSlot.third
                )
                val newPages = maxOf(cur.pageCount, nextSlot.first + 1)
                cur.copy(homeItems = cur.homeItems + newItem, pageCount = newPages)
            }
            _notices.tryEmit(UiNotice.Info("${appInfo.label} added to Home screen."))
        }
    }

    fun pinAppToDock(appInfo: InstalledAppInfo) {
        viewModelScope.launch {
            settingsStore.update { cur ->
                val filtered = cur.dockApps.filterNot { it.key == appInfo.key }
                val updated = (filtered + appInfo.toAppRef()).takeLast(cur.dockSize)
                cur.copy(dockApps = updated)
            }
            _notices.tryEmit(UiNotice.Info("${appInfo.label} pinned to Dock."))
        }
    }

    fun removeFromDock(appKey: String) {
        viewModelScope.launch {
            settingsStore.update { cur ->
                cur.copy(dockApps = cur.dockApps.filterNot { it.key == appKey })
            }
        }
    }

    fun renameHomeShortcut(itemId: String, newLabel: String?) {
        viewModelScope.launch {
            settingsStore.update { cur ->
                val updated = cur.homeItems.map { item ->
                    if (item is HomeItem.AppShortcut && item.id == itemId) {
                        item.copy(appRef = item.appRef.copy(customLabel = newLabel?.takeIf { it.isNotBlank() }))
                    } else item
                }
                cur.copy(homeItems = updated)
            }
        }
    }

    fun createFolder(name: String, initialApp: AppRef, secondApp: AppRef? = null, page: Int = 0) {
        viewModelScope.launch {
            settingsStore.update { cur ->
                val slot = findFreeSlot(cur, page)
                val apps = listOfNotNull(initialApp, secondApp).distinctBy { it.key }
                val folder = HomeItem.FolderItem(
                    id = UUID.randomUUID().toString(),
                    name = name.ifBlank { "Folder" },
                    apps = apps,
                    page = slot.first,
                    row = slot.second,
                    col = slot.third
                )
                cur.copy(homeItems = cur.homeItems + folder, pageCount = maxOf(cur.pageCount, slot.first + 1))
            }
            _notices.tryEmit(UiNotice.Info("Folder \"$name\" created."))
        }
    }

    fun groupShortcutIntoNewFolder(sourceItemId: String, folderName: String, additionalApp: AppRef?) {
        viewModelScope.launch {
            settingsStore.update { cur ->
                val source = cur.homeItems.filterIsInstance<HomeItem.AppShortcut>().firstOrNull { it.id == sourceItemId }
                    ?: return@update cur
                val apps = listOfNotNull(source.appRef, additionalApp).distinctBy { it.key }
                val folder = HomeItem.FolderItem(
                    id = UUID.randomUUID().toString(),
                    name = folderName.ifBlank { "Folder" },
                    apps = apps,
                    page = source.page,
                    row = source.row,
                    col = source.col
                )
                cur.copy(homeItems = cur.homeItems.filterNot { it.id == sourceItemId } + folder)
            }
        }
    }

    fun addAppToFolder(folderId: String, appRef: AppRef) {
        viewModelScope.launch {
            settingsStore.update { cur ->
                val updated = cur.homeItems.map { item ->
                    if (item is HomeItem.FolderItem && item.id == folderId) {
                        if (item.apps.any { it.key == appRef.key }) item
                        else item.copy(apps = item.apps + appRef)
                    } else item
                }
                cur.copy(homeItems = updated)
            }
        }
    }

    fun removeAppFromFolder(folderId: String, appKey: String) {
        viewModelScope.launch {
            settingsStore.update { cur ->
                val updated = cur.homeItems.mapNotNull { item ->
                    if (item is HomeItem.FolderItem && item.id == folderId) {
                        val remaining = item.apps.filterNot { it.key == appKey }
                        if (remaining.isEmpty()) null else item.copy(apps = remaining)
                    } else item
                }
                cur.copy(homeItems = updated)
            }
        }
    }

    fun renameFolder(folderId: String, newName: String) {
        viewModelScope.launch {
            settingsStore.update { cur ->
                val updated = cur.homeItems.map { item ->
                    if (item is HomeItem.FolderItem && item.id == folderId) {
                        item.copy(name = newName.ifBlank { "Folder" })
                    } else item
                }
                cur.copy(homeItems = updated)
            }
        }
    }

    fun addBuiltInWidget(type: BuiltInWidgetType, page: Int) {
        viewModelScope.launch {
            settingsStore.update { cur ->
                val widget = HomeItem.WidgetItem(
                    id = UUID.randomUUID().toString(),
                    appWidgetId = -1,
                    providerPackage = getApplication<Application>().packageName,
                    providerClass = "builtin",
                    label = type.label,
                    builtInType = type,
                    page = page,
                    row = 0,
                    col = 0,
                    colSpan = cur.gridColumns,
                    rowSpan = 1
                )
                cur.copy(homeItems = cur.homeItems + widget)
            }
            _notices.tryEmit(UiNotice.Info("${type.label} widget added."))
        }
    }

    fun addSystemWidget(
        appWidgetId: Int,
        providerPackage: String,
        providerClass: String,
        label: String,
        colSpan: Int,
        rowSpan: Int,
        page: Int
    ) {
        viewModelScope.launch {
            settingsStore.update { cur ->
                val widget = HomeItem.WidgetItem(
                    id = UUID.randomUUID().toString(),
                    appWidgetId = appWidgetId,
                    providerPackage = providerPackage,
                    providerClass = providerClass,
                    label = label,
                    builtInType = null,
                    page = page,
                    row = 0,
                    col = 0,
                    colSpan = colSpan.coerceIn(1, cur.gridColumns),
                    rowSpan = rowSpan.coerceIn(1, 3)
                )
                cur.copy(homeItems = cur.homeItems + widget)
            }
            _notices.tryEmit(UiNotice.Info("$label widget added to Home."))
        }
    }

    fun resizeWidget(itemId: String, colSpan: Int, rowSpan: Int) {
        viewModelScope.launch {
            settingsStore.update { cur ->
                val updated = cur.homeItems.map { item ->
                    if (item is HomeItem.WidgetItem && item.id == itemId) {
                        item.copy(
                            colSpan = colSpan.coerceIn(1, cur.gridColumns),
                            rowSpan = rowSpan.coerceIn(1, 3)
                        )
                    } else item
                }
                cur.copy(homeItems = updated)
            }
        }
    }

    fun removeHomeItem(itemId: String, onWidgetDeleted: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val target = settings.value.homeItems.firstOrNull { it.id == itemId }
            if (target is HomeItem.WidgetItem && target.appWidgetId > 0) {
                onWidgetDeleted(target.appWidgetId)
            }
            settingsStore.update { cur ->
                cur.copy(homeItems = cur.homeItems.filterNot { it.id == itemId })
            }
        }
    }

    fun moveHomeItemToPage(itemId: String, targetPage: Int) {
        viewModelScope.launch {
            settingsStore.update { cur ->
                val page = targetPage.coerceIn(0, 4)
                val updated = cur.homeItems.map { item ->
                    when {
                        item.id != itemId -> item
                        item is HomeItem.AppShortcut -> item.copy(page = page)
                        item is HomeItem.FolderItem -> item.copy(page = page)
                        item is HomeItem.WidgetItem -> item.copy(page = page)
                        else -> item
                    }
                }
                cur.copy(homeItems = updated, pageCount = maxOf(cur.pageCount, page + 1))
            }
        }
    }

    fun addHomePage() {
        viewModelScope.launch {
            settingsStore.update { cur ->
                cur.copy(pageCount = (cur.pageCount + 1).coerceAtMost(5))
            }
        }
    }

    fun exportBackup(context: Context, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = runCatching {
                val json = settingsStore.exportBackupJson()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                true
            }.getOrDefault(false)
            if (ok) {
                _notices.tryEmit(UiNotice.Info("Backup exported successfully."))
            } else {
                _notices.tryEmit(UiNotice.Error("Failed to export backup file."))
            }
        }
    }

    fun importBackup(context: Context, uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val raw = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (raw.isNullOrBlank()) {
                _notices.tryEmit(UiNotice.Error("Selected backup file is empty or unreadable."))
                return@launch
            }
            val result = settingsStore.importBackupJson(raw)
            if (result.isSuccess) {
                _notices.tryEmit(UiNotice.Info("Backup restored successfully."))
            } else {
                _notices.tryEmit(UiNotice.Error("Invalid backup file format."))
            }
        }
    }

    fun resetLayoutToDefaults() {
        viewModelScope.launch {
            settingsStore.resetLayoutToDefaults(installedApps.value)
            _notices.tryEmit(UiNotice.Info("Home layout reset to defaults."))
        }
    }

    private fun findFreeSlot(cur: LauncherSettings, preferredPage: Int): Triple<Int, Int, Int> {
        for (p in preferredPage until 5) {
            val occupied = cur.homeItems.filter { it.page == p }.map { it.row to it.col }.toSet()
            for (r in 0 until cur.gridRows) {
                for (c in 0 until cur.gridColumns) {
                    if ((r to c) !in occupied) {
                        return Triple(p, r, c)
                    }
                }
            }
        }
        return Triple(preferredPage, 0, 0)
    }
}
