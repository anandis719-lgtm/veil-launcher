package com.example.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.InstalledAppsRepository
import com.example.model.AppRef
import com.example.model.HomeItem
import com.example.model.InstalledAppInfo
import com.example.model.LauncherSettings
import com.example.ui.components.AppIconTile

@Composable
fun FolderExpandedDialog(
    folder: HomeItem.FolderItem,
    installedApps: List<InstalledAppInfo>,
    appsRepository: InstalledAppsRepository,
    settings: LauncherSettings,
    onLaunchApp: (AppRef) -> Unit,
    onRemoveAppFromFolder: (String) -> Unit,
    onRenameFolder: (String) -> Unit,
    onDeleteFolder: () -> Unit,
    onDismiss: () -> Unit
) {
    var editingName by remember { mutableStateOf(false) }
    var draftName by remember(folder.name) { mutableStateOf(folder.name) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            tonalElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    1.dp,
                    Color(settings.accentPalette.primaryHex).copy(alpha = 0.35f),
                    MaterialTheme.shapes.extraLarge
                )
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (editingName) {
                        OutlinedTextField(
                            value = draftName,
                            onValueChange = { draftName = it },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = {
                            onRenameFolder(draftName)
                            editingName = false
                        }) {
                            Text("Save")
                        }
                    } else {
                        Text(
                            text = folder.name,
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { editingName = true }
                        )
                        IconButton(onClick = { editingName = true }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Rename Folder")
                        }
                        IconButton(onClick = {
                            onDeleteFolder()
                            onDismiss()
                        }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete Folder",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.height(240.dp)
                ) {
                    items(folder.apps, key = { it.key }) { ref ->
                        val resolved = installedApps.firstOrNull { it.key == ref.key }
                        val label = ref.customLabel ?: resolved?.label ?: ref.packageName
                        AppIconTile(
                            label = label,
                            packageName = ref.packageName,
                            activityName = ref.activityName,
                            appsRepository = appsRepository,
                            settings = settings,
                            showLabel = true,
                            onClick = {
                                onDismiss()
                                onLaunchApp(ref)
                            },
                            onLongClick = { onRemoveAppFromFolder(ref.key) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Tip: Long-press an app inside the folder to remove it.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeShortcutContextSheet(
    shortcut: HomeItem.AppShortcut,
    resolvedLabel: String,
    pageCount: Int,
    onRename: (String?) -> Unit,
    onCreateFolderFromHere: (String) -> Unit,
    onMoveToPage: (Int) -> Unit,
    onOpenAppInfo: () -> Unit,
    onRemoveFromHome: () -> Unit,
    onDismiss: () -> Unit
) {
    var showRename by remember { mutableStateOf(false) }
    var renameText by remember(resolvedLabel) { mutableStateOf(resolvedLabel) }
    var showFolderInput by remember { mutableStateOf(false) }
    var folderName by remember { mutableStateOf("Folder") }

    if (showRename) {
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("Rename Shortcut") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Custom Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onRename(renameText)
                    showRename = false
                    onDismiss()
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRename = false }) { Text("Cancel") }
            }
        )
    }

    if (showFolderInput) {
        AlertDialog(
            onDismissRequest = { showFolderInput = false },
            title = { Text("Convert to Folder") },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text("Folder Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onCreateFolderFromHere(folderName)
                    showFolderInput = false
                    onDismiss()
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showFolderInput = false }) { Text("Cancel") }
            }
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(resolvedLabel, style = MaterialTheme.typography.titleLarge)
            Text(
                shortcut.appRef.packageName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider()

            SheetRow(Icons.Rounded.Edit, "Rename Icon Label") { showRename = true }
            SheetRow(Icons.Rounded.CreateNewFolder, "Convert to Folder") { showFolderInput = true }
            if (pageCount > 1) {
                val nextPage = (shortcut.page + 1) % pageCount
                SheetRow(Icons.Rounded.DriveFileMove, "Move to Page ${nextPage + 1}") {
                    onMoveToPage(nextPage)
                    onDismiss()
                }
            }
            SheetRow(Icons.Rounded.Info, "App Info") {
                onOpenAppInfo()
                onDismiss()
            }
            SheetRow(Icons.Rounded.Close, "Remove from Home", destructive = true) {
                onRemoveFromHome()
                onDismiss()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeEmptySpaceSheet(
    currentPage: Int,
    onAddWidget: () -> Unit,
    onAddPage: () -> Unit,
    onOpenWallpaperSettings: () -> Unit,
    onOpenSecretSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text("Home Screen Options", style = MaterialTheme.typography.titleLarge)
            Text(
                text = "Page ${currentPage + 1}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider()

            SheetRow(Icons.Rounded.Widgets, "Add Widget") {
                onDismiss()
                onAddWidget()
            }
            SheetRow(Icons.Rounded.Wallpaper, "Wallpapers & Theme") {
                onDismiss()
                onOpenWallpaperSettings()
            }
            SheetRow(Icons.Rounded.Add, "Add Home Page") {
                onDismiss()
                onAddPage()
            }
            SheetRow(Icons.Rounded.Lock, "Open Veil Settings (Secret Vault)") {
                onDismiss()
                onOpenSecretSettings()
            }
        }
    }
}

@Composable
private fun SheetRow(
    icon: ImageVector,
    label: String,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = color)
    }
}
