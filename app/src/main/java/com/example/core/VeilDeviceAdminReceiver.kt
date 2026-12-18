package com.example.core

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

/**
 * Minimal DeviceAdminReceiver used exclusively to prevent accidental or unauthorized
 * uninstallation of Veil Launcher while it is set as Default Launcher with its icon hidden.
 */
class VeilDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return "Veil Launcher Uninstall Password Protection is active. Enter your password in Veil Settings > Uninstall Protection to unlock App Info & uninstall safely."
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
    }
}
