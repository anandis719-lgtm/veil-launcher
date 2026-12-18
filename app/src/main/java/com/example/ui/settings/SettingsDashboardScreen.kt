package com.example.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ads.AdConfig
import com.example.ads.AdsManager
import com.example.ads.WebAdSlot
import com.example.core.LauncherComponentState
import com.example.model.AccentPalette
import com.example.model.DrawerSortOption
import com.example.model.ExternalIconPackInfo
import com.example.model.FontChoice
import com.example.model.GridSpacingOption
import com.example.model.IconShapeOption
import com.example.model.InstalledAppInfo
import com.example.model.LauncherSettings
import com.example.model.LauncherStylePreset
import com.example.model.SecretGestureOption
import com.example.model.ThemeMode
import com.example.model.WallpaperOption
import com.example.ui.UiNotice
import com.example.ui.components.CreateSecretPinDialog
import com.example.ui.components.SecretPinVerifyDialog
import com.example.ui.theme.VerifiedGreen
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.flow.SharedFlow

@Composable
fun SettingsDashboardScreen(
    settings: LauncherSettings,
    componentState: LauncherComponentState,
    installedApps: List<InstalledAppInfo>,
    externalPacks: List<ExternalIconPackInfo>,
    notices: SharedFlow<UiNotice>,
    showBackArrow: Boolean,
    onBack: () -> Unit,
    onOpenHomeScreen: () -> Unit,
    onRequestDefaultLauncher: () -> Unit,
    onSelectLauncherStyle: (LauncherStylePreset) -> Unit,
    onAutoHideWhenDefaultChange: (Boolean) -> Unit,
    onHideLauncherIcon: () -> Unit,
    onShowLauncherIcon: () -> Unit,
    onRequestUninstallProtection: () -> Unit,
    onDisableUninstallProtection: () -> Unit,
    onSavePin: (pin: String, hint: String) -> Unit,
    onRemovePin: () -> Unit,
    onVerifyPin: (String) -> Boolean,
    onUnlockAndOpenAppInfo: () -> Unit,
    onSecretGestureChange: (SecretGestureOption) -> Unit,
    onSecretSearchCodeChange: (String) -> Unit,
    onSelectWallpaper: (WallpaperOption) -> Unit,
    onPickCustomPhoto: () -> Unit,
    onWallpaperDimChange: (Float) -> Unit,
    onGridDimensionsChange: (Int, Int) -> Unit,
    onGridSpacingChange: (GridSpacingOption) -> Unit,
    onDockSizeChange: (Int) -> Unit,
    onShowSearchBarChange: (Boolean) -> Unit,
    onShowIconLabelsChange: (Boolean) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentChange: (AccentPalette) -> Unit,
    onFontChange: (FontChoice) -> Unit,
    onIconSizeChange: (Int) -> Unit,
    onIconShapeChange: (IconShapeOption) -> Unit,
    onIconPackChange: (String) -> Unit,
    onDrawerSortChange: (DrawerSortOption) -> Unit,
    onShowCategoriesChange: (Boolean) -> Unit,
    onUnhideApp: (String) -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onResetLayout: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val adsState by AdsManager.state.collectAsStateWithLifecycle()
    var showRequiresDefaultDialog by remember { mutableStateOf(false) }
    var showUninstallProtectionPrompt by remember { mutableStateOf(false) }
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var pinDialogForUninstallSetup by remember { mutableStateOf(false) }
    var pendingProtectedAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var draftSearchCode by remember(settings.secretSearchCode) { mutableStateOf(settings.secretSearchCode) }
    val runWithPinIfEnabled: (() -> Unit) -> Unit = { action ->
        if (settings.secretPinEnabled) {
            pendingProtectedAction = action
        } else {
            action()
        }
    }

    LaunchedEffect(notices) {
        notices.collect { notice ->
            when (notice) {
                is UiNotice.Info -> snackbarHostState.showSnackbar(notice.message)
                is UiNotice.Error -> snackbarHostState.showSnackbar(notice.message)
                UiNotice.RequiresDefaultForHide -> showRequiresDefaultDialog = true
                UiNotice.PromptUninstallProtection -> showUninstallProtectionPrompt = true
            }
        }
    }

    if (showUninstallProtectionPrompt) {
        AlertDialog(
            onDismissRequest = { showUninstallProtectionPrompt = false },
            title = { Text("Enable Uninstall Protection?") },
            text = {
                Text(
                    "Veil Launcher is now your Default Launcher with its icon hidden. " +
                        "Activate Android Device Admin Uninstall Protection so Veil cannot be uninstalled from system settings."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUninstallProtectionPrompt = false
                        onRequestUninstallProtection()
                    },
                    modifier = Modifier.testTag("confirm_activate_uninstall_protection")
                ) {
                    Text("Activate Protection")
                }
            },
            dismissButton = {
                TextButton(onClick = { showUninstallProtectionPrompt = false }) {
                    Text("Not Now")
                }
            }
        )
    }

    if (showRequiresDefaultDialog) {
        AlertDialog(
            onDismissRequest = { showRequiresDefaultDialog = false },
            title = { Text("Set Default Launcher First") },
            text = {
                Text(
                    "To prevent locking you out of Veil Launcher, please set Veil as your Default " +
                        "Home Launcher before hiding the app drawer icon. Once active, pressing the " +
                        "Home button opens Veil directly and your secret gesture opens Settings."
                )
            },
            confirmButton = {
                Button(onClick = {
                    showRequiresDefaultDialog = false
                    onRequestDefaultLauncher()
                }) {
                    Text("Set as Default Launcher")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRequiresDefaultDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showPinSetupDialog) {
        CreateSecretPinDialog(
            initialHint = settings.secretPinHint,
            title = if (pinDialogForUninstallSetup) "Set Uninstall & App Info Password" else "Configure Secret PIN",
            subtitle = if (pinDialogForUninstallSetup) {
                "Require this PIN before opening App Info, disabling Uninstall Protection, or uninstalling apps."
            } else {
                "Set a 4–8 digit PIN to protect Settings, App Info, and Uninstall actions."
            },
            onSavePin = { pin, hint ->
                pinDialogForUninstallSetup = false
                onSavePin(pin, hint)
            },
            onDismiss = {
                pinDialogForUninstallSetup = false
                showPinSetupDialog = false
            }
        )
    }

    pendingProtectedAction?.let { protectedAction ->
        SecretPinVerifyDialog(
            title = "Password Required",
            subtitle = "Enter your PIN to unlock App Info & Uninstall",
            allowRecovery = false,
            pinHint = settings.secretPinHint,
            onVerify = onVerifyPin,
            onUnlocked = {
                pendingProtectedAction = null
                protectedAction()
            },
            onEmergencyResetPin = {},
            onDismiss = { pendingProtectedAction = null }
        )
    }

    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            title = { Text("Reset Home Layout?") },
            text = { Text("This restores the default Home screen grid, dock, and built-in clock widget.") },
            confirmButton = {
                Button(onClick = {
                    showResetConfirmDialog = false
                    onResetLayout()
                }) { Text("Reset") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) { Text("Cancel") }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 12.dp,
                top = 12.dp,
                bottom = 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
        ) {
            // Header
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        if (showBackArrow) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("settings_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                            }
                        }
                        Column {
                            Text(
                                text = "Veil Launcher",
                                style = MaterialTheme.typography.headlineMedium
                            )
                            Text(
                                text = "Control Center & Stealth Access",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = onOpenHomeScreen,
                        modifier = Modifier.testTag("open_home_screen_button")
                    ) {
                        Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Home")
                    }
                }
            }

            // 0. Phone UI Style Preset (Stock Phone vs Modern Glass)
            item {
                SettingsSectionCard(
                    title = "Launcher UI Style",
                    subtitle = "OnePlus Oxygen default, Stock Phone feel, or Modern Glass look",
                    icon = Icons.Rounded.Palette
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LauncherStylePreset.entries.forEach { preset ->
                            val selected = settings.launcherStyle == preset
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f),
                                        shape = MaterialTheme.shapes.medium
                                    )
                                    .clickable { onSelectLauncherStyle(preset) }
                                    .testTag("launcher_style_${preset.name}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.outline
                                            )
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = preset.label,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = preset.description,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 1. Default Launcher Status Card
            item {
                SettingsSectionCard(
                    title = "Default Launcher Status",
                    subtitle = "Required before hiding the app drawer icon",
                    icon = Icons.Rounded.Home
                ) {
                    val isDefault = componentState.isDefaultLauncher
                    val statusColor = if (isDefault) VerifiedGreen else WarningAmber
                    Surface(
                        color = statusColor.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(
                                imageVector = if (isDefault) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = statusColor
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (isDefault) "Default Launcher Active" else "Not Set as Default Launcher",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = statusColor
                                )
                                Text(
                                    text = if (isDefault) {
                                        "Pressing the Android Home button opens Veil HomeActivity."
                                    } else {
                                        "Optional: set Veil as your Home app via Android ROLE_HOME."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = onRequestDefaultLauncher,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("set_default_launcher_button")
                    ) {
                        Text(if (isDefault) "Manage Default Home Role" else "Set as Default Launcher")
                    }
                }
            }

            // 2. Hide Launcher App Icon Card (Verified PackageManager State)
            item {
                SettingsSectionCard(
                    title = "Hide Launcher App Icon",
                    subtitle = "Disables AppIconActivity while keeping HomeActivity active",
                    icon = if (componentState.isAppIconHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility
                ) {
                    val iconHiddenVerified = componentState.isAppIconHidden && !componentState.isAppIconInDrawerQuery
                    val homeSafe = componentState.isHomeActivityEnabled && componentState.isHomeInHomeQuery

                    // Verified OS Component Readout
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            VerificationRow(
                                label = "App Drawer Icon (AppIconActivity)",
                                value = if (iconHiddenVerified) "HIDDEN (Verified Disabled)" else "VISIBLE (Enabled)",
                                ok = true
                            )
                            VerificationRow(
                                label = "Home Launcher (HomeActivity)",
                                value = if (homeSafe) "ACTIVE (Always Enabled)" else "ATTENTION",
                                ok = homeSafe
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    SettingSwitchRow(
                        title = "Auto-Hide When Default",
                        subtitle = "Automatically hide the app drawer icon as soon as Veil is set as Default Launcher",
                        checked = settings.autoHideWhenDefault,
                        onCheckedChange = onAutoHideWhenDefaultChange,
                        testTag = "auto_hide_when_default_toggle"
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text("Hide My Launcher Icon", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (iconHiddenVerified) {
                                    "Icon removed from app drawer. Home button still opens Veil."
                                } else {
                                    "Hide Veil's icon from the app drawer after setting as Default."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = iconHiddenVerified,
                            onCheckedChange = { shouldHide ->
                                if (shouldHide) onHideLauncherIcon() else runWithPinIfEnabled(onShowLauncherIcon)
                            },
                            modifier = Modifier.testTag("hide_icon_toggle")
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (iconHiddenVerified) {
                        Button(
                            onClick = { runWithPinIfEnabled(onShowLauncherIcon) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VerifiedGreen,
                                contentColor = Color(0xFF052E16)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("show_icon_button")
                        ) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Show My Launcher Icon")
                        }
                    } else {
                        OutlinedButton(
                            onClick = onHideLauncherIcon,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hide_icon_button")
                        ) {
                            Icon(Icons.Rounded.VisibilityOff, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Hide My Launcher Icon")
                        }
                    }
                }
            }

            // 2b. Uninstall Protection Card (OS Device Admin + Self-Uninstall Guard)
            item {
                val osProtected = componentState.isUninstallProtectionActive
                val guardActive = componentState.isDefaultLauncher || componentState.isAppIconHidden || osProtected
                SettingsSectionCard(
                    title = "Uninstall Protection",
                    subtitle = "Prevent Veil Launcher from being uninstalled while default & hidden",
                    icon = Icons.Rounded.Security
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            VerificationRow(
                                label = "OS Uninstall Block (Device Admin)",
                                value = if (osProtected) "ACTIVE (Uninstall Blocked)" else "INACTIVE",
                                ok = osProtected
                            )
                            VerificationRow(
                                label = "In-Launcher Self-Uninstall Guard",
                                value = if (guardActive) "ACTIVE" else "STANDBY",
                                ok = guardActive
                            )
                            VerificationRow(
                                label = "App Info & Uninstall Password",
                                value = if (settings.secretPinEnabled) "PIN PROTECTED" else "NOT SET",
                                ok = settings.secretPinEnabled
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (osProtected) {
                            "System Settings App Info Uninstall is locked by Device Admin. Enter your password below to unlock Uninstall or open App Info."
                        } else {
                            "Activate Android Device Admin + Password Lock so nobody can uninstall Veil from System Settings without your PIN."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    if (!settings.secretPinEnabled) {
                        FilledTonalButton(
                            onClick = {
                                pinDialogForUninstallSetup = true
                                showPinSetupDialog = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("set_uninstall_password_button")
                        ) {
                            Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Set Uninstall & App Info Password")
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    if (osProtected) {
                        OutlinedButton(
                            onClick = { runWithPinIfEnabled(onDisableUninstallProtection) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("disable_uninstall_protection_button")
                        ) {
                            Text("Disable Uninstall Protection (Allow Uninstall)")
                        }
                    } else {
                        Button(
                            onClick = onRequestUninstallProtection,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("enable_uninstall_protection_button")
                        ) {
                            Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Activate Uninstall Protection")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { runWithPinIfEnabled(onUnlockAndOpenAppInfo) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("unlock_veil_app_info_button")
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Unlock & Open Veil App Info (Uninstall)")
                    }
                }
            }

            // 2c. 160×600 Adsterra tower zone (height-capped so it never fills the screen)
            item {
                val towerHtml = adsState.htmlFor(AdConfig.AdPlacement.SETTINGS_TOWER)
                if (towerHtml.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                        ) {
                            WebAdSlot(
                                html = towerHtml,
                                widthPx = AdConfig.AdPlacement.SETTINGS_TOWER.width,
                                heightPx = AdConfig.AdPlacement.SETTINGS_TOWER.height,
                                maxSlotHeight = 280.dp,
                                testTag = "settings_adsterra_tower"
                            )
                        }
                    }
                }
            }

            // 3. Secret Access System (PIN + Gesture + Search Code)
            item {
                SettingsSectionCard(
                    title = "Secret Access System",
                    subtitle = "Reopen Settings anytime after hiding the app icon",
                    icon = Icons.Rounded.Security
                ) {
                    Text(
                        text = "Secret Home Screen Gesture",
                        style = MaterialTheme.typography.labelMedium
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SecretGestureOption.entries.forEach { gesture ->
                            val selected = settings.secretGesture == gesture
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable { onSecretGestureChange(gesture) }
                                    .testTag("secret_gesture_${gesture.name}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.outline
                                            )
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(gesture.label, style = MaterialTheme.typography.bodyLarge)
                                        Text(
                                            gesture.description,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Secret PIN Protection", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (settings.secretPinEnabled) "PIN Lock Active (anti-lockout recovery enabled)"
                                else "Disabled — secret gesture opens Settings directly",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (settings.secretPinEnabled) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                TextButton(onClick = {
                                    runWithPinIfEnabled {
                                        pinDialogForUninstallSetup = false
                                        showPinSetupDialog = true
                                    }
                                }) { Text("Change") }
                                TextButton(onClick = { runWithPinIfEnabled(onRemovePin) }) { Text("Remove") }
                            }
                        } else {
                            FilledTonalButton(
                                onClick = { showPinSetupDialog = true },
                                modifier = Modifier.testTag("configure_pin_button")
                            ) {
                                Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Set PIN")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = draftSearchCode,
                        onValueChange = {
                            draftSearchCode = it
                            if (it.trim().length >= 3) onSecretSearchCodeChange(it)
                        },
                        label = { Text("Secret Search Bar Trigger Code") },
                        supportingText = {
                            Text("Type this code into the Home or Drawer search bar to open Settings anytime.")
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("secret_search_code_input")
                    )
                }
            }

            // 4. Home Screen, Wallpapers & Grid
            item {
                SettingsSectionCard(
                    title = "Home Screen & Wallpapers",
                    subtitle = "Wallpapers, grid columns, spacing, and dock",
                    icon = Icons.Rounded.GridView
                ) {
                    WallpaperAndGridSection(
                        settings = settings,
                        onSelectWallpaper = onSelectWallpaper,
                        onPickCustomPhoto = onPickCustomPhoto,
                        onWallpaperDimChange = onWallpaperDimChange,
                        onGridDimensionsChange = onGridDimensionsChange,
                        onGridSpacingChange = onGridSpacingChange,
                        onDockSizeChange = onDockSizeChange,
                        onShowSearchBarChange = onShowSearchBarChange,
                        onShowIconLabelsChange = onShowIconLabelsChange
                    )
                }
            }

            // 5. Theme, Fonts & Icon Packs
            item {
                SettingsSectionCard(
                    title = "Theme, Typography & Icon Packs",
                    subtitle = "Colors, fonts, icon size, shape, and icon packs",
                    icon = Icons.Rounded.Palette
                ) {
                    ThemeAndIconsSection(
                        settings = settings,
                        externalPacks = externalPacks,
                        onThemeModeChange = onThemeModeChange,
                        onAccentChange = onAccentChange,
                        onFontChange = onFontChange,
                        onIconSizeChange = onIconSizeChange,
                        onIconShapeChange = onIconShapeChange,
                        onIconPackChange = onIconPackChange
                    )
                }
            }

            // 6. App Drawer & Hidden Apps
            item {
                SettingsSectionCard(
                    title = "App Drawer & Hidden Apps",
                    subtitle = "Sorting, categories, and hidden applications vault",
                    icon = Icons.Rounded.Apps
                ) {
                    HiddenAppsAndDrawerSection(
                        settings = settings,
                        installedApps = installedApps,
                        onDrawerSortChange = onDrawerSortChange,
                        onShowCategoriesChange = onShowCategoriesChange,
                        onUnhideApp = onUnhideApp
                    )
                }
            }

            // 7. Backup & Restore
            item {
                SettingsSectionCard(
                    title = "Backup & Restore",
                    subtitle = "Export or import your launcher layout and theme as JSON",
                    icon = Icons.Rounded.Backup
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = onExportBackup,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_backup_button")
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export")
                        }
                        OutlinedButton(
                            onClick = onImportBackup,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_backup_button")
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restore")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = { showResetConfirmDialog = true },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Reset Home Layout to Defaults")
                    }
                }
            }

            // Ads (Adsterra zone slot)
            item {
                SettingsSectionCard(
                    title = "Ads",
                    subtitle = "Adsterra ads are built in and active automatically — optional per-zone overrides below",
                    icon = Icons.Rounded.Campaign
                ) {
                    AdsSettingsSection(
                        onNotify = { message ->
                            coroutineScope.launch { snackbarHostState.showSnackbar(message) }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun VerificationRow(
    label: String,
    value: String,
    ok: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (ok) MaterialTheme.colorScheme.primary else WarningAmber
        )
    }
}
