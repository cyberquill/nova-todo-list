package com.nova.core.model

/** Drives list detail, calendar and search. Empty sets mean "no constraint". */
data class TaskFilter(
    val listIds: Set<Long> = emptySet(),
    val tagIds: Set<Long> = emptySet(),
    val tagMode: TagMatchMode = TagMatchMode.ANY,
    val priorities: Set<Priority> = emptySet(),
    val efforts: Set<Effort> = emptySet(),
    val durationRange: IntRange? = null,
    val dueRange: DueRange? = null,
    val completion: CompletionFilter = CompletionFilter.OPEN,
    val query: String? = null,
)

data class DueRange(
    val kind: DueRangeKind,
    /** Only meaningful when [kind] is [DueRangeKind.CUSTOM]. */
    val startEpochMillis: Long? = null,
    val endEpochMillis: Long? = null,
)
