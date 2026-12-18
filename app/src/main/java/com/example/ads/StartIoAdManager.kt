package com.example.ads

import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import com.example.BuildConfig
import com.example.R
import com.startapp.sdk.ads.nativead.NativeAdDetails
import com.startapp.sdk.ads.nativead.NativeAdPreferences
import com.startapp.sdk.ads.nativead.StartAppNativeAd
import com.startapp.sdk.ads.splash.SplashConfig
import com.startapp.sdk.adsbase.Ad
import com.startapp.sdk.adsbase.StartAppAd
import com.startapp.sdk.adsbase.StartAppSDK
import com.startapp.sdk.adsbase.adlisteners.AdDisplayListener
import com.startapp.sdk.adsbase.adlisteners.AdEventListener
import com.startapp.sdk.adsbase.model.AdPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

object AdPacingPolicy {
    enum class FullscreenAdKind { VIDEO, INTERSTITIAL }

    const val MAX_DAILY_FULLSCREEN_ADS = 15
    const val COOLDOWN_MINUTES = 45
    const val MIN_INTERVAL_MS = COOLDOWN_MINUTES * 60_000L

    fun nextAdKind(dailyShown: Int): FullscreenAdKind {
        return FullscreenAdKind.VIDEO
    }

    fun dayKey(nowMs: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", year, month, day)
    }

    fun effectiveCountToday(lastDayKey: String, currentDayKey: String, storedCount: Int): Int {
        return if (lastDayKey == currentDayKey) storedCount.coerceAtLeast(0) else 0
    }

    fun canShowAutoFullscreenAd(
        lastDayKey: String,
        currentDayKey: String,
        storedCount: Int,
        lastShownAtMs: Long,
        nowMs: Long
    ): Boolean {
        val countToday = effectiveCountToday(lastDayKey, currentDayKey, storedCount)
        if (countToday >= MAX_DAILY_FULLSCREEN_ADS) return false
        if (lastShownAtMs <= 0L) return true
        return (nowMs - lastShownAtMs) >= MIN_INTERVAL_MS
    }

    fun nextEligibleAtMs(
        lastDayKey: String,
        currentDayKey: String,
        storedCount: Int,
        lastShownAtMs: Long
    ): Long {
        val countToday = effectiveCountToday(lastDayKey, currentDayKey, storedCount)
        if (countToday >= MAX_DAILY_FULLSCREEN_ADS) {
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis
        }
        return if (lastShownAtMs <= 0L) 0L else lastShownAtMs + MIN_INTERVAL_MS
    }

    /**
     * Only counts an ad as valid toward the 15/day quota if it was actually displayed (adDisplayed).
     * If the ad failed to display or no ad was available, the count and cooldown remain unchanged.
     */
    fun recordDisplayOutcome(
        wasDisplayed: Boolean,
        currentDayCount: Int,
        lastShownAtMs: Long,
        nowMs: Long
    ): Pair<Int, Long> {
        if (!wasDisplayed) {
            return currentDayCount.coerceAtLeast(0) to lastShownAtMs
        }
        val nextCount = (currentDayCount.coerceAtLeast(0) + 1).coerceAtMost(MAX_DAILY_FULLSCREEN_ADS)
        return nextCount to nowMs
    }
}

data class StartIoAdCenterState(
    val accountId: String = StartIoAdManager.ACCOUNT_ID,
    val appId: String = StartIoAdManager.APP_ID,
    val sdkInitialized: Boolean = false,
    val sdkInitError: String = "",
    val testAdsEnabled: Boolean = false,
    val homeAdsEnabled: Boolean = true,
    val appOpenAdsEnabled: Boolean = true,
    val splashAdsEnabled: Boolean = true,
    val returnAdsEnabled: Boolean = false,
    val dailyAdsShown: Int = 0,
    val dailyBannerImpressions: Int = 0,
    val dailyVideoAdsShown: Int = 0,
    val dailyInterstitialAdsShown: Int = 0,
    val lastAppOpenAdResult: String = "Ready (not triggered yet)",
    val isEmulatorDetected: Boolean = false,
    val maxDailyAds: Int = AdPacingPolicy.MAX_DAILY_FULLSCREEN_ADS,
    val cooldownMinutes: Int = AdPacingPolicy.COOLDOWN_MINUTES,
    val lastAutoAdShownAtMs: Long = 0L,
    val nextAdEligibleAtMs: Long = 0L,
    val preloadedReady: Boolean = false,
    val bannerStatus: String = "Ready",
    val mrecStatus: String = "Ready",
    val nativeStatus: String = "Idle",
    val interstitialStatus: String = "Ready",
    val videoStatus: String = "Ready",
    val rewardedStatus: String = "Ready",
    val splashStatus: String = "Ready",
    val rewardCount: Int = 0,
    val adFreeUntilMs: Long = 0L,
    val bannerCooldownUntilMs: Long = 0L,
    val mrecCooldownUntilMs: Long = 0L,
    val retryEpoch: Int = 0,
    val inlineLoadAuthorized: Boolean = false,
    val nativeAdDetails: NativeAdDetails? = null
) {
    fun isBannerAdFreeActive(nowMs: Long = System.currentTimeMillis()): Boolean = nowMs < adFreeUntilMs

    fun canLoadBanner(nowMs: Long = System.currentTimeMillis()): Boolean =
        sdkInitialized && !isBannerAdFreeActive(nowMs) && nowMs >= bannerCooldownUntilMs

    fun canLoadMrec(nowMs: Long = System.currentTimeMillis()): Boolean =
        sdkInitialized && !isBannerAdFreeActive(nowMs) && nowMs >= mrecCooldownUntilMs

    fun remainingDailyAds(): Int = (maxDailyAds - dailyAdsShown).coerceAtLeast(0)

    fun remainingCooldownMinutes(nowMs: Long = System.currentTimeMillis()): Long {
        if (nextAdEligibleAtMs <= nowMs) return 0L
        return ((nextAdEligibleAtMs - nowMs) + 59_999L) / 60_000L
    }
}

object StartIoAdManager {

    const val ACCOUNT_ID = "176406749"
    const val APP_ID = "211624780"
    private const val PREFS_NAME = "startio_ads_prefs"
    private const val KEY_HOME_ADS_ENABLED = "home_ads_enabled"
    private const val KEY_APP_OPEN_ADS_ENABLED = "app_open_ads_enabled"
    private const val KEY_SPLASH_ENABLED = "splash_enabled"
    private const val KEY_RETURN_ENABLED = "return_enabled"
    private const val KEY_TEST_ADS_ENABLED = "test_ads_mode_v6"
    private const val KEY_DAILY_DATE = "daily_ad_date"
    private const val KEY_DAILY_COUNT = "daily_ad_count"
    private const val KEY_DAILY_BANNER_COUNT = "daily_banner_count"
    private const val KEY_DAILY_VIDEO_COUNT = "daily_video_count"
    private const val KEY_DAILY_INTERSTITIAL_COUNT = "daily_interstitial_count"
    private const val KEY_LAST_AUTO_AD_MS = "last_auto_ad_ms"
    private const val KEY_REWARD_COUNT = "reward_count"
    private const val KEY_AD_FREE_UNTIL = "ad_free_until"
    private const val REWARD_DURATION_MS = 15 * 60 * 1000L
    private const val NO_FILL_BACKOFF_MS = 60 * 1000L
    private const val INLINE_NO_FILL_BACKOFF_MS = 30 * 1000L

    private val _state = MutableStateFlow(StartIoAdCenterState())
    val state: StateFlow<StartIoAdCenterState> = _state.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private val initCompleted = AtomicBoolean(false)

    // Kept so a live-ad no-fill can switch this install over to Start.io test inventory
    // without waiting for the operator to open Settings.
    @Volatile
    private var appContextRef: Context? = null

    @Volatile
    private var liveNoFillStreak: Int = 0

    @Volatile
    private var nativeAdHolder: StartAppNativeAd? = null

    @Volatile
    private var preloadedAppOpenAd: StartAppAd? = null

    @Volatile
    private var preloadedAdIsVideo: Boolean = false

    @Volatile
    private var isPreloadingAppOpen = false

    @Volatile
    private var lastPreloadFailureMs = 0L

    @Volatile
    private var isLoadingNative = false

    @Volatile
    private var lastNativeFailureMs = 0L

    fun initialize(context: Context) {
        appContextRef = context.applicationContext
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val today = AdPacingPolicy.dayKey(now)
        val savedDay = prefs.getString(KEY_DAILY_DATE, "") ?: ""
        val savedCount = prefs.getInt(KEY_DAILY_COUNT, 0)
        val effectiveCount = AdPacingPolicy.effectiveCountToday(savedDay, today, savedCount)
        val effectiveBannerCount = AdPacingPolicy.effectiveCountToday(
            savedDay, today, prefs.getInt(KEY_DAILY_BANNER_COUNT, 0)
        )
        val effectiveVideoCount = AdPacingPolicy.effectiveCountToday(
            savedDay, today, prefs.getInt(KEY_DAILY_VIDEO_COUNT, 0)
        )
        val effectiveInterstitialCount = AdPacingPolicy.effectiveCountToday(
            savedDay, today, prefs.getInt(KEY_DAILY_INTERSTITIAL_COUNT, 0)
        )
        if (savedDay != today) {
            prefs.edit()
                .putString(KEY_DAILY_DATE, today)
                .putInt(KEY_DAILY_COUNT, 0)
                .putInt(KEY_DAILY_BANNER_COUNT, 0)
                .putInt(KEY_DAILY_VIDEO_COUNT, 0)
                .putInt(KEY_DAILY_INTERSTITIAL_COUNT, 0)
                .apply()
        }

        val emulator = isEmulatorDevice()
        val homeAdsEnabled = prefs.getBoolean(KEY_HOME_ADS_ENABLED, true)
        val appOpenAdsEnabled = prefs.getBoolean(KEY_APP_OPEN_ADS_ENABLED, true)
        val splashEnabled = prefs.getBoolean(KEY_SPLASH_ENABLED, true)
        val returnEnabled = prefs.getBoolean(KEY_RETURN_ENABLED, false)
        // Debug builds default to Start.io test inventory ON, so a debug APK shows an ad
        // even when the app id has no live inventory yet. Release builds never use test mode.
        val defaultTestAds = BuildConfig.DEBUG
        val testAdsEnabled = if (BuildConfig.DEBUG) prefs.getBoolean(KEY_TEST_ADS_ENABLED, defaultTestAds) else false
        val lastAutoAdMs = prefs.getLong(KEY_LAST_AUTO_AD_MS, 0L)
        val rewardCount = prefs.getInt(KEY_REWARD_COUNT, 0)
        val adFreeUntil = prefs.getLong(KEY_AD_FREE_UNTIL, 0L)
        val nextEligible = AdPacingPolicy.nextEligibleAtMs(savedDay, today, savedCount, lastAutoAdMs)

        _state.update {
            it.copy(
                appId = APP_ID,
                isEmulatorDetected = emulator,
                testAdsEnabled = testAdsEnabled,
                homeAdsEnabled = homeAdsEnabled,
                appOpenAdsEnabled = appOpenAdsEnabled,
                splashAdsEnabled = splashEnabled,
                returnAdsEnabled = returnEnabled,
                dailyAdsShown = effectiveCount,
                dailyBannerImpressions = effectiveBannerCount,
                dailyVideoAdsShown = effectiveVideoCount,
                dailyInterstitialAdsShown = effectiveInterstitialCount,
                lastAutoAdShownAtMs = lastAutoAdMs,
                nextAdEligibleAtMs = nextEligible,
                rewardCount = rewardCount,
                adFreeUntilMs = adFreeUntil
            )
        }

        val appCtx = context.applicationContext
        val resolvedAppId = runCatching {
            appCtx.getString(R.string.startapp_app_id).ifBlank { APP_ID }
        }.getOrDefault(APP_ID)

        // Test mode is a static SDK flag read when metadata requests are built. Set it
        // before init() (and again on completion) so the very first metadata request
        // already carries testAdsEnabled=true in debug builds.
        runCatching { StartAppSDK.setTestAdsEnabled(testAdsEnabled) }
        runCatching { StartAppSDK.enableReturnAds(returnEnabled) }

        fun schedulePreloads() {
            // Stagger background ad preloads so Banner, Video, and Native don't burst simultaneously
            mainHandler.postDelayed({ preloadAppOpenInterstitial(appCtx) }, 700L)
            mainHandler.postDelayed({ loadNativeAd(appCtx, forceReload = false) }, 1_400L)
        }

        fun completeSdkInit(fromCallback: Boolean) {
            val firstCompletion = initCompleted.compareAndSet(false, true)
            if (!firstCompletion && !fromCallback) return
            runCatching { StartAppSDK.setTestAdsEnabled(_state.value.testAdsEnabled) }
            // Consent is stateful: calling it before init() triggers a metadata request
            // inside StartAppSDK without an initialized SDK. Record it once init has been
            // dispatched (callback or fallback), before any ad request is issued.
            // First call writes the preference and refreshes metadata; later calls are no-ops.
            runCatching {
                StartAppSDK.setUserConsent(appCtx, "pas", System.currentTimeMillis(), true)
            }
            lastNativeFailureMs = 0L
            lastPreloadFailureMs = 0L
            // Inline slots are authorized on every device. Blocking them on emulators was why
            // banner/MREC only ever rendered the "Tap to load" placeholder.
            // This state update is unconditional and exception-safe so a thrown SDK call can
            // never leave the UI stuck in "Initializing…".
            _state.update {
                it.copy(
                    sdkInitialized = true,
                    sdkInitError = if (fromCallback) "" else it.sdkInitError,
                    inlineLoadAuthorized = true,
                    bannerCooldownUntilMs = 0L,
                    mrecCooldownUntilMs = 0L
                )
            }
            if (firstCompletion && emulator) {
                _state.update {
                    it.copy(
                        bannerStatus = "Loading…",
                        mrecStatus = "Loading…",
                        videoStatus = "Ready (emulator)",
                        interstitialStatus = "Ready (emulator)",
                        nativeStatus = "Loading…"
                    )
                }
            }
            if (firstCompletion || fromCallback) {
                schedulePreloads()
            }
        }

        val initDispatched = runCatching {
            StartAppSDK.initParams(appCtx, resolvedAppId)
                .setAccountId(ACCOUNT_ID)
                .setCallback {
                    completeSdkInit(fromCallback = true)
                }
                .init()
            true
        }.getOrElse { err ->
            val msg = err.message ?: "init error"
            _state.update {
                it.copy(
                    sdkInitError = msg,
                    bannerStatus = "SDK init failed: $msg",
                    mrecStatus = "SDK init failed: $msg",
                    nativeStatus = "SDK init failed: $msg"
                )
            }
            false
        }

        if (initDispatched) {
            // Fallback in case network callback is slow so UI never stays uninitialized.
            // Scheduled outside init's runCatching so a synchronous throw cannot cancel it.
            mainHandler.postDelayed({ completeSdkInit(fromCallback = false) }, 2_500L)
        } else {
            // Init failed synchronously; still unblock the UI so retries can run.
            mainHandler.postDelayed({ completeSdkInit(fromCallback = false) }, 300L)
        }
    }

    fun createAdPreferences(): AdPreferences {
        return AdPreferences().apply {
            setTestMode(_state.value.testAdsEnabled)
        }
    }

    /**
     * A live request that comes back empty means the app id has no inventory yet (new/unapproved
     * app). Debug builds auto-switch to Start.io test inventory after two empty responses so a
     * slot never sits blank while the app is being tested.
     */
    private fun noteLiveNoFill() {
        if (_state.value.testAdsEnabled) return
        liveNoFillStreak += 1
        if (!BuildConfig.DEBUG || liveNoFillStreak < 2) return
        val ctx = appContextRef ?: return
        liveNoFillStreak = 0
        setTestAdsEnabled(ctx, true)
        _state.update {
            it.copy(
                bannerStatus = "Live inventory empty — switched to Test ads",
                mrecStatus = "Live inventory empty — switched to Test ads",
                nativeStatus = "Live inventory empty — switched to Test ads"
            )
        }
    }

    fun refreshDailyQuota(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val today = AdPacingPolicy.dayKey(now)
        val savedDay = prefs.getString(KEY_DAILY_DATE, "") ?: ""
        val savedCount = prefs.getInt(KEY_DAILY_COUNT, 0)
        val lastAutoAdMs = prefs.getLong(KEY_LAST_AUTO_AD_MS, 0L)
        val effectiveCount = AdPacingPolicy.effectiveCountToday(savedDay, today, savedCount)
        val effectiveBannerCount = AdPacingPolicy.effectiveCountToday(
            savedDay, today, prefs.getInt(KEY_DAILY_BANNER_COUNT, 0)
        )
        val effectiveVideoCount = AdPacingPolicy.effectiveCountToday(
            savedDay, today, prefs.getInt(KEY_DAILY_VIDEO_COUNT, 0)
        )
        val effectiveInterstitialCount = AdPacingPolicy.effectiveCountToday(
            savedDay, today, prefs.getInt(KEY_DAILY_INTERSTITIAL_COUNT, 0)
        )
        if (savedDay != today) {
            prefs.edit()
                .putString(KEY_DAILY_DATE, today)
                .putInt(KEY_DAILY_COUNT, 0)
                .putInt(KEY_DAILY_BANNER_COUNT, 0)
                .putInt(KEY_DAILY_VIDEO_COUNT, 0)
                .putInt(KEY_DAILY_INTERSTITIAL_COUNT, 0)
                .apply()
        }
        val nextEligible = AdPacingPolicy.nextEligibleAtMs(today, today, effectiveCount, lastAutoAdMs)
        _state.update {
            it.copy(
                dailyAdsShown = effectiveCount,
                dailyBannerImpressions = effectiveBannerCount,
                dailyVideoAdsShown = effectiveVideoCount,
                dailyInterstitialAdsShown = effectiveInterstitialCount,
                lastAutoAdShownAtMs = lastAutoAdMs,
                nextAdEligibleAtMs = nextEligible
            )
        }
    }

    fun setHomeAdsEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_HOME_ADS_ENABLED, enabled)
            .apply()
        _state.update { it.copy(homeAdsEnabled = enabled) }
    }

    fun setAppOpenAdsEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_APP_OPEN_ADS_ENABLED, enabled)
            .apply()
        _state.update { it.copy(appOpenAdsEnabled = enabled) }
        if (enabled) {
            preloadAppOpenInterstitial(context.applicationContext)
        }
    }

    fun setSplashAdsEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SPLASH_ENABLED, enabled)
            .apply()
        _state.update { it.copy(splashAdsEnabled = enabled) }
    }

    fun setReturnAdsEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_RETURN_ENABLED, enabled)
            .apply()
        runCatching {
            StartAppSDK.enableReturnAds(enabled)
        }
        _state.update { it.copy(returnAdsEnabled = enabled) }
    }

    fun setTestAdsEnabled(context: Context, enabled: Boolean) {
        val effective = if (BuildConfig.DEBUG) enabled else false
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_TEST_ADS_ENABLED, effective)
            .apply()
        lastPreloadFailureMs = 0L
        lastNativeFailureMs = 0L
        preloadedAppOpenAd = null
        runCatching { StartAppSDK.setTestAdsEnabled(effective) }
        // Test mode is carried in metadata requests; refresh metadata after a runtime toggle.
        runCatching {
            if (_state.value.sdkInitialized) StartAppSDK.startNewSession(context.applicationContext)
        }
        _state.update {
            it.copy(
                testAdsEnabled = effective,
                preloadedReady = false,
                inlineLoadAuthorized = true,
                bannerCooldownUntilMs = 0L,
                mrecCooldownUntilMs = 0L,
                retryEpoch = it.retryEpoch + 1,
                nativeAdDetails = null
            )
        }
        preloadAppOpenInterstitial(context.applicationContext, userTriggered = true)
        loadNativeAd(context.applicationContext, forceReload = true)
    }

    fun retryInlineAds(context: Context) {
        lastNativeFailureMs = 0L
        lastPreloadFailureMs = 0L
        _state.update {
            it.copy(
                inlineLoadAuthorized = true,
                bannerCooldownUntilMs = 0L,
                mrecCooldownUntilMs = 0L,
                retryEpoch = it.retryEpoch + 1,
                bannerStatus = "Retrying…",
                mrecStatus = "Retrying…"
            )
        }
        preloadAppOpenInterstitial(context.applicationContext, userTriggered = true)
        loadNativeAd(context.applicationContext, forceReload = true)
    }

    fun retryBannerOnly() {
        _state.update {
            it.copy(
                inlineLoadAuthorized = true,
                bannerCooldownUntilMs = 0L,
                retryEpoch = it.retryEpoch + 1,
                bannerStatus = "Loading…"
            )
        }
    }

    fun retryMrecOnly() {
        _state.update {
            it.copy(
                inlineLoadAuthorized = true,
                mrecCooldownUntilMs = 0L,
                retryEpoch = it.retryEpoch + 1,
                mrecStatus = "Loading…"
            )
        }
    }

    fun preloadAppOpenInterstitial(context: Context, userTriggered: Boolean = false) {
        val current = _state.value
        if (!current.sdkInitialized) return
        if (isPreloadingAppOpen || preloadedAppOpenAd != null) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_APP_OPEN_ADS_ENABLED, true)) return

        val now = System.currentTimeMillis()
        if (!userTriggered && lastPreloadFailureMs > 0L && (now - lastPreloadFailureMs) < NO_FILL_BACKOFF_MS) {
            return
        }

        val today = AdPacingPolicy.dayKey(now)
        val savedDay = prefs.getString(KEY_DAILY_DATE, "") ?: ""
        val savedCount = prefs.getInt(KEY_DAILY_COUNT, 0)
        val lastAutoAdMs = prefs.getLong(KEY_LAST_AUTO_AD_MS, 0L)
        if (!AdPacingPolicy.canShowAutoFullscreenAd(savedDay, today, savedCount, lastAutoAdMs, now)) {
            return
        }

        isPreloadingAppOpen = true
        loadPreloadCandidate(
            appContext = context.applicationContext,
            mode = StartAppAd.AdMode.VIDEO,
            allowFallback = false
        )
    }

    private fun loadPreloadCandidate(
        appContext: Context,
        mode: StartAppAd.AdMode,
        allowFallback: Boolean
    ) {
        runCatching {
            val candidate = StartAppAd(appContext)
            candidate.loadAd(mode, createAdPreferences(), object : AdEventListener {
                override fun onReceiveAd(ad: Ad) {
                    isPreloadingAppOpen = false
                    lastPreloadFailureMs = 0L
                    preloadedAppOpenAd = candidate
                    val isVideoMode = mode == StartAppAd.AdMode.VIDEO
                    preloadedAdIsVideo = isVideoMode
                    _state.update {
                        it.copy(
                            preloadedReady = true,
                            videoStatus = if (isVideoMode) "App-Open Video Ready" else it.videoStatus,
                            interstitialStatus = if (isVideoMode) "Video Preloaded & Ready" else "App-Open Ad Ready"
                        )
                    }
                }

                override fun onFailedToReceiveAd(ad: Ad?) {
                    if (allowFallback) {
                        mainHandler.postDelayed({
                            loadPreloadCandidate(
                                appContext = appContext,
                                mode = StartAppAd.AdMode.AUTOMATIC,
                                allowFallback = false
                            )
                        }, 1_500L)
                        return
                    }
                    isPreloadingAppOpen = false
                    lastPreloadFailureMs = System.currentTimeMillis()
                    preloadedAppOpenAd = null
                    preloadedAdIsVideo = false
                    _state.update {
                        it.copy(
                            preloadedReady = false,
                            videoStatus = "Waiting (${ad?.errorMessage ?: "no fill"})",
                            interstitialStatus = "Waiting (${ad?.errorMessage ?: "no fill"})"
                        )
                    }
                    noteLiveNoFill()
                }
            })
        }.onFailure {
            isPreloadingAppOpen = false
            lastPreloadFailureMs = System.currentTimeMillis()
            preloadedAppOpenAd = null
            preloadedAdIsVideo = false
        }
    }

    /**
     * Shows a preloaded Start.io Video/Interstitial when launching an app ONLY if:
     * - App-open ads are enabled and rewarded ad-free break is not active
     * - Today's VALID displayed auto fullscreen count < 15
     * - At least 45 minutes have passed since the previous valid displayed fullscreen ad
     * - A preloaded ad is ready.
     * IMPORTANT: If the ad does NOT actually display (adNotDisplayed or no fill), it is NOT
     * counted toward the 15/day quota and does NOT start the cooldown.
     */
    fun maybeShowPacedAppOpenAdThenLaunch(
        activity: Activity,
        targetPackageName: String,
        onLaunchTargetApp: () -> Unit
    ) {
        val now = System.currentTimeMillis()
        refreshDailyQuota(activity)
        val current = _state.value

        if (!current.appOpenAdsEnabled ||
            current.isBannerAdFreeActive(now) ||
            targetPackageName == activity.packageName
        ) {
            onLaunchTargetApp()
            return
        }

        val prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val today = AdPacingPolicy.dayKey(now)
        val savedDay = prefs.getString(KEY_DAILY_DATE, "") ?: ""
        val savedCount = prefs.getInt(KEY_DAILY_COUNT, 0)
        val lastAutoAdMs = prefs.getLong(KEY_LAST_AUTO_AD_MS, 0L)

        val eligible = AdPacingPolicy.canShowAutoFullscreenAd(
            lastDayKey = savedDay,
            currentDayKey = today,
            storedCount = savedCount,
            lastShownAtMs = lastAutoAdMs,
            nowMs = now
        )

        val readyAd = preloadedAppOpenAd
        val isVideo = preloadedAdIsVideo
        if (!eligible || readyAd == null) {
            if (eligible && readyAd == null) {
                _state.update {
                    it.copy(lastAppOpenAdResult = "Not shown (No ad ready — Not counted)")
                }
                preloadAppOpenInterstitial(activity.applicationContext)
            } else if (!eligible) {
                val reason = if (AdPacingPolicy.effectiveCountToday(savedDay, today, savedCount) >= AdPacingPolicy.MAX_DAILY_FULLSCREEN_ADS) {
                    "Daily 15/15 limit completed"
                } else {
                    "45m cooldown active (Not counted)"
                }
                _state.update { it.copy(lastAppOpenAdResult = reason) }
            }
            onLaunchTargetApp()
            return
        }

        preloadedAppOpenAd = null
        preloadedAdIsVideo = false
        _state.update { it.copy(preloadedReady = false) }

        val launched = AtomicBoolean(false)
        val countedValid = AtomicBoolean(false)
        fun launchOnce() {
            if (launched.compareAndSet(false, true)) {
                preloadAppOpenInterstitial(activity.applicationContext)
                onLaunchTargetApp()
            }
        }

        val showAttempted = runCatching {
            readyAd.showAd(object : AdDisplayListener {
                override fun adHidden(ad: Ad?) {
                    _state.update { it.copy(interstitialStatus = "Closed (${_state.value.dailyAdsShown}/15 valid)") }
                    launchOnce()
                }

                override fun adDisplayed(ad: Ad?) {
                    if (countedValid.compareAndSet(false, true)) {
                        recordAutoFullscreenAdShown(activity, System.currentTimeMillis(), isVideo = isVideo)
                    }
                    _state.update {
                        it.copy(
                            interstitialStatus = "Valid Shown (${_state.value.dailyAdsShown}/15 today)"
                        )
                    }
                }

                override fun adClicked(ad: Ad?) {
                    _state.update { it.copy(interstitialStatus = "Clicked (${_state.value.dailyAdsShown}/15 today)") }
                }

                override fun adNotDisplayed(ad: Ad?) {
                    // Not displayed -> NOT valid, NOT counted toward 15/day quota
                    _state.update {
                        it.copy(
                            interstitialStatus = "Not displayed (Not counted)",
                            lastAppOpenAdResult = "Not shown (${ad?.errorMessage ?: "dismissed/failed"} — Not valid)"
                        )
                    }
                    launchOnce()
                }
            })
            true
        }.getOrDefault(false)

        if (!showAttempted) {
            _state.update {
                it.copy(lastAppOpenAdResult = "Show failed (Not valid)")
            }
            launchOnce()
        }
    }

    fun showSplashIfEnabled(activity: Activity, savedInstanceState: Bundle?, forcePreview: Boolean = false) {
        if (!forcePreview && !_state.value.splashAdsEnabled) return
        val now = System.currentTimeMillis()
        if (!forcePreview) {
            val prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val today = AdPacingPolicy.dayKey(now)
            val savedDay = prefs.getString(KEY_DAILY_DATE, "") ?: ""
            val savedCount = prefs.getInt(KEY_DAILY_COUNT, 0)
            val lastAutoAdMs = prefs.getLong(KEY_LAST_AUTO_AD_MS, 0L)
            if (!AdPacingPolicy.canShowAutoFullscreenAd(savedDay, today, savedCount, lastAutoAdMs, now)) {
                return
            }
        }
        runCatching {
            val config = SplashConfig()
                .setTheme(SplashConfig.Theme.DEEP_BLUE)
                .setAppName(activity.getString(R.string.app_name))
                .setLogo(R.mipmap.ic_launcher_round)
            StartAppAd.showSplash(activity, savedInstanceState, config)
            // Note: SplashConfig does not provide adDisplayed confirmation, so we do NOT consume the 15/day quota here.
            _state.update { it.copy(splashStatus = "Triggered") }
        }.onFailure { err ->
            _state.update { it.copy(splashStatus = "Unavailable (${err.message ?: "error"})") }
        }
    }

    private fun recordAutoFullscreenAdShown(context: Context, nowMs: Long, isVideo: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val today = AdPacingPolicy.dayKey(nowMs)
        val savedDay = prefs.getString(KEY_DAILY_DATE, "") ?: ""
        val savedCount = AdPacingPolicy.effectiveCountToday(savedDay, today, prefs.getInt(KEY_DAILY_COUNT, 0))
        val lastShownAt = prefs.getLong(KEY_LAST_AUTO_AD_MS, 0L)
        val (newCount, validTs) = AdPacingPolicy.recordDisplayOutcome(
            wasDisplayed = true,
            currentDayCount = savedCount,
            lastShownAtMs = lastShownAt,
            nowMs = nowMs
        )
        val videoCount = AdPacingPolicy.effectiveCountToday(savedDay, today, prefs.getInt(KEY_DAILY_VIDEO_COUNT, 0)) +
            if (isVideo) 1 else 0
        val interstitialCount = AdPacingPolicy.effectiveCountToday(savedDay, today, prefs.getInt(KEY_DAILY_INTERSTITIAL_COUNT, 0)) +
            if (!isVideo) 1 else 0

        prefs.edit()
            .putString(KEY_DAILY_DATE, today)
            .putInt(KEY_DAILY_COUNT, newCount)
            .putInt(KEY_DAILY_VIDEO_COUNT, videoCount)
            .putInt(KEY_DAILY_INTERSTITIAL_COUNT, interstitialCount)
            .putLong(KEY_LAST_AUTO_AD_MS, validTs)
            .apply()

        val nextEligible = AdPacingPolicy.nextEligibleAtMs(today, today, newCount, validTs)
        _state.update {
            it.copy(
                dailyAdsShown = newCount,
                dailyVideoAdsShown = videoCount,
                dailyInterstitialAdsShown = interstitialCount,
                lastAutoAdShownAtMs = validTs,
                nextAdEligibleAtMs = nextEligible,
                lastAppOpenAdResult = "Valid • ${if (isVideo) "Video" else "Interstitial"} shown ($newCount/15)"
            )
        }
    }

    fun recordBannerImpression(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val today = AdPacingPolicy.dayKey(System.currentTimeMillis())
        val savedDay = prefs.getString(KEY_DAILY_DATE, "") ?: ""
        val nextCount = AdPacingPolicy.effectiveCountToday(savedDay, today, prefs.getInt(KEY_DAILY_BANNER_COUNT, 0)) + 1
        prefs.edit()
            .putString(KEY_DAILY_DATE, today)
            .putInt(KEY_DAILY_BANNER_COUNT, nextCount)
            .apply()
        _state.update {
            it.copy(
                dailyBannerImpressions = nextCount,
                bannerStatus = "Shown ($nextCount impressions today)"
            )
        }
    }

    private fun recordManualFullscreenDisplayed(context: Context, isVideo: Boolean) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val today = AdPacingPolicy.dayKey(System.currentTimeMillis())
        val savedDay = prefs.getString(KEY_DAILY_DATE, "") ?: ""
        val key = if (isVideo) KEY_DAILY_VIDEO_COUNT else KEY_DAILY_INTERSTITIAL_COUNT
        val nextCount = AdPacingPolicy.effectiveCountToday(savedDay, today, prefs.getInt(key, 0)) + 1
        prefs.edit()
            .putString(KEY_DAILY_DATE, today)
            .putInt(key, nextCount)
            .apply()
        _state.update {
            if (isVideo) it.copy(dailyVideoAdsShown = nextCount) else it.copy(dailyInterstitialAdsShown = nextCount)
        }
    }

    fun updateBannerStatus(status: String) {
        _state.update { it.copy(bannerStatus = status) }
    }

    private fun inlineBackoffMs(): Long {
        return if (_state.value.testAdsEnabled) 20_000L else INLINE_NO_FILL_BACKOFF_MS
    }

    fun recordBannerNoFill(errorMessage: String? = null) {
        val until = System.currentTimeMillis() + inlineBackoffMs()
        val detail = errorMessage?.trim()?.takeIf { it.isNotEmpty() }
        val msg = when {
            detail != null && _state.value.testAdsEnabled -> "$detail (20s retry)"
            detail != null -> "$detail (30s retry)"
            _state.value.testAdsEnabled -> "Waiting for fill (20s retry)"
            else -> "No live fill (30s retry)"
        }
        _state.update {
            it.copy(
                bannerStatus = msg,
                bannerCooldownUntilMs = until
            )
        }
        noteLiveNoFill()
    }

    fun updateMrecStatus(status: String) {
        _state.update { it.copy(mrecStatus = status) }
    }

    fun recordMrecNoFill(errorMessage: String? = null) {
        val until = System.currentTimeMillis() + inlineBackoffMs()
        val detail = errorMessage?.trim()?.takeIf { it.isNotEmpty() }
        val msg = when {
            detail != null && _state.value.testAdsEnabled -> "$detail (20s retry)"
            detail != null -> "$detail (30s retry)"
            _state.value.testAdsEnabled -> "Waiting for fill (20s retry)"
            else -> "No live fill (30s retry)"
        }
        _state.update {
            it.copy(
                mrecStatus = msg,
                mrecCooldownUntilMs = until
            )
        }
        noteLiveNoFill()
    }

    fun loadNativeAd(context: Context, forceReload: Boolean = false) {
        val current = _state.value
        if (!current.sdkInitialized) return
        if (!forceReload && current.nativeAdDetails != null) return
        if (isLoadingNative) return

        val now = System.currentTimeMillis()
        if (!forceReload && lastNativeFailureMs > 0L && (now - lastNativeFailureMs) < NO_FILL_BACKOFF_MS) {
            return
        }

        isLoadingNative = true
        _state.update { it.copy(nativeStatus = "Loading…") }
        runCatching {
            val nativeAd = StartAppNativeAd(context.applicationContext)
            nativeAdHolder = nativeAd
            val prefs = NativeAdPreferences().apply {
                setAdsNumber(1)
                setAutoBitmapDownload(true)
                setTestMode(_state.value.testAdsEnabled)
            }
            nativeAd.setPreferences(prefs)
            nativeAd.loadAd(object : AdEventListener {
                override fun onReceiveAd(ad: Ad) {
                    isLoadingNative = false
                    val details = nativeAd.nativeAds?.firstOrNull()
                    if (details == null) {
                        lastNativeFailureMs = System.currentTimeMillis()
                    } else {
                        lastNativeFailureMs = 0L
                    }
                    _state.update {
                        it.copy(
                            nativeAdDetails = details,
                            nativeStatus = if (details != null) "Loaded" else "Waiting for inventory"
                        )
                    }
                }

                override fun onFailedToReceiveAd(ad: Ad?) {
                    isLoadingNative = false
                    lastNativeFailureMs = System.currentTimeMillis()
                    _state.update {
                        it.copy(nativeStatus = "Waiting (${ad?.errorMessage ?: "no fill"})")
                    }
                    noteLiveNoFill()
                }
            })
        }.onFailure { err ->
            isLoadingNative = false
            lastNativeFailureMs = System.currentTimeMillis()
            _state.update { it.copy(nativeStatus = "Waiting (${err.message ?: "error"})") }
        }
    }

    fun showInterstitialAd(
        activity: Activity,
        onFinished: (String) -> Unit = {}
    ) {
        val readyPreloaded = preloadedAppOpenAd
        val preloadedVideo = preloadedAdIsVideo
        if (readyPreloaded != null) {
            preloadedAppOpenAd = null
            preloadedAdIsVideo = false
            _state.update { it.copy(preloadedReady = false, interstitialStatus = "Showing…") }
            val shown = runCatching {
                readyPreloaded.showAd(object : AdDisplayListener {
                    override fun adHidden(ad: Ad?) {
                        _state.update { it.copy(interstitialStatus = "Closed") }
                        onFinished("Interstitial ad closed.")
                    }

                    override fun adDisplayed(ad: Ad?) {
                        recordManualFullscreenDisplayed(activity, isVideo = preloadedVideo)
                        _state.update { it.copy(interstitialStatus = "Displayed") }
                    }

                    override fun adClicked(ad: Ad?) {
                        _state.update { it.copy(interstitialStatus = "Clicked") }
                    }

                    override fun adNotDisplayed(ad: Ad?) {
                        val reason = ad?.errorMessage ?: "Ad not displayed"
                        _state.update { it.copy(interstitialStatus = reason) }
                        onFinished("Interstitial skipped: $reason")
                    }
                })
                true
            }.getOrDefault(false)
            if (shown) return
        }

        _state.update { it.copy(interstitialStatus = "Loading…") }
        runCatching {
            val interstitial = StartAppAd(activity)
            interstitial.loadAd(StartAppAd.AdMode.AUTOMATIC, createAdPreferences(), object : AdEventListener {
                override fun onReceiveAd(ad: Ad) {
                    _state.update { it.copy(interstitialStatus = "Showing…") }
                    interstitial.showAd(object : AdDisplayListener {
                        override fun adHidden(ad: Ad?) {
                            _state.update { it.copy(interstitialStatus = "Closed") }
                            onFinished("Interstitial ad closed.")
                        }

                        override fun adDisplayed(ad: Ad?) {
                            recordManualFullscreenDisplayed(activity, isVideo = false)
                            _state.update { it.copy(interstitialStatus = "Displayed") }
                        }

                        override fun adClicked(ad: Ad?) {
                            _state.update { it.copy(interstitialStatus = "Clicked") }
                        }

                        override fun adNotDisplayed(ad: Ad?) {
                            val reason = ad?.errorMessage ?: "Ad not displayed"
                            _state.update { it.copy(interstitialStatus = reason) }
                            onFinished("Interstitial skipped: $reason")
                        }
                    })
                }

                override fun onFailedToReceiveAd(ad: Ad?) {
                    val reason = ad?.errorMessage ?: "No fill right now"
                    _state.update { it.copy(interstitialStatus = "No fill: $reason") }
                    onFinished("No ad inventory available right now ($reason).")
                }
            })
        }.onFailure { err ->
            val msg = err.message ?: "error"
            _state.update { it.copy(interstitialStatus = "Error: $msg") }
            onFinished("Interstitial error: $msg")
        }
    }

    fun showVideoAd(
        activity: Activity,
        onFinished: (String) -> Unit = {}
    ) {
        _state.update { it.copy(videoStatus = "Loading video…") }
        runCatching {
            val videoAd = StartAppAd(activity)
            videoAd.loadAd(StartAppAd.AdMode.VIDEO, createAdPreferences(), object : AdEventListener {
                override fun onReceiveAd(ad: Ad) {
                    _state.update { it.copy(videoStatus = "Playing video…") }
                    videoAd.showAd(object : AdDisplayListener {
                        override fun adHidden(ad: Ad?) {
                            _state.update { it.copy(videoStatus = "Completed / Closed") }
                            onFinished("Video ad finished.")
                        }

                        override fun adDisplayed(ad: Ad?) {
                            recordManualFullscreenDisplayed(activity, isVideo = true)
                            _state.update { it.copy(videoStatus = "Displayed") }
                        }

                        override fun adClicked(ad: Ad?) {
                            _state.update { it.copy(videoStatus = "Clicked") }
                        }

                        override fun adNotDisplayed(ad: Ad?) {
                            val reason = ad?.errorMessage ?: "Ad not displayed"
                            _state.update { it.copy(videoStatus = reason) }
                            onFinished("Video ad skipped: $reason")
                        }
                    })
                }

                override fun onFailedToReceiveAd(ad: Ad?) {
                    val reason = ad?.errorMessage ?: "No video fill right now"
                    _state.update { it.copy(videoStatus = "No fill: $reason") }
                    onFinished("Video ad unavailable right now ($reason).")
                }
            })
        }.onFailure { err ->
            val msg = err.message ?: "error"
            _state.update { it.copy(videoStatus = "Error: $msg") }
            onFinished("Video ad error: $msg")
        }
    }

    fun showRewardedVideoAd(
        activity: Activity,
        onRewardEarned: () -> Unit,
        onFailedOrClosed: (String) -> Unit = {}
    ) {
        _state.update { it.copy(rewardedStatus = "Loading video…") }
        runCatching {
            val rewarded = StartAppAd(activity)
            var rewardGranted = false
            rewarded.setVideoListener {
                if (!rewardGranted) {
                    rewardGranted = true
                    grantAdFreeReward(activity)
                    _state.update { it.copy(rewardedStatus = "Reward Earned!") }
                    onRewardEarned()
                }
            }
            rewarded.loadAd(StartAppAd.AdMode.REWARDED_VIDEO, createAdPreferences(), object : AdEventListener {
                override fun onReceiveAd(ad: Ad) {
                    _state.update { it.copy(rewardedStatus = "Playing…") }
                    rewarded.showAd(object : AdDisplayListener {
                        override fun adHidden(ad: Ad?) {
                            if (!rewardGranted) {
                                _state.update { it.copy(rewardedStatus = "Closed before completion") }
                                onFailedOrClosed("Watch full video to earn 15 min Ad-Free Break.")
                            }
                        }

                        override fun adDisplayed(ad: Ad?) {
                            recordManualFullscreenDisplayed(activity, isVideo = true)
                            _state.update { it.copy(rewardedStatus = "Displayed") }
                        }

                        override fun adClicked(ad: Ad?) {
                            _state.update { it.copy(rewardedStatus = "Clicked") }
                        }

                        override fun adNotDisplayed(ad: Ad?) {
                            val reason = ad?.errorMessage ?: "Unable to display"
                            _state.update { it.copy(rewardedStatus = reason) }
                            onFailedOrClosed("Rewarded video not displayed: $reason")
                        }
                    })
                }

                override fun onFailedToReceiveAd(ad: Ad?) {
                    val reason = ad?.errorMessage ?: "No video inventory right now"
                    _state.update { it.copy(rewardedStatus = "Failed: $reason") }
                    onFailedOrClosed("Rewarded video unavailable: $reason")
                }
            })
        }.onFailure { err ->
            val msg = err.message ?: "error"
            _state.update { it.copy(rewardedStatus = "Error: $msg") }
            onFailedOrClosed("Rewarded video error: $msg")
        }
    }

    private fun grantAdFreeReward(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val newCount = prefs.getInt(KEY_REWARD_COUNT, 0) + 1
        val until = System.currentTimeMillis() + REWARD_DURATION_MS
        prefs.edit()
            .putInt(KEY_REWARD_COUNT, newCount)
            .putLong(KEY_AD_FREE_UNTIL, until)
            .apply()
        _state.update {
            it.copy(
                rewardCount = newCount,
                adFreeUntilMs = until
            )
        }
    }

    private fun isEmulatorDevice(): Boolean {
        val qemuProp = runCatching {
            val cls = Class.forName("android.os.SystemProperties")
            val get = cls.getMethod("get", String::class.java)
            val kq = get.invoke(null, "ro.kernel.qemu") as? String
            val bq = get.invoke(null, "ro.boot.qemu") as? String
            val hw = (get.invoke(null, "ro.hardware") as? String).orEmpty().lowercase(Locale.US)
            kq == "1" || bq == "1" || hw.contains("ranchu") || hw.contains("goldfish") ||
                hw.contains("cutf") || hw.contains("vsoc")
        }.getOrDefault(false)

        if (qemuProp) return true

        val fp = Build.FINGERPRINT.lowercase(Locale.US)
        val model = Build.MODEL.lowercase(Locale.US)
        val hw = Build.HARDWARE.lowercase(Locale.US)
        val prod = Build.PRODUCT.lowercase(Locale.US)
        val board = Build.BOARD.lowercase(Locale.US)
        val dev = Build.DEVICE.lowercase(Locale.US)
        val mfg = Build.MANUFACTURER.lowercase(Locale.US)

        return (Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic")) ||
            fp.startsWith("generic") ||
            fp.contains("vsoc") ||
            fp.contains("emulator") ||
            hw.contains("goldfish") ||
            hw.contains("ranchu") ||
            hw.contains("cutf") ||
            hw.contains("vsoc") ||
            board.contains("cutf") ||
            board.contains("goldfish") ||
            dev.contains("vsoc") ||
            dev.contains("emulator") ||
            model.contains("google_sdk") ||
            model.contains("emulator") ||
            model.contains("cuttlefish") ||
            model.contains("android sdk built for") ||
            mfg.contains("genymotion") ||
            prod.contains("sdk_gphone") ||
            prod.contains("google_sdk") ||
            prod.startsWith("cf_") ||
            prod.contains("aosp_cf") ||
            prod.contains("emulator") ||
            prod.contains("simulator")
    }
}
