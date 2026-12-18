package com.example.core

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import com.example.AppIconActivity
import com.example.HomeActivity

data class LauncherComponentState(
    val appIconComponentSetting: Int,
    val homeComponentSetting: Int,
    val isAppIconHidden: Boolean,
    val isAppIconInDrawerQuery: Boolean,
    val isHomeActivityEnabled: Boolean,
    val isHomeInHomeQuery: Boolean,
    val isDefaultLauncher: Boolean,
    val isUninstallProtectionActive: Boolean = false
)

sealed interface ComponentToggleResult {
    data class Success(val state: LauncherComponentState) : ComponentToggleResult
    data class RequiresDefaultLauncher(val state: LauncherComponentState) : ComponentToggleResult
    data class VerificationFailed(val reason: String, val state: LauncherComponentState) : ComponentToggleResult
}

object LauncherVisibilityManager {

    fun appIconComponent(context: Context): ComponentName =
        ComponentName(context.packageName, AppIconActivity::class.java.name)

    fun homeComponent(context: Context): ComponentName =
        ComponentName(context.packageName, HomeActivity::class.java.name)

    fun inspectState(context: Context): LauncherComponentState {
        val pm = context.packageManager
        val iconComp = appIconComponent(context)
        val homeComp = homeComponent(context)

        val iconSetting = pm.getComponentEnabledSetting(iconComp)
        val homeSetting = pm.getComponentEnabledSetting(homeComp)

        val isIconDisabled = iconSetting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
            iconSetting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER ||
            iconSetting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED

        val isHomeDisabled = homeSetting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
            homeSetting == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER

        val launcherActivities = queryActivitiesForPackage(
            pm = pm,
            packageName = context.packageName,
            intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        )
        val homeActivities = queryActivitiesForPackage(
            pm = pm,
            packageName = context.packageName,
            intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        )

        val iconInQuery = launcherActivities.any { it.activityInfo.name == AppIconActivity::class.java.name }
        val homeInQuery = homeActivities.any { it.activityInfo.name == HomeActivity::class.java.name }

        return LauncherComponentState(
            appIconComponentSetting = iconSetting,
            homeComponentSetting = homeSetting,
            isAppIconHidden = isIconDisabled,
            isAppIconInDrawerQuery = iconInQuery,
            isHomeActivityEnabled = !isHomeDisabled,
            isHomeInHomeQuery = homeInQuery,
            isDefaultLauncher = LauncherRoleManager.isDefaultLauncher(context),
            isUninstallProtectionActive = UninstallProtectionManager.isUninstallProtectionActive(context)
        )
    }

    /**
     * Self-healing safeguard: ensures HomeActivity is never accidentally disabled.
     */
    fun ensureHomeActivityEnabled(context: Context) {
        val pm = context.packageManager
        val homeComp = homeComponent(context)
        val current = pm.getComponentEnabledSetting(homeComp)
        if (current == PackageManager.COMPONENT_ENABLED_STATE_DISABLED ||
            current == PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER
        ) {
            pm.setComponentEnabledSetting(
                homeComp,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
        }
    }

    /**
     * Disables ONLY AppIconActivity while verifying HomeActivity stays enabled and resolvable.
     * Never claims success unless PackageManager state and intent queries verify the change.
     */
    fun hideLauncherIcon(
        context: Context,
        requireDefaultLauncher: Boolean = true,
        defaultLauncherCheck: (Context) -> Boolean = LauncherRoleManager::isDefaultLauncher
    ): ComponentToggleResult {
        ensureHomeActivityEnabled(context)
        val initialState = inspectState(context).copy(
            isDefaultLauncher = defaultLauncherCheck(context)
        )

        if (requireDefaultLauncher && !initialState.isDefaultLauncher) {
            return ComponentToggleResult.RequiresDefaultLauncher(initialState)
        }

        val pm = context.packageManager
        val iconComp = appIconComponent(context)
        val homeComp = homeComponent(context)

        try {
            pm.setComponentEnabledSetting(
                iconComp,
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
            // Explicitly ensure HomeActivity remains enabled
            pm.setComponentEnabledSetting(
                homeComp,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
        } catch (t: Throwable) {
            return ComponentToggleResult.VerificationFailed(
                reason = t.message ?: "Failed to update component state",
                state = inspectState(context)
            )
        }

        val verified = inspectState(context)
        return when {
            !verified.isAppIconHidden -> ComponentToggleResult.VerificationFailed(
                reason = "PackageManager did not report AppIconActivity as disabled.",
                state = verified
            )
            verified.isAppIconInDrawerQuery -> ComponentToggleResult.VerificationFailed(
                reason = "AppIconActivity is still listed in LAUNCHER intent queries.",
                state = verified
            )
            !verified.isHomeActivityEnabled || !verified.isHomeInHomeQuery -> {
                // Roll back icon disable if HomeActivity was somehow affected
                showLauncherIcon(context)
                ComponentToggleResult.VerificationFailed(
                    reason = "HomeActivity verification failed; restored app icon for safety.",
                    state = inspectState(context)
                )
            }
            else -> ComponentToggleResult.Success(verified)
        }
    }

    /**
     * Re-enables AppIconActivity and verifies it is resolvable in LAUNCHER queries.
     */
    fun showLauncherIcon(context: Context): ComponentToggleResult {
        ensureHomeActivityEnabled(context)
        val pm = context.packageManager
        val iconComp = appIconComponent(context)

        try {
            pm.setComponentEnabledSetting(
                iconComp,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
        } catch (t: Throwable) {
            return ComponentToggleResult.VerificationFailed(
                reason = t.message ?: "Failed to re-enable AppIconActivity",
                state = inspectState(context)
            )
        }

        val verified = inspectState(context)
        return if (!verified.isAppIconHidden && verified.isAppIconInDrawerQuery && verified.isHomeActivityEnabled) {
            ComponentToggleResult.Success(verified)
        } else {
            ComponentToggleResult.VerificationFailed(
                reason = "AppIconActivity enabled state could not be verified.",
                state = verified
            )
        }
    }

    private fun queryActivitiesForPackage(
        pm: PackageManager,
        packageName: String,
        intent: Intent
    ): List<ResolveInfo> {
        intent.setPackage(packageName)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
    }
}
