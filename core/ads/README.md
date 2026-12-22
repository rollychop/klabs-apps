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

## Switching networks

Each app's `ads.properties` has two switches. Both are on when left out, apply to debug and release builds, and need a
new build to take effect.

| | `meta=true` | `meta=false` |
|---|---|---|
| `google=true` | Google and Meta compete for each ad | Google's ads only. Meta's software is not in the app |
| `google=false` | No ads | No ads |

Meta can't run alone, because its ads arrive through Google's software. `google=false` therefore means no ads: Google's
software is never started, and Meta's is not in the app. To stop Meta in an app people already have, without an update,
pause its mediation groups in AdMob; Meta's software then still starts.

## Test ads and Meta

- Debug builds always use Google's test ads. Release builds use them too while `ads.properties` has `testAds=true` and
  no real ids. Test ads earn nothing; real ids take over by themselves.
- Meta Audience Network joins through AdMob mediation (bidding). Apps need no code for it: it starts bidding when it is
  added to our ad units in AdMob. Steps: [PLACEMENT.md](../../docs/ads/PLACEMENT.md#meta-audience-network).
- Google's test ad units never return a Meta ad. Debug builds therefore have a second icon, **Meta test ads** (hidden when Meta is off), that asks
  Meta directly for its own test banner, native and full-screen ad.

## Data

Google Mobile Ads Next-Gen SDK 1.7.0, UMP 4.0.0 and Meta Audience Network 6.22.1. No analytics or Firebase. The
advertising ID permission is kept and Google's data settings are left at their defaults, except a content rating limit
of PG. Meta says its SDK may receive device identifiers, device attributes (model, screen size, Android version, SDK
versions) and ad performance (impressions, clicks, placement, viewability). It starts with the ads, even before Meta is
set up in AdMob, so privacy policies must name it unless the app has `meta=false`. Where European consent law applies, it starts only if the person
agreed to Meta on Google's consent form; a later change counts from the next launch. Meta's Limited Data Use is always on: Meta works out the location and
limits data in US states with a privacy law. Session, action and ad-count timers for the limits stay on the device in
the `klabs_ads` preferences file.
