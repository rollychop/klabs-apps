# Permivia: Play Console answers and launch steps

Checked on 2026-12-22 against the code and the merged release manifest. The answers assume ads are on: with empty ids in `ads.properties`, a release build runs without ads. "Judgement" marks our reading of a rule. None of this is legal advice.

## Before the first upload (Rohit)

- [ ] Search the name Permivia by hand in the Play app and at USPTO. A Play id can never change.
- [ ] Have a fluent Spanish speaker read the questions and the app text.
- [ ] Create the AdMob app with one banner, one native and one interstitial unit, and put the ids in `apps/permivia/ads.properties`.
- [ ] In AdMob, publish a European regulations message and a US states message, or the choices the privacy policy describes won't appear.
- [ ] Switch on GitHub Pages (`main`, `/docs`) so that the privacy page is live.
- [ ] Ask the DMV whether the written test is still offered in Spanish. If not, change the listing.
- [ ] From 1 January 2027, California's AB 1043 (age signals) may apply. Check what Play asks developers to do.
- [ ] Try Google's test ads and TalkBack once on a real phone.

## App content

| Section | Answer |
|---|---|
| Privacy policy | https://rollychop.github.io/klabs-apps/permivia/privacy/ (source: `docs/permivia/privacy/index.html`) |
| Category, tags | Education |
| Ads | Yes |
| Sign-in details | Nothing is restricted. No login. |
| Target audience | 13 to 15, 16 to 17, 18 and over. Not under 13 (judgement: a California permit starts at 15 and a half). |
| Content rating | Reference or education. No to all sensitive content. If asked about alcohol: it is mentioned only as driving law. |
| Advertising ID | Yes: advertising or marketing, analytics, fraud prevention |
| Government apps | No. Not made by or for a government. |
| Financial, health, news | No |

## Data safety

Collects or shares data: **yes**, through the ads SDK. Encrypted in transit: yes. Accounts: none. Deletion request: no, we hold nothing.

Each type is collected and shared, not ephemeral, required, for advertising or marketing, analytics, and fraud prevention:
approximate location (from the IP address), app interactions, crash logs, diagnostics, device or other IDs.

Not declared: answers and results stay on the device (Android's own backup is not collection by us), and an error report is an email that the person sends.

Recheck [Google's ads SDK data disclosure](https://developers.google.com/admob/android/next-gen/privacy/play-data-disclosure) before submitting.

## Rules this listing must keep

- Say "unofficial" in the short description and name the official sources with links ([Misleading claims policy](https://support.google.com/googleplay/android-developer/answer/9514050)). No DMV logo, seal or form image.
- Never say guaranteed, real test questions, or that the test has an official number of questions.
- Later states go inside this app, not into one app per state.

## Listing files

Text: `en-US/`, `es-US/`. Pictures: `graphics/<language>/` in number order, `graphics/icon-512.png`. To rebuild them, see the top of `graphics/build.mjs`.
Feature graphic alt text: "A yellow warning sign with a check mark beside a road." / "Una señal amarilla con una marca de verificación junto a una carretera."
