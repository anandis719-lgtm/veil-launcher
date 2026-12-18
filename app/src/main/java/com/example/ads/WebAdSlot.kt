package com.example.ads

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.util.Locale

/**
 * Renders a raw Adsterra tag (script snippet) inside a transparent WebView.
 *
 * The WebView is sized to the zone's native px dimensions, then uniformly scaled down with CSS
 * `transform` so a 468×60, 300×250, 160×300 or 160×600 zone fits the available width without
 * cropping or horizontal scrolling. Tall zones are also capped by [maxSlotHeight].
 *
 * Tag clicks leave the launcher via an external browser intent instead of loading the
 * advertiser page inline, so the launcher never becomes a browser.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebAdSlot(
    html: String,
    modifier: Modifier = Modifier,
    widthPx: Int = 320,
    heightPx: Int = 50,
    maxSlotHeight: Dp = 640.dp,
    testTag: String = "adsterra_ad_slot"
) {
    if (html.isBlank()) return

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val availableWidth = maxWidth.value
        val widthScale = if (widthPx > 0) (availableWidth / widthPx).coerceAtMost(1f) else 1f
        val heightScale = if (heightPx > 0) (maxSlotHeight.value / heightPx).coerceAtMost(1f) else 1f
        val scale = minOf(widthScale, heightScale).coerceIn(0.1f, 1f)
        val slotHeight = (heightPx * scale).dp

        val document = remember(html, widthPx, heightPx, scale) {
            wrapAdDocument(html, widthPx, heightPx, scale)
        }

        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .height(slotHeight)
                .testTag(testTag),
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(Color.TRANSPARENT)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadWithOverviewMode = false
                    settings.useWideViewPort = true
                    settings.builtInZoomControls = false
                    settings.displayZoomControls = false
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest
                        ): Boolean {
                            val url = request.url?.toString().orEmpty()
                            if (url.startsWith("http://") || url.startsWith("https://")) {
                                runCatching {
                                    view.context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                    )
                                }
                            }
                            return true
                        }
                    }
                    tag = document
                    loadDataWithBaseURL(BASE_URL, document, "text/html", "utf-8", null)
                }
            },
            update = { view ->
                if (view.tag != document) {
                    view.tag = document
                    view.loadDataWithBaseURL(BASE_URL, document, "text/html", "utf-8", null)
                }
            },
            onRelease = { view ->
                runCatching {
                    view.stopLoading()
                    view.destroy()
                }
            }
        )
    }
}

private const val BASE_URL = "https://localhost/"

private fun wrapAdDocument(
    html: String,
    widthPx: Int,
    heightPx: Int,
    scale: Float
): String {
    if (html.contains("<html", ignoreCase = true)) return html
    val scaleText = String.format(Locale.US, "%.4f", scale)
    val scaledWidth = (widthPx * scale).toInt().coerceAtLeast(1)
    val scaledHeight = (heightPx * scale).toInt().coerceAtLeast(1)
    return """
        <!doctype html>
        <html><head><meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <style>
          html,body{margin:0;padding:0;background:transparent;overflow:hidden;}
          #adbox{width:${scaledWidth}px;height:${scaledHeight}px;margin:0 auto;overflow:hidden;}
          #adscale{width:${widthPx}px;height:${heightPx}px;transform:scale($scaleText);transform-origin:top left;}
        </style>
        </head><body><div id="adbox"><div id="adscale">$html</div></div></body></html>
    """.trimIndent()
}
