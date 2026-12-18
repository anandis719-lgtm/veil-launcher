package com.example.ads

/**
 * Adsterra placement helpers.
 *
 * Operator-supplied banner snippet looks like:
 *   <script type="text/javascript">
 *     atOptions = { 'key' : 'c48cac3d...', 'format' : 'iframe', 'height' : 50, 'width' : 320, 'params' : {} };
 *   </script>
 *   <script type="text/javascript" src="https://bancadeltempoidea.org/22/c48cac3d.../invoke.js"></script>
 *
 * [renderHtml] accepts either a full snippet (kept verbatim), a full invoke URL, or the bare
 * zone key. Bare keys/URLs are rebuilt into the operator's exact two-script tag with the
 * dimensions of the placement that requested them.
 */
object Adsterra {
    private val hostKeyPatterns = listOf(
        Regex("bancadeltempoidea\\.org/(?:22/)?([A-Za-z0-9_-]+)(?:/invoke\\.js)?"),
        Regex("highperformanceformat\\.com/([A-Za-z0-9_-]+)/invoke\\.js")
    )
    private val atOptionsKeyPattern = Regex("'key'\\s*:\\s*'([A-Za-z0-9_-]+)'")
    private val doubleQuotedKeyPattern = Regex("\"key\"\\s*:\\s*\"([A-Za-z0-9_-]+)\"")
    private val bareKeyPattern = Regex("^[A-Za-z0-9_-]{8,}$")

    fun extractKey(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""
        for (pattern in hostKeyPatterns) {
            pattern.find(trimmed)?.let { return it.groupValues[1] }
        }
        atOptionsKeyPattern.find(trimmed)?.let { return it.groupValues[1] }
        doubleQuotedKeyPattern.find(trimmed)?.let { return it.groupValues[1] }
        return if (bareKeyPattern.matches(trimmed)) trimmed else ""
    }

    fun bannerTag(
        key: String,
        width: Int = 320,
        height: Int = 50
    ): String {
        val k = extractKey(key)
        if (k.isEmpty()) return ""
        return """
            <script type="text/javascript">
                atOptions = {
                    'key' : '$k',
                    'format' : 'iframe',
                    'height' : $height,
                    'width' : $width,
                    'params' : {}
                };
            </script>
            <script data-cfasync="false" type="text/javascript" src="${AdConfig.INVOKE_HOST}/$k/invoke.js"></script>
        """.trimIndent()
    }

    /** Ready-to-render ad HTML: full snippet kept verbatim, bare key/URL rebuilt at the given size. */
    fun renderHtml(
        input: String,
        width: Int = 320,
        height: Int = 50
    ): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith("<")) return trimmed
        val key = extractKey(trimmed)
        if (key.isEmpty()) return ""
        return bannerTag(key, width, height)
    }
}
