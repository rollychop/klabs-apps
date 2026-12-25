# Puja app: todo and handoff

Updated 2026-12-23. Other projects work in this repo at the same time.

## Rules for puja work
- The app is one folder: `python3 tools/new_app.py "App Name"` (add `--engine` for a plain Kotlin logic module). The package name follows the app name.
- Reuse the shared code. Add to it only with care: prefer new files or a new module, and don't change behaviour other apps rely on. Ownership is in `docs/HANDOFF.md`.
- Pull before you push. Never force-push.
- Developer name: Kitewise. Public contact: hello@klabs.in.
- Ads: go through `core/ads`, test ids only until real ones are supplied.

## Todo
Puja ideas and most others failed the critic. The first app is now a front and back camera app (narrow pass, 2026-12-23).
- [x] Bare camera test app: `apps/dualtest` on branch `claude/dualtest`, throwaway, don't merge
- [ ] Rohit: run it on real phones and send the report. Don't start the full app before that
- [ ] Choose a name, check it is free, then create the module with `tools/new_app.py`
- [ ] Build the app
- [ ] Fresh end-to-end review with a screenshot at every step, repeat until it passes
- [ ] Store listing, graphics, privacy policy, Play declarations

## Learned from the camera test (emulators only)
- CameraX 1.7.0 records both cameras into one 720x1280 file (Preview + VideoCapture, `CompositionSettings`), including a 10-minute run.
- It throws unless the phone declares support, even if both cameras do open together.
- `CompositionSettings` can't crop, so side by side has black bars. A full-height split needs our own drawing step.
- Media3 Transformer 1.11.2 joins two takes in one video, with both sounds mixed.
- First real phone (Galaxy SM-S938B, Android 17, 2026-12-25): both cameras at 30 fps with sound in step for 7 s, joins in under a second. 10 minutes not tested yet.
- Joined AAC sound can start slightly before zero, and `MediaExtractor.sampleTime` is then negative. Loop on `sampleTrackIndex`, or the file looks silent.
- On the slow emulator the sound sometimes ends seconds before the picture. Not seen on the Galaxy.

## State of the shared code (2026-12-22)
- On `main`: build conventions, `core/common`, `core/designsystem`, `core/appshell`, `apps/starter`.
- Also on `main` since 2026-12-23: `core/ads`, `core/testing`.
- Checked: a module made by `new_app.py` from `main` builds a debug APK.

## Before publishing
- Play ids keep the form `in.klabs.<name>` (decided 2026-12-23).
