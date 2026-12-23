import XCTest
import React
import PrebidMobile
import VeonPrebidMobileGAMEventHandlers
import VeonPrebidMultiAdLoader
import VeonPrebidRemoteConfig
@testable import VeonPrebidReactNative

/// Tests that the native view correctly receives and stores props set via KVC,
/// and that all command methods are callable without crashing.
/// This verifies the JS → Native bridge on iOS: when React Native sets a prop
/// or dispatches a command, the native view processes it correctly.
class VeonPrebidReactNativeViewTests: XCTestCase {

    var view: VeonPrebidReactNativeView!

    override func setUp() {
        super.setUp()
        view = VeonPrebidReactNativeView(frame: CGRect(x: 0, y: 0, width: 320, height: 50))
    }

    override func tearDown() {
        view = nil
        super.tearDown()
    }

    // MARK: - Props via KVC (how Fabric ComponentView sets them)

    func testSetAdTypeViaKVC() {
        view.setValue("banner" as NSString, forKey: "adTypeValue")
        XCTAssertEqual(view.adParameters.adType, "banner")
    }

    func testSetConfigIdViaKVC() {
        view.setValue("config-123" as NSString, forKey: "configIdValue")
        XCTAssertEqual(view.adParameters.configId, "config-123")
    }

    func testSetAdUnitIdViaKVC() {
        view.setValue("/network/ad-unit" as NSString, forKey: "adUnitIdValue")
        XCTAssertEqual(view.adParameters.adUnitId, "/network/ad-unit")
    }

    func testSetYangoAdUnitIdViaKVC() {
        view.setValue("R-M-test-unit" as NSString, forKey: "yangoAdUnitIdValue")
        XCTAssertEqual(view.adParameters.yangoAdUnitId, "R-M-test-unit")
    }

    func testEmptyAdUnitIdsViaKVCBecomeNil() {
        view.setValue("/network/ad-unit" as NSString, forKey: "adUnitIdValue")
        view.setValue("R-M-test-unit" as NSString, forKey: "yangoAdUnitIdValue")
        view.setValue("" as NSString, forKey: "adUnitIdValue")
        view.setValue("" as NSString, forKey: "yangoAdUnitIdValue")
        XCTAssertNil(view.adParameters.adUnitId)
        XCTAssertNil(view.adParameters.yangoAdUnitId)
    }

    func testSetWidthViaKVC() {
        view.setValue(NSNumber(value: 320), forKey: "widthValue")
        XCTAssertEqual(view.adParameters.bannerWidth, 320)
    }

    func testSetHeightViaKVC() {
        view.setValue(NSNumber(value: 250), forKey: "heightValue")
        XCTAssertEqual(view.adParameters.bannerHeight, 250)
    }

    func testSetRefreshIntervalViaKVC() {
        view.setValue(NSNumber(value: 60.0), forKey: "refreshIntervalValue")
        XCTAssertEqual(view.adParameters.refreshInterval, 60.0)
    }

    // MARK: - Props via direct property assignment (how ViewManager sets them)

    func testSetAdTypeDirectly() {
        view.adTypeValue = "interstitial"
        XCTAssertEqual(view.adParameters.adType, "interstitial")
    }

    func testSetConfigIdDirectly() {
        view.configIdValue = "my-config"
        XCTAssertEqual(view.adParameters.configId, "my-config")
    }

    func testSetAdUnitIdDirectly() {
        view.adUnitIdValue = "/test/unit"
        XCTAssertEqual(view.adParameters.adUnitId, "/test/unit")
    }

    func testSetWidthDirectly() {
        view.widthValue = 300
        XCTAssertEqual(view.adParameters.bannerWidth, 300)
    }

    func testSetHeightDirectly() {
        view.heightValue = 250
        XCTAssertEqual(view.adParameters.bannerHeight, 250)
    }

    func testSetRefreshIntervalDirectly() {
        view.refreshIntervalValue = 45
        XCTAssertEqual(view.adParameters.refreshInterval, 45.0)
    }

    // MARK: - Default values

    func testDefaultAdParameters() {
        XCTAssertNil(view.adParameters.adType)
        XCTAssertNil(view.adParameters.configId)
        XCTAssertNil(view.adParameters.adUnitId)
        XCTAssertEqual(view.adParameters.bannerWidth, 0)
        XCTAssertEqual(view.adParameters.bannerHeight, 0)
        XCTAssertEqual(view.adParameters.refreshInterval, 30.0)
    }

    // MARK: - Commands respond to selectors (how Fabric ComponentView dispatches them)

    func testRespondsToLoadBanner() {
        XCTAssertTrue(view.responds(to: #selector(VeonPrebidReactNativeView.loadBanner)))
    }

    func testRespondsToShowBanner() {
        XCTAssertTrue(view.responds(to: #selector(VeonPrebidReactNativeView.showBanner)))
    }

    func testRespondsToHideBanner() {
        XCTAssertTrue(view.responds(to: #selector(VeonPrebidReactNativeView.hideBanner)))
    }

    func testRespondsToLoadInterstitial() {
        XCTAssertTrue(view.responds(to: #selector(VeonPrebidReactNativeView.loadInterstitial)))
    }

    func testRespondsToShowInterstitial() {
        XCTAssertTrue(view.responds(to: #selector(VeonPrebidReactNativeView.showInterstitial)))
    }

    func testRespondsToHideInterstitial() {
        XCTAssertTrue(view.responds(to: #selector(VeonPrebidReactNativeView.hideInterstitial)))
    }

    func testRespondsToLoadAndShowRewarded() {
        XCTAssertTrue(view.responds(to: #selector(VeonPrebidReactNativeView.loadRewarded)))
        XCTAssertTrue(view.responds(to: #selector(VeonPrebidReactNativeView.showRewarded)))
    }

    func testRespondsToPauseAuction() {
        XCTAssertTrue(view.responds(to: #selector(VeonPrebidReactNativeView.pauseAuction)))
    }

    func testRespondsToResumeAuction() {
        XCTAssertTrue(view.responds(to: #selector(VeonPrebidReactNativeView.resumeAuction)))
    }

    func testRespondsToDestroyAuction() {
        XCTAssertTrue(view.responds(to: #selector(VeonPrebidReactNativeView.destroyAuction)))
    }

    // MARK: - Commands callable via performSelector (exact path Fabric uses)

    func testPerformSelectorLoadBanner() {
        // Should not crash — missing configId/adUnitId will just log and return
        view.perform(#selector(VeonPrebidReactNativeView.loadBanner))
    }

    func testPerformSelectorShowBanner() {
        view.perform(#selector(VeonPrebidReactNativeView.showBanner))
    }

    func testPerformSelectorHideBanner() {
        view.perform(#selector(VeonPrebidReactNativeView.hideBanner))
    }

    func testPerformSelectorLoadInterstitial() {
        view.perform(#selector(VeonPrebidReactNativeView.loadInterstitial))
    }

    func testPerformSelectorShowInterstitial() {
        view.perform(#selector(VeonPrebidReactNativeView.showInterstitial))
    }

    func testPerformSelectorHideInterstitial() {
        view.perform(#selector(VeonPrebidReactNativeView.hideInterstitial))
    }

    func testPerformSelectorPauseAuction() {
        view.perform(#selector(VeonPrebidReactNativeView.pauseAuction))
    }

    func testPerformSelectorResumeAuction() {
        view.perform(#selector(VeonPrebidReactNativeView.resumeAuction))
    }

    func testPerformSelectorDestroyAuction() {
        view.perform(#selector(VeonPrebidReactNativeView.destroyAuction))
    }

    // MARK: - Event blocks exist as KVC-settable properties

    func testEventBlocksSettableViaKVC() {
        let block: @convention(block) (NSDictionary) -> Void = { _ in }

        // Should not crash — these are the exact keys Fabric ComponentView uses
        view.setValue(block, forKey: "onAdLoaded")
        view.setValue(block, forKey: "onAdDisplayed")
        view.setValue(block, forKey: "onAdFailed")
        view.setValue(block, forKey: "onAdSourceFailed")
        view.setValue(block, forKey: "onAdClicked")
        view.setValue(block, forKey: "onAdClosed")
        view.setValue(block, forKey: "onAdRewardEarned")
    }

    // MARK: - Event callback wiring

    func testOnAdFailedBlockIsAssignable() {
        var callbackFired = false
        view.onAdFailed = { _ in callbackFired = true }

        // Verify block was assigned (not nil)
        XCTAssertNotNil(view.onAdFailed)

        // Invoke directly to verify wiring
        view.onAdFailed?([:])
        XCTAssertTrue(callbackFired)
    }

    func testRewardedDelegateReportsSelectedPrebidSource() {
        view.adParameters.configId = "reward-config"
        view.adParameters.adUnitId = "/network/rewarded"
        view.rewardedSource = "prebid"

        var loadedSource: String?
        view.onAdLoaded = { event in
            loadedSource = event?["sdkType"] as? String
        }
        let handler = GAMRewardedAdEventHandler(adUnitID: "/network/rewarded")
        let adUnit = RewardedAdUnit(configID: "reward-config", eventHandler: handler)

        view.rewardedAdDidReceiveAd(adUnit)

        XCTAssertEqual(loadedSource, "prebid")
    }

    func testRewardedDelegateEmitsRewardPayloadWithGamSource() {
        view.adParameters.configId = "reward-config"
        view.adParameters.adUnitId = "/network/rewarded"
        view.rewardedSource = "gam"

        var events: [[AnyHashable: Any]] = []
        view.onAdRewardEarned = { event in
            if let event { events.append(event) }
        }
        let handler = GAMRewardedAdEventHandler(adUnitID: "/network/rewarded")
        let adUnit = RewardedAdUnit(configID: "reward-config", eventHandler: handler)

        XCTAssertTrue(events.isEmpty)
        let reward = PrebidReward()
        reward.type = "coins"
        reward.count = 5
        view.rewardedAdUserDidEarnReward(adUnit, reward: reward)

        XCTAssertEqual(events.count, 1)
        XCTAssertEqual(events.first?["sdkType"] as? String, "gam")
        XCTAssertEqual(events.first?["rewardType"] as? String, "coins")
        XCTAssertEqual(events.first?["rewardAmount"] as? Int, 5)
    }

    func testMultiBannerLoaderDoesNotReportPartialFailure() {
        view.adParameters.configId = "banner-config"
        view.adParameters.adUnitId = "/network/banner"
        var loadedSource: String?
        var failedSource: String?
        var sourceFailure: [AnyHashable: Any]?
        view.onAdLoaded = { loadedSource = $0?["sdkType"] as? String }
        view.onAdFailed = { failedSource = $0?["sdkType"] as? String }
        view.onAdSourceFailed = { sourceFailure = $0 }

        let loader = VeonMultiBannerAdLoader(
            rootViewController: nil, adSize: CGSize(width: 320, height: 50),
            refreshInterval: 30, configId: "banner-config",
            gamAdUnitId: "/network/banner", yandexAdUnitId: nil
        )
        view.bannerLoader = loader
        view.bannerSourceIdsByLoader[ObjectIdentifier(loader)] = AuctionSourceIds(
            gam: "/network/banner", yandex: nil
        )
        view.bannerLoader(loader, didFailToLoad: .prebid, error: nil)
        let banner = UIView()
        view.bannerLoader(loader, didLoad: banner, from: .gam)

        XCTAssertNil(failedSource)
        XCTAssertEqual(sourceFailure?["sdkType"] as? String, "prebid")
        XCTAssertEqual(sourceFailure?["error"] as? String, "Unknown error")
        XCTAssertEqual(loadedSource, "gam")
        XCTAssertTrue(view.loadedBannerView === banner)
    }

    func testBannerReplacementKeepsVisibleAdUntilNewBannerLoads() {
        view.adParameters.bannerWidth = 320
        view.adParameters.bannerHeight = 50
        let oldLoader = VeonMultiBannerAdLoader(
            rootViewController: nil, adSize: CGSize(width: 320, height: 50),
            refreshInterval: 30, configId: "old", gamAdUnitId: "old", yandexAdUnitId: nil
        )
        let newLoader = VeonMultiBannerAdLoader(
            rootViewController: nil, adSize: CGSize(width: 320, height: 50),
            refreshInterval: 30, configId: "new", gamAdUnitId: "new", yandexAdUnitId: nil
        )
        let oldBanner = UIView()
        view.bannerLoader = oldLoader
        view.loadedBannerView = oldBanner
        view.showBanner()
        view.retiringBannerLoader = oldLoader
        view.bannerLoader = newLoader

        XCTAssertNotNil(oldBanner.superview)
        let newBanner = UIView()
        view.bannerLoader(newLoader, didLoad: newBanner, from: .gam)

        XCTAssertNil(oldBanner.superview)
        XCTAssertNotNil(newBanner.superview)
        XCTAssertTrue(view.loadedBannerView === newBanner)
        XCTAssertNil(view.retiringBannerLoader)
    }

    func testBannerReloadFailureRetainsDisplayedBanner() {
        view.adParameters.bannerWidth = 320
        view.adParameters.bannerHeight = 50
        let oldLoader = VeonMultiBannerAdLoader(
            rootViewController: nil, adSize: CGSize(width: 320, height: 50),
            refreshInterval: 30, configId: "old", gamAdUnitId: "old", yandexAdUnitId: nil
        )
        let newLoader = VeonMultiBannerAdLoader(
            rootViewController: nil, adSize: CGSize(width: 320, height: 50),
            refreshInterval: 30, configId: "new", gamAdUnitId: "new", yandexAdUnitId: nil
        )
        let oldBanner = UIView()
        view.bannerLoader = oldLoader
        view.loadedBannerView = oldBanner
        view.showBanner()
        view.retiringBannerLoader = oldLoader
        view.bannerLoader = newLoader
        view.bannerSourceIdsByLoader[ObjectIdentifier(oldLoader)] = AuctionSourceIds(gam: "old", yandex: nil)
        view.bannerSourceIdsByLoader[ObjectIdentifier(newLoader)] = AuctionSourceIds(gam: "new", yandex: nil)

        view.bannerLoaderDidFailAll(newLoader)

        XCTAssertNotNil(oldBanner.superview)
        XCTAssertTrue(view.bannerLoader === oldLoader)
        XCTAssertNil(view.retiringBannerLoader)
        XCTAssertNotNil(view.bannerSourceIdsByLoader[ObjectIdentifier(oldLoader)])
        XCTAssertNil(view.bannerSourceIdsByLoader[ObjectIdentifier(newLoader)])
    }

    func testBannerReportsFailureOnlyWhenAllSourcesFail() {
        view.adParameters.configId = "banner-config"
        view.adParameters.adUnitId = "/network/banner"
        var failures = 0
        view.onAdFailed = { _ in failures += 1 }
        let loader = VeonMultiBannerAdLoader(
            rootViewController: nil, adSize: CGSize(width: 320, height: 50),
            refreshInterval: 30, configId: "banner-config",
            gamAdUnitId: "/network/banner", yandexAdUnitId: nil
        )
        view.bannerLoader = loader
        view.bannerLoader(loader, didFailToLoad: .prebid, error: nil)
        XCTAssertEqual(failures, 0)
        view.bannerLoaderDidFailAll(loader)
        XCTAssertEqual(failures, 1)
    }

    func testRetiringBannerStillReportsClick() {
        let oldLoader = VeonMultiBannerAdLoader(
            rootViewController: nil, adSize: CGSize(width: 320, height: 50),
            refreshInterval: 30, configId: "old", gamAdUnitId: "old", yandexAdUnitId: nil
        )
        var clicks = 0
        view.onAdClicked = { _ in clicks += 1 }
        view.retiringBannerLoader = oldLoader
        view.bannerLoader(oldLoader, didRecordClickFrom: .prebid)
        XCTAssertEqual(clicks, 1)
    }

    func testMultiInterstitialLoaderDoesNotReportPartialFailure() {
        view.adParameters.configId = "interstitial-config"
        view.adParameters.adUnitId = "/network/interstitial"
        var loadedSource: String?
        var failedSource: String?
        var sourceFailure: [AnyHashable: Any]?
        view.onAdLoaded = { loadedSource = $0?["sdkType"] as? String }
        view.onAdFailed = { failedSource = $0?["sdkType"] as? String }
        view.onAdSourceFailed = { sourceFailure = $0 }

        let loader = VeonMultiInterstitialAdLoader(
            configId: "interstitial-config", gamAdUnitId: "/network/interstitial",
            yandexAdUnitId: nil
        )
        view.interstitialLoader = loader
        view.interstitialSourceIdsByLoader[ObjectIdentifier(loader)] = AuctionSourceIds(
            gam: "/network/interstitial", yandex: nil
        )
        view.interstitialLoader(loader, didFailToLoad: .gam, error: nil)
        view.interstitialLoader(loader, didLoadFrom: .prebid)

        XCTAssertNil(failedSource)
        XCTAssertEqual(sourceFailure?["sdkType"] as? String, "gam")
        XCTAssertEqual(sourceFailure?["error"] as? String, "Unknown error")
        XCTAssertEqual(loadedSource, "prebid")
    }

    func testInterstitialReportsFailureOnlyWhenAllSourcesFail() {
        var failures = 0
        view.onAdFailed = { _ in failures += 1 }
        let loader = VeonMultiInterstitialAdLoader(
            configId: "interstitial-config", gamAdUnitId: "/network/interstitial",
            yandexAdUnitId: nil
        )
        view.interstitialLoader = loader
        view.interstitialSourceIdsByLoader[ObjectIdentifier(loader)] = AuctionSourceIds(
            gam: "/network/interstitial", yandex: nil
        )
        view.interstitialLoader(loader, didFailToLoad: .gam, error: nil)
        XCTAssertEqual(failures, 0)
        view.interstitialLoaderDidFailAll(loader)
        XCTAssertEqual(failures, 1)
    }

    func testBannerSourceFailureUsesIdsFromLoadCycle() {
        var failedSources: [String] = []
        view.onAdSourceFailed = { event in
            if let sdk = event?["sdkType"] as? String { failedSources.append(sdk) }
        }
        let loader = VeonMultiBannerAdLoader(
            rootViewController: nil, adSize: CGSize(width: 320, height: 50),
            refreshInterval: 30, configId: "banner-config",
            gamAdUnitId: "/network/banner", yandexAdUnitId: nil
        )
        view.bannerLoader = loader
        view.bannerSourceIdsByLoader[ObjectIdentifier(loader)] = AuctionSourceIds(
            gam: "/network/banner", yandex: nil
        )
        view.adParameters.adUnitId = nil
        view.adParameters.yangoAdUnitId = "R-M-new-unit"

        view.bannerLoader(loader, didFailToLoad: .gam, error: nil)
        view.bannerLoader(loader, didFailToLoad: .yandex, error: nil)

        XCTAssertEqual(failedSources, ["gam"])
    }

    func testInterstitialSourceFailureUsesIdsFromLoadCycle() {
        var failedSources: [String] = []
        view.onAdSourceFailed = { event in
            if let sdk = event?["sdkType"] as? String { failedSources.append(sdk) }
        }
        let loader = VeonMultiInterstitialAdLoader(
            configId: "interstitial-config", gamAdUnitId: nil,
            yandexAdUnitId: "R-M-original-unit"
        )
        view.interstitialLoader = loader
        view.interstitialSourceIdsByLoader[ObjectIdentifier(loader)] = AuctionSourceIds(
            gam: nil, yandex: "R-M-original-unit"
        )
        view.adParameters.adUnitId = "/network/new-unit"
        view.adParameters.yangoAdUnitId = nil

        view.interstitialLoader(loader, didFailToLoad: .yandex, error: nil)
        view.interstitialLoader(loader, didFailToLoad: .gam, error: nil)

        XCTAssertEqual(failedSources, ["yandex"])
    }

    // MARK: - Interstitial presentation state

    private func makeInterstitialLoader() -> VeonMultiInterstitialAdLoader {
        VeonMultiInterstitialAdLoader(
            configId: "interstitial-config", gamAdUnitId: "/network/interstitial",
            yandexAdUnitId: nil
        )
    }

    func testShowBeforeInterstitialIsReadyKeepsLoadingLoader() {
        let loader = makeInterstitialLoader()
        view.interstitialLoader = loader
        var failure: String?
        view.onAdFailed = { failure = $0?["error"] as? String }

        view.showInterstitial()

        XCTAssertEqual(failure, "No interstitial loaded yet")
        XCTAssertTrue(view.interstitialLoader === loader)
        XCTAssertNil(view.displayedInterstitialLoader)
    }

    func testShowWhileInterstitialIsDisplayedDoesNotReplaceIt() {
        let displayed = makeInterstitialLoader()
        let next = makeInterstitialLoader()
        view.displayedInterstitialLoader = displayed
        view.interstitialLoader = next
        var failure: String?
        view.onAdFailed = { failure = $0?["error"] as? String }

        view.showInterstitial()

        XCTAssertEqual(failure, "An interstitial is already displayed")
        XCTAssertTrue(view.displayedInterstitialLoader === displayed)
        XCTAssertTrue(view.interstitialLoader === next)
    }

    func testDismissOldInterstitialKeepsNextLoaderAndAllowsShowAttempt() {
        let displayed = makeInterstitialLoader()
        let next = makeInterstitialLoader()
        view.displayedInterstitialLoader = displayed
        view.interstitialLoader = next
        var closed = 0
        var shown = 0
        var failure: String?
        view.onAdClosed = { _ in closed += 1 }
        view.onAdDisplayed = { _ in shown += 1 }
        view.onAdFailed = { failure = $0?["error"] as? String }

        view.interstitialLoader(displayed, willPresent: .gam)
        view.interstitialLoader(displayed, didDismiss: .gam)
        view.interstitialLoader(displayed, didDismiss: .gam)
        view.showInterstitial()

        XCTAssertEqual(shown, 1)
        XCTAssertEqual(closed, 1)
        XCTAssertNil(view.displayedInterstitialLoader)
        XCTAssertTrue(view.interstitialLoader === next)
        XCTAssertEqual(failure, "No interstitial loaded yet")
    }

    func testFailedToShowReleasesDisplayedLoader() {
        let displayed = makeInterstitialLoader()
        let next = makeInterstitialLoader()
        view.interstitialLoader = next
        view.displayedInterstitialLoader = displayed
        var failure: [AnyHashable: Any]?
        view.onAdFailed = { failure = $0 }

        view.interstitialLoader(displayed, didFailToShow: .gam, error: nil)

        XCTAssertEqual(failure?["sdkType"] as? String, "gam")
        XCTAssertEqual(failure?["error"] as? String, "Failed to show interstitial")
        XCTAssertNil(view.displayedInterstitialLoader)
        XCTAssertTrue(view.interstitialLoader === next)
    }

    // MARK: - DestroyAuction cleanup

    func testDestroyAuctionCleansUp() {
        view.adTypeValue = "banner"
        view.configIdValue = "test"
        view.adUnitIdValue = "/test/unit"

        view.destroyAuction()

        // After destroy, internal ad objects should be nil
        XCTAssertNil(view.bannerLoader)
        XCTAssertNil(view.interstitialLoader)
        XCTAssertNil(view.loadedBannerView)
    }

    func testDestroyAuctionResetsPausedState() {
        view.pauseAuction()
        XCTAssertTrue(view.auctionPaused)

        view.destroyAuction()

        XCTAssertFalse(view.auctionPaused)
    }

    // MARK: - Multiple prop updates

    func testMultiplePropsSetCorrectly() {
        view.adTypeValue = "banner"
        view.configIdValue = "config-456"
        view.adUnitIdValue = "/network/banner-unit"
        view.widthValue = 728
        view.heightValue = 90
        view.refreshIntervalValue = 120

        XCTAssertEqual(view.adParameters.adType, "banner")
        XCTAssertEqual(view.adParameters.configId, "config-456")
        XCTAssertEqual(view.adParameters.adUnitId, "/network/banner-unit")
        XCTAssertEqual(view.adParameters.bannerWidth, 728)
        XCTAssertEqual(view.adParameters.bannerHeight, 90)
        XCTAssertEqual(view.adParameters.refreshInterval, 120.0)
    }
}
