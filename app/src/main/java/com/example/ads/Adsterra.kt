package com.example.ads

/**
 * Adsterra placement helpers.
 *
 * A dashboard banner snippet looks like:
 *   <script type="text/javascript">
 *     atOptions = { 'key' : '0123abcd...', 'format' : 'iframe', 'height' : 50, 'width' : 320, 'params' : {} };
 *     document.write('<scr' + 'ipt type="text/javascript" src="//www.highperformanceformat.com/0123abcd.../invoke.js"></scr' + 'ipt>');
 *   </script>
 *
 * [renderHtml] accepts either that full snippet (used verbatim, byte for byte) or the bare
 * zone key, which is wrapped into the standard 320x50 iframe invoke tag.
 */
object Adsterra {
    private const val INVOKE_HOST = "//www.highperformanceformat.com"

    private val srcKeyPattern = Regex("highperformanceformat\\.com/([A-Za-z0-9_-]+)/invoke\\.js")
    private val atOptionsKeyPattern = Regex("'key'\\s*:\\s*'([A-Za-z0-9_-]+)'")
    private val bareKeyPattern = Regex("^[A-Za-z0-9_-]{8,}$")

    fun extractKey(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""
        srcKeyPattern.find(trimmed)?.let { return it.groupValues[1] }
        atOptionsKeyPattern.find(trimmed)?.let { return it.groupValues[1] }
        return if (bareKeyPattern.matches(trimmed)) trimmed else ""
    }

    fun bannerTag(key: String, width: Int = AdConfig.BANNER_WIDTH, height: Int = AdConfig.BANNER_HEIGHT): String {
        val k = extractKey(key)
        if (k.isEmpty()) return ""
        return """
            <script type="text/javascript">
              atOptions = { 'key' : '$k', 'format' : 'iframe', 'height' : $height, 'width' : $width, 'params' : {} };
              document.write('<scr' + 'ipt type="text/javascript" src="$INVOKE_HOST/$k/invoke.js"></scr' + 'ipt>');
            </script>
        """.trimIndent()
    }

    /** Ready-to-render ad HTML: full snippet kept verbatim, bare key wrapped into the standard tag. */
    fun renderHtml(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith("<")) return trimmed
        return bannerTag(trimmed)
    }
}
