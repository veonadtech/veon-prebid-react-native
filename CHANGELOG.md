# CHANGELOG

## 0.7.2-yango

### Added
* Banner and interstitial auctions can include Yango on Android and iOS through the optional `yangoAdUnitId` prop. Ad events retain the native source name `yandex`.
* iOS registers the Yango source provider from the Veon SDK 0.5.3 CocoaPods modules. Android uses the `0.5.6.1-yango` native SDK branch.

### Changed
* iOS installs Veon SDK 0.5.3, Google Mobile Ads 13.6.0, and Yandex Mobile Ads 8.4.0 through CocoaPods instead of Swift Package Manager. The example adds Vungle, Mintegral, InMobi, and Pangle mediation adapters as pods.
* iOS example uses `use_frameworks!` and `use_modular_headers!` with dynamic framework linkage. Its minimum deployment target is 13.0, as required by the Veon 0.5.3 SDK.
* A GAM `adUnitId` can be omitted for banner and interstitial when `yangoAdUnitId` is supplied.
* Android final load failure now waits for all configured sources, including Yango.
* Android creates a fresh banner or interstitial loader for each manual load, so failed sources and updated ad unit IDs are retried.
* Android emits `onAdDisplayed` for GAM and Yango banner impressions; iOS treats cleared ad unit props as absent IDs.
* Android and iOS preserve presentation callbacks from an interstitial that is already on screen when the next ad starts loading.
* Android uses Yandex Mobile Ads 8.8.0 with Veon Prebid SDK `0.5.6.1-yango`. The example updates the InMobi, Mintegral, Pangle, and Vungle mediation adapters to the versions in the VEON Android installation guide.

### Limitations
* Yango rewarded is unavailable in the current Android and iOS native SDK integrations. A Yango rewarded request emits `onAdSourceFailed`; existing Prebid/GAM rewarded loading remains available when `adUnitId` is provided.

## 0.7.1

### Changed
* Android: reverted the Next-Gen Google Mobile Ads integration to `play-services-ads:23.6.0` and the legacy `eventhandlers` artifact. Banner and interstitial use `MultiBannerLoader` and `MultiInterstitialAdLoader`; rewarded uses `GamRewardedEventHandler`.
* Android: updated Veon Prebid SDK to `0.5.5.1-legacy` and set Kotlin to `2.1.20`. Restored the legacy Google Mobile Ads compatibility check and the library's `minSdkVersion` of 21.
* Android: aligned multi-loader and listener imports with the classes provided by the legacy SDK.

## 0.7.0

### Changed
* Android: upgraded Veon Prebid SDK to 0.5.5 and Kotlin to 2.3.0, which is required to read the SDK's Kotlin metadata.
* iOS: upgraded `VeonPrebidMobile` and `VeonPrebidMobileGAMEventHandlers` to 0.5.3 and `Google-Mobile-Ads-SDK` to 13.6.0. The example continues to install them through CocoaPods.
* iOS: banner and interstitial now use the 0.5.3 Multi Ad Loaders for independent Prebid and GAM requests. The `configHost` URL is passed to the iOS remote configuration module for source priority.
* Updated the example's CocoaPods version and added an Xcode 26 workaround for React Native's `fmt` pod.

### Added
* Added `onAdSourceFailed` for each source-specific failure, including the failing source in `sdkType`. `onAdFailed` remains the final load or presentation failure callback; another source can still load after a source failure.
* iOS XCTest target and coverage for the native event bridge and rewarded source and reward payload; updated Android and JS event tests.

### Fixed
* Rewarded callbacks report the selected ad source instead of inferring it from the presence of a Prebid bid. Android uses an Activity to present a Prebid rewarded creative.
* Reward notifications are forwarded from the ad SDK's earned-reward callback; the example shows its reward alert after the ad closes.
* iOS banner, interstitial, and rewarded callbacks now expose the relevant ad source to React Native.

## 0.6.1
### Changed
* Maintenance release of 0.6.0 with no public API changes.

## 0.6.0
### Changed
* **Android: migrated to the Google Next-Gen Mobile Ads SDK (GMA)** for the banner and interstitial GAM waterfall fallback, and bumped the Veon Prebid SDK 0.3.2 → 0.4.2:
  * Banner: `MultiBannerLoader` → `MultiBannerLoaderNextGenGam`; interstitial: `MultiInterstitialAdLoader` → `MultiInterstitialAdLoaderNextGenGam` (`org.prebid.mobile.api.multiloadernextgen`)
  * Multi-loader listeners moved package: `api.multiadloader.listeners` → `api.multiloadercommon` (interfaces unchanged)
  * Rewarded GAM fallback handler: `GamRewardedEventHandler` → `NextGenRewardedEventHandler` — the Prebid header-bidding path (`RewardedAdUnit`, winning-bid detection) is untouched; only the ad-server event handler swapped, forced because the two GMA SDKs cannot coexist
  * SDK init now initializes the Next-Gen GMA SDK (`MobileAds.initialize` with `InitializationConfig`) on a background thread, reading the AdMob application id from the host app's manifest `com.google.android.gms.ads.APPLICATION_ID` meta-data; dropped the legacy `checkGoogleMobileAdsCompatibility` call
* Android dependencies: replaced `play-services-ads` with the Next-Gen `ads-mobile-sdk:0.25.0-beta01`, `eventhandlers` → `eventhandlers.nextgen`, and excluded `play-services-ads-api` (its base `com.google.android.gms.ads.*` classes duplicate those bundled in the Next-Gen SDK, which would otherwise fail the build)
* Android `minSdkVersion` raised 21 → 24 (required by the Next-Gen GMA SDK)
* Interstitial container size is now derived from the bid response (`bid.w`/`bid.h`) instead of
* always filling the screen, capped so it never exceeds the display's size

## 0.5.0
### Added
* **Rewarded video ad format** — full support across JS, iOS, and Android (was missing from the React Native port, only iOS had partial scaffolding):
  * New commands: `loadRewarded` / `showRewarded` exposed via `AdController`, `useVeonPrebidAd` hook, and the native component spec
  * New event: `onAdRewardEarned` with `{ configId, adUnitId, sdkType, rewardType, rewardAmount }` payload
  * New type: `RewardData` exported from the package root
* `RewardedExample` component in `example/src/BannerExample.tsx` showing the minimal load → show → reward earned flow
* Rewarded section in the example app demonstrating explicit load/show buttons and the reward earned Alert
* Unit test coverage for the new rewarded commands, event propagation, and hook type-guards (49/49 tests passing)

### Fixed
* iOS: `rewardedAdUserDidEarnReward` delegate now forwards the reward payload to JS (previously only logged via `NSLog`)
* iOS: `loadRewardVideo` now clears the prior `RewardedAdUnit` delegate before reassigning — prevents duplicate `onAdLoaded` / `onAdFailed` callbacks on rapid double-loads

### Changed
* iOS: removed auto-show inside `rewardedAdDidReceiveAd` — publishers must now call `showRewarded()` explicitly (matches Android behaviour and the interstitial pattern)
* iOS: `loadInterstitial` / `showInterstitial` / `hideInterstitial` no longer branch internally based on `adType === "rewardvideo"` — use the dedicated `loadRewarded` / `showRewarded` commands instead
* Android: rewarded `sdkType` is detected from `bidResponse.winningBid` (Prebid vs GAM) instead of being hardcoded
* iOS: rewarded `sdkType` documented as always reporting `"prebid"` — Prebid iOS SDK does not publicly expose the mediated source for rewarded ads (unlike Android)

## 0.4.0
### Changed
* Android version upgraded to 0.3.2
* Enables video player click for rewarded ads with clickthrough URL
* GAM ad is requested even if the Prebid SDK is not initialized

## 0.3.0
* **fix(init):** `VeonPrebidSDK.initialize()` is now guaranteed to resolve or reject within `initTimeoutMillis` (default 15 s) — previously the promise could hang indefinitely on network stalls, causing publishers' splash screens to freeze.
  * iOS: `Prebid.initializeSDK` status/error parameters are now honoured — `.failed` rejects with `INIT_FAILED` (previously resolved as "successfully"); added 20 s native safety timer.
  * Android: removed `NO_ACTIVITY` hard-fail on cold-start splash (falls back to application context); reordered `setPbsDebug` / `setTimeoutMillis` / `setShareGeoLocation` / `checkGoogleMobileAdsCompatibility` to run **before** `initializeSdk`; added 20 s native safety timer; concurrent-init guard.
  * JS: added `initTimeoutMillis` to `PrebidConfig`; `initialize()` wraps the native call in `Promise.race` and clears the cached promise on any rejection so retries work.
  * New rejection codes: `INIT_TIMEOUT`, `INIT_TIMEOUT_NATIVE`, `INIT_IN_PROGRESS`, `NO_CONTEXT` (Android).
* iOS native dependencies upgraded: VeonPrebidMobile 0.0.5 → 0.1.0, VeonPrebidMobileGAMEventHandlers 0.0.5 → 0.1.0, Google-Mobile-Ads-SDK 12.3.0 → 13.0.0 (required by the new event handlers pod)
* Android SDK version updated to 0.3.0
## Fixed
* Make NativeDataAsset len optional like iOS
* hb_cache_id_local is not added to targetingKeywords if adObject is null
* Fix bar layout params is null
* Fix Adm native wrapper parsing
* Exception during looking for cache
* Fix Unit tests
## Changed
* Send ifa_type for IFA
* Resume refreshing for Mediation banner
* Readable exceptions and useless logs
* ORTB config for ad unit level (Aligns with iOS implementation)
* Reusable rendering API banner (removes the destruction of Prebid WebView when it is detached
  from the screen. So now the Prebid banner can be used in the RecyclerView and can be reused
  many times to show the advertisement faster.)
* minSdkVersion upgraded to 23
* GAM SDK upgraded to 25.1.0

## 0.2.7
### Fixed
* Android: "Could not find generated setter for class VeonPrebidReactNativeViewManager" — implemented Codegen-generated `VeonPrebidReactNativeViewManagerInterface` and `VeonPrebidReactNativeViewManagerDelegate` for Fabric (New Architecture) compatibility while preserving `@ReactProp` annotations for Old Architecture backward compatibility

### Added
* Android unit tests (46 tests) — ViewManager prop/command dispatch via delegate and Paper fallback
* iOS unit tests (32 tests) — native view KVC prop setting, selector-based command dispatch, event wiring
* JS unit tests (31 tests) — component prop forwarding, imperative command dispatch, event callbacks, VeonPrebidView ref forwarding, null ref safety after unmount

## 0.2.6
### Fixed
* Android: banner ad disappearing when navigating to another screen — added `onAttachedToWindow` to re-display banner after reattach and `onDetachedFromWindow` now pauses refresh to prevent stale view replacements

## 0.2.5
### Fixed
* iOS: The Ad with custom sizes is not loaded from GAM Admanager with error "Invalid ad width or height".
### Changed
* Android SDK bumped to ver 0.2.0

## 0.2.4
### Fixed
* Android: banner ad disappearing after navigating away and returning — removed premature `destroy()` call from `onDetachedFromWindow` (cleanup now handled by `ViewManager.onDropViewInstance()` only)
* Android: wrapped `receiveCommand` dispatches in `UiThreadUtil.runOnUiThread` to ensure command execution is serialized on the UI thread

## 0.2.3
### Fixed
* Android: string command handler now matches by name (`"loadBanner"`) with numeric string fallback (`"0"`)

## 0.2.2
### Fixed
* iOS: `failed to verify module interface of 'PrebidMobileGAMEventHandlers'` — added `-no-verify-emitted-module-interface` and `DEFINES_MODULE` to native pod (0.0.5) podspec
* iOS: `'Commands' is a reserved export` — added clean JS generator (`scripts/generate-native-component-js.js`) to strip TypeScript syntax from codegen spec output
* Metro: `Could not find component config for native component` — added `"react-native": "./src/index.tsx"` to package.json `exports` so Metro loads TypeScript source directly
* Android: `Unknown command` — string command handler now matches by name (`"loadBanner"`) with numeric string fallback (`"0"`)

### Changed
* Dropped Expo support — SDK now targets bare React Native CLI only
* Removed `app.plugin.js` (Expo config plugin)
* Removed `ios/veon_prebid_helper.rb` (post-install helper no longer needed)
* Removed `@expo/config-plugins` from dependencies
* iOS native dependencies upgraded: VeonPrebidMobile 0.0.4 → 0.0.5, VeonPrebidMobileGAMEventHandlers 0.0.4 → 0.0.5
* Simplified example Podfile — redundant pod declarations removed (auto-linked via podspec)
* Updated installation docs for bare RN CLI (EN + RU)

## 0.1.9
### Changed
* Expo config plugin now writes `use_frameworks! :linkage => :static` directly to Podfile for reliable iOS builds
* Simplified `app.plugin.js` — removed redundant Podfile.properties.json approach

## 0.1.8
### Added
* `error` and `sdkType` fields to Fabric event payload (Codegen spec + ComponentView.mm)
* `@expo/config-plugins` as optional peer dependency
* `./app.plugin.js` and `./app.plugin` to package.json `exports`

## 0.1.7
### Added
* iOS static frameworks support in Expo config plugin (`use_frameworks! :linkage => :static`)
* Post-install hook for VeonPrebidMobile Swift module resolution

## 0.1.6
### Added
* Native commands for banner and interstitial actions via UIManager dispatch
* Fabric migration for iOS — `VeonPrebidReactNativeViewComponentView.mm` command handling

### Changed
* Refactored `VeonPrebidAd.tsx` to use imperative commands via Codegen
* Updated `VeonPrebidReactNativeViewNativeComponent.ts` with command definitions

## 0.1.5
### Added
* Expo config plugin (`app.plugin.js`) for automatic iOS build configuration
* CocoaPods dependencies and Swift module setup via plugin

### Changed
* Simplified `VeonPrebidReactNativeViewComponentView.mm` event bridging
* Updated podspec with improved dependency management
* Android `compileSdk` and `targetSdk` upgraded

## 0.1.4
### Fixed
* Android: Prebid UI operations now run on the main thread to prevent threading issues

### Changed
* Updated podspec with additional pod dependencies
* Updated peer dependencies

## 0.1.3
### Fixed
* iOS build failure (`'react/utils/fnv1a.h' file not found`) when using `use_frameworks! :linkage => :static` on React Native 0.76+
* TypeScript build errors preventing `npm publish` (duplicate `AdType` export, missing `AdConfig`/`AdEventListener` types, `onAdFailed` type mismatch with native component)

### Changed
* Added `HEADER_SEARCH_PATHS` to podspec for React Native Fabric framework headers when `USE_FRAMEWORKS` is enabled
* Aligned `VeonPrebidViewProps` event signatures with native `AdEventPayload` (`adId`, `sdk`, `message`)
* Set minimum peer dependency to `react-native >= 0.76.0`

### Removed
* Lefthook pre-commit hooks
* `package-lock.json` and `Podfile.lock` from git tracking

## 0.1.1
### Changed
* Android SDK version updated to 0.1.1

## 0.1.0
* Initial release
