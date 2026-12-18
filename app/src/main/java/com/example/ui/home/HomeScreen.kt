package com.example.ui.home

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.LauncherComponentState
import com.example.data.InstalledAppsRepository
import com.example.model.AppRef
import com.example.model.BuiltInWidgetType
import com.example.model.DrawerSortOption
import com.example.model.HomeItem
import com.example.model.InstalledAppInfo
import com.example.model.LauncherSettings
import com.example.model.LauncherStylePreset
import com.example.model.SecretGestureOption
import com.example.model.WallpaperOption
import com.example.ui.UiNotice
import com.example.ui.components.AppIconTile
import com.example.ui.components.FolderTile
import com.example.ui.components.HomeWidgetCard
import com.example.ui.components.SecretPinVerifyDialog
import com.example.ads.AdsManager
import com.example.ads.WebAdSlot
import com.example.ui.components.WallpaperBackground
import com.example.ui.components.WidgetActionDialog
import com.example.ui.components.WidgetPickerSheet
import com.example.ui.drawer.AppDrawerOverlay
import com.example.ads.AdConfig
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    settings: LauncherSettings,
    installedApps: List<InstalledAppInfo>,
    componentState: LauncherComponentState,
    appsRepository: InstalledAppsRepository,
    appWidgetHost: AppWidgetHost?,
    appWidgetManager: AppWidgetManager?,
    installedWidgetProviders: List<AppWidgetProviderInfo>,
    notices: SharedFlow<UiNotice>,
    homeResetSignal: Int,
    onLaunchApp: (packageName: String, activityName: String) -> Unit,
    onPinToHome: (InstalledAppInfo, page: Int) -> Unit,
    onPinToDock: (InstalledAppInfo) -> Unit,
    onRemoveFromDock: (appKey: String) -> Unit,
    onRenameShortcut: (itemId: String, newLabel: String?) -> Unit,
    onConvertShortcutToFolder: (itemId: String, folderName: String) -> Unit,
    onCreateFolderWithApp: (folderName: String, InstalledAppInfo, page: Int) -> Unit,
    onAddAppToFolder: (folderId: String, AppRef) -> Unit,
    onRemoveAppFromFolder: (folderId: String, appKey: String) -> Unit,
    onRenameFolder: (folderId: String, newName: String) -> Unit,
    onMoveItemToPage: (itemId: String, targetPage: Int) -> Unit,
    onRemoveHomeItem: (itemId: String) -> Unit,
    onAddBuiltInWidget: (BuiltInWidgetType, page: Int) -> Unit,
    onRequestBindSystemWidget: (AppWidgetProviderInfo, page: Int) -> Unit,
    onResizeWidget: (itemId: String, colSpan: Int, rowSpan: Int) -> Unit,
    onAddPage: () -> Unit,
    onHideAppFromDrawer: (packageName: String) -> Unit,
    onSortChange: (DrawerSortOption) -> Unit,
    onOpenAppInfo: (packageName: String) -> Unit,
    onUninstallApp: (packageName: String) -> Unit,
    onRequestDefaultLauncher: () -> Unit,
    onRequestUninstallProtection: () -> Unit,
    onVerifyPin: (String) -> Boolean,
    onEmergencyResetPin: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { settings.pageCount.coerceAtLeast(1) })
    val adsState by AdsManager.state.collectAsStateWithLifecycle()
    val headerAdHtml = adsState.htmlFor(AdConfig.AdPlacement.HOME_HEADER)
    val dockAdHtml = adsState.htmlFor(AdConfig.AdPlacement.HOME_DOCK)

    var isDrawerOpen by remember { mutableStateOf(false) }
    var isQuickSearchOpen by remember { mutableStateOf(false) }
    var showEmptySpaceSheet by remember { mutableStateOf(false) }
    var showWidgetPicker by remember { mutableStateOf(false) }
    var showPinPrompt by remember { mutableStateOf(false) }
    var dismissedDefaultBanner by remember { mutableStateOf(false) }
    var dismissedProtectionBanner by remember { mutableStateOf(false) }
    var showUninstallProtectionDialog by remember { mutableStateOf(false) }

    LaunchedEffect(notices) {
        notices.collect { notice ->
            if (notice is UiNotice.PromptUninstallProtection) {
                showUninstallProtectionDialog = true
            }
        }
    }

    var activeFolderId by remember { mutableStateOf<String?>(null) }
    var activeShortcutMenu by remember { mutableStateOf<HomeItem.AppShortcut?>(null) }
    var activeWidgetMenu by remember { mutableStateOf<HomeItem.WidgetItem?>(null) }
    var dockAppToRemove by remember { mutableStateOf<AppRef?>(null) }

    // Triggered when Home button is pressed while already on HomeActivity (onNewIntent)
    LaunchedEffect(homeResetSignal) {
        if (homeResetSignal > 0) {
            isDrawerOpen = false
            isQuickSearchOpen = false
            showEmptySpaceSheet = false
            showWidgetPicker = false
            activeFolderId = null
            activeShortcutMenu = null
            activeWidgetMenu = null
            if (pagerState.currentPage != 0) {
                pagerState.animateScrollToPage(0)
            }
        }
    }

    // Never exit HomeActivity on System Back
    BackHandler {
        when {
            activeFolderId != null -> activeFolderId = null
            isQuickSearchOpen -> isQuickSearchOpen = false
            isDrawerOpen -> isDrawerOpen = false
            pagerState.currentPage != 0 -> scope.launch { pagerState.animateScrollToPage(0) }
        }
    }

    var pendingProtectedAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val triggerSecretSettings: () -> Unit = {
        if (settings.secretPinEnabled) {
            showPinPrompt = true
        } else {
            onOpenSettings()
        }
    }

    val runWithPin: (() -> Unit) -> Unit = { action ->
        if (settings.secretPinEnabled) {
            pendingProtectedAction = action
        } else {
            action()
        }
    }

    // Tap counter for double / triple tap secret gestures
    var tapCount by remember { mutableIntStateOf(0) }
    var lastTapTimeMs by remember { mutableLongStateOf(0L) }

    val handleEmptyAreaTap: () -> Unit = {
        val now = System.currentTimeMillis()
        if (now - lastTapTimeMs <= 450L) {
            tapCount++
        } else {
            tapCount = 1
        }
        lastTapTimeMs = now

        when (settings.secretGesture) {
            SecretGestureOption.DOUBLE_TAP_HOME -> if (tapCount >= 2) {
                tapCount = 0
                triggerSecretSettings()
            }
            SecretGestureOption.TRIPLE_TAP_HOME -> if (tapCount >= 3) {
                tapCount = 0
                triggerSecretSettings()
            }
            else -> Unit
        }
    }

    val accent = Color(settings.accentPalette.primaryHex)
    val isLightWall = settings.wallpaper == WallpaperOption.LIGHT_MINIMAL
    val dockContainerColor = if (isLightWall) Color(0xCCFFFFFF) else Color(0x99101828)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_screen_root")
    ) {
        WallpaperBackground(settings = settings)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                // Multi-finger secret gesture detector
                .pointerInput(settings.secretGesture) {
                    if (settings.secretGesture == SecretGestureOption.TWO_FINGER_SWIPE_UP ||
                        settings.secretGesture == SecretGestureOption.TWO_FINGER_SWIPE_DOWN
                    ) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            var startAvgY: Float? = null
                            var triggered = false
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) break
                                if (pressed.size >= 2 && !triggered) {
                                    val avgY = pressed.map { it.position.y }.average().toFloat()
                                    if (startAvgY == null) {
                                        startAvgY = avgY
                                    } else {
                                        val deltaY = avgY - startAvgY
                                        if (settings.secretGesture == SecretGestureOption.TWO_FINGER_SWIPE_UP &&
                                            deltaY < -90f
                                        ) {
                                            triggered = true
                                            triggerSecretSettings()
                                        } else if (settings.secretGesture == SecretGestureOption.TWO_FINGER_SWIPE_DOWN &&
                                            deltaY > 90f
                                        ) {
                                            triggered = true
                                            triggerSecretSettings()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                // Single-finger vertical swipe: up -> drawer, down -> quick search.
                // Runs on the final pass and ignores consumed changes so page scrolling
                // inside HomePageContent is never stolen by the launcher gesture.
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var totalDragY = 0f
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Final)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            if (change.isConsumed) {
                                totalDragY = 0f
                                continue
                            }
                            totalDragY += change.positionChange().y
                            if (totalDragY < -90f && !isDrawerOpen) {
                                isDrawerOpen = true
                                break
                            } else if (totalDragY > 90f && !isDrawerOpen && !isQuickSearchOpen) {
                                isQuickSearchOpen = true
                                break
                            }
                        }
                    }
                }
        ) {
            // Optional gentle banner when not default launcher (never forces user)
            if (!componentState.isDefaultLauncher && !dismissedDefaultBanner) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                        .testTag("home_default_launcher_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Home,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Set Veil as Default Home",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClick = onRequestDefaultLauncher)
                        )
                        TextButton(
                            onClick = onRequestDefaultLauncher,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("home_banner_set_default")
                        ) {
                            Text("Enable")
                        }
                        IconButton(onClick = { dismissedDefaultBanner = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Uninstall Protection Prompt Banner when Default + Hidden and Device Admin is not active yet
            if (componentState.isDefaultLauncher &&
                componentState.isAppIconHidden &&
                !componentState.isUninstallProtectionActive &&
                !dismissedProtectionBanner
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                        .testTag("home_uninstall_protection_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Block app uninstall while hidden",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier
                                .weight(1f)
                                .clickable(onClick = onRequestUninstallProtection)
                        )
                        TextButton(
                            onClick = onRequestUninstallProtection,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("home_banner_activate_protection")
                        ) {
                            Text("Activate")
                        }
                        IconButton(onClick = { dismissedProtectionBanner = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Adsterra wide header zone (468×60) — scaled to the available width
            if (headerAdHtml.isNotBlank()) {
                Surface(
                    color = dockContainerColor.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                ) {
                    WebAdSlot(
                        html = headerAdHtml,
                        widthPx = AdConfig.AdPlacement.HOME_HEADER.width,
                        heightPx = AdConfig.AdPlacement.HOME_HEADER.height,
                        maxSlotHeight = 80.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        testTag = "home_adsterra_header"
                    )
                }
            }

            val isStockPhone = settings.launcherStyle == LauncherStylePreset.STOCK_PHONE

            // Top Search Bar in MODERN_GLASS mode
            if (settings.showSearchBar && !isStockPhone) {
                HomeSearchPill(
                    containerColor = dockContainerColor,
                    accent = accent,
                    isLightWall = isLightWall,
                    onClick = { isQuickSearchOpen = true },
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }

            // Multi-page Home Workspace
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { pageIndex ->
                HomePageContent(
                    pageIndex = pageIndex,
                    settings = settings,
                    installedApps = installedApps,
                    appsRepository = appsRepository,
                    appWidgetHost = appWidgetHost,
                    appWidgetManager = appWidgetManager,
                    onLaunchApp = onLaunchApp,
                    onOpenFolder = { activeFolderId = it.id },
                    onLongPressShortcut = { activeShortcutMenu = it },
                    onLongPressFolder = { activeFolderId = it.id },
                    onLongPressWidget = { activeWidgetMenu = it },
                    onSearchTap = { isQuickSearchOpen = true },
                    onEmptyTap = handleEmptyAreaTap,
                    onEmptyLongPress = { showEmptySpaceSheet = true }
                )
            }

            // Page indicator + Drawer pull-up pill
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (settings.pageCount > 1) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        repeat(settings.pageCount) { index ->
                            val selected = pagerState.currentPage == index
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 8.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selected) accent
                                        else Color.White.copy(alpha = 0.35f)
                                    )
                            )
                        }
                    }
                }

                // Subtle swipe/tap handle to open App Drawer
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { isDrawerOpen = true }
                        .padding(horizontal = 16.dp, vertical = 2.dp)
                        .testTag("open_drawer_pill")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "Open App Drawer",
                        tint = if (isLightWall) Color(0xFF334155) else Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Swipe up for apps",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isLightWall) Color(0xFF334155) else Color.White.copy(alpha = 0.78f)
                    )
                }
            }

            // Adsterra banner above Dock (320×50)
            if (dockAdHtml.isNotBlank()) {
                Surface(
                    color = dockContainerColor.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    WebAdSlot(
                        html = dockAdHtml,
                        widthPx = AdConfig.AdPlacement.HOME_DOCK.width,
                        heightPx = AdConfig.AdPlacement.HOME_DOCK.height,
                        maxSlotHeight = 64.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        testTag = "home_adsterra_banner"
                    )
                }
            }

            // Custom Dock (transparent/subtle in Stock Phone mode, frosted capsule in Modern Glass)
            Surface(
                color = if (isStockPhone) Color.Transparent else dockContainerColor,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = if (isStockPhone) 4.dp else 8.dp)
                    .then(
                        if (isStockPhone) Modifier
                        else Modifier.border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp))
                    )
                    .testTag("home_dock_bar")
            ) {
                Row(
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    val dockItems = settings.dockApps.take(settings.dockSize)
                    if (dockItems.isEmpty()) {
                        IconButton(
                            onClick = { isDrawerOpen = true },
                            modifier = Modifier.testTag("dock_drawer_fallback")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Apps,
                                contentDescription = "Open App Drawer",
                                tint = accent
                            )
                        }
                    } else {
                        dockItems.forEach { ref ->
                            val resolved = installedApps.firstOrNull { it.key == ref.key }
                            val label = ref.customLabel
                                ?: settings.customAppLabels[ref.key]
                                ?: resolved?.label
                                ?: ref.packageName
                            AppIconTile(
                                label = label,
                                packageName = ref.packageName,
                                activityName = ref.activityName,
                                appsRepository = appsRepository,
                                settings = settings,
                                showLabel = false,
                                onClick = { onLaunchApp(ref.packageName, ref.activityName) },
                                onLongClick = { dockAppToRemove = ref },
                                testTag = "dock_app_${ref.packageName}"
                            )
                        }
                    }
                }
            }

            // Bottom Pixel-style Search Pill in STOCK_PHONE mode
            if (settings.showSearchBar && isStockPhone) {
                HomeSearchPill(
                    containerColor = if (isLightWall) Color(0xDDF8FAFC) else Color(0xAA162033),
                    accent = accent,
                    isLightWall = isLightWall,
                    onClick = { isQuickSearchOpen = true },
                    modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 10.dp, top = 2.dp)
                )
            }
        }

        // Animated App Drawer Overlay
        AnimatedVisibility(
            visible = isDrawerOpen,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
            ) + fadeIn(),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = spring(stiffness = Spring.StiffnessMedium)
            ) + fadeOut()
        ) {
            AppDrawerOverlay(
                apps = installedApps,
                settings = settings,
                appsRepository = appsRepository,
                folders = settings.homeItems.filterIsInstance<HomeItem.FolderItem>(),
                onLaunchApp = { app ->
                    isDrawerOpen = false
                    onLaunchApp(app.packageName, app.activityName)
                },
                onPinToHome = { app ->
                    onPinToHome(app, pagerState.currentPage)
                },
                onPinToDock = onPinToDock,
                onHideApp = onHideAppFromDrawer,
                onAddToFolder = { folderId, app ->
                    onAddAppToFolder(folderId, app.toAppRef())
                },
                onCreateFolderWithApp = { name, app ->
                    onCreateFolderWithApp(name, app, pagerState.currentPage)
                },
                onOpenAppInfo = { pkg -> runWithPin { onOpenAppInfo(pkg) } },
                onUninstallApp = { pkg -> runWithPin { onUninstallApp(pkg) } },
                onSortChange = onSortChange,
                onSecretAccessTriggered = {
                    isDrawerOpen = false
                    triggerSecretSettings()
                },
                onCloseDrawer = { isDrawerOpen = false }
            )
        }

        // Quick Search Modal (supports Secret Code unlock)
        if (isQuickSearchOpen) {
            QuickSearchDialog(
                apps = installedApps.filter { it.packageName !in settings.hiddenPackages },
                secretSearchCode = settings.secretSearchCode,
                onLaunchApp = {
                    isQuickSearchOpen = false
                    onLaunchApp(it.packageName, it.activityName)
                },
                onSecretCodeMatched = {
                    isQuickSearchOpen = false
                    triggerSecretSettings()
                },
                onDismiss = { isQuickSearchOpen = false }
            )
        }

        // Expanded Folder Dialog
        activeFolderId?.let { folderId ->
            val folder = settings.homeItems
                .filterIsInstance<HomeItem.FolderItem>()
                .firstOrNull { it.id == folderId }
            if (folder != null) {
                FolderExpandedDialog(
                    folder = folder,
                    installedApps = installedApps,
                    appsRepository = appsRepository,
                    settings = settings,
                    onLaunchApp = { ref -> onLaunchApp(ref.packageName, ref.activityName) },
                    onRemoveAppFromFolder = { key -> onRemoveAppFromFolder(folder.id, key) },
                    onRenameFolder = { newName -> onRenameFolder(folder.id, newName) },
                    onDeleteFolder = { onRemoveHomeItem(folder.id) },
                    onDismiss = { activeFolderId = null }
                )
            }
        }

        // Shortcut Context Sheet
        activeShortcutMenu?.let { shortcut ->
            val resolved = installedApps.firstOrNull { it.key == shortcut.appRef.key }
            val label = shortcut.appRef.customLabel
                ?: settings.customAppLabels[shortcut.appRef.key]
                ?: resolved?.label
                ?: shortcut.appRef.packageName
            HomeShortcutContextSheet(
                shortcut = shortcut,
                resolvedLabel = label,
                pageCount = settings.pageCount,
                onRename = { newLabel -> onRenameShortcut(shortcut.id, newLabel) },
                onCreateFolderFromHere = { name -> onConvertShortcutToFolder(shortcut.id, name) },
                onMoveToPage = { page -> onMoveItemToPage(shortcut.id, page) },
                onOpenAppInfo = { runWithPin { onOpenAppInfo(shortcut.appRef.packageName) } },
                onRemoveFromHome = { onRemoveHomeItem(shortcut.id) },
                onDismiss = { activeShortcutMenu = null }
            )
        }

        // Widget Action Dialog
        activeWidgetMenu?.let { widget ->
            WidgetActionDialog(
                widget = widget,
                maxColumns = settings.gridColumns,
                onResize = { colSpan, rowSpan -> onResizeWidget(widget.id, colSpan, rowSpan) },
                onRemove = { onRemoveHomeItem(widget.id) },
                onDismiss = { activeWidgetMenu = null }
            )
        }

        // Empty Space Context Sheet
        if (showEmptySpaceSheet) {
            HomeEmptySpaceSheet(
                currentPage = pagerState.currentPage,
                onAddWidget = { showWidgetPicker = true },
                onAddPage = onAddPage,
                onOpenWallpaperSettings = triggerSecretSettings,
                onOpenSecretSettings = triggerSecretSettings,
                onDismiss = { showEmptySpaceSheet = false }
            )
        }

        // Uninstall Protection Dialog triggered on Home right after Default + Hide
        if (showUninstallProtectionDialog && !componentState.isUninstallProtectionActive) {
            AlertDialog(
                onDismissRequest = { showUninstallProtectionDialog = false },
                title = { Text("Activate Uninstall Protection") },
                text = {
                    Text(
                        "Veil Launcher is now your Default Launcher with its app icon hidden. " +
                            "Enable Android Device Admin Uninstall Protection so the app cannot be uninstalled from System Settings or Play Store."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showUninstallProtectionDialog = false
                            onRequestUninstallProtection()
                        },
                        modifier = Modifier.testTag("home_dialog_activate_protection")
                    ) {
                        Text("Activate Now")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showUninstallProtectionDialog = false }) {
                        Text("Later")
                    }
                }
            )
        }

        // Widget Picker Sheet
        if (showWidgetPicker) {
            WidgetPickerSheet(
                installedProviders = installedWidgetProviders,
                onAddBuiltIn = { type -> onAddBuiltInWidget(type, pagerState.currentPage) },
                onAddSystemWidget = { provider ->
                    onRequestBindSystemWidget(provider, pagerState.currentPage)
                },
                onDismiss = { showWidgetPicker = false }
            )
        }

        // Dock Remove Confirmation
        dockAppToRemove?.let { ref ->
            AlertDialog(
                onDismissRequest = { dockAppToRemove = null },
                title = { Text("Remove from Dock?") },
                text = { Text("Remove this shortcut from the Home screen dock? You can re-pin it anytime from the App Drawer.") },
                confirmButton = {
                    Button(onClick = {
                        onRemoveFromDock(ref.key)
                        dockAppToRemove = null
                    }) { Text("Remove") }
                },
                dismissButton = {
                    TextButton(onClick = { dockAppToRemove = null }) { Text("Cancel") }
                }
            )
        }

        // Secret PIN Prompt (Settings Access)
        if (showPinPrompt) {
            SecretPinVerifyDialog(
                pinHint = settings.secretPinHint,
                onVerify = onVerifyPin,
                onUnlocked = {
                    showPinPrompt = false
                    onOpenSettings()
                },
                onEmergencyResetPin = onEmergencyResetPin,
                onDismiss = { showPinPrompt = false }
            )
        }

        // Password Prompt (App Info & Uninstall Lock)
        pendingProtectedAction?.let { protectedAction ->
            SecretPinVerifyDialog(
                title = "Password Required",
                subtitle = "Enter PIN to open App Info or Uninstall",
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
    }
}

@Composable
private fun HomeSearchPill(
    containerColor: Color,
    accent: Color,
    isLightWall: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(28.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(28.dp))
            .clickable(onClick = onClick)
            .testTag("home_search_bar")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Search",
                tint = accent
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Search apps…",
                style = MaterialTheme.typography.bodyLarge,
                color = if (isLightWall) Color(0xFF475569) else Color(0xFFE2E8F0),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun HomePageContent(
    pageIndex: Int,
    settings: LauncherSettings,
    installedApps: List<InstalledAppInfo>,
    appsRepository: InstalledAppsRepository,
    appWidgetHost: AppWidgetHost?,
    appWidgetManager: AppWidgetManager?,
    onLaunchApp: (packageName: String, activityName: String) -> Unit,
    onOpenFolder: (HomeItem.FolderItem) -> Unit,
    onLongPressShortcut: (HomeItem.AppShortcut) -> Unit,
    onLongPressFolder: (HomeItem.FolderItem) -> Unit,
    onLongPressWidget: (HomeItem.WidgetItem) -> Unit,
    onSearchTap: () -> Unit,
    onEmptyTap: () -> Unit,
    onEmptyLongPress: () -> Unit
) {
    val pageItems = remember(settings.homeItems, pageIndex) {
        settings.homeItems.filter { it.page == pageIndex }
    }
    val adsState by AdsManager.state.collectAsStateWithLifecycle()
    val inlineAdHtml = adsState.htmlFor(AdConfig.AdPlacement.HOME_INLINE)
    val widgets = remember(pageItems) { pageItems.filterIsInstance<HomeItem.WidgetItem>() }
    val gridItems = remember(pageItems) {
        pageItems.filter { it !is HomeItem.WidgetItem }
            .sortedWith(compareBy({ it.row }, { it.col }))
    }

    val hSpace = settings.gridSpacing.horizontalDp.dp
    val vSpace = settings.gridSpacing.verticalDp.dp
    val currentOnEmptyTap by rememberUpdatedState(onEmptyTap)
    val currentOnEmptyLongPress by rememberUpdatedState(onEmptyLongPress)

    Column(
        verticalArrangement = Arrangement.spacedBy(vSpace),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { currentOnEmptyTap() },
                    onLongPress = { currentOnEmptyLongPress() }
                )
            }
            .padding(horizontal = hSpace, vertical = 8.dp)
    ) {
        widgets.forEach { widget ->
            HomeWidgetCard(
                item = widget,
                settings = settings,
                appWidgetHost = appWidgetHost,
                appWidgetManager = appWidgetManager,
                onSearchTap = onSearchTap,
                onLongPressWidget = { onLongPressWidget(widget) }
            )
        }

        // Render icon/folder rows cleanly inside scrollable column
        val rows = gridItems.chunked(settings.gridColumns)
        rows.forEach { rowItems ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(hSpace),
                modifier = Modifier.fillMaxWidth()
            ) {
                rowItems.forEach { item ->
                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier.weight(1f)
                    ) {
                        when (item) {
                            is HomeItem.AppShortcut -> {
                                val resolved = installedApps.firstOrNull { it.key == item.appRef.key }
                                val label = item.appRef.customLabel
                                    ?: settings.customAppLabels[item.appRef.key]
                                    ?: resolved?.label
                                    ?: item.appRef.packageName
                                AppIconTile(
                                    label = label,
                                    packageName = item.appRef.packageName,
                                    activityName = item.appRef.activityName,
                                    appsRepository = appsRepository,
                                    settings = settings,
                                    showLabel = settings.showIconLabels,
                                    onClick = { onLaunchApp(item.appRef.packageName, item.appRef.activityName) },
                                    onLongClick = { onLongPressShortcut(item) },
                                    testTag = "home_app_${item.appRef.packageName}"
                                )
                            }
                            is HomeItem.FolderItem -> {
                                FolderTile(
                                    name = item.name,
                                    apps = item.apps,
                                    appsRepository = appsRepository,
                                    settings = settings,
                                    onClick = { onOpenFolder(item) },
                                    onLongClick = { onLongPressFolder(item) }
                                )
                            }
                            is HomeItem.WidgetItem -> Unit
                        }
                    }
                }
                repeat(settings.gridColumns - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        if (pageIndex == 0 && inlineAdHtml.isNotBlank()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
            ) {
                Surface(
                    color = Color(0x55101828),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("home_adsterra_inline_surface")
                ) {
                    WebAdSlot(
                        html = inlineAdHtml,
                        widthPx = AdConfig.AdPlacement.HOME_INLINE.width,
                        heightPx = AdConfig.AdPlacement.HOME_INLINE.height,
                        maxSlotHeight = 280.dp,
                        modifier = Modifier.padding(4.dp),
                        testTag = "home_adsterra_inline"
                    )
                }
            }
        }

        if (pageItems.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
            ) {
                Text(
                    text = "Page ${pageIndex + 1} • Long-press to add widgets or pin apps from Drawer",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.6f)
                )
            }
        }
    }
}

@Composable
private fun QuickSearchDialog(
    apps: List<InstalledAppInfo>,
    secretSearchCode: String,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onSecretCodeMatched: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val results = remember(apps, query) {
        if (query.isBlank()) apps.take(8)
        else apps.filter {
            it.label.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Quick Search", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { input ->
                        query = input
                        if (input.trim() == secretSearchCode) {
                            onSecretCodeMatched()
                        }
                    },
                    placeholder = { Text("Type app name or secret code…") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_search_input")
                )
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.height(240.dp)
                ) {
                    items(results, key = { it.key }) { app ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onLaunchApp(app) }
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
