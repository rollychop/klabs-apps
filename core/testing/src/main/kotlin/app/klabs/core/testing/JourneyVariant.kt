package app.klabs.core.testing

/**
 * A device setup to run a journey on. [qualifiers] use Robolectric's resource-qualifier syntax.
 * On a real device or emulator only [Phone] runs, on whatever screen that device has.
 */
enum class JourneyVariant(val qualifiers: String, val fontScale: Float = 1f) {
    Phone("w411dp-h891dp-normal-long-notround-any-420dpi-keyshidden-nonav"),
    Dark("w411dp-h891dp-normal-long-notround-night-420dpi-keyshidden-nonav"),
    SmallPhone("w320dp-h569dp-small-notlong-notround-any-320dpi-keyshidden-nonav"),
    LargeText("w411dp-h891dp-normal-long-notround-any-420dpi-keyshidden-nonav", fontScale = 1.5f),
    Tablet("w800dp-h1280dp-xlarge-notlong-notround-any-240dpi-keyshidden-nonav"),
}
