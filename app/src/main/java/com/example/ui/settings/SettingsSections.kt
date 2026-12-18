package com.example.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AccentPalette
import com.example.model.BuiltInIconPack
import com.example.model.DrawerSortOption
import com.example.model.ExternalIconPackInfo
import com.example.model.FontChoice
import com.example.model.GridSpacingOption
import com.example.model.IconShapeOption
import com.example.model.InstalledAppInfo
import com.example.model.LauncherSettings
import com.example.model.ThemeMode
import com.example.model.WallpaperOption
import kotlin.math.roundToInt

@Composable
fun SettingsSectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), MaterialTheme.shapes.large)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WallpaperAndGridSection(
    settings: LauncherSettings,
    onSelectWallpaper: (WallpaperOption) -> Unit,
    onPickCustomPhoto: () -> Unit,
    onWallpaperDimChange: (Float) -> Unit,
    onGridDimensionsChange: (Int, Int) -> Unit,
    onGridSpacingChange: (GridSpacingOption) -> Unit,
    onDockSizeChange: (Int) -> Unit,
    onShowSearchBarChange: (Boolean) -> Unit,
    onShowIconLabelsChange: (Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Wallpaper Style", style = MaterialTheme.typography.labelMedium)
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            WallpaperPreviewTile(
                label = "Aurora",
                resId = R.drawable.img_wallpaper_aurora,
                selected = settings.wallpaper == WallpaperOption.AURORA,
                onClick = { onSelectWallpaper(WallpaperOption.AURORA) },
                modifier = Modifier.weight(1f)
            )
            WallpaperPreviewTile(
                label = "Dunes",
                resId = R.drawable.img_wallpaper_dunes,
                selected = settings.wallpaper == WallpaperOption.DUNES,
                onClick = { onSelectWallpaper(WallpaperOption.DUNES) },
                modifier = Modifier.weight(1f)
            )
            WallpaperPreviewTile(
                label = "Prism",
                resId = R.drawable.img_wallpaper_prism,
                selected = settings.wallpaper == WallpaperOption.PRISM,
                onClick = { onSelectWallpaper(WallpaperOption.PRISM) },
                modifier = Modifier.weight(1f)
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                WallpaperOption.MIDNIGHT_SOLID,
                WallpaperOption.LIGHT_MINIMAL,
                WallpaperOption.SYSTEM_WALLPAPER
            ).forEach { option ->
                FilterChip(
                    selected = settings.wallpaper == option,
                    onClick = { onSelectWallpaper(option) },
                    label = { Text(option.label) }
                )
            }
            OutlinedButton(onClick = onPickCustomPhoto) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (settings.wallpaper == WallpaperOption.CUSTOM_IMAGE) "Change Photo" else "Pick Photo")
            }
        }

        Text(
            text = "Wallpaper Dimming: ${(settings.wallpaperDimAlpha * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelMedium
        )
        Slider(
            value = settings.wallpaperDimAlpha,
            onValueChange = onWallpaperDimChange,
            valueRange = 0f..0.7f
        )

        Text("Grid Columns (${settings.gridColumns})", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(4, 5, 6).forEach { cols ->
                FilterChip(
                    selected = settings.gridColumns == cols,
                    onClick = { onGridDimensionsChange(cols, settings.gridRows) },
                    label = { Text("$cols Cols") }
                )
            }
        }

        Text("Grid Rows (${settings.gridRows})", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(4, 5, 6, 7).forEach { rows ->
                FilterChip(
                    selected = settings.gridRows == rows,
                    onClick = { onGridDimensionsChange(settings.gridColumns, rows) },
                    label = { Text("$rows Rows") }
                )
            }
        }

        Text("Grid Spacing", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GridSpacingOption.entries.forEach { spacing ->
                FilterChip(
                    selected = settings.gridSpacing == spacing,
                    onClick = { onGridSpacingChange(spacing) },
                    label = { Text(spacing.label) }
                )
            }
        }

        Text("Dock Capacity (${settings.dockSize} apps)", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(3, 4, 5).forEach { count ->
                FilterChip(
                    selected = settings.dockSize == count,
                    onClick = { onDockSizeChange(count) },
                    label = { Text("$count") }
                )
            }
        }

        SettingSwitchRow(
            title = "Home Search Bar",
            subtitle = "Show quick search bar above the home grid",
            checked = settings.showSearchBar,
            onCheckedChange = onShowSearchBarChange,
            testTag = "toggle_search_bar"
        )
        SettingSwitchRow(
            title = "App Icon Labels",
            subtitle = "Display app titles beneath icons",
            checked = settings.showIconLabels,
            onCheckedChange = onShowIconLabelsChange,
            testTag = "toggle_icon_labels"
        )
    }
}

@Composable
private fun WallpaperPreviewTile(
    label: String,
    resId: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(14.dp))
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(14.dp)
                )
        ) {
            Image(
                painter = painterResource(id = resId),
                contentDescription = label,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (selected) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeAndIconsSection(
    settings: LauncherSettings,
    externalPacks: List<ExternalIconPackInfo>,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentChange: (AccentPalette) -> Unit,
    onFontChange: (FontChoice) -> Unit,
    onIconSizeChange: (Int) -> Unit,
    onIconShapeChange: (IconShapeOption) -> Unit,
    onIconPackChange: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Theme Mode", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = settings.themeMode == mode,
                    onClick = { onThemeModeChange(mode) },
                    label = { Text(mode.label) },
                    modifier = Modifier.testTag("theme_mode_${mode.name}")
                )
            }
        }

        Text("Accent Palette", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AccentPalette.entries.forEach { palette ->
                val selected = settings.accentPalette == palette
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { onAccentChange(palette) }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color(palette.primaryHex))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                shape = CircleShape
                            )
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = palette.label,
                                tint = Color(0xFF06101D),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        Text("Typography Font", style = MaterialTheme.typography.labelMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FontChoice.entries.forEach { font ->
                FilterChip(
                    selected = settings.fontChoice == font,
                    onClick = { onFontChange(font) },
                    label = { Text(font.label) }
                )
            }
        }

        Text("Icon Size: ${settings.iconSizeDp} dp", style = MaterialTheme.typography.labelMedium)
        Slider(
            value = settings.iconSizeDp.toFloat(),
            onValueChange = { onIconSizeChange(it.roundToInt()) },
            valueRange = 42f..70f
        )

        Text("Icon Shape", style = MaterialTheme.typography.labelMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconShapeOption.entries.forEach { shape ->
                FilterChip(
                    selected = settings.iconShape == shape,
                    onClick = { onIconShapeChange(shape) },
                    label = { Text(shape.label) }
                )
            }
        }

        Text("Icon Pack", style = MaterialTheme.typography.labelMedium)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BuiltInIconPack.entries.forEach { pack ->
                FilterChip(
                    selected = settings.selectedIconPackId == pack.id,
                    onClick = { onIconPackChange(pack.id) },
                    label = { Text(pack.label) }
                )
            }
            externalPacks.forEach { ext ->
                FilterChip(
                    selected = settings.selectedIconPackId == ext.packageName,
                    onClick = { onIconPackChange(ext.packageName) },
                    label = { Text("${ext.label} (External)") }
                )
            }
        }
    }
}

@Composable
fun HiddenAppsAndDrawerSection(
    settings: LauncherSettings,
    installedApps: List<InstalledAppInfo>,
    onDrawerSortChange: (DrawerSortOption) -> Unit,
    onShowCategoriesChange: (Boolean) -> Unit,
    onUnhideApp: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Default App Drawer Sort", style = MaterialTheme.typography.labelMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DrawerSortOption.entries.take(2).forEach { sort ->
                FilterChip(
                    selected = settings.drawerSort == sort,
                    onClick = { onDrawerSortChange(sort) },
                    label = { Text(sort.label) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            DrawerSortOption.entries.drop(2).forEach { sort ->
                FilterChip(
                    selected = settings.drawerSort == sort,
                    onClick = { onDrawerSortChange(sort) },
                    label = { Text(sort.label) }
                )
            }
        }

        SettingSwitchRow(
            title = "Category Filter Chips",
            subtitle = "Organize apps by Communication, Media, Tools, Games",
            checked = settings.showDrawerCategories,
            onCheckedChange = onShowCategoriesChange,
            testTag = "toggle_drawer_categories"
        )

        Text(
            text = "Hidden Drawer Apps (${settings.hiddenPackages.size})",
            style = MaterialTheme.typography.labelMedium
        )
        if (settings.hiddenPackages.isEmpty()) {
            Text(
                text = "No apps hidden. Long-press any app in the App Drawer to hide it.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            settings.hiddenPackages.forEach { pkg ->
                val appLabel = installedApps.firstOrNull { it.packageName == pkg }?.label ?: pkg
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(appLabel, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                pkg,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onUnhideApp(pkg) }) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Unhide")
                        }
                    }
                }
            }
        }
    }
}
