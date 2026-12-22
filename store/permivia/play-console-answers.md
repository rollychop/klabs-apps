# Permivia: Play Console answers and launch steps

Checked on 2026-12-22 against the code and the merged release manifest. The answers assume real ads. Until real ids are in `ads.properties`, a release build shows Google's test ads, which earn nothing. "Judgement" marks our reading of a rule. None of this is legal advice.

## Before the first upload (Rohit)

- [ ] Search the name Permivia by hand in the Play app and at USPTO. A Play id can never change.
- [ ] Have a fluent Spanish speaker read the questions and the app text.
- [ ] Create the AdMob app with one banner, one native and one interstitial unit, and put the ids in `apps/permivia/ads.properties`.
- [ ] In AdMob, publish a European regulations message and a US states message, or the choices the privacy policy describes won't appear. Add Meta to the ad partners of both.
- [ ] Decide about Meta ads in this app: see "Meta and learners under 18" below. Until then, don't add Permivia to a Meta mediation group in AdMob.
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

Collects or shares data: **yes**, through Google's and Meta's ads SDKs. Encrypted in transit: yes. Accounts: none. Deletion request: no, we hold nothing.

Each type is collected and shared, not ephemeral, required, for advertising or marketing, analytics, and fraud prevention:
approximate location (from the IP address), app interactions, crash logs, diagnostics, device or other IDs.

Not declared: answers and results stay on the device (Android's own backup is not collection by us), and an error report is an email that the person sends.

Meta's SDK starts with the ads even before Meta is set up in AdMob, so these answers include it from the first release. It adds no row that Google's SDK did not already need. Judgement, because Meta gives no Play answers: device details count as diagnostics, the purposes are the same three, and it is encrypted in transit. Its check for the Facebook app is described in the privacy policy, not declared as "Installed apps".

## Meta and learners under 18

- **Meta allows it.** Its [age rules](https://developers.facebook.com/documentation/audience-network/optimization/best-practices/coppa) restrict apps for children under 13. They say nothing about ages 13 to 17.
- **Google's teen setting does not reach Meta.** In the adapter we use (6.22.1.0), only the child setting changes what Meta is told. This was read in the adapter's code. So Meta is not told that a user may be a teenager, and nothing we send asks it to turn off personalized ads for that reason.
- **What still protects learners:** Limited Data Use is always on, and Meta applies it in US states with a privacy law, California included. California also asks for opt-in before selling or sharing the data of someone known to be under 16. The app never asks for age.
- **Recommended (judgement):** launch with Google's ads only, and add Meta later if a lawyer or Rohit is comfortable with the point above. HourTally has no such question.
- Before Meta is on outside the US, check in AdMob's ad inspector that a refusal in the European form stops Meta's bid.

Recheck [Google's ads SDK data disclosure](https://developers.google.com/admob/android/next-gen/privacy/play-data-disclosure) before submitting.

## Rules this listing must keep

- Say "unofficial" in the short description and name the official sources with links ([Misleading claims policy](https://support.google.com/googleplay/android-developer/answer/9514050)). No DMV logo, seal or form image.
- Never say guaranteed, real test questions, or that the test has an official number of questions.
- Later states go inside this app, not into one app per state.

## Listing files

Text: `en-US/`, `es-US/`. Pictures: `graphics/<language>/` in number order, `graphics/icon-512.png`. To rebuild them, see the top of `graphics/build.mjs`.
Feature graphic alt text: "A yellow warning sign with a check mark beside a road." / "Una señal amarilla con una marca de verificación junto a una carretera."
