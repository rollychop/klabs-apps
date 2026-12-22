# Handoff

Updated 2026-12-22.

## Working
- Build setup, convention plugins, `tools/new_app.py`, and the empty `apps/hourtally` with `apps/hourtally-engine`.
- `core/designsystem`, `core/common`, `core/appshell`, and the full `apps/starter` built on them. Its shrunk release build works too.
- `core/testing` and `.github/workflows/tests.yml`: end-to-end journeys with a screenshot at every step. Guide: `docs/TESTING.md`.

- `apps/hourtally`: all screens, on `core/ads` with test ads. Four journeys pass on five screen types. The shrunk release build works. Pay rules: `docs/hourtally/pay-rules.md`.

## Who owns what
- Repo structure, build-logic, `core/common`, `core/designsystem`, `core/appshell`, `apps/starter`: thread "Set up shared Android app repo".
- `core/ads`: thread "Plan balanced ads and earnings". `core/testing` and the test workflow: thread "Automate app testing and screenshots".
- `apps/hourtally*`: thread "Build top-earning Android app".

## Next
- [ ] Connect `core/ads` in the starter: banner in `StarterUi(adSlot)`, consent entry in `onAdPrivacy`
- [ ] Not tried on a phone yet: screens are only checked in JVM tests
- [ ] `core/ads`
- [ ] HourTally: independent critical review, then fix what it finds
- [ ] HourTally before release: real AdMob ids in `ads.properties`, a live privacy policy page, a Play and trademark name check, a recheck of the deduction limits against the final IRS form, and a run on a real phone
- [ ] Move the `NoNullnessRewrite` rule from `apps/hourtally/proguard-rules.pro` to `core/common/consumer-rules.pro`: every app that uses `core/common` needs it
