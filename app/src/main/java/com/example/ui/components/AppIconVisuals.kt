package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.InstalledAppsRepository
import com.example.model.AppRef
import com.example.model.BuiltInIconPack
import com.example.model.IconShapeOption
import com.example.model.LauncherSettings
import com.example.model.WallpaperOption
import java.io.File

fun shapeForIconOption(option: IconShapeOption): Shape = when (option) {
    IconShapeOption.SQUIRCLE -> RoundedCornerShape(percent = 28)
    IconShapeOption.CIRCLE -> CircleShape
    IconShapeOption.ROUNDED_SQUARE -> RoundedCornerShape(14.dp)
    IconShapeOption.TEARDROP -> RoundedCornerShape(
        topStartPercent = 50,
        topEndPercent = 50,
        bottomStartPercent = 50,
        bottomEndPercent = 14
    )
}

@Composable
fun WallpaperBackground(
    settings: LauncherSettings,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxSize()) {
        when (settings.wallpaper) {
            WallpaperOption.AURORA -> Image(
                painter = painterResource(id = R.drawable.img_wallpaper_aurora),
                contentDescription = "Aurora Night wallpaper",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            WallpaperOption.DUNES -> Image(
                painter = painterResource(id = R.drawable.img_wallpaper_dunes),
                contentDescription = "Twilight Dunes wallpaper",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            WallpaperOption.PRISM -> Image(
                painter = painterResource(id = R.drawable.img_wallpaper_prism),
                contentDescription = "Obsidian Prism wallpaper",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            WallpaperOption.MIDNIGHT_SOLID -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF060911), Color(0xFF0E1628), Color(0xFF090D16))
                        )
                    )
            )
            WallpaperOption.LIGHT_MINIMAL -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFFF5F7FB), Color(0xFFE5ECF6), Color(0xFFF0F4FA))
                        )
                    )
            )
            WallpaperOption.CUSTOM_IMAGE -> {
                val file = settings.customWallpaperPath?.let { File(it) }
                if (file != null && file.exists()) {
                    AsyncImage(
                        model = file,
                        contentDescription = "Custom wallpaper",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.img_wallpaper_aurora),
                        contentDescription = "Default Aurora wallpaper",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            WallpaperOption.SYSTEM_WALLPAPER -> {
                // Transparent to reveal Android system wallpaper via windowShowWallpaper
                Box(modifier = Modifier.fillMaxSize())
            }
        }

        if (settings.wallpaper != WallpaperOption.SYSTEM_WALLPAPER && settings.wallpaperDimAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = settings.wallpaperDimAlpha))
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppIconTile(
    label: String,
    packageName: String,
    activityName: String,
    appsRepository: InstalledAppsRepository,
    settings: LauncherSettings,
    showLabel: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "app_icon_$packageName"
) {
    val iconBitmap = remember(packageName, activityName, settings.selectedIconPackId) {
        appsRepository.getAppIconBitmap(packageName, activityName, settings.selectedIconPackId)
    }

    val shape = shapeForIconOption(settings.iconShape)
    val iconSize: Dp = settings.iconSizeDp.dp
    val accent = Color(settings.accentPalette.primaryHex)

    val colorFilter = remember(settings.selectedIconPackId) {
        when (settings.selectedIconPackId) {
            BuiltInIconPack.MONOCHROME.id -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
            BuiltInIconPack.PASTEL_CLAY.id -> ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.65f) })
            else -> null
        }
    }

    val tileModifier = when (settings.selectedIconPackId) {
        BuiltInIconPack.NEON_GLASS.id -> Modifier
            .size(iconSize)
            .shadow(6.dp, shape, ambientColor = accent, spotColor = accent)
            .clip(shape)
            .background(Color(0xBB0B1220))
            .border(1.5.dp, accent.copy(alpha = 0.85f), shape)
            .padding(5.dp)
        BuiltInIconPack.MONOCHROME.id -> Modifier
            .size(iconSize)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), shape)
            .padding(4.dp)
        BuiltInIconPack.PASTEL_CLAY.id -> Modifier
            .size(iconSize)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f))
            .padding(5.dp)
        BuiltInIconPack.MINIMAL_OUTLINE.id -> Modifier
            .size(iconSize)
            .clip(shape)
            .background(Color.Transparent)
            .border(1.2.dp, Color.White.copy(alpha = 0.55f), shape)
            .padding(5.dp)
        else -> Modifier
            .size(iconSize)
            .clip(shape)
    }

    val labelColor = if (settings.wallpaper == WallpaperOption.LIGHT_MINIMAL) {
        Color(0xFF0F172A)
    } else {
        Color(0xFFF8FAFC)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .widthIn(min = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = tileModifier
        ) {
            if (iconBitmap != null) {
                Image(
                    bitmap = iconBitmap.asImageBitmap(),
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    colorFilter = colorFilter,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(shape)
                )
            } else {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.primaryContainer, shape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = label,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(iconSize * 0.55f)
                    )
                }
            }
        }

        if (showLabel) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    shadow = if (settings.wallpaper != WallpaperOption.LIGHT_MINIMAL) {
                        Shadow(color = Color.Black.copy(alpha = 0.75f), offset = Offset(0f, 1f), blurRadius = 4f)
                    } else null
                ),
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderTile(
    name: String,
    apps: List<AppRef>,
    appsRepository: InstalledAppsRepository,
    settings: LauncherSettings,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = shapeForIconOption(settings.iconShape)
    val iconSize = settings.iconSizeDp.dp
    val accent = Color(settings.accentPalette.primaryHex)
    val previewApps = apps.take(4)

    val labelColor = if (settings.wallpaper == WallpaperOption.LIGHT_MINIMAL) {
        Color(0xFF0F172A)
    } else {
        Color(0xFFF8FAFC)
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .widthIn(min = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .testTag("folder_tile_$name")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(iconSize)
                .clip(shape)
                .background(Color(0xAA162033))
                .border(1.dp, accent.copy(alpha = 0.45f), shape)
                .padding(6.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize()
            ) {
                for (row in 0..1) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        for (col in 0..1) {
                            val idx = row * 2 + col
                            val ref = previewApps.getOrNull(idx)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxSize()
                            ) {
                                if (ref != null) {
                                    val bmp: Bitmap? = remember(ref.key, settings.selectedIconPackId) {
                                        appsRepository.getAppIconBitmap(
                                            ref.packageName,
                                            ref.activityName,
                                            settings.selectedIconPackId
                                        )
                                    }
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = null,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(5.dp))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (settings.showIconLabels) {
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = name,
                style = MaterialTheme.typography.labelSmall.copy(
                    shadow = if (settings.wallpaper != WallpaperOption.LIGHT_MINIMAL) {
                        Shadow(color = Color.Black.copy(alpha = 0.75f), offset = Offset(0f, 1f), blurRadius = 4f)
                    } else null
                ),
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}
