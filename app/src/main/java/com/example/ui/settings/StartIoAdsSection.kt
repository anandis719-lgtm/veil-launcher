package com.example.ui.settings

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ads.StartIoAdManager
import com.example.ui.components.StartIoMrecAd
import com.example.ui.components.StartIoNativeAdCard
import com.example.ui.theme.VerifiedGreen

@Composable
fun StartIoAdsSection(
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val adState by StartIoAdManager.state.collectAsStateWithLifecycle()

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // SDK & App ID Verification Banner
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(12.dp)
            ) {
                AdStatusLine("Start.io Account ID", adState.accountId, highlight = true)
                AdStatusLine("Start.io App ID", adState.appId, highlight = true)
                AdStatusLine(
                    "SDK & Device",
                    if (!adState.sdkInitialized) "Initializing…"
                    else if (adState.isEmulatorDetected) "Ready (Emulator)"
                    else "Ready (Physical Phone)",
                    highlight = adState.sdkInitialized
                )
                AdStatusLine(
                    "Ad Mode",
                    if (adState.testAdsEnabled) "Test Preview" else "Real Live Ads",
                    highlight = adState.sdkInitialized
                )
                if (adState.sdkInitError.isNotBlank()) {
                    AdStatusLine("SDK Init Error", adState.sdkInitError)
                }
                AdStatusLine(
                    "Valid App-Open Ads (15/day)",
                    "${adState.dailyAdsShown} / ${adState.maxDailyAds} today (${adState.remainingDailyAds()} left)",
                    highlight = adState.dailyAdsShown < adState.maxDailyAds
                )
                AdStatusLine("Last App-Open Check", adState.lastAppOpenAdResult)
                val cooldownLeft = adState.remainingCooldownMinutes()
                AdStatusLine(
                    "App-Open Ad Spacing",
                    if (adState.dailyAdsShown >= adState.maxDailyAds) "Daily limit reached"
                    else if (cooldownLeft == 0L) "Ready (${adState.cooldownMinutes}m gap)"
                    else "Next ad in $cooldownLeft min",
                    highlight = cooldownLeft == 0L && adState.dailyAdsShown < adState.maxDailyAds
                )
                AdStatusLine("Banner Shown Today", "${adState.dailyBannerImpressions} • ${adState.bannerStatus}")
                AdStatusLine("Video Ads Shown Today", "${adState.dailyVideoAdsShown} • ${adState.videoStatus}")
                AdStatusLine("Interstitials Shown Today", "${adState.dailyInterstitialAdsShown} • ${adState.interstitialStatus}")
                AdStatusLine("MREC (300×250)", adState.mrecStatus)
                AdStatusLine("Native Ad", adState.nativeStatus)
                AdStatusLine("Rewarded Video", adState.rewardedStatus)
                if (adState.isBannerAdFreeActive()) {
                    val minsLeft = ((adState.adFreeUntilMs - System.currentTimeMillis()) / 60_000L).coerceAtLeast(1)
                    AdStatusLine("Rewarded Ad-Free Pass", "$minsLeft min remaining", highlight = true)
                }
            }
        }

        val liveNoFillDetected = !adState.testAdsEnabled && (
            adState.bannerStatus.contains("NO FILL", ignoreCase = true) ||
                adState.bannerStatus.contains("No live fill", ignoreCase = true) ||
                adState.videoStatus.contains("NO FILL", ignoreCase = true) ||
                adState.nativeStatus.contains("Empty", ignoreCase = true)
            )
        if (liveNoFillDetected) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(12.dp)
                ) {
                    Text(
                        text = "Start.io Live Server returned NO FILL for ${context.packageName} (App ID ${adState.appId}). Live ads appear once the package is approved/published in the Start.io portal.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    if (com.example.BuildConfig.DEBUG) {
                        OutlinedButton(
                            onClick = {
                                StartIoAdManager.setTestAdsEnabled(context, true)
                                onNotify("Switched to Start.io Test Preview Ads")
                            },
                            modifier = Modifier.testTag("quick_enable_test_ads_button")
                        ) {
                            Text("Enable Test Preview Ads Now")
                        }
                    }
                }
            }
        }

        // Fullscreen Ad Triggers: Video, Interstitial, Rewarded Video, Splash
        Text("Video & Fullscreen Formats (15/day paced)", style = MaterialTheme.typography.labelMedium)
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = {
                    if (activity != null) {
                        StartIoAdManager.showInterstitialAd(activity) { msg -> onNotify(msg) }
                    } else {
                        onNotify("Activity unavailable to display interstitial.")
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("show_interstitial_ad_button")
            ) {
                Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Interstitial")
            }

            FilledTonalButton(
                onClick = {
                    if (activity != null) {
                        StartIoAdManager.showVideoAd(activity) { msg -> onNotify(msg) }
                    } else {
                        onNotify("Activity unavailable to play video ad.")
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("show_video_ad_button")
            ) {
                Icon(Icons.Rounded.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Video Ad")
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            FilledTonalButton(
                onClick = {
                    if (activity != null) {
                        StartIoAdManager.showRewardedVideoAd(
                            activity = activity,
                            onRewardEarned = {
                                onNotify("Reward unlocked: 15 min Ad-Free Break!")
                            },
                            onFailedOrClosed = { msg -> onNotify(msg) }
                        )
                    } else {
                        onNotify("Activity unavailable to play rewarded video.")
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("show_rewarded_ad_button")
            ) {
                Icon(Icons.Rounded.PlayCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Rewarded (${adState.rewardCount})")
            }

            OutlinedButton(
                onClick = {
                    if (activity != null) {
                        StartIoAdManager.showSplashIfEnabled(activity, null, forcePreview = true)
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("preview_splash_ad_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Splash")
            }
        }

        SettingSwitchRow(
            title = "Show Ads on Home Screen",
            subtitle = "Displays Start.io Banner & Native card on the launcher Home screen",
            checked = adState.homeAdsEnabled,
            onCheckedChange = { enabled -> StartIoAdManager.setHomeAdsEnabled(context, enabled) },
            testTag = "toggle_home_ads"
        )

        SettingSwitchRow(
            title = "App-Open Video Ads (Max 15/day)",
            subtitle = "Shows Start.io Video Ad on app launches with ${adState.cooldownMinutes}-min gap (only valid displayed ads count)",
            checked = adState.appOpenAdsEnabled,
            onCheckedChange = { enabled -> StartIoAdManager.setAppOpenAdsEnabled(context, enabled) },
            testTag = "toggle_app_open_ads"
        )

        SettingSwitchRow(
            title = "Splash Ad on App Icon Launch",
            subtitle = "Respects the 15/day limit and ${adState.cooldownMinutes}-min cooldown automatically",
            checked = adState.splashAdsEnabled,
            onCheckedChange = { enabled -> StartIoAdManager.setSplashAdsEnabled(context, enabled) },
            testTag = "toggle_splash_ads"
        )

        SettingSwitchRow(
            title = "Return Ads (Resume Interstitial)",
            subtitle = "Show Start.io Return Ad when returning to Settings from background",
            checked = adState.returnAdsEnabled,
            onCheckedChange = { enabled -> StartIoAdManager.setReturnAdsEnabled(context, enabled) },
            testTag = "toggle_return_ads"
        )

        if (com.example.BuildConfig.DEBUG) {
            SettingSwitchRow(
                title = "Start.io Test Ads Mode (All Formats)",
                subtitle = "OFF = Real Live Ads (211624780). Turn ON only for Start.io test ad previews.",
                checked = adState.testAdsEnabled,
                onCheckedChange = { enabled -> StartIoAdManager.setTestAdsEnabled(context, enabled) },
                testTag = "toggle_test_ads"
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        // Native Ad Preview
        Text("Native Ad Format", style = MaterialTheme.typography.labelMedium)
        StartIoNativeAdCard(
            nativeAd = adState.nativeAdDetails,
            nativeStatus = adState.nativeStatus,
            onRefreshClick = { StartIoAdManager.loadNativeAd(context, forceReload = true) }
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        // Banner Ad Status (live pinned banner shown in bottom bar)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Standard Banner (320×50)", style = MaterialTheme.typography.labelMedium)
                Text(
                    text = "Bottom bar status: ${adState.bannerStatus}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(
                onClick = {
                    StartIoAdManager.retryInlineAds(context)
                    onNotify("Retrying Start.io Banner, MREC & Native ads…")
                },
                modifier = Modifier.testTag("retry_startio_ads_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Retry Ads")
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

        // MREC Ad Preview
        Text("MREC Ad (300×250)", style = MaterialTheme.typography.labelMedium)
        Spacer(modifier = Modifier.height(2.dp))
        StartIoMrecAd(testTag = "settings_startio_mrec")
    }
}

@Composable
private fun AdStatusLine(
    label: String,
    value: String,
    highlight: Boolean = false
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (highlight) VerifiedGreen else MaterialTheme.colorScheme.onSurface
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
