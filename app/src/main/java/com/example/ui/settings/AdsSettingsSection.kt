package com.example.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ads.AdConfig
import com.example.ads.AdsManager
import com.example.ads.Adsterra
import com.example.ads.WebAdSlot

/**
 * Five-zone Adsterra control surface. Every placement has a built-in operator zone key; the
 * operator can override any single zone with a pasted snippet/URL/key, reset it, or preview it.
 */
@Composable
fun AdsSettingsSection(onNotify: (String) -> Unit) {
    val context = LocalContext.current
    val adsState by AdsManager.state.collectAsStateWithLifecycle()

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingSwitchRow(
            title = "${AdConfig.PROVIDER_NAME} Ads",
            subtitle = if (adsState.enabled) {
                "${adsState.readyPlacements.size} of ${AdConfig.AdPlacement.entries.size} zones live"
            } else {
                "All ad slots disabled"
            },
            checked = adsState.enabled,
            onCheckedChange = { AdsManager.setEnabled(context, it) },
            testTag = "toggle_adsterra_ads"
        )

        AdConfig.AdPlacement.entries.forEach { placement ->
            ZoneEditor(
                placement = placement,
                currentInput = adsState.inputFor(placement),
                ready = adsState.readyFor(placement),
                onSave = { input ->
                    AdsManager.setZoneInput(context, placement, input)
                    onNotify(
                        if (Adsterra.extractKey(input).isNotEmpty() || input.trim().startsWith("<")) {
                            "${placement.label} saved"
                        } else {
                            "${placement.label} saved — no zone key found, using built-in"
                        }
                    )
                },
                onReset = {
                    AdsManager.resetZoneInput(context, placement)
                    onNotify("${placement.label} reset to built-in zone")
                }
            )
        }

        Text(
            text = "Tags are rendered in a WebView. Each zone keeps its native ${AdConfig.PROVIDER_NAME} " +
                "size and is scaled to the available width; tall zones are height-capped.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ZoneEditor(
    placement: AdConfig.AdPlacement,
    currentInput: String,
    ready: Boolean,
    onSave: (String) -> Unit,
    onReset: () -> Unit
) {
    var draftInput by remember(currentInput) { mutableStateOf(currentInput) }
    var previewOpen by remember(placement) { mutableStateOf(false) }
    val draftKey = Adsterra.extractKey(draftInput)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ad_zone_${placement.slotId}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = placement.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (ready) "LIVE · ${placement.width}×${placement.height}" else "NOT RENDERING",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (ready) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.error
                    )
                }
                TextButton(
                    onClick = { previewOpen = !previewOpen },
                    enabled = ready
                ) {
                    Text(if (previewOpen) "Hide" else "Preview")
                }
            }

            OutlinedTextField(
                value = draftInput,
                onValueChange = { draftInput = it },
                label = { Text("Snippet, invoke URL or zone key") },
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = when {
                    draftInput.isBlank() -> "Blank restores the built-in ${placement.label} zone."
                    draftKey.isNotEmpty() -> "Zone key: $draftKey"
                    else -> "No Adsterra zone key detected in that text."
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (draftKey.isNotEmpty()) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onSave(draftInput) },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save Zone")
                }
                OutlinedButton(onClick = onReset) {
                    Text("Reset")
                }
            }

            if (previewOpen && ready) {
                Spacer(modifier = Modifier.height(2.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    WebAdSlot(
                        html = AdsManager.state.value.htmlFor(placement),
                        widthPx = placement.width,
                        heightPx = placement.height,
                        maxSlotHeight = 220.dp,
                        modifier = Modifier.padding(vertical = 4.dp),
                        testTag = "ad_zone_preview_${placement.slotId}"
                    )
                }
            }
        }
    }
}
