# Handoff

Updated 2026-12-22.

## Working
- Build setup, convention plugins, `tools/new_app.py`.
- `core/designsystem`, `core/common`, `core/appshell`, and the full `apps/starter` built on them. Its shrunk release build works too.
- `core/ads`: consent, banner, native, interstitial, app open and rewarded ads with limits, wired into `apps/starter`. Meta Audience Network is in, through AdMob mediation. Release builds show Google's test ads until `ads.properties` has real ids. How to use it: `core/ads/README.md`. Where ads may go: `docs/ads/PLACEMENT.md`.
- `core/testing` and `.github/workflows/tests.yml`: end-to-end journeys with a screenshot at every step. Guide: `docs/TESTING.md`.
- `apps/hourtally`: all screens, on `core/ads` with test ads. Passed an independent critical review. Journeys pass on five screen types and on the GitHub emulator. The shrunk release build works. Pay rules: `docs/hourtally/pay-rules.md`.

- `apps/permivia`, `apps/permivia-engine`: second app, California permit practice in English and Spanish. Built, tested on the JVM and reviewed. Its own list is below.

## Permivia
- Store text, pictures, Play Console answers and the launch steps: `store/permivia/`. Privacy page: `docs/permivia/privacy/`.
- Questions: `apps/permivia-engine/src/main/resources/permivia/*.txt`. The first answer is the right one. Never copy the DMV handbook's wording (CC BY-NC), and never state an official number of questions.
- All rules were checked on 2026-12-22, including two laws that change on 2027-01-01 (AB 435 child restraints, AB 2746 failure to appear). When a rule changes, also update `sources_checked` in both string files.
- [ ] Rohit: the "Before the first upload" list in `store/permivia/play-console-answers.md`
- [ ] Try it on a real phone: TalkBack in both languages, Google's test ads
- [ ] Rohit chose Google and Meta ads together, switchable (2026-12-23). The ads thread is adding the per-app switch to `core/ads`; then set both on in Permivia and re-test
- Other states go inside this app, not into one app per state

## Ads still to do
- [ ] On a real phone: look at Google's native test ad in the starter's Home. The emulator loads the banner and interstitial (`TestAdsOnDeviceTest`), but Google returned no native ad there, so that card has only been seen with sample text
- [ ] Rohit: create the AdMob app and ad units, fill `apps/hourtally/ads.properties`, publish the two privacy messages. Test ads earn nothing
- [ ] Rohit, once the app is live on Play: set up Meta Audience Network (steps in `docs/ads/PLACEMENT.md`). No Meta ad has been seen through AdMob yet; that needs both accounts

## Who owns what
- Repo structure, build-logic, `core/common`, `core/designsystem`, `core/appshell`, `apps/starter`: thread "Set up shared Android app repo".
- `core/ads`: thread "Plan balanced ads and earnings". `core/testing` and the test workflow: thread "Automate app testing and screenshots".
- `apps/hourtally*`: thread "Build top-earning Android app".
- `apps/permivia*`, `store/permivia`: thread "Build the second Android app".

## Next
- [ ] Not tried on a phone yet: screens are only checked in JVM tests
- [ ] HourTally before release: real AdMob ids in `ads.properties`, a live privacy policy page, a Play and trademark name check, a recheck of the deduction limits against the final IRS form, and a run on a real phone, where the History and Deduction native ad cards need a look (no emulator has shown a real one)
