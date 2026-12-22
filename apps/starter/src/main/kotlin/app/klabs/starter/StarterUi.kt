package app.klabs.starter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.klabs.core.ads.KlabsNativeCard
import app.klabs.core.appshell.SettingsActions
import app.klabs.core.appshell.SettingsScreen
import app.klabs.core.common.AppInfo
import app.klabs.core.common.CommonSettings
import app.klabs.core.designsystem.ButtonKind
import app.klabs.core.designsystem.EmptyState
import app.klabs.core.designsystem.Kl
import app.klabs.core.designsystem.KlAppFrame
import app.klabs.core.designsystem.KlButton
import app.klabs.core.designsystem.KlCard
import app.klabs.core.designsystem.KlChip
import app.klabs.core.designsystem.KlNavHost
import app.klabs.core.designsystem.KlPage
import app.klabs.core.designsystem.KlProgress
import app.klabs.core.designsystem.KlSpace
import app.klabs.core.designsystem.KlTab
import app.klabs.core.designsystem.KlTabBar
import app.klabs.core.designsystem.KlTextField
import app.klabs.core.designsystem.RollingNumber
import app.klabs.core.designsystem.StatTile
import app.klabs.core.designsystem.openTab
import app.klabs.core.designsystem.rememberHaptics

object Routes {
    const val HOME = "home"
    const val CONTROLS = "controls"
    const val SETTINGS = "settings"
    val tabs = setOf(HOME, CONTROLS, SETTINGS)
}

private const val GOAL = 12

/** The whole app below the theme. [adSlot] is the banner for pages without the tab bar. */
@Composable
fun StarterUi(
    app: AppInfo,
    settings: CommonSettings,
    actions: SettingsActions,
    adSlot: (@Composable () -> Unit)? = null,
    onAdPrivacy: (() -> Unit)? = null,
) {
    val nav = rememberNavController()
    val route = nav.currentBackStackEntryAsState().value?.destination?.route
    var count by rememberSaveable { mutableIntStateOf(8) }
    val tabs = listOf(
        KlTab(Routes.HOME, stringResource(R.string.tab_home), Icons.Default.Home),
        KlTab(Routes.CONTROLS, stringResource(R.string.tab_controls), Icons.AutoMirrored.Filled.List),
        KlTab(Routes.SETTINGS, stringResource(R.string.tab_settings), Icons.Default.Settings),
    )
    KlAppFrame(
        tabBar = if (route != null && route !in Routes.tabs) null else ({ KlTabBar(tabs, route ?: Routes.HOME, { nav.openTab(it.route) }) }),
        // AdMob discourages banners squeezed between content and tabs, so only inner pages get one.
        adSlot = adSlot.takeIf { route != null && route !in Routes.tabs },
    ) {
        KlNavHost(nav, Routes.HOME, Routes.tabs) {
            composable(Routes.HOME) { HomeScreen(count, { count = it.coerceAtLeast(0) }) }
            composable(Routes.CONTROLS) { ControlsScreen() }
            composable(Routes.SETTINGS) { SettingsScreen(app, settings, actions, onAdPrivacy = onAdPrivacy) }
        }
    }
}

/** A sample main screen: one big number, what it means, and one main action. Replace it. */
@Composable
fun HomeScreen(count: Int, onCount: (Int) -> Unit) {
    val haptics = rememberHaptics()
    KlPage(stringResource(R.string.app_name)) {
        KlCard {
            Text(stringResource(R.string.home_today), style = Kl.type.titleS, color = Kl.colors.inkMuted)
            RollingNumber(count.toString())
            KlProgress(count / GOAL.toFloat())
            Text(
                if (count >= GOAL) stringResource(R.string.home_done) else stringResource(R.string.home_left, GOAL - count),
                style = Kl.type.bodyS, color = Kl.colors.inkMuted,
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(KlSpace.m)) {
            StatTile(stringResource(R.string.home_goal), GOAL.toString(), Modifier.weight(1f))
            StatTile(stringResource(R.string.home_share), "${count * 100 / GOAL}%", Modifier.weight(1f))
        }
        KlButton(
            stringResource(R.string.home_add),
            {
                haptics.confirm()
                onCount(count + 1)
            },
            Modifier.fillMaxWidth(),
            icon = Icons.Default.Add,
        )
        KlButton(stringResource(R.string.home_remove), { onCount(count - 1) }, Modifier.fillMaxWidth(), ButtonKind.SECONDARY, enabled = count > 0)
        KlabsNativeCard(Ads.HomeNative, Modifier.padding(top = KlSpace.l))
    }
}

/** Every shared control in one place, to check a new brand against. Delete it in a real app. */
@Composable
fun ControlsScreen() {
    var name by rememberSaveable { mutableStateOf("") }
    var amount by rememberSaveable { mutableStateOf("abc") }
    var chip by rememberSaveable { mutableStateOf(true) }
    KlPage(stringResource(R.string.tab_controls)) {
        KlTextField(name, { name = it }, stringResource(R.string.field_name), placeholder = stringResource(R.string.field_name_hint))
        KlTextField(
            amount, { amount = it }, stringResource(R.string.field_amount), prefix = "$",
            error = if (amount.toDoubleOrNull() == null) stringResource(R.string.field_amount_error) else null,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(KlSpace.s), verticalAlignment = Alignment.CenterVertically) {
            KlChip(stringResource(R.string.chip_week), chip, { chip = true })
            KlChip(stringResource(R.string.chip_month), !chip, { chip = false })
            KlButton(stringResource(R.string.action_quiet), {}, kind = ButtonKind.QUIET)
        }
        KlButton(stringResource(R.string.action_delete), {}, Modifier.fillMaxWidth(), ButtonKind.DANGER)
        EmptyState(stringResource(R.string.empty_title), stringResource(R.string.empty_body), stringResource(R.string.empty_action), {})
    }
}
