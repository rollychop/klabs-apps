# Puja app: todo and handoff

Updated 2026-12-22. Other projects work in this repo at the same time.

## Rules for puja work
- The app is one folder: `python3 tools/new_app.py "App Name"` (add `--engine` for a plain Kotlin logic module). The package name follows the app name.
- Reuse the shared code. Add to it only with care: prefer new files or a new module, and don't change behaviour other apps rely on. Ownership is in `docs/HANDOFF.md`.
- Pull before you push. Never force-push.
- Developer name: Kitewise. Public contact: hello@klabs.in.
- Ads: go through `core/ads`, test ids only until real ones are supplied.

## Todo
- [ ] Research and score puja app ideas (in progress, separate thread)
- [ ] Criticise the top pick
- [ ] Check the app name is free, then create the module
- [ ] Build the app
- [ ] Fresh end-to-end review with a screenshot at every step, repeat until it passes
- [ ] Store listing, graphics, privacy policy, Play declarations

## State of the shared code (2026-12-22)
- On `main`: build conventions, `core/common`, `core/designsystem`, `core/appshell`, `apps/starter`.
- Not on `main` yet: `core/ads`, and `core/testing` (on branch `claude/project-thread-sja74y`).
- Checked: a module made by `new_app.py` from `main` builds a debug APK.

## Before publishing
- `new_app.py` gives Play ids of the form `in.klabs.<name>`. A Play id can't change after the first publish, and the developer name here is Kitewise, so confirm the prefix first.
