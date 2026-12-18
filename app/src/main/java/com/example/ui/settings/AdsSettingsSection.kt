package com.example.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ads.AdConfig
import com.example.ads.AdsManager
import com.example.ads.Adsterra
import com.example.ads.WebAdSlot

@Composable
fun AdsSettingsSection(onNotify: (String) -> Unit) {
    val context = LocalContext.current
    val adsState by AdsManager.state.collectAsStateWithLifecycle()
    var draftInput by remember(adsState.bannerInput) { mutableStateOf(adsState.bannerInput) }
    val draftKey = Adsterra.extractKey(draftInput)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingSwitchRow(
            title = "${AdConfig.PROVIDER_NAME} Ads",
            subtitle = if (adsState.bannerReady) {
                "Banner slot active — zone ${adsState.bannerKey}"
            } else {
                "No banner zone configured"
            },
            checked = adsState.enabled,
            onCheckedChange = { AdsManager.setEnabled(context, it) },
            testTag = "toggle_adsterra_ads"
        )

        OutlinedTextField(
            value = draftInput,
            onValueChange = { draftInput = it },
            label = { Text("${AdConfig.PROVIDER_NAME} banner snippet or zone key") },
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            minLines = 3,
            maxLines = 8,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = when {
                draftInput.isBlank() -> "Paste the Adsterra banner code (or just the zone key). " +
                    "A bare key is wrapped into the standard 320x50 invoke tag."
                draftKey.isNotEmpty() -> "Zone key detected: $draftKey"
                else -> "No Adsterra zone key found in that text yet."
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (draftKey.isNotEmpty()) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )

        Button(
            onClick = {
                AdsManager.setBannerInput(context, draftInput)
                onNotify(
                    when {
                        draftInput.isBlank() -> "Banner zone cleared"
                        draftKey.isEmpty() -> "Saved, but no Adsterra zone key was found"
                        else -> "Adsterra banner zone saved"
                    }
                )
            }
        ) {
            Text("Save Zone & Reload")
        }

        if (adsState.bannerReady) {
            Text(
                text = "Live preview",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                WebAdSlot(
                    html = adsState.bannerHtml,
                    modifier = Modifier.padding(vertical = 4.dp),
                    testTag = "settings_adsterra_preview"
                )
            }
        }
    }
}
