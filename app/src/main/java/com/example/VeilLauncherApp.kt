package com.example

import android.app.Application
import com.example.core.LauncherVisibilityManager
import com.example.data.IconPackManager
import com.example.data.InstalledAppsRepository
import com.example.data.VeilLauncherSettingsStore

class VeilLauncherApp : Application() {

    lateinit var settingsStore: VeilLauncherSettingsStore
        private set

    lateinit var iconPackManager: IconPackManager
        private set

    lateinit var appsRepository: InstalledAppsRepository
        private set

    override fun onCreate() {
        super.onCreate()
        // Self-healing guarantee: HomeActivity must never remain disabled across app/device restarts.
        LauncherVisibilityManager.ensureHomeActivityEnabled(this)
        com.example.ads.StartIoAdManager.initialize(this)

        settingsStore = VeilLauncherSettingsStore(this)
        iconPackManager = IconPackManager(this)
        appsRepository = InstalledAppsRepository(this, iconPackManager)
    }
}
