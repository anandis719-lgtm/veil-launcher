package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.PinSecurityHelper
import com.example.model.AccentPalette
import com.example.model.AppRef
import com.example.model.BuiltInIconPack
import com.example.model.BuiltInWidgetType
import com.example.model.DrawerSortOption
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.launcherDataStore: DataStore<Preferences> by preferencesDataStore(name = "veil_launcher_prefs")

class VeilLauncherSettingsStore(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val settingsJsonKey = stringPreferencesKey("launcher_settings_json")
    private val hideIconPrefKey = booleanPreferencesKey("hide_launcher_icon_pref")

    private val _settings = MutableStateFlow(LauncherSettings())
    val settings: StateFlow<LauncherSettings> = _settings.asStateFlow()

    init {
        scope.launch {
            context.launcherDataStore.data
                .map { prefs ->
                    val raw = prefs[settingsJsonKey]
                    val parsed = if (!raw.isNullOrBlank()) {
                        fromJson(raw).getOrElse { LauncherSettings() }
                    } else {
                        LauncherSettings()
                    }
                    val hideFlag = prefs[hideIconPrefKey] ?: parsed.isLauncherIconHiddenPref
                    parsed.copy(isLauncherIconHiddenPref = hideFlag)
                }
                .collect { loaded ->
                    _settings.value = loaded
                }
        }
    }

    suspend fun reloadImmediate(): LauncherSettings {
        val prefs = context.launcherDataStore.data.first()
        val raw = prefs[settingsJsonKey]
        val parsed = if (!raw.isNullOrBlank()) {
            fromJson(raw).getOrElse { LauncherSettings() }
        } else {
            LauncherSettings()
        }
        val hideFlag = prefs[hideIconPrefKey] ?: parsed.isLauncherIconHiddenPref
        val merged = parsed.copy(isLauncherIconHiddenPref = hideFlag)
        _settings.value = merged
        return merged
    }

    suspend fun update(transform: (LauncherSettings) -> LauncherSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        val serialized = toJson(updated, includeSecurity = true)
        context.launcherDataStore.edit { prefs ->
            prefs[settingsJsonKey] = serialized
            prefs[hideIconPrefKey] = updated.isLauncherIconHiddenPref
        }
    }

    suspend fun setLauncherIconHiddenPref(hidden: Boolean) {
        update { it.copy(isLauncherIconHiddenPref = hidden) }
    }

    suspend fun setPin(pin: String, hint: String) {
        val (salt, hash) = PinSecurityHelper.hashPin(pin)
        update {
            it.copy(
                secretPinEnabled = true,
                secretPinSalt = salt,
                secretPinHash = hash,
                secretPinHint = hint.trim()
            )
        }
    }

    suspend fun disablePin() {
        update {
            it.copy(
                secretPinEnabled = false,
                secretPinSalt = "",
                secretPinHash = "",
                secretPinHint = ""
            )
        }
    }

    suspend fun seedInitialLayoutIfNeeded(installedApps: List<InstalledAppInfo>) {
        if (installedApps.isEmpty()) return
        val current = _settings.value
        if (current.hasSeededDefaults) return

        val nonSelfApps = installedApps.filter { it.packageName != context.packageName }
        val candidates = if (nonSelfApps.isNotEmpty()) nonSelfApps else installedApps

        val dockList = candidates.take(current.dockSize.coerceIn(1, 5)).map { it.toAppRef() }
        val remaining = candidates.drop(dockList.size)

        val items = mutableListOf<HomeItem>()
        // Built-in Clock & Date Smart Widget at top of Page 0
        items += HomeItem.WidgetItem(
            id = "widget_clock_default",
            appWidgetId = -1,
            providerPackage = context.packageName,
            providerClass = "builtin",
            label = BuiltInWidgetType.CLOCK_DATE.label,
            builtInType = BuiltInWidgetType.CLOCK_DATE,
            page = 0,
            row = 0,
            col = 0,
            colSpan = current.gridColumns,
            rowSpan = 1
        )

        // Seed up to 8 shortcut icons below the clock widget on row 2..3
        var row = 2
        var col = 0
        remaining.take(8).forEach { app ->
            if (row < current.gridRows) {
                items += HomeItem.AppShortcut(
                    id = UUID.randomUUID().toString(),
                    appRef = app.toAppRef(),
                    page = 0,
                    row = row,
                    col = col
                )
                col++
                if (col >= current.gridColumns) {
                    col = 0
                    row++
                }
            }
        }

        // Seed a helpful Productivity/Tools folder on Page 1 if enough apps exist
        val page1Apps = remaining.drop(8).take(4).map { it.toAppRef() }
        if (page1Apps.size >= 2) {
            items += HomeItem.FolderItem(
                id = UUID.randomUUID().toString(),
                name = "Essentials",
                apps = page1Apps,
                page = 1,
                row = 0,
                col = 0
            )
        }

        update {
            if (it.hasSeededDefaults) it
            else it.copy(
                dockApps = dockList,
                homeItems = items,
                hasSeededDefaults = true
            )
        }
    }

    suspend fun recordAppLaunch(appKey: String) {
        update { current ->
            val count = (current.appLaunchCounts[appKey] ?: 0) + 1
            current.copy(appLaunchCounts = current.appLaunchCounts + (appKey to count))
        }
    }

    fun exportBackupJson(): String = toJson(_settings.value, includeSecurity = false)

    suspend fun importBackupJson(rawJson: String): Result<LauncherSettings> {
        return fromJson(rawJson).mapCatching { imported ->
            val current = _settings.value
            // Strip bound Android AppWidgetIds from external devices because OS widget IDs are host-local,
            // while preserving built-in launcher widgets, layout, folders, dock, hidden apps, and theme.
            val sanitizedItems = imported.homeItems.filter { item ->
                item !is HomeItem.WidgetItem || item.builtInType != null
            }
            val merged = imported.copy(
                isLauncherIconHiddenPref = current.isLauncherIconHiddenPref,
                secretPinEnabled = current.secretPinEnabled,
                secretPinSalt = current.secretPinSalt,
                secretPinHash = current.secretPinHash,
                secretPinHint = current.secretPinHint,
                homeItems = sanitizedItems,
                hasSeededDefaults = true
            )
            update { merged }
            merged
        }
    }

    suspend fun resetLayoutToDefaults(installedApps: List<InstalledAppInfo>) {
        update {
            it.copy(
                dockApps = emptyList(),
                homeItems = emptyList(),
                hasSeededDefaults = false
            )
        }
        seedInitialLayoutIfNeeded(installedApps)
    }

    companion object {
        fun toJson(settings: LauncherSettings, includeSecurity: Boolean): String {
            val root = JSONObject().apply {
                put("version", 1)
                put("themeMigrationOnePlus", true)
                put("isLauncherIconHiddenPref", settings.isLauncherIconHiddenPref)
                put("autoHideWhenDefault", settings.autoHideWhenDefault)
                if (includeSecurity) {
                    put("secretPinEnabled", settings.secretPinEnabled)
                    put("secretPinSalt", settings.secretPinSalt)
                    put("secretPinHash", settings.secretPinHash)
                    put("secretPinHint", settings.secretPinHint)
                }
                put("secretGesture", settings.secretGesture.name)
                put("secretSearchCode", settings.secretSearchCode)
                put("launcherStyle", settings.launcherStyle.name)
                put("themeMode", settings.themeMode.name)
                put("accentPalette", settings.accentPalette.name)
                put("fontChoice", settings.fontChoice.name)
                put("iconSizeDp", settings.iconSizeDp)
                put("iconShape", settings.iconShape.name)
                put("selectedIconPackId", settings.selectedIconPackId)
                put("gridColumns", settings.gridColumns)
                put("gridRows", settings.gridRows)
                put("gridSpacing", settings.gridSpacing.name)
                put("dockSize", settings.dockSize)
                put("showSearchBar", settings.showSearchBar)
                put("showIconLabels", settings.showIconLabels)
                put("showDrawerCategories", settings.showDrawerCategories)
                put("showSuggestedAppsInDrawer", settings.showSuggestedAppsInDrawer)
                put("drawerSort", settings.drawerSort.name)
                put("wallpaper", settings.wallpaper.name)
                put("customWallpaperPath", settings.customWallpaperPath ?: JSONObject.NULL)
                put("wallpaperDimAlpha", settings.wallpaperDimAlpha.toDouble())
                put("pageCount", settings.pageCount)
                put("hasSeededDefaults", settings.hasSeededDefaults)

                put("hiddenPackages", JSONArray(settings.hiddenPackages.toList()))

                val labelsObj = JSONObject()
                settings.customAppLabels.forEach { (k, v) -> labelsObj.put(k, v) }
                put("customAppLabels", labelsObj)

                val countsObj = JSONObject()
                settings.appLaunchCounts.forEach { (k, v) -> countsObj.put(k, v) }
                put("appLaunchCounts", countsObj)

                val dockArr = JSONArray()
                settings.dockApps.forEach { dockArr.put(appRefToJson(it)) }
                put("dockApps", dockArr)

                val itemsArr = JSONArray()
                settings.homeItems.forEach { item ->
                    itemsArr.put(homeItemToJson(item))
                }
                put("homeItems", itemsArr)
            }
            return root.toString(2)
        }

        fun fromJson(raw: String): Result<LauncherSettings> = runCatching {
            val root = JSONObject(raw)
            val hiddenSet = mutableSetOf<String>()
            root.optJSONArray("hiddenPackages")?.let { arr ->
                for (i in 0 until arr.length()) {
                    hiddenSet += arr.getString(i)
                }
            }

            val customLabels = mutableMapOf<String, String>()
            root.optJSONObject("customAppLabels")?.let { obj ->
                obj.keys().forEach { k -> customLabels[k] = obj.getString(k) }
            }

            val launchCounts = mutableMapOf<String, Int>()
            root.optJSONObject("appLaunchCounts")?.let { obj ->
                obj.keys().forEach { k -> launchCounts[k] = obj.optInt(k, 0) }
            }

            val dockList = mutableListOf<AppRef>()
            root.optJSONArray("dockApps")?.let { arr ->
                for (i in 0 until arr.length()) {
                    dockList += appRefFromJson(arr.getJSONObject(i))
                }
            }

            val itemsList = mutableListOf<HomeItem>()
            root.optJSONArray("homeItems")?.let { arr ->
                for (i in 0 until arr.length()) {
                    homeItemFromJson(arr.getJSONObject(i))?.let { itemsList += it }
                }
            }

            // One-time theme migration: existing installs adopt the OnePlus default once.
            // Any later user theme change is persisted with themeMigrationOnePlus=true.
            val themeMigrated = root.optBoolean("themeMigrationOnePlus", false)
            LauncherSettings(
                isLauncherIconHiddenPref = root.optBoolean("isLauncherIconHiddenPref", false),
                autoHideWhenDefault = root.optBoolean("autoHideWhenDefault", true),
                secretPinEnabled = root.optBoolean("secretPinEnabled", false),
                secretPinSalt = root.optString("secretPinSalt", ""),
                secretPinHash = root.optString("secretPinHash", ""),
                secretPinHint = root.optString("secretPinHint", ""),
                secretGesture = enumOrDefault(root.optString("secretGesture"), SecretGestureOption.DOUBLE_TAP_HOME),
                secretSearchCode = root.optString("secretSearchCode", "*#8345#").ifBlank { "*#8345#" },
                launcherStyle = if (themeMigrated) enumOrDefault(root.optString("launcherStyle"), LauncherStylePreset.ONEPLUS) else LauncherStylePreset.ONEPLUS,
                themeMode = if (themeMigrated) enumOrDefault(root.optString("themeMode"), ThemeMode.DARK) else ThemeMode.DARK,
                accentPalette = if (themeMigrated) enumOrDefault(root.optString("accentPalette"), AccentPalette.ONEPLUS_RED) else AccentPalette.ONEPLUS_RED,
                fontChoice = if (themeMigrated) enumOrDefault(root.optString("fontChoice"), FontChoice.OUTFIT) else FontChoice.OUTFIT,
                iconSizeDp = root.optInt("iconSizeDp", 56).coerceIn(40, 72),
                iconShape = if (themeMigrated) enumOrDefault(root.optString("iconShape"), IconShapeOption.SQUIRCLE) else IconShapeOption.SQUIRCLE,
                selectedIconPackId = root.optString("selectedIconPackId", BuiltInIconPack.SYSTEM.id)
                    .ifBlank { BuiltInIconPack.SYSTEM.id },
                gridColumns = root.optInt("gridColumns", 4).coerceIn(4, 6),
                gridRows = root.optInt("gridRows", 5).coerceIn(4, 7),
                gridSpacing = enumOrDefault(root.optString("gridSpacing"), GridSpacingOption.BALANCED),
                dockSize = root.optInt("dockSize", 4).coerceIn(3, 5),
                showSearchBar = root.optBoolean("showSearchBar", true),
                showIconLabels = root.optBoolean("showIconLabels", true),
                showDrawerCategories = root.optBoolean("showDrawerCategories", true),
                showSuggestedAppsInDrawer = root.optBoolean("showSuggestedAppsInDrawer", true),
                drawerSort = enumOrDefault(root.optString("drawerSort"), DrawerSortOption.NAME_ASC),
                wallpaper = enumOrDefault(root.optString("wallpaper"), WallpaperOption.AURORA),
                customWallpaperPath = root.optString("customWallpaperPath", "").takeIf { it.isNotBlank() && it != "null" },
                wallpaperDimAlpha = root.optDouble("wallpaperDimAlpha", 0.22).toFloat().coerceIn(0f, 0.8f),
                hiddenPackages = hiddenSet,
                customAppLabels = customLabels,
                appLaunchCounts = launchCounts,
                dockApps = dockList,
                homeItems = itemsList,
                pageCount = root.optInt("pageCount", 2).coerceIn(1, 5),
                hasSeededDefaults = root.optBoolean("hasSeededDefaults", false)
            )
        }

        private fun appRefToJson(ref: AppRef): JSONObject = JSONObject().apply {
            put("packageName", ref.packageName)
            put("activityName", ref.activityName)
            put("customLabel", ref.customLabel ?: JSONObject.NULL)
        }

        private fun appRefFromJson(obj: JSONObject): AppRef = AppRef(
            packageName = obj.getString("packageName"),
            activityName = obj.getString("activityName"),
            customLabel = obj.optString("customLabel", "").takeIf { it.isNotBlank() && it != "null" }
        )

        private fun homeItemToJson(item: HomeItem): JSONObject = JSONObject().apply {
            put("id", item.id)
            put("page", item.page)
            put("row", item.row)
            put("col", item.col)
            when (item) {
                is HomeItem.AppShortcut -> {
                    put("type", "app")
                    put("appRef", appRefToJson(item.appRef))
                }
                is HomeItem.FolderItem -> {
                    put("type", "folder")
                    put("name", item.name)
                    val arr = JSONArray()
                    item.apps.forEach { arr.put(appRefToJson(it)) }
                    put("apps", arr)
                }
                is HomeItem.WidgetItem -> {
                    put("type", "widget")
                    put("appWidgetId", item.appWidgetId)
                    put("providerPackage", item.providerPackage)
                    put("providerClass", item.providerClass)
                    put("label", item.label)
                    put("builtInType", item.builtInType?.name ?: JSONObject.NULL)
                    put("colSpan", item.colSpan)
                    put("rowSpan", item.rowSpan)
                }
            }
        }

        private fun homeItemFromJson(obj: JSONObject): HomeItem? {
            val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
            val page = obj.optInt("page", 0)
            val row = obj.optInt("row", 0)
            val col = obj.optInt("col", 0)
            return when (obj.optString("type")) {
                "app" -> {
                    val refObj = obj.optJSONObject("appRef") ?: return null
                    HomeItem.AppShortcut(id, appRefFromJson(refObj), page, row, col)
                }
                "folder" -> {
                    val name = obj.optString("name", "Folder")
                    val appsArr = obj.optJSONArray("apps") ?: JSONArray()
                    val apps = buildList {
                        for (i in 0 until appsArr.length()) {
                            add(appRefFromJson(appsArr.getJSONObject(i)))
                        }
                    }
                    HomeItem.FolderItem(id, name, apps, page, row, col)
                }
                "widget" -> {
                    val builtInStr = obj.optString("builtInType", "")
                    val builtIn = BuiltInWidgetType.entries.firstOrNull { it.name == builtInStr }
                    HomeItem.WidgetItem(
                        id = id,
                        appWidgetId = obj.optInt("appWidgetId", -1),
                        providerPackage = obj.optString("providerPackage", ""),
                        providerClass = obj.optString("providerClass", ""),
                        label = obj.optString("label", "Widget"),
                        builtInType = builtIn,
                        page = page,
                        row = row,
                        col = col,
                        colSpan = obj.optInt("colSpan", 4),
                        rowSpan = obj.optInt("rowSpan", 1)
                    )
                }
                else -> null
            }
        }

        private inline fun <reified T : Enum<T>> enumOrDefault(raw: String?, default: T): T {
            if (raw.isNullOrBlank()) return default
            return enumValues<T>().firstOrNull { it.name == raw } ?: default
        }
    }
}
