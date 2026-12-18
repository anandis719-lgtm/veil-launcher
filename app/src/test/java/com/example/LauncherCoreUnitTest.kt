package com.example

import com.example.ads.AdsState
import com.example.ads.Adsterra
import com.example.core.PinSecurityHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherCoreUnitTest {

    @Test
    fun `PIN hashing verifies matching PIN and rejects wrong PIN`() {
        val (salt, hash) = PinSecurityHelper.hashPin("4829")
        assertTrue(PinSecurityHelper.verifyPin("4829", salt, hash))
        assertFalse(PinSecurityHelper.verifyPin("0000", salt, hash))
        assertFalse(PinSecurityHelper.verifyPin("4829", "", hash))
    }

    @Test
    fun `Adsterra zone key is extracted from a pasted dashboard snippet`() {
        val snippet = """
            <script type="text/javascript">
              atOptions = { 'key' : '3f9a1c2b7d8e4f60a1b2c3d4e5f60718', 'format' : 'iframe', 'height' : 50, 'width' : 320, 'params' : {} };
              document.write('<scr' + 'ipt type="text/javascript" src="//www.highperformanceformat.com/3f9a1c2b7d8e4f60a1b2c3d4e5f60718/invoke.js"></scr' + 'ipt>');
            </script>
        """.trimIndent()
        assertEquals("3f9a1c2b7d8e4f60a1b2c3d4e5f60718", Adsterra.extractKey(snippet))
        assertEquals("3f9a1c2b7d8e4f60a1b2c3d4e5f60718", Adsterra.extractKey("3f9a1c2b7d8e4f60a1b2c3d4e5f60718"))
        assertEquals("", Adsterra.extractKey("not a key"))
        assertEquals("", Adsterra.extractKey(""))
    }

    @Test
    fun `Bare Adsterra key is wrapped into the standard 320x50 invoke tag`() {
        val key = "3f9a1c2b7d8e4f60a1b2c3d4e5f60718"
        val tag = Adsterra.renderHtml(key)
        assertTrue(tag.contains("atOptions"))
        assertTrue(tag.contains("'key' : '$key'"))
        assertTrue(tag.contains("'width' : 320"))
        assertTrue(tag.contains("'height' : 50"))
        assertTrue(tag.contains("highperformanceformat.com/$key/invoke.js"))
    }

    @Test
    fun `Full Adsterra snippet is rendered verbatim without re-wrapping`() {
        val snippet = "<script src=\"//example.invalid/invoke.js\"></script>"
        assertEquals(snippet, Adsterra.renderHtml(snippet))
    }

    @Test
    fun `Adsterra banner slot only renders when ads are enabled and a zone resolves`() {
        assertFalse(AdsState().bannerReady)
        assertFalse(AdsState(enabled = true, bannerInput = "   ").bannerReady)
        assertFalse(AdsState(enabled = true, bannerInput = "not a key").bannerReady)
        assertFalse(AdsState(enabled = false, bannerInput = "3f9a1c2b7d8e4f60a1b2c3d4e5f60718").bannerReady)
        val live = AdsState(enabled = true, bannerInput = "3f9a1c2b7d8e4f60a1b2c3d4e5f60718")
        assertTrue(live.bannerReady)
        assertEquals("3f9a1c2b7d8e4f60a1b2c3d4e5f60718", live.bannerKey)
    }
}
