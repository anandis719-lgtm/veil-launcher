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
import com.example.ads.WebAdSlot

@Composable
fun AdsSettingsSection(onNotify: (String) -> Unit) {
    val context = LocalContext.current
    val adsState by AdsManager.state.collectAsStateWithLifecycle()
    var draftBanner by remember(adsState.bannerHtml) { mutableStateOf(adsState.bannerHtml) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingSwitchRow(
            title = "${AdConfig.PROVIDER_NAME} Ads",
            subtitle = if (adsState.bannerReady) "Banner slot active" else "No banner tag configured",
            checked = adsState.enabled,
            onCheckedChange = { AdsManager.setEnabled(context, it) },
            testTag = "toggle_steria_ads"
        )

        OutlinedTextField(
            value = draftBanner,
            onValueChange = { draftBanner = it },
            label = { Text("${AdConfig.PROVIDER_NAME} banner tag (HTML / script)") },
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            minLines = 4,
            maxLines = 8,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                AdsManager.setBannerHtml(context, draftBanner)
                onNotify(
                    if (draftBanner.isBlank()) "Banner tag cleared"
                    else "${AdConfig.PROVIDER_NAME} banner tag saved"
                )
            }
        ) {
            Text("Save Tag & Reload")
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
                    testTag = "settings_steria_preview"
                )
            }
        } else {
            Text(
                text = "Paste the banner placement tag from the ${AdConfig.PROVIDER_NAME} dashboard. " +
                    "The slot stays hidden until a tag is saved.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
