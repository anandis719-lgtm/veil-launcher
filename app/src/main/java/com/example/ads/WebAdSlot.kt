package com.example.ads

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.util.Locale

/**
 * Renders a raw Adsterra tag (script snippet) inside a transparent WebView.
 *
 * The WebView is sized to the zone's native dimensions times the computed scale, and the
 * document's viewport is set to the native width at that same initial scale. Adsterra's
 * invoker appends its iframe straight to `document.body`, so the whole viewport (including
 * the live iframe) scales together — a wrapper div around the pasted snippet would not
 * scale the script's own iframe. Tall zones are also capped by [maxSlotHeight].
 *
 * Navigation contract:
 *  - the ad document loads under the ad host's own https origin (not localhost), with a
 *    browser-like UA (WebView `; wv` marker removed), third-party cookies, mixed content and
 *    DOM storage enabled so Adsterra's invoker + iframe can run;
 *  - subframe loads/navigations on ad infrastructure stay inside the WebView;
 *  - a click that navigates the main frame (or a gesture-driven subframe to an external
 *    advertiser host) opens in the external browser instead, so the launcher never turns into
 *    a browser and the ad iframe is never mistaken for a click.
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

    val baseUrl = remember(html) { baseUrlFor(html) }
    val baseHost = remember(baseUrl) { Uri.parse(baseUrl).host?.lowercase(Locale.US).orEmpty() }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        val availableWidth = if (maxWidth.value.isFinite()) maxWidth.value else widthPx.toFloat()
        val widthScale = if (widthPx > 0) (availableWidth / widthPx).coerceAtMost(1f) else 1f
        val heightScale = if (heightPx > 0) (maxSlotHeight.value / heightPx).coerceAtMost(1f) else 1f
        val scale = minOf(widthScale, heightScale).coerceIn(0.1f, 1f)
        val slotWidth = (widthPx * scale).dp
        val slotHeight = (heightPx * scale).dp

        val document = remember(html, widthPx, heightPx, scale) {
            wrapAdDocument(html, widthPx, scale)
        }

        AndroidView(
            modifier = Modifier
                .width(slotWidth)
                .height(slotHeight)
                .testTag(testTag),
            factory = { ctx ->
                createAdWebView(ctx, baseUrl, baseHost, document)
            },
            update = { view ->
                if (view.tag != document) {
                    view.tag = document
                    view.loadDataWithBaseURL(baseUrl, document, "text/html", "utf-8", null)
                }
            },
            onRelease = { view ->
                runCatching {
                    view.stopLoading()
                    view.removeAllViews()
                    view.destroy()
                }
            }
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
private fun createAdWebView(
    ctx: Context,
    baseUrl: String,
    baseHost: String,
    document: String
): WebView {
    return WebView(ctx).apply {
        setBackgroundColor(Color.TRANSPARENT)
        isFocusable = false
        isFocusableInTouchMode = false
        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false
        overScrollMode = View.OVER_SCROLL_NEVER

        settings.apply {
            setSupportMultipleWindows(false)
            javaScriptEnabled = true
            domStorageEnabled = true
            @Suppress("DEPRECATION")
            databaseEnabled = true
            javaScriptCanOpenWindowsAutomatically = true
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            cacheMode = WebSettings.LOAD_DEFAULT
            loadsImagesAutomatically = true
            loadWithOverviewMode = false
            useWideViewPort = true
            builtInZoomControls = false
            displayZoomControls = false
            setSupportZoom(false)
            textZoom = 100
            allowFileAccess = false
            allowContentAccess = false
            val rawUa = userAgentString.orEmpty()
            userAgentString = rawUa
                .replace(Regex(";\\s*wv\\b"), "")
                .replace(Regex("\\s*Version/4\\.0"), "")
        }

        val cookies = CookieManager.getInstance()
        cookies.setAcceptCookie(true)
        cookies.setAcceptThirdPartyCookies(this, true)

        webChromeClient = WebChromeClient()
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val uri = request.url ?: return false
                val scheme = uri.scheme?.lowercase(Locale.US).orEmpty()
                if (scheme != "http" && scheme != "https") return false
                val host = uri.host?.lowercase(Locale.US).orEmpty()

                if (request.isForMainFrame) {
                    openExternally(view.context, uri)
                    return true
                }
                if (request.hasGesture() && !isAdInfrastructure(host, baseHost)) {
                    openExternally(view.context, uri)
                    return true
                }
                return false
            }
        }

        tag = document
        loadDataWithBaseURL(baseUrl, document, "text/html", "utf-8", null)
    }
}

private fun openExternally(context: Context, uri: Uri) {
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

private val FIRST_URL_HOST = Regex("""(?:https?:)?//([A-Za-z0-9.-]+\.[A-Za-z]{2,})""")
private const val FALLBACK_BASE_URL = "https://bancadeltempoidea.org/"

private fun baseUrlFor(html: String): String {
    val host = FIRST_URL_HOST.find(html)?.groupValues?.get(1)?.lowercase(Locale.US)
    return if (!host.isNullOrEmpty()) "https://$host/" else FALLBACK_BASE_URL
}

private val AD_INFRASTRUCTURE_HOSTS = listOf(
    "bancadeltempoidea.org",
    "highperformanceformat.com",
    "protrafficinspector.com",
    "zoologyfibre.com",
    "static.nresystems.com"
)

private fun isAdInfrastructure(host: String, baseHost: String): Boolean {
    if (host.isEmpty()) return true
    if (baseHost.isNotEmpty() && (host == baseHost || host.endsWith(".$baseHost"))) return true
    return AD_INFRASTRUCTURE_HOSTS.any { allowed ->
        host == allowed || host.endsWith(".$allowed")
    }
}

private val VIEWPORT_META = Regex("(?i)<meta[^>]*name\\s*=\\s*['\"]viewport['\"][^>]*>")
private val HEAD_OPEN = Regex("(?i)<head(?:\\s[^>]*)?>")

private fun wrapAdDocument(
    html: String,
    widthPx: Int,
    scale: Float
): String {
    val scaleText = String.format(Locale.US, "%.4f", scale)
    val viewport = "<meta name=\"viewport\" content=\"width=${widthPx}, initial-scale=$scaleText\">"
    val style = "<style>html,body{margin:0;padding:0;background:transparent;overflow:hidden;}</style>"
    if (html.contains("<html", ignoreCase = true)) {
        return when {
            VIEWPORT_META.containsMatchIn(html) ->
                VIEWPORT_META.replace(html) { viewport }
            HEAD_OPEN.containsMatchIn(html) ->
                HEAD_OPEN.replace(html) { match -> match.value + viewport + style }
            else -> viewport + style + html
        }
    }
    return """
        <!doctype html>
        <html><head><meta charset="utf-8">$viewport$style</head><body>$html</body></html>
    """.trimIndent()
}
