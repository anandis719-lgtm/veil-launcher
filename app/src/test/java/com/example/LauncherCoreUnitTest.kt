package com.example

import com.example.ads.AdsState
import com.example.core.PinSecurityHelper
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
    fun `Steria banner slot only renders when ads are enabled and a tag is configured`() {
        assertFalse(AdsState().bannerReady)
        assertFalse(AdsState(enabled = true, bannerHtml = "   ").bannerReady)
        assertFalse(AdsState(enabled = false, bannerHtml = "<script>atOptions</script>").bannerReady)
        assertTrue(AdsState(enabled = true, bannerHtml = "<script>atOptions</script>").bannerReady)
    }
}
