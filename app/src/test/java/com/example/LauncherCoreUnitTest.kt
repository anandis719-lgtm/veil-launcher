package com.example

import com.example.ads.AdPacingPolicy
import com.example.ads.StartIoAdCenterState
import com.example.ads.StartIoAdManager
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
    fun `Start_io App ID and rewarded ad-free window behave accurately`() {
        assertEquals("211624780", StartIoAdManager.APP_ID)
        val activeState = StartIoAdCenterState(adFreeUntilMs = 2_000L)
        assertTrue(activeState.isBannerAdFreeActive(nowMs = 1_500L))
        assertFalse(activeState.isBannerAdFreeActive(nowMs = 2_000L))
    }

    @Test
    fun `AdPacingPolicy enforces 15 ads per day max and prevents back-to-back ads`() {
        val day = "2026-12-17"
        val t0 = 1_000_000L

        // First ad of the day is allowed
        assertTrue(AdPacingPolicy.canShowAutoFullscreenAd(day, day, 0, 0L, t0))

        // Immediate back-to-back ad (5 min later) is blocked
        assertFalse(AdPacingPolicy.canShowAutoFullscreenAd(day, day, 1, t0, t0 + 5 * 60_000L))

        // Allowed again once cooldown (45 min) has passed
        assertTrue(
            AdPacingPolicy.canShowAutoFullscreenAd(
                day,
                day,
                1,
                t0,
                t0 + AdPacingPolicy.MIN_INTERVAL_MS
            )
        )

        // Blocked completely once 15 ads have already been shown today
        assertFalse(
            AdPacingPolicy.canShowAutoFullscreenAd(
                day,
                day,
                15,
                t0,
                t0 + AdPacingPolicy.MIN_INTERVAL_MS * 2
            )
        )

        // Resets cleanly on a new calendar day once cooldown has passed
        assertTrue(
            AdPacingPolicy.canShowAutoFullscreenAd(
                "2026-12-16",
                day,
                15,
                t0,
                t0 + AdPacingPolicy.MIN_INTERVAL_MS
            )
        )

        // App-Open system always prioritizes Video Ads across the 15/day quota
        assertEquals(AdPacingPolicy.FullscreenAdKind.VIDEO, AdPacingPolicy.nextAdKind(0))
        assertEquals(AdPacingPolicy.FullscreenAdKind.VIDEO, AdPacingPolicy.nextAdKind(1))
        assertEquals(AdPacingPolicy.FullscreenAdKind.VIDEO, AdPacingPolicy.nextAdKind(2))
    }

    @Test
    fun `Ad that failed to display does NOT count toward 15-day quota or cooldown`() {
        val day = "2026-12-17"
        val t0 = 5_000_000L

        // Ad failed / adNotDisplayed -> must remain 0/15 and cooldown untouched (0L)
        val (countAfterFail, lastTsAfterFail) = AdPacingPolicy.recordDisplayOutcome(
            wasDisplayed = false,
            currentDayCount = 0,
            lastShownAtMs = 0L,
            nowMs = t0
        )
        assertEquals(0, countAfterFail)
        assertEquals(0L, lastTsAfterFail)
        assertTrue(AdPacingPolicy.canShowAutoFullscreenAd(day, day, countAfterFail, lastTsAfterFail, t0 + 1_000L))

        // Only confirmed adDisplayed increments count and sets cooldown timestamp
        val (countAfterShown, lastTsAfterShown) = AdPacingPolicy.recordDisplayOutcome(
            wasDisplayed = true,
            currentDayCount = countAfterFail,
            lastShownAtMs = lastTsAfterFail,
            nowMs = t0 + 2_000L
        )
        assertEquals(1, countAfterShown)
        assertEquals(t0 + 2_000L, lastTsAfterShown)
        assertFalse(AdPacingPolicy.canShowAutoFullscreenAd(day, day, countAfterShown, lastTsAfterShown, t0 + 60_000L))
    }
}
