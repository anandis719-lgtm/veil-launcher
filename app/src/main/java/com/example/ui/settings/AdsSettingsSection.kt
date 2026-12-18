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
 * Five-zone Adsterra control surface. Every placement already renders its built-in operator
 * zone key with zero setup; this section is optional — override a zone with a snippet/URL/key,
 * reset it, or preview it.
 */
@Composable
fun AdsSettingsSection(onNotify: (String) -> Unit) {
    val context = LocalContext.current
    val adsState by AdsManager.state.collectAsStateWithLifecycle()

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SettingSwitchRow(
            title = "${AdConfig.PROVIDER_NAME} Ads",
            subtitle = if (adsState.enabled) {
                "${adsState.readyPlacements.size} of ${AdConfig.AdPlacement.entries.size} built-in zones active"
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
                isOverridden = adsState.isOverridden(placement),
                ready = adsState.readyFor(placement),
                previewHtml = adsState.htmlFor(placement),
                onSave = { input ->
                    AdsManager.setZoneInput(context, placement, input)
                    val clean = input.trim()
                    val valid = clean.isNotEmpty() &&
                        clean != placement.defaultInput &&
                        Adsterra.extractKey(clean).isNotEmpty()
                    onNotify(
                        if (valid) {
                            "${placement.label} override saved"
                        } else {
                            "${placement.label} — built-in zone active"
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
            text = "Built-in ${AdConfig.PROVIDER_NAME} zones render automatically in a WebView. " +
                "Each zone keeps its native size and scales to the available width; tall zones are height-capped. " +
                "Override fields are optional.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ZoneEditor(
    placement: AdConfig.AdPlacement,
    currentInput: String,
    isOverridden: Boolean,
    ready: Boolean,
    previewHtml: String,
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
                        text = when {
                            !ready -> "NOT RENDERING"
                            isOverridden -> "LIVE · custom override · ${placement.width}×${placement.height}"
                            else -> "LIVE · built-in · ${placement.width}×${placement.height}"
                        },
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
                label = { Text("Optional override — snippet, URL or zone key") },
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = when {
                    draftInput.isBlank() -> "Blank keeps the built-in ${placement.label} zone."
                    draftKey.isNotEmpty() && draftInput.trim() != placement.defaultInput ->
                        "Override zone key: $draftKey"
                    draftKey.isNotEmpty() -> "Built-in zone key active."
                    else -> "No Adsterra zone key detected — Save keeps the built-in zone."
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
                    Text("Save Override")
                }
                OutlinedButton(onClick = onReset) {
                    Text("Reset")
                }
            }

            if (previewOpen && previewHtml.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    WebAdSlot(
                        html = previewHtml,
                        widthPx = placement.width,
                        heightPx = placement.height,
                        maxSlotHeight = 200.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        testTag = "ad_zone_preview_${placement.slotId}"
                    )
                }
            }
        }
    }
}
