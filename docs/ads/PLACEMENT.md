# Ad placement rules

For every app in this repo. Written 2026-12-22; Google's pages were read as copies from Nov to Dec 2026.
The code limits are in `core/ads` (`AdCaps`, `AdPolicy`). The placement choices are up to each app.

## Principles

1. An ad never sits between a person and the thing they opened the app to do.
2. Ads follow finished work. They never interrupt it, delay it or gate the user's own data.
3. Retention is worth more than one extra impression: income is daily users times ads per user.
4. If no ad is ready, the app carries on at once and leaves no gap.

## Formats

| Format | Where it goes | Never |
|---|---|---|
| Banner (large anchored adaptive) | Bottom of reading screens that have **no** bottom navigation | Next to buttons, or between content and a navigation bar |
| Native card | In a list after real items, or below a result | First item, on a form, or on screen together with a banner |
| Interstitial | After a finished task, on the way back | Launch, exit, Back, forms, before a result |
| App open | Off by default. Warm return after a real absence | First sessions; widget, notification or shortcut opens; apps for children |
| Rewarded | A bonus the user asks for | Exporting or reading their own data |

One ad on screen at a time. Onboarding, settings, privacy, backup and any quick one-tap screen have none.

**Bottom navigation matters.** AdMob discourages banners "sandwiched" between content and app navigation, because they
collect accidental clicks. Tab screens therefore use a native card. Detail screens without the bar use the banner.

## Limits in code (defaults)

| Limit | Value | Reason |
|---|---|---|
| No full-screen ads for new users | first 3 days and first 2 sessions | Our choice: protect early retention |
| Interstitial warm-up | 60 seconds into a session | Our choice |
| Finished actions between interstitials | 3 | Google's floor is 2; `AdCaps` rejects anything lower |
| Interstitials | 1 per session, 2 per day | Our choice |
| Gap after any full-screen ad | 10 minutes | Google forbids back-to-back interstitials |
| App open | 30 minutes away, 4 hours apart, 1 per day | Google says it works best in apps opened more than once every 4 hours |

A session ends after 30 minutes in the background.

## HourTally

| Screen | Ad | Placement id |
|---|---|---|
| Home / clock, add or edit shift, onboarding, jobs, settings, backup | None | |
| History, 3 or more pay periods | One native card after the third period | `history_native` |
| History, fewer than 3 periods | None | |
| Pay-period detail (no bottom navigation) | Banner | `period_banner` |
| Overtime deduction | Native card below the result and disclaimer | `deduction_native` |
| Returning from a finished export | Interstitial, if the limits allow | `export_interstitial` |
| Returning from a completed W-2 check | Interstitial, if the limits allow | `w2_interstitial` |

- This differs from the build spec once: the spec puts a banner on History until three periods exist. History has bottom
  navigation, so that banner would be the discouraged sandwich. New users simply see no ad there.
- If `ReviewPrompt.onGoodMoment` returns true, Play was asked for a rating: skip the interstitial.
- Call `recordAction()` when a shift is saved, a clock-out completes, an export finishes or a W-2 check completes.
- The export file must be saved or shared before the interstitial is requested.
- Leave app open and rewarded off for v1, as the spec says.
- Never pass wages, employers or tax figures to the ads module.

### What it may earn

The critic's estimate for this ad load is about $0.0068 per daily user, or roughly **$810 a month at 4,000 daily users**.
That assumed 0.1 app open ads per session. Without them, using the same assumed prices, it is about $0.0056, or roughly
**$670 a month**. Users, retention and ad prices are all guesses until the app has real traffic; most new apps earn less.

Per session: banner 1.2 x $0.70, native 0.3 x $3.50, interstitial 0.1 x $9 = $2.79 per 1,000 sessions; 2 sessions a day.

### After launch, change one thing at a time

1. Wait for 4 weeks of data or 1,000 daily users.
2. Try app open ads first. Keep them only if day-7 retention does not fall.
3. Then try 3 interstitials per day.
4. A remove-ads purchase calls `setAdsRemoved(true)`; everything else already obeys it.

## Permivia

| Screen | Ad | Placement id |
|---|---|---|
| Welcome, every question, Mock test, Signs, Settings, Sources | None | |
| Practice | One native card after the third topic | `topics_native` |
| Result | Native card below the score and buttons | `result_native` |
| Review answers (no bottom navigation) | Banner | `review_banner` |
| "Done" on the result of a set of 10 or more | Interstitial, if the limits allow; never on Back | `set_finished_interstitial` |

- Learners study for days, not months, so the grace period is one session instead of three days. All other limits are the defaults.
- Everyone gets the teen ad treatment and G-rated ads, because permits start at 15 and a half. Meta's adapter does not pass the teen setting on, so keep Permivia out of Meta mediation groups until Rohit decides: see "Meta and learners under 18" in `store/permivia/play-console-answers.md`.

## AdMob console

- Create one ad unit per format and put the ids in `apps/<name>/ads.properties`.
- Set banner refresh to 60 seconds.
- Under Privacy & messaging, publish a European regulations message and a US states message. Without them the
  consent code has nothing to show.
- Publish `app-ads.txt` on the developer website named in the Play listing.
- Block sensitive categories you do not want beside pay data, such as payday loans and gambling.
- Never tap your own live ads. Debug builds always request Google's test ads.

## Meta Audience Network

Meta bids against Google for each banner, native and interstitial ad, and the higher bid shows. The code is in every app
already. Meta has no app open ads here, and it only serves apps that are live on Google Play, so do this after launch:

1. In Meta Monetization Manager, add the app and create one placement per format. Pick **Native**, not Native Banner.
2. In AdMob, under Mediation, set up Meta Audience Network bidding with the system user access token from Meta.
3. Create one mediation group per format and map each AdMob ad unit to its Meta placement. Leave the EEA, UK and
   Switzerland out of the group's locations at first. The app doesn't start Meta's software there without consent, but
   nobody has yet confirmed, with ad inspector, that AdMob then also stops asking it for bids.
4. In AdMob's Privacy & messaging, add Meta to the ad partners of both messages.
5. Add Meta's line to `app-ads.txt`.
6. To check it, register the phone as a test device in both consoles, install and sign in to the Facebook app, then use
   AdMob's ad inspector with a single-source test.

## Sources

- Interstitials: https://support.google.com/admob/answer/6201362 and https://support.google.com/googleplay/android-developer/answer/9857753
- Banners: https://support.google.com/admob/answer/6275345 and https://support.google.com/admob/answer/16875101
- App open: https://support.google.com/admob/answer/9341964
- Native: https://support.google.com/admob/answer/6329638
- US privacy: https://developers.google.com/admob/android/next-gen/privacy/us-iab-support
- Meta: https://developers.google.com/admob/android/next-gen/mediation/meta and https://developers.facebook.com/docs/audience-network/optimization/best-practices/an-policy
- SDK choice: https://developers.google.com/ads/blog/posts/2026/07/announcing-google-mobile-ads-next-gen
