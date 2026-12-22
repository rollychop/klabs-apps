# klabs-apps

One repo, many Android apps. Shared code is in `core/`, each app is one folder in `apps/`.

- New app: `python3 tools/new_app.py "App Name"` (`--engine` adds a plain Kotlin logic module). Settings finds modules by folder.
- Ids: folder `apps/foo`, code `app.klabs.foo`, Play id `in.klabs.foo`. A Play id can never change after publishing.
- Modules: `:core:common`, `:core:designsystem`, `:core:ads`, `:core:appshell`, `:core:testing`. Code is under `app.klabs.core.<module>`.
- Convention plugins in `build-logic/`: `klabs.app`, `klabs.library`, `klabs.jvm`. SDK levels and versions are in `gradle/libs.versions.toml`.
- Apps never call the Google ads SDK directly, and put no ids in code: real AdMob ids go in `apps/<name>/ads.properties`.
- Never commit an upload key. Release signing reads `KLABS_UPLOAD_KEYSTORE`, `KLABS_KEYSTORE_PASSWORD`, `KLABS_KEY_ALIAS`.
- Test one app: `./gradlew :apps:foo:testDebugUnitTest`. Build it: `./gradlew :apps:foo:assembleDebug`.
- End-to-end journeys with a screenshot at every step go in `apps/<name>/src/journeys/kotlin`: see `docs/TESTING.md`.
- Current state and next steps: `docs/HANDOFF.md`. Read it first and update it when you stop.
