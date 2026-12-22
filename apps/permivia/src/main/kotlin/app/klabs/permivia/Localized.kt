package app.klabs.permivia

import android.content.res.Configuration
import android.view.ContextThemeWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.intl.LocaleList
import app.klabs.permivia.engine.Language
import java.util.Locale

val LocalLanguage = staticCompositionLocalOf { Language.ENGLISH }

/** Spanish if the phone is in Spanish, otherwise English. */
@Composable
fun phoneLanguage(): Language =
    if (LocalConfiguration.current.locales[0].language == Language.SPANISH.code) Language.SPANISH else Language.ENGLISH

/** Shows [content] in [language], whatever the phone is set to. Nothing restarts, so no place is lost. */
@Composable
fun Localized(language: Language, content: @Composable () -> Unit) {
    val base = LocalContext.current
    val configuration = LocalConfiguration.current
    val local = remember(configuration, language) {
        Configuration(configuration).apply { setLocale(Locale(language.code, "US")) }
    }
    // Wraps the activity, so anything that looks for it through the context still finds it.
    val context = remember(base, local) { ContextThemeWrapper(base, 0).apply { applyOverrideConfiguration(local) } }
    CompositionLocalProvider(
        LocalLanguage provides language,
        LocalConfiguration provides local,
        LocalContext provides context,
        content = content,
    )
}

/** Tells TalkBack which language to read [text] in. */
@Composable
fun spoken(text: String): AnnotatedString =
    AnnotatedString(text, SpanStyle(localeList = LocaleList(LocalLanguage.current.code)))
