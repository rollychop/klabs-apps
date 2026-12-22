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

## Release build check, 2026-12-22
`claude/hourtally-v1` at 44adfd7, rechecked at 9b12865 and 5a0fe70 (adds an optional name for time sheets, now in the policy): code and merged release manifest read.

Matches the policy:
- [x] No server, analytics, crash reporting, account or purchase. The only Google libraries are the Next-Gen ads SDK 1.7.0, UMP 4.0.0 and Play in-app review 2.0.2.
- [x] `allowBackup="false"`, and every domain excluded from cloud backup and device transfer
- [x] Permissions: notifications, internet, network state, basic phone state, advertising ID, wake lock, foreground service. No location.
- [x] Individual shifts and jobs can be deleted. "Delete all data" clears the database, tax figures, reminder and cached exports.
- [x] Settings opens the policy address, and shows ad privacy choices only when UMP requires them
- [x] Disclaimers, W-2 note, export warning and official links are in place

Fixed in 9b12865:
- [x] Setup said "Everything stays on this phone", which the ads SDK made untrue
- [x] "Delete all data" said it removes every setting, but theme, motion and haptics stay
- [x] The ads SDK manifest removes `RECEIVE_BOOT_COMPLETED`, which WorkManager needs to restore the clock-out reminder after a restart. The app now declares it itself, and it is in the merged manifest. Not tried on a restarted phone.

## Meta Audience Network, added at Rohit's request
PR 5 adds Meta Audience Network 6.22.1 through AdMob bidding. The policy and Play answers already name it.

- [ ] PR 5 is merged. If it is dropped, take Meta out of the policy and `play-console-answers.md`.
- [x] No new permissions from Meta: the ads thread checked HourTally's shrunk release manifest. It adds one package query, for the Facebook app.
- [ ] PR 5 has the European consent gate for Meta (promised by the ads thread on 2026-12-22; the policy relies on it)
- [ ] Rohit decides on countries: US only is recommended, see `play-console-answers.md`

## Todo
- [ ] Recheck Google's Next-Gen ads data disclosure page just before submitting
- [x] Ads thread confirmed its facts above
- [x] App thread turned Android backup off
- [x] Recheck the manifest after the three changes above
- [x] Developer name (Kitewise) and public privacy email (hello@klabs.in), from Rohit on 2026-12-22. Effective date set to the same day; change it if the policy changes.
- [ ] Merge PR 1, then GitHub repo Settings > Pages > Deploy from a branch > `main`, `/docs`. The page is then https://rollychop.github.io/klabs-apps/hourtally/privacy/. Hosting there is our proposal; Rohit has not confirmed it.
- [ ] Open that address signed out, then put it in the app and Play Console
- [ ] Publish the European and US state messages in AdMob
- [x] Store screenshots: `graphics/screenshots/`, built by `graphics/screenshots.mjs`. Rebuild if the screens change. Captions in `play-console-answers.md`
- [ ] Rohit or a lawyer reads the policy before launch
