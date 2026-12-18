package com.example.data

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.provider.Settings
import android.util.LruCache
import com.example.model.AppCategory
import com.example.model.InstalledAppInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class InstalledAppsRepository(
    private val context: Context,
    private val iconPackManager: IconPackManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pm: PackageManager = context.packageManager
    private val launcherApps: LauncherApps? =
        context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps

    private val _apps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val apps: StateFlow<List<InstalledAppInfo>> = _apps.asStateFlow()

    private val iconCache = LruCache<String, Bitmap>(160)

    private val launcherCallback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) {
            refreshApps()
        }

        override fun onPackageAdded(packageName: String, user: UserHandle) {
            refreshApps()
        }

        override fun onPackageChanged(packageName: String, user: UserHandle) {
            iconCache.evictAll()
            refreshApps()
        }

        override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            refreshApps()
        }

        override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) {
            refreshApps()
        }
    }

    private val packageReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            iconCache.evictAll()
            refreshApps()
        }
    }

    init {
        runCatching {
            launcherApps?.registerCallback(launcherCallback)
        }
        runCatching {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addDataScheme("package")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(packageReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(packageReceiver, filter)
            }
        }
        refreshApps()
    }

    fun refreshApps() {
        scope.launch {
            val loaded = queryInstalledLaunchableApps()
            _apps.value = loaded
        }
    }

    fun refreshAppsSync(): List<InstalledAppInfo> {
        val loaded = queryInstalledLaunchableApps()
        _apps.value = loaded
        return loaded
    }

    private fun queryInstalledLaunchableApps(): List<InstalledAppInfo> {
        val results = mutableListOf<InstalledAppInfo>()
        val seenKeys = mutableSetOf<String>()

        // Prefer LauncherApps when available; fallback to PackageManager queryIntentActivities
        val activityList = runCatching {
            launcherApps?.getActivityList(null, Process.myUserHandle())
        }.getOrNull()

        if (!activityList.isNullOrEmpty()) {
            for (info in activityList) {
                val component = info.componentName
                val key = "${component.packageName}/${component.className}"
                if (seenKeys.add(key)) {
                    val appInfo = info.applicationInfo
                    val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    results += InstalledAppInfo(
                        label = info.label?.toString()?.ifBlank { component.packageName } ?: component.packageName,
                        packageName = component.packageName,
                        activityName = component.className,
                        category = resolveCategory(appInfo, info.label?.toString().orEmpty(), isSys),
                        firstInstallTime = info.firstInstallTime,
                        isSystemApp = isSys
                    )
                }
            }
        } else {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, 0)
            }
            for (ri in resolved) {
                val pkg = ri.activityInfo.packageName
                val cls = ri.activityInfo.name
                val key = "$pkg/$cls"
                if (seenKeys.add(key)) {
                    val appInfo = ri.activityInfo.applicationInfo
                    val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    val label = ri.loadLabel(pm).toString().ifBlank { pkg }
                    val installTime = runCatching {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L)).firstInstallTime
                        } else {
                            @Suppress("DEPRECATION")
                            pm.getPackageInfo(pkg, 0).firstInstallTime
                        }
                    }.getOrDefault(0L)
                    results += InstalledAppInfo(
                        label = label,
                        packageName = pkg,
                        activityName = cls,
                        category = resolveCategory(appInfo, label, isSys),
                        firstInstallTime = installTime,
                        isSystemApp = isSys
                    )
                }
            }
        }

        return results.sortedBy { it.label.lowercase() }
    }

    fun getAppIconBitmap(
        packageName: String,
        activityName: String,
        iconPackId: String
    ): Bitmap? {
        val cacheKey = "$iconPackId|$packageName/$activityName"
        iconCache.get(cacheKey)?.let { return it }

        val drawable: Drawable? =
            iconPackManager.loadIconFromPack(iconPackId, packageName, activityName)
                ?: runCatching {
                    pm.getActivityIcon(ComponentName(packageName, activityName))
                }.getOrNull()
                ?: runCatching {
                    pm.getApplicationIcon(packageName)
                }.getOrNull()

        val bitmap = drawable?.toBitmapSafe() ?: return null
        iconCache.put(cacheKey, bitmap)
        return bitmap
    }

    fun launchApp(packageName: String, activityName: String): Boolean {
        val component = ComponentName(packageName, activityName)
        val launchedViaLauncherApps = runCatching {
            launcherApps?.startMainActivity(component, Process.myUserHandle(), null, null)
            true
        }.getOrDefault(false)
        if (launchedViaLauncherApps) return true

        val intent = pm.getLaunchIntentForPackage(packageName)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } ?: Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
            setComponent(component)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openAppInfo(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun requestUninstall(packageName: String): Boolean {
        if (com.example.core.UninstallProtectionManager.isSelfUninstallBlocked(context, packageName)) {
            return false
        }
        val intent = Intent(Intent.ACTION_DELETE).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun resolveCategory(
        appInfo: ApplicationInfo,
        label: String,
        isSystemApp: Boolean
    ): AppCategory {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            when (appInfo.category) {
                ApplicationInfo.CATEGORY_GAME -> return AppCategory.GAMES
                ApplicationInfo.CATEGORY_AUDIO,
                ApplicationInfo.CATEGORY_VIDEO,
                ApplicationInfo.CATEGORY_IMAGE -> return AppCategory.MEDIA
                ApplicationInfo.CATEGORY_SOCIAL,
                ApplicationInfo.CATEGORY_NEWS -> return AppCategory.COMMUNICATION
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> return AppCategory.PRODUCTIVITY
                ApplicationInfo.CATEGORY_MAPS,
                ApplicationInfo.CATEGORY_ACCESSIBILITY -> return AppCategory.TOOLS
            }
        }
        val lowerPkg = appInfo.packageName.lowercase()
        val lowerLabel = label.lowercase()
        return when {
            lowerPkg.contains("dialer") || lowerPkg.contains("messaging") ||
                lowerPkg.contains("mms") || lowerPkg.contains("whatsapp") ||
                lowerPkg.contains("telegram") || lowerPkg.contains("mail") ||
                lowerLabel.contains("chat") || lowerLabel.contains("phone") -> AppCategory.COMMUNICATION
            lowerPkg.contains("camera") || lowerPkg.contains("gallery") ||
                lowerPkg.contains("photos") || lowerPkg.contains("music") ||
                lowerPkg.contains("youtube") || lowerPkg.contains("spotify") ||
                lowerPkg.contains("video") -> AppCategory.MEDIA
            lowerPkg.contains("docs") || lowerPkg.contains("calendar") ||
                lowerPkg.contains("notes") || lowerPkg.contains("keep") ||
                lowerPkg.contains("drive") || lowerPkg.contains("office") -> AppCategory.PRODUCTIVITY
            lowerPkg.contains("game") || lowerLabel.contains("game") -> AppCategory.GAMES
            isSystemApp || lowerPkg.contains("settings") || lowerPkg.contains("android.") -> AppCategory.SYSTEM
            else -> AppCategory.TOOLS
        }
    }

    private fun Drawable.toBitmapSafe(): Bitmap {
        if (this is BitmapDrawable && bitmap != null && !bitmap.isRecycled) {
            return bitmap
        }
        val width = intrinsicWidth.coerceIn(48, 192)
        val height = intrinsicHeight.coerceIn(48, 192)
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        setBounds(0, 0, canvas.width, canvas.height)
        draw(canvas)
        return bmp
    }
}
