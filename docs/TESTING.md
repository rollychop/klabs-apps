# End-to-end journeys

A journey uses the app the way a person does and saves a screenshot after every step.
Put journeys in `apps/<name>/src/journeys/kotlin/app/klabs/<name>/`. The same file runs on the JVM and on a device, and `klabs.app` adds everything it needs.

```kotlin
@RunWith(AndroidJUnit4::class)
class AddEntryJourney {
    @get:Rule val journey = JourneyRule(MainActivity::class)

    @Test fun phone() = addEntry(JourneyVariant.Phone)
    @Test fun largeText() = addEntry(JourneyVariant.LargeText)

    private fun addEntry(variant: JourneyVariant) = journey("Add an entry", variant) {
        step("Open the app") { see("No entries yet") }
        step("Open the form") { tap("Add entry") }
        step("Enter a name") { type("Name", "Asha") }
        step("Rotate", changesScreen = false) { recreate(); see("Asha") }
        step("Save") { tap("Save"); see("Saved Asha") }
    }
}
```

- In a step: `tap`, `type`, `see`, `dontSee`, `back`, `recreate`. They match the exact text or content description and scroll to it. Use `compose` for anything else.
- Variants: `Phone`, `Dark`, `SmallPhone`, `LargeText`, `Tablet`. Give each its own `@Test`, so it starts with a fresh app. A device runs only `Phone`.
- `beforeLaunch = { context -> ... }` seeds data. A device keeps app data between tests, so clear what the journey depends on there.
- Turn ads off or use a placeholder in JVM journeys: the ads SDK needs a device.

## Run and look

```
./gradlew :apps:<name>:testDebugUnitTest          # any machine, no emulator
./gradlew :apps:<name>:connectedDebugAndroidTest  # needs a device or emulator
```

Open `apps/<name>/build/e2e/index.html`. Each step's screenshot is in `build/e2e/<journey>/<variant>/`, with `journey.json` holding the findings.
Device runs land in `build/outputs/connected_android_test_additional_output/`.
GitHub runs both on every pull request and keeps the results as `journeys-jvm` and `journeys-device`.

## Checks on every step

| Finding | Result |
|---|---|
| `BLANK_SCREEN`, `MISSING_LABEL` | Fails the step |
| `CUT_OFF_TEXT`, `FAINT_TEXT` (contrast under 3:1), `CROWDED_TARGET`, `NO_VISIBLE_CHANGE` | Listed in the report |

Before release, pass `failOn = Issue.entries.toSet()` to `JourneyRule` to make every finding fail.
The checks don't replace looking at the screenshots: they can't judge layout, wording or taste.

## Limits

JVM runs use Robolectric: no status bar, keyboard, real ads, Play services or system permission dialogs. The emulator run covers those.
