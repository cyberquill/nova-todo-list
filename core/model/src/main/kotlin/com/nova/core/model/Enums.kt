package com.nova.core.model

enum class Priority { LOW, MEDIUM, HIGH }

enum class Effort { XS, S, M, L, XL }

enum class ReminderStyle { NOTIFICATION, ALARM }

enum class RecurrenceFrequency { DAILY, WEEKLY, MONTHLY }

enum class MonthDayPolicy { SAME_DAY_OF_MONTH, LAST_DAY_OF_MONTH, SAME_WEEKDAY_OF_MONTH }

/** Every task property the AI is allowed to populate. Used for provenance tracking. */
enum class TaskField { LIST, PRIORITY, EFFORT, DURATION, DUE_AT, TAGS, REMINDER, NOTES }

enum class AiProviderId { ON_DEVICE, CLOUD }

enum class AiAvailability { AVAILABLE, DOWNLOADABLE, DOWNLOADING, UNAVAILABLE }

enum class TagMatchMode { ANY, ALL }

enum class CompletionFilter { OPEN, COMPLETED, ALL }

enum class DueRangeKind { OVERDUE, TODAY, WEEK, CUSTOM, NONE }
