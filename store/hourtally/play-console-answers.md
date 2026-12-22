# HourTally: Play Console "App content" answers

Checked on 2026-12-22 against the code and merged release manifest of `claude/hourtally-v1` at 5a0fe70, with the merged manifest from 9b12865 (the app's own manifest and libraries did not change after that). Check again if the build changes. The answers assume ads are on: with the ids in `ads.properties` empty, a release build runs without ads. "Judgement" marks an answer that is a reading of the rules, not something Google states about this kind of app. None of this is legal advice.

| Section | Answer |
|---|---|
| Privacy policy | https://rollychop.github.io/klabs-apps/hourtally/privacy/ (live only after GitHub Pages is switched on, see `HANDOFF.md`). Source: `docs/hourtally/privacy/index.html`. It must be a public web page, not a PDF, and also linked inside the app. |
| Ads | Yes, the app contains ads. |
| Sign-in details | Nothing is restricted. No login. |
| Target audience | 18 and over only (judgement: the app is for employed adults, and this keeps it outside the Families rules). |
| Content rating | Utility or productivity category. Answer No to violence, sexual content, gambling, drugs, user interaction and location sharing. |
| Advertising ID | Yes, used. Purposes: advertising or marketing, analytics, fraud prevention. |
| Government apps | No. Not made by or for a government. |
| Financial features | "My app doesn't provide any financial features". See below. |
| Health, news | No. |
| Foreground service, exact alarms | Nothing to declare. The build requests the general foreground service permission through WorkManager, but no typed foreground service and no exact alarms (judgement; follow Play Console if it asks). |

## Data safety

Overview questions:

| Question | Answer |
|---|---|
| Does the app collect or share any required user data types? | **Yes** (through Google's and Meta's ads SDKs) |
| Is all collected data encrypted in transit? | **Yes** |
| Account creation | The app does not allow accounts |
| Can users request that data is deleted? | **No**. We hold nothing to delete, and the ads data is held by Google and Meta. |

Data types. Each one is **collected and shared**, **not** processed ephemerally, and **required** (the user cannot switch collection off in the app):

| Data type | Why it is declared | Purposes, for both collection and sharing |
|---|---|---|
| Location: approximate location | Google and Meta can work it out from the IP address | Advertising or marketing; Analytics; Fraud prevention, security and compliance |
| App activity: app interactions | Google: launches, taps, video views. Meta: ad views, taps, placement and visibility | Same three |
| App info and performance: crash logs | See the note below | Same three |
| App info and performance: diagnostics | Google: launch time, hang rate, energy use. Meta: device model, screen size, Android and SDK versions | Same three |
| Device or other IDs | Advertising ID (both), app set ID (Google) | Same three |

**Meta.** Meta Audience Network 6.22.1 joins through AdMob bidding ([PR 5](https://github.com/rollychop/klabs-apps/pull/5)) and starts with the ads even before it is set up in AdMob, so these answers include it from the first release. Meta [lists what its SDK may receive](https://developers.facebook.com/blog/post/2022/07/18/resources-for-completing-app-store-data-practice-questionnaires-apps-facebook-or-audience-network-sdk), but gives no Play data types, purposes, encryption or sharing answers. Judgement, not Meta's words: it counts as sharing, because Meta is a third party; device details fit best under diagnostics; the purposes are the same three; and it is encrypted in transit. It adds no row that Google's SDK did not already need. Its manifest also lets the app see whether the Facebook app is installed. Meta does not list that as collected, so "Installed apps" is not declared (judgement); the privacy policy mentions the check.

Crash logs: the ads module leaves the ads SDK's crash reporting on, and the ads thread read a 10 December copy of Google's Next-Gen page that lists crash logs. An earlier copy (updated 2026-11-12) did not. Recheck that page just before submitting.

Not declared, and why:

- **The optional name for time sheets (Personal info).** It is stored on the device and leaves it only in a file the user exports or backs up.
- **Pay rates, estimated pay, income and W-2 figures (Financial info), shifts and notes (App activity, Other user-generated content).** They are processed only on the device. Google does not count that as collection.
- **PDF, CSV and backup files.** The user starts each transfer and picks the destination. Google exempts that from "sharing".
- **Ratings and reviews left on Google Play's own rating card.** The user types them into Google Play, not into HourTally (judgement: Google says each developer must decide this one). See [In-app reviews, Data safety](https://developer.android.com/guide/playcore/in-app-review).
- **Precise location, contacts, email address.** Not used.

Any of these changes makes the answers wrong: adding Firebase, crash reporting, analytics, another ad network, an account, cloud sync or a purchase.

Sources: [Next-Gen ads SDK data disclosure](https://developers.google.com/admob/android/next-gen/privacy/play-data-disclosure), [older ads SDK data disclosure](https://developers.google.com/admob/android/privacy/play-data-disclosure), [Data safety form](https://support.google.com/googleplay/android-developer/answer/10787469).

## Financial features declaration

Select **"My app doesn't provide any financial features"** (judgement).

Reason: HourTally records hours and does arithmetic on numbers the user enters. It does not lend, move, hold or invest money, does not give early access to wages, and does not recommend a financial or tax decision. Google's list includes "Financial advice" and "Other", and its page says nothing about calculators.

If review disagrees, change the answer to **Other** and describe it as: "Work hours log with an on-device estimate of gross pay and of the federal overtime deduction. No accounts, payments, loans, advice or filing."

To keep this true, no screen, notification or listing line may say "you should claim", "maximize your refund" or similar.

Source: [Financial features declaration](https://support.google.com/googleplay/android-developer/answer/13849271).

## Government information

The app reports federal tax and overtime rules, so Google requires clear sources and a clear statement that it is not a government app, in the store listing. Our listing has both; the in-app wording is in `in-app-text.md`. Never use an IRS or Labor Department logo, seal or form image, or their names in the title or icon.

Source: [Misleading claims policy](https://support.google.com/googleplay/android-developer/answer/9514050).

## AdMob setup that the policy depends on

In AdMob, under Privacy & messaging, publish both a **European regulations** message and a **US state regulations** message for this app. Without them, the consent choices described in the privacy policy will not appear. Add **Meta** to the ad partners of both messages ([Google's Meta guide](https://developers.google.com/admob/android/next-gen/mediation/meta)).

## Countries

Recommended: release in the **United States only** at first (judgement, for Rohit to decide). The app is about US overtime law and US tax. It also avoids an open point. PR 5 starts Meta's SDK only after agreement where European consent law applies, but it is unconfirmed whether AdMob still asks Meta's adapter to bid after a refusal. Until AdMob's ad inspector shows it does not, leave the EEA, UK and Switzerland out of the Meta mediation groups.

Source: [US state regulations messages](https://support.google.com/admob/answer/10862202).

## Store graphics

| Asset | File | Google's requirement |
|---|---|---|
| App icon | `graphics/icon-512.png` | 512 x 512, 32-bit PNG, full square, under 1024 KB |
| Feature graphic | `graphics/feature-graphic-1024x500.png` | 1024 x 500, JPEG or 24-bit PNG without alpha |
| Phone screenshots | `graphics/screenshots/`, in number order | 2 to 8, each side 320 to 3840 px, longest side at most 2.3 times the shortest |

Feature graphic alt text (140 characters or less):

> Time card for a 46-hour week. Regular hours are blue bars and the last six hours, on Friday, are orange for overtime.

Screenshot order and captions (sample data, ads off):

1. Clock in and out with one tap
2. See which hours are overtime
3. Estimate your gross pay
4. Look back at every pay period
5. Export your time card as PDF or CSV
6. Estimate your overtime deduction

Source: [Preview assets](https://support.google.com/googleplay/android-developer/answer/9866151).
