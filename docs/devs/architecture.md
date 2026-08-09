# Architecture

## Module graph

```
:app                     Application, DI graph, navigation host, activities
:core:model              Pure Kotlin/JVM domain types — no Android dependencies
:core:database           Room entities, DAOs, repositories, JSON archive
:core:designsystem       Theme, colour, contrast, typography, motion, shared components
:core:datastore          User preferences
:core:ai                 TaskEnricher abstraction, providers, resolver, validation
:core:reminders          Scheduling, receivers, channels, recurrence, alarm service
:feature:tasks           Today, lists, list detail, composer, detail, search, filters
:feature:calendar        Calendar and agenda
:feature:settings        Settings
```

Dependency direction is strictly `feature → core`. Features never depend on each other; `:app`
is the only composition root and the only place that knows all of them.

`:core:model` is a plain JVM module on purpose. If something needs an Android type, it does not
belong in the domain layer.

## Data flow

```
Repository (Flow) → ViewModel (StateFlow<XxxUiState>) → Composable
                  ← sealed XxxAction ←
```

Repositories expose `Flow`. ViewModels expose exactly one `StateFlow` of an immutable UI state
and accept a sealed action type. Composables are passive.

## Invariants that must not be broken

These are the things that will silently corrupt behaviour if changed carelessly.

### `Task.userEditedFields` is the AI merge guard

Any direct user interaction with a property permanently locks that field for the lifetime of the
draft — *including clearing it back to empty*, because clearing is an explicit choice. The set is
sent to the model as `lockedFields` and re-checked on merge; the client-side check is
authoritative. AI-applied values never enter the set. Persisted with the task so a later
re-suggest honours the same locks. Spec §7.3 / §7.5.

### `Reminder.anchorAt` is immutable for a series

Recurrence maths always measures from the anchor, never from the previously computed occurrence.
This is what makes Jan 31 → Feb 28 → **Mar 31** work instead of drifting to Mar 28.

### Only the next occurrence is ever armed

`AlarmManager` holds at most one pending intent per reminder. When it fires, the receiver
computes and arms the following one. Re-arming a reminder that has already fired without
advancing it causes an immediate infinite refire loop — this was a real bug, see
[reminders-and-alarms.md](reminders-and-alarms.md).

### `ReminderScheduler` is the only thing that touches `AlarmManager`

Everything else goes through the interface. Request codes are derived deterministically from the
reminder id so cancellation and replacement are reliable.

### Filtering happens in SQL

`TaskFilterQueryBuilder` builds the query; empty sets mean "no constraint". Only *ordering* is
done in Kotlin, because sort keys like priority are stored as enum names and would sort
alphabetically rather than semantically. Values are always bound as `?` arguments, never
concatenated.

### Deleting a list never deletes tasks

Tasks are moved to Inbox first (§4.2).

## Navigation

Navigation 3 with typed `NavKey` routes in `app/navigation/Routes.kt`. `TopLevelBackStack` keeps
one back stack per tab. The composer doubles as the edit surface via `TaskComposerDest(taskId)`.

Known deviation: spec §10.1 describes the composer as a modal bottom sheet; it is currently a
full-screen destination.
