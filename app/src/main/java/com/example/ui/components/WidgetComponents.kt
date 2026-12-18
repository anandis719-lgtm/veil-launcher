package com.example.ui.components

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import com.example.model.BuiltInWidgetType
import com.example.model.HomeItem
import com.example.model.LauncherSettings
import com.example.model.LauncherStylePreset
import com.example.model.WallpaperOption
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeWidgetCard(
    item: HomeItem.WidgetItem,
    settings: LauncherSettings,
    appWidgetHost: AppWidgetHost?,
    appWidgetManager: AppWidgetManager?,
    onSearchTap: () -> Unit,
    onLongPressWidget: () -> Unit,
    modifier: Modifier = Modifier
) {
    val widgetHeight = (item.rowSpan.coerceIn(1, 3) * 108).dp
    val accent = Color(settings.accentPalette.primaryHex)
    val isLightWall = settings.wallpaper == WallpaperOption.LIGHT_MINIMAL
    val cardColor = if (isLightWall) Color(0xCCFFFFFF) else Color(0x880E1626)
    val textColor = if (isLightWall) Color(0xFF0F172A) else Color(0xFFF8FAFC)
    val subColor = if (isLightWall) Color(0xFF475569) else Color(0xFFCBD5E1)

    val isStockPhone = settings.launcherStyle == LauncherStylePreset.STOCK_PHONE

    if (item.builtInType != null) {
        val useBorderless = isStockPhone && item.builtInType == BuiltInWidgetType.CLOCK_DATE
        Surface(
            color = if (useBorderless) Color.Transparent else cardColor,
            shape = MaterialTheme.shapes.large,
            modifier = modifier
                .fillMaxWidth()
                .height(widgetHeight)
                .then(
                    if (useBorderless) Modifier
                    else Modifier.border(1.dp, accent.copy(alpha = 0.22f), MaterialTheme.shapes.large)
                )
                .combinedClickable(
                    onClick = {
                        if (item.builtInType == BuiltInWidgetType.QUICK_SEARCH) onSearchTap()
                    },
                    onLongClick = onLongPressWidget
                )
                .testTag("builtin_widget_${item.builtInType.name}")
        ) {
            when (item.builtInType) {
                BuiltInWidgetType.CLOCK_DATE -> BuiltInClockContent(
                    textColor = textColor,
                    subColor = subColor,
                    accent = accent,
                    isStockPhone = isStockPhone
                )
                BuiltInWidgetType.SYSTEM_STATUS -> BuiltInSystemStatusContent(textColor, subColor, accent)
                BuiltInWidgetType.QUICK_SEARCH -> BuiltInSearchContent(subColor, accent)
            }
        }
    } else if (appWidgetHost != null && appWidgetManager != null && item.appWidgetId > 0) {
        val providerInfo = remember(item.appWidgetId) {
            appWidgetManager.getAppWidgetInfo(item.appWidgetId)
        }
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(widgetHeight)
                .clip(MaterialTheme.shapes.large)
                .background(cardColor)
                .combinedClickable(
                    onClick = {},
                    onLongClick = onLongPressWidget
                )
                .testTag("system_widget_${item.appWidgetId}")
        ) {
            if (providerInfo != null) {
                AndroidView(
                    factory = { ctx ->
                        appWidgetHost.createView(ctx, item.appWidgetId, providerInfo).apply {
                            setAppWidget(item.appWidgetId, providerInfo)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Icon(Icons.Rounded.Widgets, contentDescription = null, tint = accent)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${item.label} (Unavailable)",
                        color = textColor,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun BuiltInClockContent(
    textColor: Color,
    subColor: Color,
    accent: Color,
    isStockPhone: Boolean
) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(15_000L)
        }
    }
    val timeText = remember(now) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now))
    }
    val dateText = remember(now) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(now))
    }
    val batteryPct = remember(now) { readBatteryPercent(context) }
    val textShadow = Shadow(
        color = Color.Black.copy(alpha = 0.45f),
        offset = Offset(0f, 2f),
        blurRadius = 8f
    )

    if (isStockPhone) {
        // Native flagship "At a Glance" borderless phone header
        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontWeight = FontWeight.Normal,
                    shadow = textShadow
                ),
                color = textColor
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.titleMedium.copy(shadow = textShadow),
                    color = subColor
                )
                Surface(
                    color = Color.Black.copy(alpha = 0.24f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryChargingFull,
                            contentDescription = "Battery",
                            tint = accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "$batteryPct%",
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor
                        )
                    }
                }
            }
        }
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Column {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Light),
                    color = textColor
                )
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.titleMedium,
                    color = subColor
                )
            }
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(accent)
            )
        }
    }
}

@Composable
private fun BuiltInSystemStatusContent(textColor: Color, subColor: Color, accent: Color) {
    val context = LocalContext.current
    val batteryPct = remember { readBatteryPercent(context) }
    val freeGb = remember { readFreeStorageGb() }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.BatteryChargingFull,
                contentDescription = "Battery",
                tint = accent
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text("$batteryPct%", style = MaterialTheme.typography.titleMedium, color = textColor)
                Text("Battery", style = MaterialTheme.typography.labelSmall, color = subColor)
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Storage,
                contentDescription = "Storage",
                tint = accent
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text("${freeGb} GB", style = MaterialTheme.typography.titleMedium, color = textColor)
                Text("Available", style = MaterialTheme.typography.labelSmall, color = subColor)
            }
        }
    }
}

@Composable
private fun BuiltInSearchContent(subColor: Color, accent: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Icon(Icons.Rounded.Search, contentDescription = "Search", tint = accent)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = "Search apps or enter secret code…",
            style = MaterialTheme.typography.bodyLarge,
            color = subColor
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WidgetPickerSheet(
    installedProviders: List<AppWidgetProviderInfo>,
    onAddBuiltIn: (BuiltInWidgetType) -> Unit,
    onAddSystemWidget: (AppWidgetProviderInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val pm = context.packageManager

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Add Widget to Home",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = "Choose a Veil Smart Widget or an installed Android App Widget",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.height(400.dp)
            ) {
                item {
                    Text(
                        text = "Built-in Smart Widgets",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(BuiltInWidgetType.entries) { type ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onAddBuiltIn(type)
                                onDismiss()
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = type.label,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Rounded.Add, contentDescription = "Add")
                        }
                    }
                }

                if (installedProviders.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(8.dp))
                        HorizontalDivider()
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Installed App Widgets (${installedProviders.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    items(installedProviders, key = { it.provider.flattenToString() }) { info ->
                        val label = remember(info) { info.loadLabel(pm) }
                        val iconBmp = remember(info) {
                            runCatching { info.loadIcon(context, 0)?.toBitmap(96, 96) }.getOrNull()
                        }
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onAddSystemWidget(info)
                                    onDismiss()
                                }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                if (iconBmp != null) {
                                    Image(
                                        bitmap = iconBmp.asImageBitmap(),
                                        contentDescription = label,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Widgets,
                                        contentDescription = label,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = info.provider.packageName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.Rounded.Add, contentDescription = "Add Widget")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun WidgetActionDialog(
    widget: HomeItem.WidgetItem,
    maxColumns: Int,
    onResize: (colSpan: Int, rowSpan: Int) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(widget.label) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Adjust widget height (rows):")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..3).forEach { rows ->
                        val selected = widget.rowSpan == rows
                        Surface(
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onResize(maxColumns, rows) }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 12.dp)
                            ) {
                                Text("${rows}x")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            IconButton(onClick = {
                onRemove()
                onDismiss()
            }) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove Widget",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

private fun readBatteryPercent(context: Context): Int {
    val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    return if (level >= 0 && scale > 0) (level * 100) / scale else 100
}

private fun readFreeStorageGb(): Long {
    return runCatching {
        val stat = StatFs(Environment.getDataDirectory().path)
        (stat.availableBytes / (1024L * 1024L * 1024L))
    }.getOrDefault(0L)
}
