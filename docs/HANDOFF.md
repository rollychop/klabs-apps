# Handoff

Updated 2026-12-22.

## Working
- Build setup, convention plugins, `tools/new_app.py`.
- `core/designsystem`, `core/common`, `core/appshell`, and the full `apps/starter` built on them. Its shrunk release build works too.
- `core/ads`: consent, banner, native, interstitial, app open and rewarded ads with limits, wired into `apps/starter`. Meta Audience Network is in, through AdMob mediation. Release builds show Google's test ads until `ads.properties` has real ids. How to use it: `core/ads/README.md`. Where ads may go: `docs/ads/PLACEMENT.md`.
- `core/testing` and `.github/workflows/tests.yml`: end-to-end journeys with a screenshot at every step. Guide: `docs/TESTING.md`.
- `apps/hourtally`: all screens, on `core/ads` with test ads. Passed an independent critical review. Journeys pass on five screen types and on the GitHub emulator. The shrunk release build works. Pay rules: `docs/hourtally/pay-rules.md`.

## Ads still to do
- [ ] On a real phone: look at Google's native test ad in the starter's Home. The emulator loads the banner and interstitial (`TestAdsOnDeviceTest`), but Google returned no native ad there, so that card has only been seen with sample text
- [ ] Rohit: create the AdMob app and ad units, fill `apps/hourtally/ads.properties`, publish the two privacy messages. Test ads earn nothing
- [ ] Rohit, once the app is live on Play: set up Meta Audience Network (steps in `docs/ads/PLACEMENT.md`). No Meta ad has been seen through AdMob yet; that needs both accounts

## Who owns what
- Repo structure, build-logic, `core/common`, `core/designsystem`, `core/appshell`, `apps/starter`: thread "Set up shared Android app repo".
- `core/ads`: thread "Plan balanced ads and earnings". `core/testing` and the test workflow: thread "Automate app testing and screenshots".
- `apps/hourtally*`: thread "Build top-earning Android app".
- `store/hourtally`, `docs/hourtally/privacy`: thread "Prepare HourTally store graphics and policies". Its state is in `store/hourtally/HANDOFF.md`.

## Next
- [ ] Not tried on a phone yet: screens are only checked in JVM tests
- [ ] HourTally before release: real AdMob ids in `ads.properties`, a live privacy policy page, a Play and trademark name check, a recheck of the deduction limits against the final IRS form, and a run on a real phone, where the History and Deduction native ad cards need a look (no emulator has shown a real one)
