package com.example.ui.components

import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ads.StartIoAdManager
import com.startapp.sdk.ads.banner.Banner
import com.startapp.sdk.ads.banner.BannerListener
import com.startapp.sdk.ads.banner.Mrec
import com.startapp.sdk.ads.nativead.NativeAdDetails
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private fun dpToPx(context: android.content.Context, dp: Int): Int {
    return TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        dp.toFloat(),
        context.resources.displayMetrics
    ).roundToInt()
}

@Composable
fun StartIoBannerAd(
    modifier: Modifier = Modifier,
    testTag: String = "startio_banner_ad"
) {
    val adState by StartIoAdManager.state.collectAsStateWithLifecycle()
    var bannerViewRef by remember { mutableStateOf<Banner?>(null) }
    var adLoaded by remember(adState.testAdsEnabled, adState.retryEpoch) { mutableStateOf(false) }
    var retryTick by remember(adState.testAdsEnabled, adState.retryEpoch) { mutableStateOf(0) }

    // Recreate the Banner view after cooldown on real devices because Start.io BannerStandard sets callbackSent=true permanently after a failure
    LaunchedEffect(retryTick, adState.bannerCooldownUntilMs) {
        if (retryTick > 0 && !adLoaded) {
            val waitMs = (adState.bannerCooldownUntilMs - System.currentTimeMillis()).coerceAtLeast(15_000L)
            delay(waitMs + 250L)
            if (!adLoaded) {
                StartIoAdManager.retryBannerOnly()
            }
        }
    }

    DisposableEffect(adState.testAdsEnabled, adState.retryEpoch) {
        onDispose {
            runCatching { bannerViewRef?.hideBanner() }
            bannerViewRef = null
        }
    }

    key(adState.testAdsEnabled, adState.retryEpoch) {
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxWidth()
                .testTag(testTag)
        ) {
            val availableWidth = maxWidth
            // Start.io standard Banner requires >= 320x50 dp
            if (availableWidth >= 320.dp) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(width = 320.dp, height = 50.dp)
                ) {
                    if (adState.sdkInitialized && adState.inlineLoadAuthorized) {
                        AndroidView(
                            factory = { ctx ->
                                val wPx = dpToPx(ctx, 320)
                                val hPx = dpToPx(ctx, 50)
                                lateinit var banner: Banner
                                banner = Banner(
                                    ctx,
                                    StartIoAdManager.createAdPreferences(),
                                    object : BannerListener {
                                        override fun onReceiveAd(view: View?) {
                                            adLoaded = true
                                            banner.visibility = View.VISIBLE
                                            runCatching { banner.showBanner() }
                                            banner.requestLayout()
                                            StartIoAdManager.updateBannerStatus("Loaded")
                                        }

                                        override fun onFailedToReceiveAd(view: View?) {
                                            adLoaded = false
                                            val err = (view as? Banner)?.errorMessage ?: banner.errorMessage
                                            StartIoAdManager.recordBannerNoFill(err)
                                            retryTick++
                                        }

                                        override fun onImpression(view: View?) {
                                            StartIoAdManager.recordBannerImpression(ctx)
                                        }

                                        override fun onClick(view: View?) {
                                            StartIoAdManager.updateBannerStatus("Clicked")
                                        }
                                    }
                                ).apply {
                                    layoutParams = ViewGroup.LayoutParams(wPx, hPx)
                                    minimumWidth = wPx
                                    minimumHeight = hPx
                                }
                                bannerViewRef = banner
                                banner
                            },
                            modifier = Modifier.size(width = 320.dp, height = 50.dp)
                        )
                    }

                    if (!adLoaded) {
                        Surface(
                            onClick = { StartIoAdManager.retryBannerOnly() },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(width = 320.dp, height = 50.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                                Text(
                                    text = when {
                                        !adState.sdkInitialized -> "Ad slot initializing…"
                                        !adState.inlineLoadAuthorized -> "Start.io Banner • Tap to load"
                                        else -> "Ad • ${adState.bannerStatus} (Tap to reload)"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    onClick = { StartIoAdManager.retryBannerOnly() },
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
                        Text(
                            text = "Banner slot requires 320dp width (${availableWidth.value.toInt()}dp available)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StartIoMrecAd(
    modifier: Modifier = Modifier,
    testTag: String = "startio_mrec_ad"
) {
    val adState by StartIoAdManager.state.collectAsStateWithLifecycle()
    var mrecViewRef by remember { mutableStateOf<Mrec?>(null) }
    var adLoaded by remember(adState.testAdsEnabled, adState.retryEpoch) { mutableStateOf(false) }
    var retryTick by remember(adState.testAdsEnabled, adState.retryEpoch) { mutableStateOf(0) }

    LaunchedEffect(retryTick, adState.mrecCooldownUntilMs) {
        if (retryTick > 0 && !adLoaded) {
            val waitMs = (adState.mrecCooldownUntilMs - System.currentTimeMillis()).coerceAtLeast(15_000L)
            delay(waitMs + 250L)
            if (!adLoaded) {
                StartIoAdManager.retryMrecOnly()
            }
        }
    }

    DisposableEffect(adState.testAdsEnabled, adState.retryEpoch) {
        onDispose {
            runCatching { mrecViewRef?.hideBanner() }
            mrecViewRef = null
        }
    }

    key(adState.testAdsEnabled, adState.retryEpoch) {
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxWidth()
                .testTag(testTag)
        ) {
            val availableWidth = maxWidth
            // Start.io MREC strictly requires 300x250 dp
            if (availableWidth >= 300.dp) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(width = 300.dp, height = 250.dp)
                ) {
                    if (adState.sdkInitialized && adState.inlineLoadAuthorized) {
                        AndroidView(
                            factory = { ctx ->
                                val wPx = dpToPx(ctx, 300)
                                val hPx = dpToPx(ctx, 250)
                                lateinit var mrec: Mrec
                                val listener = object : BannerListener {
                                    override fun onReceiveAd(view: View?) {
                                        adLoaded = true
                                        mrec.visibility = View.VISIBLE
                                        runCatching { mrec.showBanner() }
                                        mrec.requestLayout()
                                        StartIoAdManager.updateMrecStatus("Loaded (300×250)")
                                    }

                                    override fun onFailedToReceiveAd(view: View?) {
                                        adLoaded = false
                                        val err = (view as? Mrec)?.errorMessage ?: mrec.errorMessage
                                        StartIoAdManager.recordMrecNoFill(err)
                                        retryTick++
                                    }

                                    override fun onImpression(view: View?) {
                                        StartIoAdManager.updateMrecStatus("Impression recorded")
                                    }

                                    override fun onClick(view: View?) {
                                        StartIoAdManager.updateMrecStatus("Clicked")
                                    }
                                }
                                val prefs = StartIoAdManager.createAdPreferences()
                                mrec = if (ctx is android.app.Activity) {
                                    Mrec(ctx, prefs, listener)
                                } else {
                                    @Suppress("DEPRECATION")
                                    Mrec(ctx, prefs, listener)
                                }
                                mrec.apply {
                                    layoutParams = ViewGroup.LayoutParams(wPx, hPx)
                                    minimumWidth = wPx
                                    minimumHeight = hPx
                                }
                                mrecViewRef = mrec
                                mrec
                            },
                            modifier = Modifier.size(width = 300.dp, height = 250.dp)
                        )
                    }

                    if (!adLoaded) {
                        Surface(
                            onClick = { StartIoAdManager.retryMrecOnly() },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(width = 300.dp, height = 250.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = when {
                                        !adState.sdkInitialized -> "MREC initializing…"
                                        !adState.inlineLoadAuthorized -> "MREC (300×250) • Tap to load"
                                        else -> "MREC (300×250) • ${adState.mrecStatus}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else {
                Surface(
                    onClick = { StartIoAdManager.retryMrecOnly() },
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "MREC (300×250) needs 300dp width (${availableWidth.value.toInt()}dp available)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StartIoNativeAdCard(
    nativeAd: NativeAdDetails?,
    nativeStatus: String,
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val surfaceArgb = MaterialTheme.colorScheme.surfaceVariant.toArgb()
    val onSurfaceArgb = MaterialTheme.colorScheme.onSurface.toArgb()
    val secondaryTextArgb = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val primaryArgb = MaterialTheme.colorScheme.primary.toArgb()
    val onPrimaryArgb = MaterialTheme.colorScheme.onPrimary.toArgb()

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("startio_native_ad_card")
    ) {
        if (nativeAd == null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Native Ad Slot",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "Status: $nativeStatus",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = onRefreshClick,
                    modifier = Modifier.testTag("refresh_native_ad_button")
                ) {
                    Text("Load")
                }
            }
        } else {
            Column(modifier = Modifier.padding(10.dp)) {
                AndroidView(
                    factory = { ctx ->
                        val minHPx = dpToPx(ctx, 72)

                        val root = LinearLayout(ctx).apply {
                            orientation = LinearLayout.HORIZONTAL
                            gravity = Gravity.CENTER_VERTICAL
                            minimumHeight = minHPx
                            setPadding(dpToPx(ctx, 10), dpToPx(ctx, 10), dpToPx(ctx, 10), dpToPx(ctx, 10))
                            background = GradientDrawable().apply {
                                setColor(surfaceArgb)
                                cornerRadius = dpToPx(ctx, 12).toFloat()
                            }
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            )
                        }

                        val iconView = ImageView(ctx).apply {
                            id = View.generateViewId()
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            layoutParams = LinearLayout.LayoutParams(dpToPx(ctx, 52), dpToPx(ctx, 52)).apply {
                                marginEnd = dpToPx(ctx, 12)
                            }
                        }

                        val textCol = LinearLayout(ctx).apply {
                            orientation = LinearLayout.VERTICAL
                            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                        }

                        val badgeView = TextView(ctx).apply {
                            text = "AD • SPONSORED"
                            textSize = 10f
                            setTextColor(primaryArgb)
                        }

                        val titleView = TextView(ctx).apply {
                            id = View.generateViewId()
                            textSize = 14f
                            maxLines = 1
                            ellipsize = TextUtils.TruncateAt.END
                            setTextColor(onSurfaceArgb)
                        }

                        val descView = TextView(ctx).apply {
                            id = View.generateViewId()
                            textSize = 12f
                            maxLines = 2
                            ellipsize = TextUtils.TruncateAt.END
                            setTextColor(secondaryTextArgb)
                        }

                        textCol.addView(badgeView)
                        textCol.addView(titleView)
                        textCol.addView(descView)

                        val ctaButton = Button(ctx).apply {
                            id = View.generateViewId()
                            textSize = 12f
                            isAllCaps = false
                            setTextColor(onPrimaryArgb)
                            background = GradientDrawable().apply {
                                setColor(primaryArgb)
                                cornerRadius = dpToPx(ctx, 18).toFloat()
                            }
                            setPadding(dpToPx(ctx, 14), dpToPx(ctx, 6), dpToPx(ctx, 14), dpToPx(ctx, 6))
                            layoutParams = LinearLayout.LayoutParams(
                                ViewGroup.LayoutParams.WRAP_CONTENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT
                            ).apply {
                                marginStart = dpToPx(ctx, 8)
                            }
                        }

                        root.addView(iconView)
                        root.addView(textCol)
                        root.addView(ctaButton)
                        root.tag = listOf(iconView, titleView, descView, ctaButton)
                        root
                    },
                    update = { root ->
                        @Suppress("UNCHECKED_CAST")
                        val views = root.tag as List<View>
                        val iconView = views[0] as ImageView
                        val titleView = views[1] as TextView
                        val descView = views[2] as TextView
                        val ctaButton = views[3] as Button

                        titleView.text = nativeAd.title.ifBlank { "Recommended App" }
                        descView.text = nativeAd.description
                        val bitmap = nativeAd.secondaryImageBitmap ?: nativeAd.imageBitmap
                        if (bitmap != null) {
                            iconView.visibility = View.VISIBLE
                            iconView.setImageBitmap(bitmap)
                        } else {
                            iconView.visibility = View.GONE
                        }
                        ctaButton.text = nativeAd.callToAction.takeIf { it.isNotBlank() } ?: "Open"

                        // Register interaction only after Android layout assigns non-zero bounds
                        root.post {
                            if (root.isAttachedToWindow && root.width > 0 && root.height > 0) {
                                runCatching {
                                    nativeAd.registerViewForInteraction(root, listOf(ctaButton, root))
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Start.io Native Ad • $nativeStatus",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = onRefreshClick) {
                        Text("Refresh")
                    }
                }
            }
        }
    }
}
