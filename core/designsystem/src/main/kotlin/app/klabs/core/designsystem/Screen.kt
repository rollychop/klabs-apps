package app.klabs.core.designsystem

import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost

/**
 * The frame of a whole app: the page on top, then the ad slot, then the tab bar.
 *
 * Pass [adSlot] only on pages without a [tabBar]: AdMob discourages banners between content and
 * navigation. The slot has a divider and gaps around it, and takes no space when it draws nothing.
 */
@Composable
fun KlAppFrame(
    modifier: Modifier = Modifier,
    tabBar: (@Composable () -> Unit)? = null,
    adSlot: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Column(modifier.fillMaxSize().background(Kl.colors.bg)) {
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
        if (adSlot != null) AdSlot(adSlot)
        if (tabBar != null) tabBar() else Box(Modifier.windowInsetsPadding(WindowInsets.navigationBars))
    }
}

@Composable
private fun AdSlot(ad: @Composable () -> Unit) {
    val line = Kl.colors.hairline
    Box(
        Modifier.fillMaxWidth()
            .drawBehind { if (size.height > 0f) drawRect(line, size = Size(size.width, 1.dp.toPx())) }
            .layout { measurable, constraints ->
                val gap = KlSpace.s.roundToPx()
                val p = measurable.measure(constraints.offset(vertical = -2 * gap))
                // An ad that isn't there takes no room, gaps included.
                if (p.height == 0) layout(p.width, 0) {} else layout(p.width, p.height + 2 * gap) { p.place(0, gap) }
            },
        contentAlignment = Alignment.Center,
    ) { ad() }
}

/**
 * A scrolling page with a heading. Pass [onBack] on inner pages. The content column is centred and
 * at most [KlSpace.maxContent] wide. For long lists use [KlPageFrame] with your own LazyColumn.
 */
@Composable
fun KlPage(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
    scroll: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    KlPageFrame(title, modifier, onBack, actions) {
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).imePadding()
                .padding(start = KlSpace.margin, end = KlSpace.margin, bottom = KlSpace.xl),
            verticalArrangement = Arrangement.spacedBy(KlSpace.m),
            content = content,
        )
    }
}

@Composable
fun KlPageFrame(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
    content: @Composable () -> Unit,
) {
    Box(
        modifier.fillMaxSize().background(Kl.colors.bg)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(Modifier.widthIn(max = KlSpace.maxContent).fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 64.dp)
                    .padding(start = if (onBack != null) KlSpace.s else KlSpace.margin, end = KlSpace.s),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(KlSpace.xs),
            ) {
                if (onBack != null) {
                    KlIconButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.kl_back), onBack)
                }
                Text(
                    title,
                    Modifier.weight(1f).semantics { heading() },
                    style = Kl.type.headline, color = Kl.colors.ink, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                actions()
            }
            Box(Modifier.weight(1f)) { content() }
        }
    }
}

data class KlTab(val route: String, val label: String, val icon: ImageVector)

/** The tab bar. A pill slides behind the selected icon. */
@Composable
fun KlTabBar(tabs: List<KlTab>, selected: String?, onSelect: (KlTab) -> Unit, modifier: Modifier = Modifier) {
    val c = Kl.colors
    val haptics = rememberHaptics()
    val index = tabs.indexOfFirst { it.route == selected }
    Column(modifier.fillMaxWidth().background(c.surface)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.hairline))
        BoxWithConstraints(
            Modifier.align(Alignment.CenterHorizontally).widthIn(max = KlSpace.maxContent)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)),
        ) {
            val slot = maxWidth / tabs.size
            val x by animateDpAsState(slot * index.coerceAtLeast(0) + (slot - 60.dp) / 2, Kl.moveSpec(), label = "pill")
            if (index >= 0) Box(Modifier.offset(x = x, y = 8.dp).size(60.dp, 32.dp).clip(CircleShape).background(c.sunk))
            Row(Modifier.selectableGroup()) {
                tabs.forEachIndexed { i, tab ->
                    val on = i == index
                    val ink by animateColorAsState(if (on) c.ink else c.inkMuted, label = "tab")
                    Column(
                        Modifier.width(slot).heightIn(min = 68.dp)
                            .selectable(on, role = Role.Tab) {
                                if (!on) haptics.tick()
                                onSelect(tab)
                            }
                            .padding(top = 12.dp, bottom = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(tab.icon, null, Modifier.size(24.dp), tint = ink)
                        // Names stop growing at 130%, or a small phone with large text would shorten them to "Prac…".
                        val density = LocalDensity.current
                        CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.3f))) {
                            Text(tab.label, style = Kl.type.caption, color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

/**
 * A NavHost with the shared motion. Tabs cross-fade; every other page slides in from the end and
 * back out again, and follows the finger on a predictive back gesture.
 */
@Composable
fun KlNavHost(
    nav: NavHostController,
    start: String,
    tabRoutes: Set<String>,
    modifier: Modifier = Modifier,
    builder: NavGraphBuilder.() -> Unit,
) {
    val calm = Kl.reduceMotion
    val fadeInSpec = tween<Float>(if (calm) 120 else 220, delayMillis = if (calm) 0 else 60, easing = KlMotion.standard)
    val fadeOutSpec = tween<Float>(if (calm) 120 else 90, easing = KlMotion.standard)
    fun isTabs(from: String?, to: String?) = from in tabRoutes && to in tabRoutes
    NavHost(
        nav, start, modifier.background(Kl.colors.bg),
        enterTransition = {
            val fade: EnterTransition = fadeIn(fadeInSpec)
            if (calm || isTabs(initialState.destination.route, targetState.destination.route)) fade
            else fade + slideIntoContainer(SlideDirection.Start, tween(380, easing = KlMotion.enter)) { it / 5 }
        },
        exitTransition = {
            val fade: ExitTransition = fadeOut(fadeOutSpec)
            if (calm || isTabs(initialState.destination.route, targetState.destination.route)) fade
            else fade + slideOutOfContainer(SlideDirection.Start, tween(380, easing = KlMotion.enter)) { it / 10 }
        },
        popEnterTransition = {
            val fade: EnterTransition = fadeIn(fadeInSpec)
            if (calm || isTabs(initialState.destination.route, targetState.destination.route)) fade
            else fade + slideIntoContainer(SlideDirection.End, tween(320, easing = KlMotion.enter)) { it / 10 }
        },
        popExitTransition = {
            val fade: ExitTransition = fadeOut(tween(if (calm) 120 else 180, easing = KlMotion.standard))
            if (calm || isTabs(initialState.destination.route, targetState.destination.route)) fade
            else fade + slideOutOfContainer(SlideDirection.End, tween(320, easing = KlMotion.standard)) { it / 5 }
        },
        builder = builder,
    )
}

/** Opens a tab, keeping each tab's own place and scroll. */
fun NavHostController.openTab(route: String) = navigate(route) {
    popUpTo(graph.startDestinationId) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
