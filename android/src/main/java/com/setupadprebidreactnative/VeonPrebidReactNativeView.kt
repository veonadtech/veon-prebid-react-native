package com.setupadprebidreactnative

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import com.facebook.react.bridge.Arguments
import com.facebook.react.bridge.ReactContext
import com.facebook.react.bridge.WritableMap
import com.facebook.react.uimanager.events.RCTEventEmitter
import com.yandex.mobile.ads.common.ImpressionData
import org.prebid.mobile.AdSize
import org.prebid.mobile.api.data.SdkType
import org.prebid.mobile.api.exceptions.AdException
import org.prebid.mobile.api.multiadloader.MultiBannerLoader
import org.prebid.mobile.api.multiadloader.MultiInterstitialAdLoader
import org.prebid.mobile.api.multiadloader.listeners.MultiBannerViewListener
import org.prebid.mobile.api.multiadloader.listeners.MultiInterstitialAdListener
import org.prebid.mobile.api.rendering.BannerView
import org.prebid.mobile.api.rendering.RewardedAdUnit
import org.prebid.mobile.api.rendering.listeners.RewardedAdUnitListener
import org.prebid.mobile.eventhandlers.GamRewardedEventHandler
import org.prebid.mobile.rendering.bidding.data.bid.Bid
import org.prebid.mobile.rendering.bidding.interfaces.RewardedEventHandler
import org.prebid.mobile.rendering.bidding.listeners.RewardedVideoEventListener
import org.prebid.mobile.rendering.interstitial.rewarded.Reward
import org.prebid.mobile.configuration.SdkConfigHolder
import java.util.concurrent.atomic.AtomicBoolean

class VeonPrebidReactNativeView(private val reactContext: ReactContext) : FrameLayout(reactContext) {
  private val TAG = "VeonPrebidRN"

  // Ad loaders
  @Volatile private var bannerLoader: MultiBannerLoader? = null
  @Volatile private var interstitialLoader: MultiInterstitialAdLoader? = null
  @Volatile private var displayedInterstitialLoader: MultiInterstitialAdLoader? = null
  private var readyInterstitialLoader: MultiInterstitialAdLoader? = null
  private var rewardedAdUnit: RewardedAdUnit? = null
  @Volatile private var rewardedSource: SdkType? = null
  private val rewardedRewardSent = AtomicBoolean(false)
  @Volatile private var skipPrematureRewardedClose = false
  private val bannerFailures = SourceFailureTracker()
  private val interstitialFailures = SourceFailureTracker()

  // Ad parameters - stored individually for compatibility with ViewManager
  private var adType: String? = null
  private var configId: String? = null
  private var adUnitId: String? = null
  private var yangoAdUnitId: String? = null
  private var width: Int = 0
  private var height: Int = 0
  private var refreshInterval: Int = 30

  // Banner view reference
  private var bannerView: BannerView? = null
  private var adView: View? = null

  // Track banner display state (survives SDK removing old view on refresh)
  private var isBannerShowing = false

  // Track if parameters are complete
  private var paramsComplete = false

  // Main thread handler to ensure all Prebid/WebView operations run on UI thread
  private val mainHandler = Handler(Looper.getMainLooper())

  // Runnable for forcing layout after programmatic view changes
  private val measureAndLayout = Runnable {
    measure(
      MeasureSpec.makeMeasureSpec(getWidth(), MeasureSpec.EXACTLY),
      MeasureSpec.makeMeasureSpec(getHeight(), MeasureSpec.EXACTLY)
    )
    layout(left, top, right, bottom)
  }

  init {
    Log.d(TAG, "VeonPrebidReactNativeView initialized")

    // Set layout params for the container
    val params = LayoutParams(
      LayoutParams.MATCH_PARENT,
      LayoutParams.WRAP_CONTENT
    )
    params.gravity = Gravity.CENTER
    layoutParams = params
  }

  // Override requestLayout to force React Native to re-render programmatically added children
  override fun requestLayout() {
    super.requestLayout()
    post(measureAndLayout)
  }

  // Individual setters for React Native props
  fun setAdType(type: String) {
    this.adType = type
    Log.d(TAG, "AdType set: $type")
  }

  fun setConfigId(id: String) {
    this.configId = id
    Log.d(TAG, "ConfigId set: $id")
  }

  fun setAdUnitId(id: String?) {
    this.adUnitId = id
    Log.d(TAG, "AdUnitId set: $id")
  }

  fun setYangoAdUnitId(id: String?) {
    yangoAdUnitId = id
  }

  fun setAdWidth(w: Int) {
    this.width = w
    Log.d(TAG, "Width set: $w")
  }

  fun setAdHeight(h: Int) {
    this.height = h
    Log.d(TAG, "Height set: $h")
  }

  fun setRefreshInterval(interval: Int) {
    this.refreshInterval = interval
    Log.d(TAG, "RefreshInterval set: $interval")
  }

  fun loadBanner() {
    Log.d(TAG, "loadBanner called - configId=$configId, adUnitId=$adUnitId")
    val cfg = requireAuctionParams("load banner") ?: return
    val aid = adUnitId
    val yandexId = yangoAdUnitId

    // Ensure banner creation and loading happens on the main thread.
    // Prebid OMID SDK registers a ContentObserver on the calling thread's Looper;
    // if that thread is not main, WebView calls from the observer will crash.
    runOnMainThread {
      val wasShowing = isBannerShowing
      destroyBannerLoader()
      isBannerShowing = wasShowing
      val sources = activeSources(aid, yandexId)
      bannerFailures.reset(sources)
      if (sources.isEmpty()) {
        sendEvent("onAdFailed", "No configured ad sources are enabled by remote priority")
        return@runOnMainThread
      }
      createBannerLoader(cfg, aid, yandexId, sources)

      Log.d(TAG, "Calling bannerLoader.loadAd()")
      bannerLoader?.loadAd()
    }
  }

  fun showBanner() {
    Log.d(TAG, "showBanner called - adView=$adView, size before: ${adView?.width}x${adView?.height}")

    adView?.let { view ->
      // Remove all existing children first to avoid stale views
      if (childCount > 0) {
        removeAllViews()
      }

      if (view.parent != null) {
        Log.d(TAG, "Removing view from old parent: ${view.parent}")
        (view.parent as? FrameLayout)?.removeView(view)
      }

      Log.d(TAG, "Adding banner view to container - size: ${width}x${height}dp")

      // Convert dp to pixels for layout
      val density = resources.displayMetrics.density
      val widthPx = (width * density).toInt()
      val heightPx = (height * density).toInt()

      // Set layout params on the ad view itself
      view.layoutParams = LayoutParams(widthPx, heightPx)

      val params = LayoutParams(widthPx, heightPx)
      params.gravity = Gravity.CENTER
      addView(view, params)

      visibility = View.VISIBLE
      isBannerShowing = true

      // Force layout and measure
      view.measure(
        View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(heightPx, View.MeasureSpec.EXACTLY)
      )
      view.layout(0, 0, widthPx, heightPx)
      view.requestLayout()
      requestLayout()

      Log.d(TAG, "Banner view added - pixels: ${widthPx}x${heightPx}px, view size: ${view.width}x${view.height}, childCount=$childCount")
    } ?: run {
      Log.w(TAG, "No banner view to show - adView is null. Try calling loadBanner first.")
      sendEvent("onAdFailed", "No banner loaded yet")
    }
  }

  fun hideBanner() {
    Log.d(TAG, "hideBanner called")
    isBannerShowing = false
    adView?.let { view ->
      removeView(view)
      visibility = View.GONE
      Log.d(TAG, "Banner view removed and hidden")
    }
  }

  private fun createBannerLoader(configId: String, adUnitId: String?, yandexAdUnitId: String?, sources: Set<SdkType>) {
    Log.d(TAG, "Creating banner loader - size: ${width}x${height}, configId: $configId, adUnitId: $adUnitId, refresh: $refreshInterval")

    try {
      val loader = MultiBannerLoader(
        context = context,
        adSize = AdSize(width, height),
        configId = configId,
        gamAdUnitId = adUnitId,
        yandexAdUnitId = yandexAdUnitId,
        autoRefreshDelay = refreshInterval
      )
      bannerLoader = loader

      Log.d(TAG, "MultiBannerLoader created successfully")

      loader.setListener(object : MultiBannerViewListener {
        override fun onAdLoaded(view: View, sdk: SdkType) {
          runOnMainThread {
            if (bannerLoader !== loader) return@runOnMainThread
            bannerFailures.clear()
            Log.d(TAG, "Banner LOADED from ${sdk.name}, isBannerShowing=$isBannerShowing")
            adView = view
            sendEvent("onAdLoaded", sdk)

            // Auto-refresh: if banner was already displayed, replace old view with new one
            if (isBannerShowing) {
              Log.d(TAG, "Banner refresh detected - auto-replacing displayed view")
              post {
                if (bannerLoader === loader) showBanner()
              }
            }
          }
        }

        override fun onAdFailed(error: String?, sdk: SdkType?) {
          if (bannerLoader !== loader) return
          val errorMsg = error ?: "Unknown error"
          val sdkName = sdk?.name ?: "unknown"
          Log.e(TAG, "Banner FAILED: $errorMsg (SDK: $sdkName)")
          runOnMainThread {
            if (bannerLoader === loader) reportSourceFailure(bannerFailures, sources, sdk, errorMsg)
          }
        }

        override fun onAdClicked(bannerView: BannerView?, sdk: SdkType) {
          if (bannerLoader !== loader) return
          Log.d(TAG, "Banner clicked from ${sdk.name}")
          sendEvent("onAdClicked", sdk)
        }

        override fun onAdClosed(bannerView: BannerView?, sdk: SdkType) {
          if (bannerLoader !== loader) return
          Log.d(TAG, "Banner closed from ${sdk.name}")
          sendEvent("onAdClosed", sdk)
        }

        override fun onAdDisplayed(bannerAdView: BannerView?, sdk: SdkType) {
          if (bannerLoader !== loader) return
          this@VeonPrebidReactNativeView.bannerView = bannerAdView
          Log.d(TAG, "Banner DISPLAYED from ${sdk.name}")
          sendEvent("onAdDisplayed", sdk)
        }

        override fun onImpression(impressionData: ImpressionData?, sdk: SdkType) {
          if (bannerLoader !== loader) return
          Log.d(TAG, "Banner impression from ${sdk.name}")
          if (sdk == SdkType.YANDEX || sdk == SdkType.GAM) sendEvent("onAdDisplayed", sdk)
        }

        override fun onLeftApplication(sdk: SdkType) = Unit

        override fun onReturnedToApplication(sdk: SdkType) = Unit

        override fun onAdOpened(sdk: SdkType) {
          if (bannerLoader !== loader) return
          Log.d(TAG, "Banner opened from ${sdk.name}")
        }
      })

      Log.d(TAG, "Banner listener set successfully")
    } catch (e: Exception) {
      Log.e(TAG, "Error creating banner loader", e)
      sendEvent("onAdFailed", "Error creating banner: ${e.message}")
    }
  }

  fun loadInterstitial() {
    Log.d(TAG, "loadInterstitial called")
    val cfg = requireAuctionParams("load interstitial") ?: return
    val aid = adUnitId
    val yandexId = yangoAdUnitId

    runOnMainThread {
      if (interstitialLoader != null && interstitialLoader === displayedInterstitialLoader) {
        interstitialLoader = null
      } else {
        destroyInterstitialLoader()
      }
      readyInterstitialLoader = null
      val sources = activeSources(aid, yandexId)
      interstitialFailures.reset(sources)
      if (sources.isEmpty()) {
        sendEvent("onAdFailed", "No configured ad sources are enabled by remote priority")
        return@runOnMainThread
      }
      createInterstitialLoader(cfg, aid, yandexId, sources)

      Log.d(TAG, "Calling interstitialLoader.loadAd()")
      interstitialLoader?.loadAd()
    }
  }

  fun showInterstitial() {
    Log.d(TAG, "showInterstitial called")
    runOnMainThread {
      if (displayedInterstitialLoader != null) {
        sendEvent("onAdFailed", "An interstitial is already displayed")
        return@runOnMainThread
      }
      interstitialLoader?.let { loader ->
        if (readyInterstitialLoader !== loader) {
          sendEvent("onAdFailed", "No interstitial loaded yet")
          return@runOnMainThread
        }
        readyInterstitialLoader = null
        displayedInterstitialLoader = loader
        try {
          loader.showAd()
        } catch (e: Exception) {
          Log.e(TAG, "Error showing interstitial", e)
          if (displayedInterstitialLoader === loader) {
            sendEvent("onAdFailed", "Error showing interstitial: ${e.message}")
            finishDisplayedInterstitialLoader(loader)
          }
        }
      } ?: run {
        Log.w(TAG, "No interstitial to show")
        sendEvent("onAdFailed", "No interstitial loaded yet")
      }
    }
  }

  fun hideInterstitial() {
    Log.d(TAG, "hideInterstitial called")
    runOnMainThread {
      destroyDisplayedInterstitialLoader()
      destroyInterstitialLoader()
    }
  }

  private fun createInterstitialLoader(configId: String, adUnitId: String?, yandexAdUnitId: String?, sources: Set<SdkType>) {
    Log.d(TAG, "Creating interstitial loader")

    try {
      val loader = MultiInterstitialAdLoader(
        context = reactContext.currentActivity ?: reactContext,
        configId = configId,
        gamAdUnitId = adUnitId,
        yandexAdUnitId = yandexAdUnitId
      )
      interstitialLoader = loader

      Log.d(TAG, "MultiInterstitialAdLoader created successfully")

      loader.setListener(object : MultiInterstitialAdListener {
        override fun onAdLoaded(sdk: SdkType) {
          runOnMainThread {
            if (interstitialLoader !== loader) return@runOnMainThread
            readyInterstitialLoader = loader
            interstitialFailures.clear()
            Log.d(TAG, "Interstitial LOADED from ${sdk.name}")
            sendEvent("onAdLoaded", sdk)
          }
        }

        override fun onAdDisplayed(sdk: SdkType) {
          runOnMainThread {
            if (displayedInterstitialLoader !== loader) return@runOnMainThread
            Log.d(TAG, "Interstitial DISPLAYED from ${sdk.name}")
            sendEvent("onAdDisplayed", sdk)
          }
        }

        override fun onAdFailed(error: String?, sdk: SdkType?) {
          if (interstitialLoader !== loader) return
          val errorMsg = error ?: "Unknown error"
          val sdkName = sdk?.name ?: "unknown"
          Log.e(TAG, "Interstitial FAILED: $errorMsg (SDK: $sdkName)")
          runOnMainThread {
            if (interstitialLoader === loader) reportSourceFailure(interstitialFailures, sources, sdk, errorMsg)
          }
        }

        override fun onAdFailedToShow(error: String?, sdk: SdkType?) {
          val errorMsg = error ?: "Unknown error"
          runOnMainThread {
            if (displayedInterstitialLoader !== loader) return@runOnMainThread
            Log.e(TAG, "Interstitial FAILED TO SHOW: $errorMsg (SDK: ${sdk?.name ?: "unknown"})")
            sendEvent("onAdFailed", errorMsg, sdk)
            finishDisplayedInterstitialLoader(loader)
          }
        }

        override fun onAdClicked(sdk: SdkType) {
          runOnMainThread {
            if (displayedInterstitialLoader !== loader) return@runOnMainThread
            Log.d(TAG, "Interstitial clicked from ${sdk.name}")
            sendEvent("onAdClicked", sdk)
          }
        }

        override fun onAdClosed(sdk: SdkType) {
          runOnMainThread {
            if (displayedInterstitialLoader !== loader) return@runOnMainThread
            Log.d(TAG, "Interstitial closed from ${sdk.name}")
            sendEvent("onAdClosed", sdk)
            finishDisplayedInterstitialLoader(loader)
          }
        }

        override fun onImpression(impressionData: ImpressionData?, sdk: SdkType) = Unit
      })

      Log.d(TAG, "Interstitial listener set successfully")
    } catch (e: Exception) {
      Log.e(TAG, "Error creating interstitial loader", e)
      sendEvent("onAdFailed", "Error creating interstitial: ${e.message}")
    }
  }

  fun loadRewarded() {
    Log.d(TAG, "loadRewarded called - configId=$configId, adUnitId=$adUnitId")
    if (!yangoAdUnitId.isNullOrBlank()) {
      sendEvent("onAdSourceFailed", "Yango rewarded is not supported by the native SDK", SdkType.YANDEX)
    }
    val (cfg, aid) = requireParams("load rewarded") ?: return

    runOnMainThread {
      if (rewardedAdUnit == null) {
        Log.d(TAG, "Rewarded ad unit is null, creating new one")
        createRewardedAdUnit(cfg, aid)
      }

      Log.d(TAG, "Calling rewardedAdUnit.loadAd()")
      rewardedAdUnit?.loadAd()
    }
  }

  fun showRewarded() {
    Log.d(TAG, "showRewarded called")
    runOnMainThread {
      rewardedAdUnit?.show() ?: run {
        Log.w(TAG, "No rewarded loaded to show")
        sendEvent("onAdFailed", "No rewarded loaded yet")
      }
    }
  }

  private fun createRewardedAdUnit(configId: String, adUnitId: String) {
    Log.d(TAG, "Creating rewarded ad unit - configId: $configId, adUnitId: $adUnitId")

    try {
      val activity = reactContext.currentActivity
      if (activity == null) {
        Log.e(TAG, "Cannot create rewarded ad unit: currentActivity is null")
        sendEvent("onAdFailed", "Current activity is null")
        return
      }

      rewardedSource = null
      rewardedRewardSent.set(false)
      skipPrematureRewardedClose = false
      val eventHandler = TrackedRewardedEventHandler(activity, adUnitId)
      // Prebid presents the winning full-screen creative through this context.
      // A ThemedReactContext can load it, but its interstitial manager requires an Activity to show it.
      rewardedAdUnit = TrackedRewardedAdUnit(activity, configId, eventHandler)

      Log.d(TAG, "RewardedAdUnit created successfully")

      rewardedAdUnit?.setRewardedAdUnitListener(object : RewardedAdUnitListener {
        override fun onAdLoaded(rewardedAdUnit: RewardedAdUnit?) {
          // The SDK may start the Prebid fallback internally after GAM fails,
          // without calling the handler's onPrebidSdkWin callback again.
          val sdk = rewardedSdkType() ?: SdkType.PREBID.also { rewardedSource = it }
          Log.d(TAG, "Rewarded LOADED from ${sdk.name}")
          sendEvent("onAdLoaded", sdk)
        }

        override fun onAdDisplayed(rewardedAdUnit: RewardedAdUnit?) {
          val sdk = rewardedSdkType()
          Log.d(TAG, "Rewarded DISPLAYED from ${sdk?.name ?: "unknown"}")
          sendEvent("onAdDisplayed", sdk)
        }

        override fun onAdFailed(rewardedAdUnit: RewardedAdUnit?, exception: AdException?) {
          val errorMsg = exception?.message ?: "Unknown error"
          val sdk = rewardedSource ?: SdkType.PREBID
          Log.e(TAG, "Rewarded FAILED: $errorMsg (SDK: ${sdk.name})")
          sendEvent("onAdFailed", errorMsg, sdk)
        }

        override fun onAdClicked(rewardedAdUnit: RewardedAdUnit?) {
          val sdk = rewardedSdkType()
          Log.d(TAG, "Rewarded clicked from ${sdk?.name ?: "unknown"}")
          sendEvent("onAdClicked", sdk)
        }

        override fun onAdClosed(rewardedAdUnit: RewardedAdUnit?) {
          val sdk = rewardedSdkType()
          Log.d(TAG, "Rewarded closed from ${sdk?.name ?: "unknown"}")
          sendEvent("onAdClosed", sdk)
        }

        override fun onUserEarnedReward(rewardedAdUnit: RewardedAdUnit?, reward: Reward?) {
          if (!rewardedRewardSent.compareAndSet(false, true)) return
          val rewardType = reward?.type ?: ""
          val rewardAmount = reward?.count ?: 0
          val sdk = rewardedSdkType()
          Log.d(TAG, "User earned reward - type: $rewardType, amount: $rewardAmount, sdk: ${sdk?.name ?: "unknown"}")
          sendRewardEvent(rewardType, rewardAmount, sdk)
        }
      })

      Log.d(TAG, "Rewarded listener set successfully")
    } catch (e: Exception) {
      Log.e(TAG, "Error creating rewarded ad unit", e)
      sendEvent("onAdFailed", "Error creating rewarded: ${e.message}")
    }
  }

  // Pause/Resume/Destroy methods for compatibility
  fun pauseAuction() {
    Log.d(TAG, "pauseAuction called")
    bannerView?.stopRefresh()
  }

  fun resumeAuction() {
    Log.d(TAG, "resumeAuction called")
    bannerView?.setAutoRefreshDelay(refreshInterval)
  }

  fun destroyAuction() {
    Log.d(TAG, "destroyAuction called")
    destroy()
  }

  private fun getSdkTypeName(sdk: SdkType?): String {
    return sdk?.name?.lowercase() ?: "unknown"
  }

  // Send event with SDK type (for successful events)
  private fun sendEvent(eventName: String, sdk: SdkType?) {
    val event: WritableMap = Arguments.createMap()
    event.putString("configId", configId)
    event.putString("adUnitId", adUnitId)
    event.putString("sdkType", getSdkTypeName(sdk))

    try {
      reactContext
        .getJSModule(RCTEventEmitter::class.java)
        .receiveEvent(id, eventName, event)
      Log.d(TAG, "Event sent: $eventName - SDK: ${sdk?.name ?: "unknown"}")
    } catch (e: Exception) {
      Log.e(TAG, "Error sending event: $eventName", e)
    }
  }

  // Validates that configId and adUnitId are set before starting an ad operation.
  // Returns the validated (configId, adUnitId) pair so callers can use the values
  // without `!!`. If either is null, logs the failure, emits onAdFailed, and returns null.
  private fun requireParams(operation: String): Pair<String, String>? {
    val cfg = configId
    val aid = adUnitId
    if (cfg == null || aid == null) {
      Log.e(TAG, "Cannot $operation: configId or adUnitId is null")
      sendEvent("onAdFailed", "Config ID or Ad Unit ID is null")
      return null
    }
    return cfg to aid
  }

  private fun requireAuctionParams(operation: String): String? {
    val cfg = configId
    if (cfg.isNullOrBlank() || (adUnitId.isNullOrBlank() && yangoAdUnitId.isNullOrBlank())) {
      sendEvent("onAdFailed", "Cannot $operation: configId and at least one ad unit ID are required")
      return null
    }
    return cfg
  }

  private fun activeSources(gamAdUnitId: String?, yandexAdUnitId: String?): Set<SdkType> = buildSet {
    add(SdkType.PREBID)
    if (!gamAdUnitId.isNullOrBlank()) add(SdkType.GAM)
    if (!yandexAdUnitId.isNullOrBlank()) add(SdkType.YANDEX)
  }.intersect(SdkConfigHolder.priorityOrderSDK.toSet())

  // The handler reports which ad actually won before the RewardedAdUnit callback.
  private fun rewardedSdkType(): SdkType? {
    return rewardedSource
  }

  // Configured sources load independently. A failure is final when every source
  // in the current load cycle has failed.
  private fun reportSourceFailure(failures: SourceFailureTracker, sources: Set<SdkType>, sdk: SdkType?, error: String) {
    if (sdk != null && sdk !in sources) return
    sendEvent("onAdSourceFailed", error, sdk)
    failures.record(sdk, error)?.let { sendEvent("onAdFailed", it) }
  }

  // The SDK stores the auction error here before passing a null bid to the event handler.
  private class TrackedRewardedAdUnit(context: Context, configId: String, handler: RewardedEventHandler) :
    RewardedAdUnit(context, configId, handler) {
    fun prebidErrorMessage(): String? = prebidException?.message
  }

  private inner class TrackedRewardedEventHandler(activity: android.app.Activity, adUnitId: String) : RewardedEventHandler {
    private val delegate = GamRewardedEventHandler(activity, adUnitId)
    @Volatile private var hadPrebidBid = false

    override fun setRewardedEventListener(listener: RewardedVideoEventListener) {
      delegate.setRewardedEventListener(object : RewardedVideoEventListener {
        override fun onPrebidSdkWin() {
          rewardedSource = SdkType.PREBID
          Log.d(TAG, "Rewarded source selected: PREBID")
          listener.onPrebidSdkWin()
        }

        override fun onAdServerWin(reward: Any?) {
          if (hadPrebidBid) Log.d(TAG, "GAM selected its own ad instead of the Prebid bid")
          rewardedSource = SdkType.GAM
          Log.d(TAG, "Rewarded source selected: GAM")
          listener.onAdServerWin(reward)
        }

        override fun onAdFailed(exception: AdException?) {
          val message = exception?.message ?: "Unknown GAM error"
          Log.e(TAG, "GAM rewarded FAILED: $message")
          runOnMainThread { sendEvent("onAdSourceFailed", message, SdkType.GAM) }
          if (hadPrebidBid) {
            rewardedSource = SdkType.PREBID
            Log.d(TAG, "Rewarded falling back to PREBID after GAM failure")
          }
          listener.onAdFailed(exception)
        }

        override fun onAdClicked() = listener.onAdClicked()
        override fun onAdClosed() {
          if (skipPrematureRewardedClose) {
            skipPrematureRewardedClose = false
            Log.d(TAG, "Ignoring early GAM rewarded close emitted with reward")
            return
          }
          listener.onAdClosed()
        }
        override fun onAdDisplayed() = listener.onAdDisplayed()
        override fun onUserEarnedReward() {
          Log.d(TAG, "GAM rewarded reward callback received")
          skipPrematureRewardedClose = true
          // SDK 0.5.5 emits an extra Closed in the same callback turn as Reward.
          // Clear the guard on the next turn so a later genuine dismissal is
          // still forwarded if that SDK behavior is corrected.
          mainHandler.post { skipPrematureRewardedClose = false }
          listener.onUserEarnedReward()
          if (rewardedSource == SdkType.GAM && rewardedRewardSent.compareAndSet(false, true)) {
            val reward = delegate.reward
            sendRewardEvent(reward?.type ?: "", reward?.count ?: 0, SdkType.GAM)
          }
        }
      })
    }

    override fun requestAdWithBid(bid: Bid?) {
      rewardedSource = null
      rewardedRewardSent.set(false)
      skipPrematureRewardedClose = false
      hadPrebidBid = bid != null && bid.price > 0
      if (!hadPrebidBid) {
        val message = (rewardedAdUnit as? TrackedRewardedAdUnit)?.prebidErrorMessage()
          ?: "Prebid did not return a winning bid"
        Log.d(TAG, "Prebid rewarded failed: $message")
        runOnMainThread { sendEvent("onAdSourceFailed", message, SdkType.PREBID) }
      }
      delegate.requestAdWithBid(bid)
    }
    override fun show() = delegate.show()
    override fun trackImpression() = delegate.trackImpression()
    override fun destroy() = delegate.destroy()
    override fun getReward(): Reward? = delegate.reward
  }

  // Send rewarded reward earned event
  private fun sendRewardEvent(rewardType: String, rewardAmount: Int, sdk: SdkType?) {
    val event: WritableMap = Arguments.createMap()
    event.putString("configId", configId)
    event.putString("adUnitId", adUnitId)
    event.putString("sdkType", getSdkTypeName(sdk))
    event.putString("rewardType", rewardType)
    event.putInt("rewardAmount", rewardAmount)

    try {
      reactContext
        .getJSModule(RCTEventEmitter::class.java)
        .receiveEvent(id, "onAdRewardEarned", event)
      Log.d(TAG, "Event sent: onAdRewardEarned - type: $rewardType, amount: $rewardAmount, sdk: ${sdk?.name ?: "unknown"}")
    } catch (e: Exception) {
      Log.e(TAG, "Error sending event: onAdRewardEarned", e)
    }
  }

  // Send event with error message (for failed events)
  private fun sendEvent(eventName: String, error: String, sdk: SdkType? = null) {
    val event: WritableMap = Arguments.createMap()
    event.putString("configId", configId)
    event.putString("adUnitId", adUnitId)
    event.putString("error", error)
    if (sdk != null) {
      event.putString("sdkType", getSdkTypeName(sdk))
    }

    try {
      reactContext
        .getJSModule(RCTEventEmitter::class.java)
        .receiveEvent(id, eventName, event)
      Log.d(TAG, "Event sent: $eventName - Error: $error")
    } catch (e: Exception) {
      Log.e(TAG, "Error sending event: $eventName", e)
    }
  }

  private fun destroyBannerLoader() {
    val loader = bannerLoader
    bannerLoader = null
    try {
      removeAllViews()
      bannerView?.destroy()
      loader?.destroy()
      Log.d(TAG, "Banner loader destroyed")
    } catch (e: Exception) {
      Log.w(TAG, "Error destroying banner: $e")
    } finally {
      bannerView = null
      bannerLoader = null
      adView = null
      isBannerShowing = false
    }
  }

  private fun destroyInterstitialLoader() {
    val loader = interstitialLoader
    interstitialLoader = null
    if (readyInterstitialLoader === loader) readyInterstitialLoader = null
    try {
      loader?.destroy()
      Log.d(TAG, "Interstitial loader destroyed")
    } catch (e: Exception) {
      Log.w(TAG, "Error destroying interstitial: $e")
    } finally {
      interstitialLoader = null
    }
  }

  private fun finishDisplayedInterstitialLoader(loader: MultiInterstitialAdLoader) {
    displayedInterstitialLoader = null
    if (readyInterstitialLoader === loader) readyInterstitialLoader = null
    if (interstitialLoader === loader) {
      destroyInterstitialLoader()
    } else {
      loader.destroy()
    }
  }

  private fun destroyDisplayedInterstitialLoader() {
    val loader = displayedInterstitialLoader ?: return
    displayedInterstitialLoader = null
    if (interstitialLoader !== loader) loader.destroy()
  }

  private fun destroyRewardedAdUnit() {
    try {
      rewardedAdUnit?.destroy()
      Log.d(TAG, "Rewarded ad unit destroyed")
    } catch (e: Exception) {
      Log.w(TAG, "Error destroying rewarded: $e")
    } finally {
      rewardedAdUnit = null
      rewardedSource = null
    }
  }

  fun destroy() {
    Log.d(TAG, "Destroying view")
    runOnMainThread {
      destroyBannerLoader()
      destroyDisplayedInterstitialLoader()
      destroyInterstitialLoader()
      destroyRewardedAdUnit()
      paramsComplete = false
    }
  }

  /**
   * Run a block on the main thread. If already on main, execute immediately.
   * This prevents Prebid OMID SDK from binding ContentObservers to background threads,
   * which would cause WebView calls from non-main threads and crash the app.
   */
  private fun runOnMainThread(block: () -> Unit) {
    val isMainThread = Looper.myLooper() == Looper.getMainLooper()
    if (isMainThread) {
      Log.d(TAG, "runOnMainThread: already on main thread, executing directly")
      block()
    } else {
      Log.w(TAG, "runOnMainThread: called from background thread '${Thread.currentThread().name}', dispatching to main")
      mainHandler.post(block)
    }
  }

  override fun onAttachedToWindow() {
    super.onAttachedToWindow()
    Log.d(TAG, "View attached to window, isBannerShowing=$isBannerShowing")

    // Resume banner refresh that was paused on detach
    bannerView?.setAutoRefreshDelay(refreshInterval)

    // Re-display banner if it was showing before detach
    if (isBannerShowing) {
      post {
        if (adView != null) {
          showBanner()
          Log.d(TAG, "Re-displaying banner after reattach")
        } else {
          Log.w(TAG, "showBanner skipped: adView null after reattach")
        }
      }
    }
  }

  override fun onDetachedFromWindow() {
    super.onDetachedFromWindow()
    Log.d(TAG, "View detached from window")
    // Pause banner refresh while detached to prevent stale view replacements
    bannerView?.stopRefresh()
    // Do not destroy here — navigation causes detach/reattach.
    // Cleanup is handled by ViewManager.onDropViewInstance() when the view is truly removed.
  }
}
