package app.klabs.core.designsystem

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView

/** False when the user turned vibration off in the app's settings. */
val LocalHapticsOn = staticCompositionLocalOf { true }

/** Touch feedback through the view: needs no permission and respects the phone's own setting. */
class Haptics internal constructor(private val view: View, private val on: Boolean) {
    /** A value stepped or a tab changed. */
    fun tick() = play(HapticFeedbackConstants.CLOCK_TICK)

    /** Something was saved or finished. */
    fun confirm() = play(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.VIRTUAL_KEY)

    /** Something was refused. */
    fun reject() = play(if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS)

    private fun play(constant: Int) {
        if (on) view.performHapticFeedback(constant)
    }
}

@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    val on = LocalHapticsOn.current
    return remember(view, on) { Haptics(view, on) }
}
