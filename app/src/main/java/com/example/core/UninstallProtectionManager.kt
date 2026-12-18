package com.example.core

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent

object UninstallProtectionManager {

    fun adminComponent(context: Context): ComponentName =
        ComponentName(context.packageName, VeilDeviceAdminReceiver::class.java.name)

    fun isUninstallProtectionActive(context: Context): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return false
        return runCatching { dpm.isAdminActive(adminComponent(context)) }.getOrDefault(false)
    }

    fun createActivateAdminIntent(context: Context): Intent {
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent(context))
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Keeps Veil Launcher protected from being uninstalled while set as your Default Launcher with its app icon hidden."
            )
        }
    }

    fun deactivateUninstallProtection(context: Context): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return false
        return runCatching {
            val comp = adminComponent(context)
            if (dpm.isAdminActive(comp)) {
                dpm.removeActiveAdmin(comp)
            }
            !dpm.isAdminActive(comp)
        }.getOrDefault(false)
    }

    fun isSelfUninstallBlocked(context: Context, targetPackage: String): Boolean {
        if (targetPackage != context.packageName) return false
        if (isUninstallProtectionActive(context)) return true
        val isDefault = LauncherRoleManager.isDefaultLauncher(context)
        val isHidden = LauncherVisibilityManager.inspectState(context).isAppIconHidden
        return isDefault || isHidden
    }
}
