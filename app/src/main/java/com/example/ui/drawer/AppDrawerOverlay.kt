package com.example.ui.drawer

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dock
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.InstalledAppsRepository
import com.example.ads.AdConfig
import com.example.ads.AdsManager
import com.example.ads.WebAdSlot
import com.example.model.AppCategory
import com.example.model.DrawerSortOption
import com.example.model.HomeItem
import com.example.model.InstalledAppInfo
import com.example.model.LauncherSettings
import com.example.ui.components.AppIconTile
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDrawerOverlay(
    apps: List<InstalledAppInfo>,
    settings: LauncherSettings,
    appsRepository: InstalledAppsRepository,
    folders: List<HomeItem.FolderItem>,
    onLaunchApp: (InstalledAppInfo) -> Unit,
    onPinToHome: (InstalledAppInfo) -> Unit,
    onPinToDock: (InstalledAppInfo) -> Unit,
    onHideApp: (String) -> Unit,
    onAddToFolder: (folderId: String, InstalledAppInfo) -> Unit,
    onCreateFolderWithApp: (folderName: String, InstalledAppInfo) -> Unit,
    onOpenAppInfo: (String) -> Unit,
    onUninstallApp: (String) -> Unit,
    onSortChange: (DrawerSortOption) -> Unit,
    onSecretAccessTriggered: () -> Unit,
    onCloseDrawer: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onCloseDrawer)

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(AppCategory.ALL) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var selectedAppForMenu by remember { mutableStateOf<InstalledAppInfo?>(null) }
    var folderDialogApp by remember { mutableStateOf<InstalledAppInfo?>(null) }
    val context = LocalContext.current
    val adsState by AdsManager.state.collectAsStateWithLifecycle()
    val drawerAdHtml = adsState.htmlFor(AdConfig.AdPlacement.DRAWER_TOP)

    val gridState = rememberLazyGridState()
    val coroutineScope = rememberCoroutineScope()

    val suggestedApps = remember(apps, settings.hiddenPackages, settings.appLaunchCounts) {
        apps.filter { it.packageName !in settings.hiddenPackages }
            .sortedByDescending { settings.appLaunchCounts[it.key] ?: 0 }
            .take(settings.gridColumns.coerceIn(4, 6))
    }

    val filteredApps = remember(apps, settings.hiddenPackages, searchQuery, selectedCategory, settings.drawerSort, settings.appLaunchCounts) {
        val visible = apps.filter { app ->
            app.packageName !in settings.hiddenPackages &&
                (selectedCategory == AppCategory.ALL || app.category == selectedCategory) &&
                (searchQuery.isBlank() ||
                    app.label.contains(searchQuery, ignoreCase = true) ||
                    app.packageName.contains(searchQuery, ignoreCase = true))
        }
        when (settings.drawerSort) {
            DrawerSortOption.NAME_ASC -> visible.sortedBy { it.label.lowercase() }
            DrawerSortOption.NAME_DESC -> visible.sortedByDescending { it.label.lowercase() }
            DrawerSortOption.RECENTLY_INSTALLED -> visible.sortedByDescending { it.firstInstallTime }
            DrawerSortOption.MOST_USED -> visible.sortedByDescending {
                settings.appLaunchCounts[it.key] ?: 0
            }
        }
    }

    val activeLetters = remember(filteredApps) {
        filteredApps.mapNotNull { it.label.firstOrNull()?.uppercaseChar() }
            .filter { it in 'A'..'Z' }
            .distinct()
            .sorted()
    }

    Surface(
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.86f),
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("app_drawer_overlay")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar with close + sort + secret settings shortcut when icon is visible
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                IconButton(
                    onClick = onCloseDrawer,
                    modifier = Modifier.testTag("close_drawer_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Close App Drawer"
                    )
                }

                Text(
                    text = "All Apps (${filteredApps.size})",
                    style = MaterialTheme.typography.titleMedium
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        IconButton(
                            onClick = { sortMenuOpen = true },
                            modifier = Modifier.testTag("drawer_sort_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = "Sort Apps"
                            )
                        }
                        DropdownMenu(
                            expanded = sortMenuOpen,
                            onDismissRequest = { sortMenuOpen = false }
                        ) {
                            DrawerSortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = option.label,
                                            fontWeight = if (option == settings.drawerSort) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    onClick = {
                                        onSortChange(option)
                                        sortMenuOpen = false
                                    }
                                )
                            }
                        }
                    }

                    if (!settings.isLauncherIconHiddenPref) {
                        IconButton(
                            onClick = onSecretAccessTriggered,
                            modifier = Modifier.testTag("drawer_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Launcher Settings"
                            )
                        }
                    }
                }
            }

            // Search bar (also supports secret search code!)
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { input ->
                    searchQuery = input
                    if (input.trim() == settings.secretSearchCode) {
                        searchQuery = ""
                        onSecretAccessTriggered()
                    }
                },
                placeholder = { Text("Search apps…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("drawer_search_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Category chips
            if (settings.showDrawerCategories) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(AppCategory.entries) { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category },
                            label = { Text(category.label) },
                            modifier = Modifier.testTag("category_chip_${category.name}")
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (filteredApps.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "No matching apps found",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (searchQuery.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            TextButton(
                                onClick = {
                                    val url = "https://www.google.com/search?q=${Uri.encode(searchQuery)}"
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }
                            ) {
                                Text("Search web for \"$searchQuery\"")
                            }
                        }
                    }
                }
            } else {
                val showSuggestions = settings.showSuggestedAppsInDrawer &&
                    searchQuery.isBlank() &&
                    selectedCategory == AppCategory.ALL &&
                    suggestedApps.isNotEmpty()

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(settings.gridColumns),
                        contentPadding = PaddingValues(
                            start = settings.gridSpacing.horizontalDp.dp,
                            end = if (activeLetters.isNotEmpty() && settings.drawerSort == DrawerSortOption.NAME_ASC) 4.dp
                            else settings.gridSpacing.horizontalDp.dp,
                            top = 8.dp,
                            bottom = 16.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(settings.gridSpacing.horizontalDp.dp),
                        verticalArrangement = Arrangement.spacedBy(settings.gridSpacing.verticalDp.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        if (drawerAdHtml.isNotBlank()) {
                            item(span = { GridItemSpan(settings.gridColumns) }) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp)
                                ) {
                                    WebAdSlot(
                                        html = drawerAdHtml,
                                        widthPx = AdConfig.AdPlacement.DRAWER_TOP.width,
                                        heightPx = AdConfig.AdPlacement.DRAWER_TOP.height,
                                        maxSlotHeight = 220.dp,
                                        testTag = "drawer_adsterra_banner"
                                    )
                                }
                            }
                        }

                        if (showSuggestions) {
                            item(span = { GridItemSpan(settings.gridColumns) }) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Suggested",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(settings.gridSpacing.horizontalDp.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        suggestedApps.forEach { app ->
                                            val customLabel = settings.customAppLabels[app.key] ?: app.label
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                AppIconTile(
                                                    label = customLabel,
                                                    packageName = app.packageName,
                                                    activityName = app.activityName,
                                                    appsRepository = appsRepository,
                                                    settings = settings,
                                                    showLabel = settings.showIconLabels,
                                                    onClick = { onLaunchApp(app) },
                                                    onLongClick = { selectedAppForMenu = app },
                                                    testTag = "suggested_app_${app.packageName}"
                                                )
                                            }
                                        }
                                        repeat((settings.gridColumns - suggestedApps.size).coerceAtLeast(0)) {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        items(filteredApps, key = { it.key }) { app ->
                            val customLabel = settings.customAppLabels[app.key] ?: app.label
                            AppIconTile(
                                label = customLabel,
                                packageName = app.packageName,
                                activityName = app.activityName,
                                appsRepository = appsRepository,
                                settings = settings,
                                showLabel = settings.showIconLabels,
                                onClick = { onLaunchApp(app) },
                                onLongClick = { selectedAppForMenu = app },
                                testTag = "drawer_app_${app.packageName}"
                            )
                        }

                    }

                    // A-Z fast index rail (when sorted A-Z)
                    if (activeLetters.size > 3 && settings.drawerSort == DrawerSortOption.NAME_ASC) {
                        val headerOffset = (if (drawerAdHtml.isNotBlank()) 1 else 0) +
                            (if (showSuggestions) 1 else 0)
                        LazyColumn(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxHeight()
                                .padding(end = 6.dp, top = 8.dp, bottom = 16.dp)
                        ) {
                            items(activeLetters) { letter ->
                                Text(
                                    text = letter.toString(),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            val idx = filteredApps.indexOfFirst {
                                                it.label.firstOrNull()?.uppercaseChar() == letter
                                            }
                                            if (idx >= 0) {
                                                coroutineScope.launch {
                                                    gridState.animateScrollToItem(idx + headerOffset)
                                                }
                                            }
                                        }
                                        .padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    selectedAppForMenu?.let { app ->
        ModalBottomSheet(onDismissRequest = { selectedAppForMenu = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()

                DrawerActionItem(Icons.Rounded.OpenInNew, "Open App") {
                    selectedAppForMenu = null
                    onLaunchApp(app)
                }
                DrawerActionItem(Icons.Rounded.AddToHomeScreen, "Add to Home Screen") {
                    selectedAppForMenu = null
                    onPinToHome(app)
                }
                DrawerActionItem(Icons.Rounded.Dock, "Pin to Dock") {
                    selectedAppForMenu = null
                    onPinToDock(app)
                }
                DrawerActionItem(Icons.Rounded.CreateNewFolder, "Add to Folder") {
                    selectedAppForMenu = null
                    folderDialogApp = app
                }
                DrawerActionItem(Icons.Rounded.VisibilityOff, "Hide from App Drawer") {
                    selectedAppForMenu = null
                    onHideApp(app.packageName)
                }
                DrawerActionItem(Icons.Rounded.Info, "App Info") {
                    selectedAppForMenu = null
                    onOpenAppInfo(app.packageName)
                }
                if (!app.isSystemApp && app.packageName != context.packageName) {
                    DrawerActionItem(Icons.Rounded.DeleteOutline, "Uninstall App", isDestructive = true) {
                        selectedAppForMenu = null
                        onUninstallApp(app.packageName)
                    }
                }
            }
        }
    }

    folderDialogApp?.let { app ->
        var newFolderName by remember { mutableStateOf(app.category.label) }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { folderDialogApp = null },
            title = { Text("Add \"${app.label}\" to Folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (folders.isNotEmpty()) {
                        Text("Existing folders:", style = MaterialTheme.typography.labelMedium)
                        folders.forEach { folder ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAddToFolder(folder.id, app)
                                        folderDialogApp = null
                                    }
                            ) {
                                Text(
                                    text = "${folder.name} (${folder.apps.size} apps)",
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                    OutlinedTextField(
                        value = newFolderName,
                        onValueChange = { newFolderName = it },
                        label = { Text("Or create new folder") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                androidx.compose.material3.Button(onClick = {
                    onCreateFolderWithApp(newFolderName, app)
                    folderDialogApp = null
                }) {
                    Text("Create Folder")
                }
            },
            dismissButton = {
                TextButton(onClick = { folderDialogApp = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun DrawerActionItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 6.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}
