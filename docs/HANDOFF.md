# Handoff

Updated 2026-12-22.

## Working
- Build setup, convention plugins, `tools/new_app.py`, and the empty `apps/hourtally` with `apps/hourtally-engine`.
- `core/designsystem`, `core/common`, `core/appshell`, and the full `apps/starter` built on them. Its shrunk release build works too.
- `core/ads`: consent, banner, native, interstitial, app open and rewarded ads with limits, wired into `apps/starter`. How to use it: `core/ads/README.md`. Where ads may go: `docs/ads/PLACEMENT.md`.
- `core/testing` and `.github/workflows/tests.yml`: end-to-end journeys with a screenshot at every step. Guide: `docs/TESTING.md`.

## Ads still to do
- [ ] On a real phone: look at Google's native test ad in the starter's Home. The emulator loads the banner and interstitial (`TestAdsOnDeviceTest`), but Google returned no native ad there, so that card has only been seen with sample text
- [ ] Wire HourTally's placements from the table in `docs/ads/PLACEMENT.md`
- [ ] Rohit: create the AdMob app and ad units, fill `apps/hourtally/ads.properties`, publish the two privacy messages

## Who owns what
- Repo structure, build-logic, `core/common`, `core/designsystem`, `core/appshell`, `apps/starter`: thread "Set up shared Android app repo".
- `core/ads`: thread "Plan balanced ads and earnings". `core/testing` and the test workflow: thread "Automate app testing and screenshots".
- `apps/hourtally*`: thread "Build top-earning Android app".

## Next
- [ ] Not tried on a phone yet: screens are only checked in JVM tests
