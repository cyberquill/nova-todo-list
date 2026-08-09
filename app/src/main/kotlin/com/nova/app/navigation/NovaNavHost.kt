package com.nova.app.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.nova.core.designsystem.component.GlassSurface
import com.nova.core.designsystem.theme.LocalAccentPalette
import com.nova.core.designsystem.theme.LocalReduceMotion
import com.nova.core.designsystem.theme.TextSecondary
import com.nova.core.designsystem.theme.brush
import com.nova.core.designsystem.theme.onPrimaryGradient
import com.nova.feature.calendar.CalendarRoute
import com.nova.feature.settings.SettingsRoute
import com.nova.feature.tasks.composer.TaskComposerRoute
import com.nova.feature.tasks.detail.TaskDetailRoute
import com.nova.feature.tasks.listdetail.ListDetailRoute
import com.nova.feature.tasks.lists.ListsRoute
import com.nova.feature.tasks.search.SearchRoute
import com.nova.feature.tasks.today.TodayRoute

private data class TopLevelEntry(val key: NavKey, val label: String, val icon: ImageVector)

private val TOP_LEVEL_ENTRIES = listOf(
    TopLevelEntry(TodayDest, "Today", Icons.Outlined.WbSunny),
    TopLevelEntry(CalendarDest, "Calendar", Icons.Outlined.CalendarMonth),
    TopLevelEntry(ListsDest, "Lists", Icons.AutoMirrored.Outlined.ViewList),
    TopLevelEntry(SettingsDest, "Settings", Icons.Outlined.Settings),
)

/**
 * §10 — bottom bar with Today · Calendar · Lists · Settings and a gradient FAB that opens the
 * composer from any tab. §10.4: on expanded windows the bar becomes a navigation rail, which is
 * the whole of the adaptive story — phone portrait remains the primary target.
 */
@Composable
fun NovaNavHost(startDestination: NavKey = TodayDest) {
    val backStack = remember(startDestination) { TopLevelBackStack<NavKey>(startDestination) }
    val reduceMotion = LocalReduceMotion.current

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val expanded = maxWidth >= 640.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (expanded) {
                NovaNavigationRail(
                    selected = backStack.topLevelKey,
                    onSelect = backStack::addTopLevel,
                    onCompose = { backStack.add(TaskComposerDest()) },
                    onSearch = { backStack.add(SearchDest) },
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                NavDisplay(
                    backStack = backStack.backStack,
                    onBack = { backStack.removeLast() },
                    modifier = Modifier.fillMaxSize(),
                    entryDecorators = listOf(
                        rememberSaveableStateHolderNavEntryDecorator(),
                        rememberViewModelStoreNavEntryDecorator(),
                    ),
                    transitionSpec = {
                        if (reduceMotion) {
                            fadeIn(tween(160)) togetherWithCompat fadeOut(tween(160))
                        } else {
                            (slideInHorizontally(tween(320)) { it / 6 } + fadeIn(tween(220))) togetherWithCompat
                                (fadeOut(tween(160)) + scaleOut(tween(220), targetScale = 0.98f))
                        }
                    },
                    popTransitionSpec = {
                        if (reduceMotion) {
                            fadeIn(tween(160)) togetherWithCompat fadeOut(tween(160))
                        } else {
                            (fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.98f)) togetherWithCompat
                                (slideOutHorizontally(tween(320)) { it / 6 } + fadeOut(tween(200)))
                        }
                    },
                    entryProvider = entryProvider {
                        entry<TodayDest> {
                            TodayRoute(
                                onTaskClick = { backStack.add(TaskDetailDest(it)) },
                                onOpenReminderSettings = { backStack.addTopLevel(SettingsDest) },
                            )
                        }
                        entry<CalendarDest> {
                            CalendarRoute(onTaskClick = { backStack.add(TaskDetailDest(it)) })
                        }
                        entry<ListsDest> {
                            ListsRoute(onListClick = { backStack.add(ListDetailDest(it)) })
                        }
                        entry<SettingsDest> { SettingsRoute() }
                        entry<SearchDest> {
                            SearchRoute(
                                onTaskClick = { backStack.add(TaskDetailDest(it)) },
                                onBack = { backStack.removeLast() },
                            )
                        }
                        entry<ListDetailDest> { key ->
                            ListDetailRoute(
                                listId = key.listId,
                                onTaskClick = { backStack.add(TaskDetailDest(it)) },
                                onBack = { backStack.removeLast() },
                            )
                        }
                        entry<TaskDetailDest> { key ->
                            TaskDetailRoute(
                                taskId = key.taskId,
                                onBack = { backStack.removeLast() },
                                onDeleted = { backStack.removeLast() },
                            )
                        }
                        entry<TaskComposerDest> { key ->
                            TaskComposerRoute(
                                taskId = key.taskId,
                                presetListId = key.presetListId,
                                presetDueAt = key.presetDueAt,
                                onSaved = { backStack.removeLast() },
                                onDismiss = { backStack.removeLast() },
                            )
                        }
                    },
                )

                if (!expanded) {
                    NovaBottomBar(
                        selected = backStack.topLevelKey,
                        onSelect = backStack::addTopLevel,
                        onCompose = { backStack.add(TaskComposerDest()) },
                        onSearch = { backStack.add(SearchDest) },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }
    }
}

/** Kept local so the transition specs read as one expression. */
private infix fun androidx.compose.animation.EnterTransition.togetherWithCompat(
    exit: androidx.compose.animation.ExitTransition,
) = androidx.compose.animation.ContentTransform(this, exit)

@Composable
private fun NovaBottomBar(
    selected: NavKey,
    onSelect: (NavKey) -> Unit,
    onCompose: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlassSurface(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(28.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TOP_LEVEL_ENTRIES.forEach { entry ->
                    NavItem(
                        entry = entry,
                        selected = entry.key == selected,
                        onClick = { onSelect(entry.key) },
                    )
                }
                NavItem(
                    entry = TopLevelEntry(SearchDest, "Search", Icons.Outlined.Search),
                    selected = false,
                    onClick = onSearch,
                )
            }
        }
        GradientFab(onClick = onCompose)
    }
}

@Composable
private fun NovaNavigationRail(
    selected: NavKey,
    onSelect: (NavKey) -> Unit,
    onCompose: () -> Unit,
    onSearch: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(96.dp)
            .background(MaterialTheme.colorScheme.surface)
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GradientFab(onClick = onCompose)
        TOP_LEVEL_ENTRIES.forEach { entry ->
            NavItem(entry = entry, selected = entry.key == selected, onClick = { onSelect(entry.key) })
        }
        NavItem(
            entry = TopLevelEntry(SearchDest, "Search", Icons.Outlined.Search),
            selected = false,
            onClick = onSearch,
        )
    }
}

@Composable
private fun NavItem(entry: TopLevelEntry, selected: Boolean, onClick: () -> Unit) {
    val palette = LocalAccentPalette.current
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            // 48dp minimum touch target with the label included (§11).
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = entry.icon,
            contentDescription = null,
            tint = if (selected) palette.primaryStart else TextSecondary,
            modifier = Modifier.size(22.dp),
        )
        Text(
            text = entry.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) palette.primaryStart else TextSecondary,
        )
    }
}

@Composable
private fun GradientFab(onClick: () -> Unit) {
    val palette = LocalAccentPalette.current
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(palette.brush)
            .selectable(selected = false, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Add, contentDescription = "New task", tint = palette.onPrimaryGradient)
    }
}
