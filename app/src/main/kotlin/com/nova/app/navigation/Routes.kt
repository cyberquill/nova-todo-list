package com.nova.app.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data object TodayDest : NavKey
@Serializable data object CalendarDest : NavKey
@Serializable data object ListsDest : NavKey
@Serializable data object SettingsDest : NavKey
@Serializable data object SearchDest : NavKey

@Serializable data class ListDetailDest(val listId: Long) : NavKey
@Serializable data class TaskDetailDest(val taskId: Long) : NavKey

/**
 * The composer doubles as the "edit task" surface: [taskId] opens an existing task, while the
 * presets pre-fill a new one when it is launched from inside a list or a calendar day.
 */
@Serializable
data class TaskComposerDest(
    val taskId: Long? = null,
    val presetListId: Long? = null,
    val presetDueAt: Long? = null,
) : NavKey

val TOP_LEVEL_ROUTES: List<NavKey> = listOf(TodayDest, CalendarDest, ListsDest, SettingsDest)
