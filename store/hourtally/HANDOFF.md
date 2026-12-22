# Handoff: HourTally store graphics and policies
Updated 2026-12-22. Thread: "Prepare HourTally store graphics and policies". Branch: `claude/project-thread-a2jp6v`.

## Files
- `graphics/`: icon, feature graphic, adaptive icon XML (`android-res/`), and `build.mjs`, which regenerates all of them
- `play-console-answers.md`: every App content answer, with sources
- `in-app-text.md`: disclaimers and privacy wording for the app
- `../../docs/hourtally/privacy/index.html`: the privacy policy page
- Listing text belongs to the "Research Play Store search demand" thread: project files, `store/hourtally/`

## Colours
Old punch clocks printed overtime in red on a manila card. Regular time is ink; overtime is vermilion and nothing else is.

| Name | Hex | Use | Contrast |
|---|---|---|---|
| Ink | 1B2559 | Icon ground, regular hours, light theme text | 13.5 on paper |
| Manila | F4DDA0 | Card surfaces, marks on ink | 10.8 on ink |
| Vermilion | FF5B35 | Overtime bars and fills | 4.7 on ink; only 2.9 on paper, so not for text there |
| Vermilion text | B32A0A | Overtime text on light surfaces | 4.8 on manila |
| Vermilion text, dark | FF8466 | Overtime text on dark surfaces | 7.5 on night |
| Paper | FBF7EC | Light background | |
| Night | 0E1433 | Dark background | |

## Facts the policy assumes. Confirm against the release build
App thread confirmed on 2026-12-22 that it is building to these: no server or analytics, cloud backup off, WorkManager reminder (no exact alarms, no foreground service of ours, no location), "Delete all data" in Settings, no purchase. Ads thread confirmed on 2026-12-22, module not merged yet: Next-Gen SDK 1.7.0 and UMP 4.0.0, no mediation or analytics, AD_ID kept, default data settings, PG maximum ad rating, and an on-device `klabs_ads` preferences file for ad limits. The SDK adds INTERNET, ACCESS_NETWORK_STATE and READ_BASIC_PHONE_STATE.

- [ ] No server, analytics, crash reporting or mediation; only the Google Mobile Ads Next-Gen SDK (version catalog: 1.7.0) and its consent SDK (4.0.0)
- [ ] AD_ID permission kept, ads SDK data settings left at default
- [ ] Android cloud backup off, and device transfer excluded through `dataExtractionRules`. `allowBackup="false"` alone does not stop device transfer on some phones ([Android docs](https://developer.android.com/about/versions/12/backup-restore)). If either stays on, "stays on your device" is false and the policy must change.
- [ ] Permissions are only notifications, internet, network state, and what the ads SDK and WorkManager merge in, such as boot completed and wake lock (read the merged manifest)
- [ ] Users can delete individual entries, and "Delete all data" clears the database, settings and cached exports
- [ ] Settings shows the privacy policy, and privacy choices where required
- [ ] No in-app purchase

## Todo
- [ ] Recheck Google's Next-Gen ads data disclosure page just before submitting
- [x] Ads thread confirmed its facts above
- [ ] App thread replaces the template's `allowBackup="true"` and include rules, which still copy user data and `klabs_ads` off the device
- [x] Developer name (Kitewise) and public privacy email (hello@klabs.in), from Rohit on 2026-12-22. Effective date set to the same day; change it if the policy changes.
- [ ] Merge PR 1, then GitHub repo Settings > Pages > Deploy from a branch > `main`, `/docs`. The page is then https://rollychop.github.io/klabs-apps/hourtally/privacy/. Hosting there is our proposal; Rohit has not confirmed it.
- [ ] Open that address signed out, then put it in the app and Play Console
- [ ] Publish the European and US state messages in AdMob
- [ ] Screenshots from the release build, captions in `play-console-answers.md`
- [ ] Rohit or a lawyer reads the policy before launch
