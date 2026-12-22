# core/ads

AdMob for every app, behind one interface. Where ads may go: [docs/ads/PLACEMENT.md](../../docs/ads/PLACEMENT.md).

```kotlin
// Application.onCreate
ads = createKlabsAds(
    this,
    enabled = BuildConfig.ADS_ENABLED,
    config = AdsConfig(
        units = AdUnits(
            banner = BuildConfig.ADMOB_BANNER_ID,
            native = BuildConfig.ADMOB_NATIVE_ID,
            interstitial = BuildConfig.ADMOB_INTERSTITIAL_ID,
        ),
    ),
)

// MainActivity.onCreate. This order matters: the ads SDK can crash a launch if super comes first.
enableEdgeToEdge()
super.onCreate(savedInstanceState)
// Asks for consent if required, then starts ads
ads.start(this)
setContent {
    CompositionLocalProvider(LocalKlabsAds provides ads) { AppTheme { KlabsAdsHost { App() } } }
}

// Placements, kept together in one file per app
val PeriodBanner = AdPlacement("period_banner", AdFormat.Banner)
val HistoryNative = AdPlacement("history_native", AdFormat.Native)
val ExportDone = AdPlacement("export_interstitial", AdFormat.Interstitial)

KlabsBanner(PeriodBanner)        // KlAppFrame adSlot, only on screens without the tab bar
KlabsNativeCard(HistoryNative)   // a list item

ads.preload(ExportDone)          // on entering the export screen
ads.recordAction()               // when the export finishes
ads.maybeShowInterstitial(activity, ExportDone) { navController.popBackStack() }
```

- Settings: show a "Privacy options" row while `state.privacyOptionsRequired` is true; it calls `showPrivacyOptions`.
- Tests and screenshots: provide `FakeAds()`. It draws real-size placeholders and never uses the network.
  `createKlabsAds` returns it by itself in JVM journeys. `TestAdsOnDeviceTest` loads Google's real test ads on an emulator. Google may have no native ad there; the card must then take no room.
- Purchases: `setAdsRemoved(true)` turns every format off and is remembered.

## Data

Google Mobile Ads Next-Gen SDK 1.7.0 and UMP 4.0.0. No mediation, analytics or Firebase. The advertising ID permission
is kept and SDK data settings are left at their defaults, except a content rating limit of PG. Session, action and
ad-count timers for the limits stay on the device in the `klabs_ads` preferences file.
