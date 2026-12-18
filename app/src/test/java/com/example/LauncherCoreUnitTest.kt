package com.example

import com.example.ads.AdConfig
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
              atOptions = {
                'key' : 'c48cac3d5c97c3626726018498e6bf08',
                'format' : 'iframe',
                'height' : 50,
                'width' : 320,
                'params' : {}
              };
            </script>
            <script type="text/javascript" src="https://bancadeltempoidea.org/22/c48cac3d5c97c3626726018498e6bf08/invoke.js"></script>
        """.trimIndent()
        assertEquals("c48cac3d5c97c3626726018498e6bf08", Adsterra.extractKey(snippet))
        assertEquals("c48cac3d5c97c3626726018498e6bf08", Adsterra.extractKey("c48cac3d5c97c3626726018498e6bf08"))
        assertEquals(
            "c48cac3d5c97c3626726018498e6bf08",
            Adsterra.extractKey("https://bancadeltempoidea.org/22/c48cac3d5c97c3626726018498e6bf08/invoke.js")
        )
        assertEquals(
            "c48cac3d5c97c3626726018498e6bf08",
            Adsterra.extractKey("https://bancadeltempoidea.org/22/c48cac3d5c97c3626726018498e6bf08")
        )
        assertEquals("", Adsterra.extractKey("not a key"))
        assertEquals("", Adsterra.extractKey(""))
    }

    @Test
    fun `all five operator zones parse with their supplied dimensions`() {
        val expected = mapOf(
            AdConfig.AdPlacement.HOME_HEADER to ("8b6303db3a6e6d7eaea7ee3d1daddf9a" to (468 to 60)),
            AdConfig.AdPlacement.HOME_DOCK to ("c48cac3d5c97c3626726018498e6bf08" to (320 to 50)),
            AdConfig.AdPlacement.HOME_INLINE to ("a5630ffe8d9998f227756a109dd8c7fc" to (300 to 250)),
            AdConfig.AdPlacement.DRAWER_TOP to ("2107ba182e91d0c3d90945e37f50193e" to (160 to 300)),
            AdConfig.AdPlacement.SETTINGS_TOWER to ("5e0f41635e63845ac1889a8bece09ef7" to (160 to 600))
        )
        assertEquals(5, AdConfig.AdPlacement.entries.size)
        assertEquals(expected.keys, AdConfig.AdPlacement.entries.toSet())
        expected.forEach { (placement, pair) ->
            assertEquals(pair.first, placement.zoneKey)
            assertEquals(pair.second.first, placement.width)
            assertEquals(pair.second.second, placement.height)
            assertEquals(pair.first, Adsterra.extractKey(placement.defaultInput))
        }
        assertEquals(5, AdConfig.AdPlacement.entries.map { it.zoneKey }.toSet().size)
        assertEquals(5, AdConfig.AdPlacement.entries.map { it.slotId }.toSet().size)
    }

    @Test
    fun `Bare Adsterra key is wrapped into the bancadeltempoidea zone tag`() {
        val key = "c48cac3d5c97c3626726018498e6bf08"
        val tag = Adsterra.renderHtml(key)
        assertTrue(tag.contains("atOptions"))
        assertTrue(tag.contains("'key' : '$key'"))
        assertTrue(tag.contains("'width' : 320"))
        assertTrue(tag.contains("'height' : 50"))
        assertTrue(tag.contains("src=\"https://bancadeltempoidea.org/22/$key\""))
        assertFalse(tag.contains("/invoke.js"))

        val custom = Adsterra.renderHtml(key, width = 468, height = 60)
        assertTrue(custom.contains("'width' : 468"))
        assertTrue(custom.contains("'height' : 60"))
        assertTrue(custom.contains("src=\"https://bancadeltempoidea.org/22/$key\""))
    }

    @Test
    fun `Full Adsterra snippet is rendered verbatim without re-wrapping`() {
        val snippet = "<script src=\"//bancadeltempoidea.org/22/abc/invoke.js\"></script>"
        assertEquals(snippet, Adsterra.renderHtml(snippet))
    }

    @Test
    fun `Every built-in zone renders its own key and dimensions`() {
        val live = AdsState(enabled = true)
        assertEquals(5, live.readyPlacements.size)
        AdConfig.AdPlacement.entries.forEach { placement ->
            assertTrue(live.readyFor(placement))
            val html = live.htmlFor(placement)
            assertTrue(html.contains("'key' : '${placement.zoneKey}'"))
            assertTrue(html.contains("'width' : ${placement.width}"))
            assertTrue(html.contains("'height' : ${placement.height}"))
            assertTrue(html.contains("src=\"https://bancadeltempoidea.org/22/${placement.zoneKey}\""))
            assertFalse(html.contains("/invoke.js"))
            assertEquals(placement.zoneKey, live.keyFor(placement))
        }
    }

    @Test
    fun `Adsterra slots only render when ads are enabled and a zone resolves`() {
        val off = AdsState(enabled = false)
        assertFalse(off.anyReady)
        AdConfig.AdPlacement.entries.forEach { placement ->
            assertFalse(off.readyFor(placement))
            assertEquals("", off.htmlFor(placement))
        }

        val badOverride = AdsState(
            enabled = true,
            zoneInputs = mapOf(AdConfig.AdPlacement.HOME_HEADER to "not a key")
        )
        assertFalse(badOverride.readyFor(AdConfig.AdPlacement.HOME_HEADER))
        assertTrue(badOverride.readyFor(AdConfig.AdPlacement.HOME_DOCK))
        assertEquals(4, badOverride.readyPlacements.size)

        val blankOverride = AdsState(
            enabled = true,
            zoneInputs = mapOf(AdConfig.AdPlacement.HOME_DOCK to "   ")
        )
        assertEquals(
            AdConfig.AdPlacement.HOME_DOCK.zoneKey,
            blankOverride.keyFor(AdConfig.AdPlacement.HOME_DOCK)
        )
    }
}
