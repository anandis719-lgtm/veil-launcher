package com.example.ads

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/**
 * Renders a raw ad tag (script / iframe snippet) inside a transparent WebView.
 *
 * Tag clicks leave the launcher via an external browser intent instead of
 * loading the advertiser page inline, so the launcher never becomes a browser.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WebAdSlot(
    html: String,
    modifier: Modifier = Modifier,
    height: Dp = AdConfig.BANNER_HEIGHT_DP.dp,
    testTag: String = "adsterra_ad_slot"
) {
    if (html.isBlank()) return

    val document = remember(html) { wrapAdDocument(html) }

    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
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
                tag = html
                loadDataWithBaseURL(BASE_URL, document, "text/html", "utf-8", null)
            }
        },
        update = { view ->
            if (view.tag != html) {
                view.tag = html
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

private const val BASE_URL = "https://localhost/"

private fun wrapAdDocument(html: String): String {
    if (html.contains("<html", ignoreCase = true)) return html
    return """
        <!doctype html>
        <html><head><meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1">
        <style>
          html,body{margin:0;padding:0;background:transparent;overflow:hidden;}
          body{display:flex;align-items:center;justify-content:center;}
        </style>
        </head><body>$html</body></html>
    """.trimIndent()
}
