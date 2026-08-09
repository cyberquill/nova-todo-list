# Nova — Design Spec

A dark-first Android TODO app with alarm-grade reminders, rich task metadata, calendar
planning, and LLM-assisted task property inference.

> **Audience:** implementation agent (opencode).
> **Scope of this document:** architecture, data model, behaviour contracts, UX design.
> Low-level implementation choices (exact function bodies, DAO signatures, Compose
> internals, test scaffolding) are intentionally left to the implementer.

---

## 1. Product summary

| | |
|---|---|
| Platform | Android only, **minSdk 36 / targetSdk 36** (Android 16+) |
| Language / UI | Kotlin, Jetpack Compose, Material 3 Expressive |
| Theme | **Dark only** (v1). Vivid, high-chroma accent system. No light theme. |
| Data | Fully local. No accounts, no sync, no backend of our own. |
| AI | On-device Gemini Nano (default) with Firebase AI Logic cloud fallback |

### Non-goals for v1
Cloud sync, multi-device, sharing/collaboration, subtasks, attachments, home-screen
widgets, Wear OS, light theme. Do not build these; do not architect against them either
beyond keeping the data layer clean.

---

## 2. Feature set

1. **Lists (buckets)** — user-created containers (Work, Personal, Shopping…), each with a
   name, icon and accent colour.
2. **Tasks** with: title, notes, priority, effort estimate, estimated duration, due date
   (optionally with time), tags, completion state.
3. **Reminders** — one or more per task, each firing as either a *notification* or a
   *full-screen alarm*, at an exact date/time.
4. **Repeating reminders** — daily / weekly / monthly, with interval and end condition.
5. **Tags + filtering** — free-form tags plus structured filters over every task property.
6. **Calendar view** — month grid with density indicators, plus an agenda pane.
7. **AI autofill** — when the user stops typing a task title, an LLM proposes values for
   the empty properties.

---

## 3. Module structure

Keep it modest. Do not over-modularise.

```
:app                     — Application, DI graph, navigation host, Activity
:core:model              — pure Kotlin domain types (no Android deps)
:core:database           — Room entities, DAOs, migrations, repositories
:core:designsystem       — theme, colour, typography, motion, shared components
:core:datastore          — user preferences (Proto or Preferences DataStore)
:core:ai                 — TaskEnricher abstraction + both providers
:core:reminders          — scheduling, receivers, notification channels, alarm service
:feature:tasks           — home, list detail, task composer, task detail
:feature:calendar        — calendar + agenda
:feature:settings        — settings screens
```

**Stack:** Hilt (DI) · Room (persistence) · DataStore (prefs) · Navigation 3 ·
WorkManager + AlarmManager (reminders) · kotlinx-datetime · kotlinx-serialization ·
Firebase AI Logic + Firebase App Check · AICore/ML Kit GenAI (on-device).

**Architecture:** unidirectional data flow. `Repository → UseCase (only where non-trivial)
→ ViewModel → immutable UiState → Composable`. Repositories expose `Flow`. ViewModels
expose a single `StateFlow<XxxUiState>` and accept a sealed `XxxAction`.

---

## 4. Domain model

### 4.1 Enumerations

```kotlin
enum class Priority { LOW, MEDIUM, HIGH }

enum class Effort { XS, S, M, L, XL }

enum class ReminderStyle { NOTIFICATION, ALARM }

enum class RecurrenceFrequency { DAILY, WEEKLY, MONTHLY }

/** Every task property the AI is allowed to populate. Used for provenance tracking. */
enum class TaskField { LIST, PRIORITY, EFFORT, DURATION, DUE_AT, TAGS, REMINDER, NOTES }
```

`Effort` is an ordinal T-shirt size and is **independent** of `estimatedDurationMinutes`.
Effort expresses complexity/cognitive load; duration expresses wall-clock time. Both are
optional and either may be set without the other.

### 4.2 Entities

| Entity | Fields |
|---|---|
| `TaskList` | `id`, `name`, `accentColor` (ARGB int), `iconKey`, `sortOrder`, `isArchived` |
| `Task` | `id`, `listId`, `title`, `notes?`, `priority?`, `effort?`, `estimatedDurationMinutes?`, `dueAt?` (epoch millis), `dueHasTime` (Boolean), `isCompleted`, `completedAt?`, `createdAt`, `updatedAt`, `sortOrder`, `userEditedFields` |
| `Tag` | `id`, `name` (unique, case-insensitive), `color` |
| `TaskTagCrossRef` | `taskId`, `tagId` (composite PK, both indexed, cascade delete) |
| `Reminder` | `id`, `taskId`, `triggerAt`, `style`, `recurrence?`, `endCondition?`, `occurrenceIndex`, `isEnabled`, `lastFiredAt?` |

Notes:
- `dueAt` + `dueHasTime` models "due on a day" vs "due at a moment". A date-only due date
  must not produce a time-of-day in the UI.
- `userEditedFields` is a persisted `Set<TaskField>` (store as a comma-joined string or
  bitmask — implementer's choice). **This is load-bearing; see §7.5.**
- Deleting a `TaskList` moves its tasks to the default "Inbox" list; it never deletes tasks.
- One `Task` may have many `Reminder`s. A repeating reminder is a *single* row that
  re-arms itself, not N rows.

### 4.3 Recurrence

A deliberately small subset of RRULE. Do not implement full iCalendar.

```kotlin
data class Recurrence(
    val frequency: RecurrenceFrequency,
    val interval: Int,                    // every N days/weeks/months, >= 1
    val daysOfWeek: Set<DayOfWeek>,       // WEEKLY only; empty => same weekday as anchor
    val monthDayPolicy: MonthDayPolicy,   // MONTHLY only
)

enum class MonthDayPolicy { SAME_DAY_OF_MONTH, LAST_DAY_OF_MONTH, SAME_WEEKDAY_OF_MONTH }

sealed interface EndCondition {
    data object Never : EndCondition
    data class OnDate(val epochMillis: Long) : EndCondition
    data class AfterOccurrences(val count: Int) : EndCondition
}
```

**Required behaviours:**
- `SAME_DAY_OF_MONTH` on the 31st must clamp to the last day of shorter months, and must
  clamp from the *original anchor*, not from the clamped value (Jan 31 → Feb 28 → **Mar 31**,
  not Mar 28).
- All recurrence maths runs in the **user's current time zone** using `kotlinx-datetime`
  `LocalDateTime`, then converts to an instant at schedule time. DST transitions must
  preserve wall-clock time (a 9:00 AM daily reminder stays 9:00 AM across a DST boundary).
- Recurrence lives on the *reminder*, not the task. Completing a task with a repeating
  reminder does not delete the reminder; it advances it. Offer "Skip next occurrence".

---

## 5. Reminders & alarms

### 5.1 Scheduling contract

`ReminderScheduler` is the single entry point. It owns all interaction with
`AlarmManager` and exposes:

```
schedule(reminder)        // arms the next occurrence only
cancel(reminderId)
rescheduleAll()           // idempotent; safe to call repeatedly
```

**Only the next occurrence of a reminder is ever armed.** When it fires, the receiver
computes and arms the following occurrence. This keeps the alarm slot count bounded and
avoids drift.

| Style | Mechanism |
|---|---|
| `ALARM` | `AlarmManager.setAlarmClock()` — exact, ignores Doze, surfaces the system alarm icon |
| `NOTIFICATION` | `setExactAndAllowWhileIdle()` |

`PendingIntent` request codes must be derived deterministically from the reminder id so
cancellation and replacement are reliable. Use `FLAG_IMMUTABLE`.

### 5.2 Firing

1. `AlarmReceiver` (a `BroadcastReceiver`) receives the intent, immediately hands off with
   `goAsync()` or by starting a foreground service — never do work inline.
2. `NOTIFICATION` style → post to the *Reminders* channel with **Complete** and
   **Snooze 10m** actions.
3. `ALARM` style → start a foreground service (type `mediaPlayback` or `specialUse`,
   whichever the implementer can justify) that plays the alarm tone, vibrates, and posts a
   high-importance notification carrying a **full-screen intent** to `AlarmRingActivity`.
4. In all cases, immediately arm the next occurrence (or mark the reminder complete if the
   end condition is met).

### 5.3 Permissions & system gates

| Permission | Purpose | Handling |
|---|---|---|
| `POST_NOTIFICATIONS` | all reminders | Runtime request on first reminder creation |
| `SCHEDULE_EXACT_ALARM` | exact firing | Check `AlarmManager.canScheduleExactAlarms()`; if false, deep-link to `ACTION_REQUEST_SCHEDULE_EXACT_ALARM` |
| `USE_FULL_SCREEN_INTENT` | alarm ring screen | Check `NotificationManager.canUseFullScreenIntent()`; if false, degrade gracefully to a heads-up notification and tell the user once |
| `RECEIVE_BOOT_COMPLETED` | survive reboot | `BootReceiver` → enqueue a one-shot `rescheduleAll()` worker |

Prefer `SCHEDULE_EXACT_ALARM` over `USE_EXACT_ALARM`. `USE_EXACT_ALARM` is auto-granted but
Play restricts it to apps whose *core* function is alarms/calendaring; a TODO app is a
grey area and risks a store rejection. Do not use it.

**Design a dedicated "Reminders need permission" state**, surfaced as a persistent banner
on the home screen and a section in Settings — not a one-shot dialog that users dismiss and
forget. Users losing alarms silently is the single worst failure mode for this app.

### 5.4 Reliability

- A periodic `WorkManager` job (every ~6h, constraint-free) calls `rescheduleAll()` as a
  self-heal for OEM alarm-killing.
- Re-arm on `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, and timezone change
  (`ACTION_TIMEZONE_CHANGED`).
- Detect and surface battery-optimisation restriction; offer the standard exemption prompt
  from Settings only (never on first launch).

### 5.5 Notification channels

| Channel | Importance | Traits |
|---|---|---|
| `alarms` | `IMPORTANCE_HIGH` | Custom alarm sound, `USAGE_ALARM` audio attributes, vibration, "bypass DND" offered |
| `reminders` | `IMPORTANCE_DEFAULT` | Default sound, no full-screen intent |

---

## 6. AI: task property inference

### 6.1 Decision

**Drop the Interactions API.** It has no Kotlin/Java SDK, which would force a hand-rolled
REST client plus a key-holding proxy service — cost and maintenance we gain nothing from,
because this is a single-turn structured-extraction call that uses none of the Interactions
API's differentiators (server-side state, agents, background execution).

Use instead:

| Provider | Role | SDK |
|---|---|---|
| **On-device** — Gemini Nano via AICore | **Default when available.** Free, offline, private, low latency. | ML Kit GenAI / `com.google.ai.edge.aicore` |
| **Cloud** — Firebase AI Logic, Gemini Flash-Lite | Fallback / user-selected. Free tier, real Kotlin SDK, App Check protects the key without us running a server. | `com.google.firebase:firebase-ai` |

There is **no regex or heuristic parser**. If both providers are unavailable or fail, the
task is simply created with the properties the user typed. That is an acceptable outcome.

> **Verify before implementing:** the on-device generative API surface (package name,
> availability/feature-download API, and whether it accepts a JSON response schema) has
> been moving. Confirm against current docs and adjust §6.4 accordingly.

### 6.2 Abstraction

```kotlin
interface TaskEnricher {
    val id: AiProviderId                       // ON_DEVICE | CLOUD
    suspend fun availability(): AiAvailability
    suspend fun enrich(request: EnrichRequest): Result<TaskSuggestion>
}

enum class AiAvailability { AVAILABLE, DOWNLOADABLE, DOWNLOADING, UNAVAILABLE }
```

`AiProviderResolver` picks the active enricher from user preference + live availability,
and exposes an observable `ActiveAiProvider` state that Settings renders directly.

**Selection rules:**
1. If the AI master toggle is off → no enricher.
2. If the user picked a provider and it is `AVAILABLE` → use it.
3. If the user picked on-device and it is `DOWNLOADABLE` → trigger the download once,
   surface progress in Settings, use cloud in the meantime.
4. If the user picked on-device and it is `UNAVAILABLE` → use cloud, and show why.
5. Default preference for a fresh install: **on-device**, resolving to cloud when the
   device can't support it.

### 6.3 Request & response

The request carries everything the model needs to resolve relative dates and to choose
among the user's actual lists and tags:

```kotlin
data class EnrichRequest(
    val title: String,
    val nowIso: String,            // ISO-8601 local datetime
    val timeZoneId: String,
    val availableLists: List<String>,
    val availableTags: List<String>,
    val lockedFields: Set<TaskField>,   // fields the user already set — see §7.5
)
```

Response schema (this is the contract; enforce it via `responseSchema` on cloud, and via
prompt + strict parsing on-device):

```jsonc
{
  "type": "object",
  "properties": {
    "listName":            { "type": ["string","null"], "description": "Must exactly match one of the provided lists, or null." },
    "priority":            { "type": ["string","null"], "enum": ["LOW","MEDIUM","HIGH", null] },
    "effort":              { "type": ["string","null"], "enum": ["XS","S","M","L","XL", null] },
    "estimatedDurationMinutes": { "type": ["integer","null"], "minimum": 1, "maximum": 2880 },
    "dueAtLocal":          { "type": ["string","null"], "description": "ISO-8601 local datetime, or date-only if no time is implied." },
    "dueHasTime":          { "type": "boolean" },
    "reminder": {
      "type": ["object","null"],
      "properties": {
        "triggerAtLocal": { "type": "string" },
        "style":          { "type": "string", "enum": ["NOTIFICATION","ALARM"] },
        "recurrence":     { "type": ["object","null"], "properties": {
            "frequency": { "type": "string", "enum": ["DAILY","WEEKLY","MONTHLY"] },
            "interval":  { "type": "integer", "minimum": 1 },
            "daysOfWeek":{ "type": "array", "items": { "type": "string" } }
        }}
      }
    },
    "tags":       { "type": "array", "items": { "type": "string" }, "maxItems": 4 },
    "confidence": { "type": "number", "minimum": 0, "maximum": 1 }
  },
  "required": ["dueHasTime", "tags", "confidence"]
}
```

**Post-validation is mandatory** — schema-valid does not mean semantically valid:
- Drop `listName` / `tags` values that don't match an existing entry (do not silently
  create lists; *do* allow creating new tags, capped at 4).
- Reject `dueAtLocal` in the past by more than a few minutes.
- Clamp `estimatedDurationMinutes` to a sane band.
- Discard the entire suggestion if `confidence` is below a threshold (start at `0.35`).
- Never let a suggestion set `title` or `notes`. The title is the user's; notes are theirs.

### 6.4 Provider-specific notes

**Cloud (Firebase AI Logic)**
- Backend: Gemini Developer API (free tier). Model: a Flash-Lite class model.
- Set `responseMimeType = "application/json"` and supply the schema, so the response is
  guaranteed-shape.
- **Enable Firebase App Check** (Play Integrity provider) — this is what makes shipping
  without our own proxy acceptable. Do not ship without it.
- Free tier means request content is used to improve Google's products. Say so plainly in
  Settings next to the cloud option, and in a first-run AI explainer.

**On-device (Gemini Nano)**
- Availability is device- and feature-dependent, and the model may need a one-time
  download. Model all four `AiAvailability` states; never assume `AVAILABLE`.
- If the on-device API cannot enforce a JSON schema, the prompt must demand a bare JSON
  object and the parser must tolerate code fences and leading/trailing prose. A parse
  failure is a normal, expected outcome — return `Result.failure` and move on silently.
- Cap the output token budget tightly; this response is small.

### 6.5 Cost & quota discipline

- One in-flight request at a time per composer session; a new trigger cancels the old.
- Skip the call entirely if the normalised title is unchanged since the last successful
  enrichment.
- Hard cap of **5 enrichment calls per composer session**; after that, offer a manual
  "Suggest details" button instead of auto-firing.
- On-device calls are exempt from the cap.

---

## 7. AI trigger & merge behaviour

This section defines the interaction the user specifically asked for. Treat it as
normative.

### 7.1 Trigger

Enrichment fires when **typing halts** in the task title field.

| Parameter | Value |
|---|---|
| Quiet period | **2500 ms** since the last text change |
| Minimum input | ≥ 10 characters **and** ≥ 2 words |
| Also fires on | Title field losing focus, or IME action, if not already fired for this text |
| Never fires on | Empty/whitespace-only input, or input unchanged since last enrichment |

Implement as a `StateFlow<String>` of the title →
`debounce(2500)` → `filter(minimum input)` → `distinctUntilChanged()` →
`mapLatest { enrich(it) }`. `mapLatest` gives the required cancel-and-restart semantics:
**if the user resumes typing, any in-flight request is cancelled and the 2500 ms timer
restarts from zero.**

Enrichment re-fires on every subsequent halt with changed text. There is no "one shot per
task" limit beyond the quota cap in §6.5.

### 7.2 Visible states

The composer shows a single, small status affordance near the title field:

| State | Presentation |
|---|---|
| Idle | nothing |
| Thinking | a subtle animated shimmer on the property chip row (not a spinner, not a dialog) |
| Applied | affected chips animate in with a brief accent glow and carry an "✦" AI marker |
| Failed / empty | nothing at all — silent no-op. Never show an error toast for this. |

The UI must **never block** on enrichment. The user can save the task at any moment; an
in-flight request is cancelled on save.

### 7.3 Merge policy — the hard rule

> **A value explicitly set by the user is never overwritten, replaced, or cleared by the AI.**

Enforced by `userEditedFields: Set<TaskField>` on the draft:

- Any direct user interaction with a property control (choosing a priority, picking a due
  date, adding a tag, changing the list, typing a duration) adds that `TaskField` to the
  set — **permanently for the lifetime of that draft**, including if the user then clears
  the value back to empty. Clearing a field is an explicit choice and must be respected.
- The set is sent to the model as `lockedFields` so it doesn't waste tokens on them, **and**
  is re-checked on merge. The client-side check is authoritative; a model that ignores
  `lockedFields` must still be unable to overwrite anything.
- AI-applied values do **not** enter `userEditedFields`. A later enrichment may freely
  replace an earlier AI-applied value.
- Tags merge additively: AI tags are unioned with existing tags, never removed. If the user
  has touched tags at all, AI contributes nothing.

`userEditedFields` is persisted on the saved `Task` so that a future "re-suggest" on an
existing task honours the same rule.

### 7.4 Undo

A single **Undo AI suggestions** affordance in the composer reverts every field the last
enrichment touched, and marks nothing as user-edited. Two consecutive enrichments only
need one level of undo.

---

## 8. Settings

### 8.1 AI section (top of Settings)

```
┌─ Smart details ───────────────────────────────────────┐
│  Fill task details automatically          [ ●———— ON ]│   ← master toggle, default ON
│  Nova reads your task title and suggests a due date,  │
│  priority, effort and tags.                           │
│                                                       │
│  ── Provider ───────────────────────────────────────  │
│  ┌───────────────────┬───────────────────┐            │
│  │   On this device  │      Cloud        │            │   ← segmented, single select
│  └───────────────────┴───────────────────┘            │
│                                                       │
│  ✦ Active: On this device · Gemini Nano               │   ← live status line
│    Runs offline. Nothing leaves your phone.           │
└───────────────────────────────────────────────────────┘
```

**Provider option states**

| Availability | "On this device" option | Status line |
|---|---|---|
| `AVAILABLE` | Enabled, selectable, **default selection** | "Runs offline. Nothing leaves your phone." |
| `DOWNLOADABLE` | Enabled, selecting it starts the download | "Downloading on-device model… using Cloud meanwhile." |
| `DOWNLOADING` | Enabled, shows progress | "Preparing on-device model — 42%" |
| `UNAVAILABLE` | **Disabled** (dimmed, not selectable) | "On-device AI isn't supported on this device. Cloud is being used instead." |

When "Cloud" is active, the status line reads: *"Uses Google's free Gemini tier. Task
titles are sent to Google and may be used to improve their products."* — verbatim intent,
wording may be polished.

Tapping a disabled option surfaces the explanation (snackbar or inline expand). It must not
be silently inert.

**Defaults:** master toggle **ON**; provider **on-device** where available, otherwise
resolving to cloud with the on-device option shown disabled.

### 8.2 Other settings sections

- **Reminders** — permission status rows with fix-it actions (notifications, exact alarms,
  full-screen intent, battery optimisation), default reminder style, default snooze length,
  alarm tone, alarm volume, vibration.
- **Appearance** — accent palette selection (see §9), reduce-motion, compact density.
- **Tasks** — default list for new tasks, whether completed tasks stay visible, week start
  day, default view on launch.
- **Data** — export/import JSON, clear completed, delete all.

---

## 9. Visual design

### 9.1 Foundation

Dark, near-black canvas with saturated, luminous accents. The mood: *neon over graphite* —
high contrast, generous negative space, colour used as information rather than decoration.

| Role | Hex |
|---|---|
| Canvas | `#08080C` |
| Surface | `#111119` |
| Surface elevated | `#191922` |
| Surface glass | `#FFFFFF` @ 6% over a blurred backdrop |
| Outline | `#2A2A38` |
| Text primary | `#F2F2F7` |
| Text secondary | `#9A9AAE` |

**Accent ramp** (default palette "Aurora"; offer 2–3 alternates in Settings):

| Token | Hex | Used for |
|---|---|---|
| Primary | `#7C4DFF` → `#B388FF` | primary actions, active nav, FAB gradient |
| Secondary | `#00E5FF` | selection, focus rings |
| Tertiary | `#FF2D95` | emphasis, streaks, celebration |
| Success | `#00E58B` | completion |

**Semantic colour**

| Meaning | Colour |
|---|---|
| Priority Low / Medium / High | `#22D3EE` · `#FBBF24` · `#FF3D71` |
| Effort XS → XL | a 5-stop ramp `#00E5FF → #7C4DFF` (cool = small, violet = large) |
| Overdue | `#FF3D71` |
| Due today | `#FFC400` |

Lists carry their own user-chosen accent, which tints that list's surfaces and progress
indicators. Dynamic colour (Material You) is **off by default** to protect the brand
palette; offer it as an opt-in.

### 9.2 Motion & materials

- Spring-based physics for everything; no linear/ease curves on user-initiated motion.
- Shared-element transitions between task row → task detail, and list card → list detail.
- Aurora mesh-gradient background on the home hero and empty states, animated slowly and
  paused when reduce-motion is on.
- Glass/blur treatment on the bottom bar, composer sheet, and filter bar.
- Completion is a *moment*: strike-through + colour drain + a brief particle or ripple burst
  in the list's accent, with haptic confirmation.
- Respect `Settings > Reduce motion`; degrade to cross-fades.

### 9.3 Typography

A geometric/variable sans for display and headings (large, tight-tracked), a neutral sans
for body. Numerals tabular in the calendar and duration fields.

---

## 10. Screens

| # | Screen | Purpose |
|---|---|---|
| 1 | **Today** (start destination) | Hero header with date + progress ring; "Overdue", "Today", "Upcoming" sections; inline quick-add |
| 2 | **Lists** | Grid of list cards — accent colour, icon, open/total counts, progress ring |
| 3 | **List detail** | Filter bar + sort; grouped task list; per-list stats |
| 4 | **Task composer** | Modal bottom sheet. Title field first and focused; property chip row below; AI populates chips |
| 5 | **Task detail** | Full editor, reminders, tags, notes, activity |
| 6 | **Calendar** | Month grid with per-day density dots coloured by highest priority; tap a day → agenda pane |
| 7 | **Search** | Full-text over titles/notes, plus filter chips |
| 8 | **Settings** | §8 |
| 9 | **Alarm ring** | Full-screen, over lockscreen: task title, huge Snooze / Dismiss / Complete |

**Navigation:** bottom bar with Today · Calendar · Lists · Settings. A gradient FAB opens
the composer from any tab. Navigation 3 with typed backstack keys.

### 10.1 Task composer layout

```
╭──────────────────────────────────────────────╮
│  ▁▁▁                                          │
│                                               │
│  What needs doing?                            │  ← title, autofocus, multiline
│  ───────────────────────────────────────────  │
│                                               │
│  [ ✦ Tomorrow 9:00 ] [ ✦ High ] [ ✦ M ]       │  ← chip row; ✦ = AI-suggested
│  [ ✦ 45m ] [ ✦ #bills ] [ Work ▾ ]            │
│                                               │
│  + Notes      🔔 Reminder      ⤺ Undo AI      │
│                                               │
│                              ╭─────────────╮  │
│                              │    Save     │  │
│                              ╰─────────────╯  │
╰──────────────────────────────────────────────╯
```

Every chip is tappable to edit and long-pressable to clear — both actions lock that field
per §7.3. Unset properties render as ghost chips.

### 10.2 Calendar

- Month grid, swipeable, with a collapsible week strip.
- Each day cell shows up to 3 dots coloured by the highest-priority task due that day, plus
  an overflow count.
- Selecting a day expands an agenda beneath (or beside, on expanded windows).
- Drag a task from the agenda onto a day cell to reschedule.
- Today is ringed in the secondary accent; days with overdue items get a red edge.

### 10.3 Filtering

A single `TaskFilter` value object drives list detail, calendar and search:

```kotlin
data class TaskFilter(
    val listIds: Set<Long> = emptySet(),
    val tagIds: Set<Long> = emptySet(),
    val tagMode: TagMatchMode = TagMatchMode.ANY,   // ANY | ALL
    val priorities: Set<Priority> = emptySet(),
    val efforts: Set<Effort> = emptySet(),
    val durationRange: IntRange? = null,
    val dueRange: DueRange? = null,                 // OVERDUE | TODAY | WEEK | CUSTOM | NONE
    val completion: CompletionFilter = CompletionFilter.OPEN,
    val query: String? = null,
)
```

- Rendered as a horizontally scrolling chip bar; active filters are filled with the accent,
  inactive are outlined. An "n filters" pill opens a full filter sheet.
- Filtering happens in SQL, not in Kotlin. Empty sets mean "no constraint".
- Saved filters ("Smart lists") pinned to the Lists screen — build only if time allows.

### 10.4 Adaptive layout

Support expanded windows without gold-plating: navigation rail replaces the bottom bar,
and Calendar and List detail use a two-pane list-detail layout. Phone portrait is the
primary target.

---

## 11. Accessibility

- All interactive targets ≥ 48dp.
- Colour is never the only carrier of meaning — priority and effort always pair colour with
  a label or glyph.
- Full TalkBack labelling, including the AI chips ("High priority, suggested by AI, double
  tap to change").
- Support large font scales and non-linear font scaling; no fixed-height text containers.
- Honour reduce-motion and high-contrast system settings.

---

## 12. Build order

| Milestone | Contents |
|---|---|
| **M0** | Project scaffold, modules, Hilt, theme + design system, navigation shell |
| **M1** | Room schema, lists + tasks CRUD, Today screen, composer (no AI), task detail |
| **M2** | Reminders: scheduler, receivers, channels, permission gates, alarm ring screen, boot/timezone re-arm |
| **M3** | Recurrence engine + repeating reminder UI |
| **M4** | Tags, `TaskFilter`, filter bar, search |
| **M5** | Calendar + agenda |
| **M6** | AI: `TaskEnricher` abstraction, cloud provider, on-device provider, resolver, debounce/merge, Settings AI section |
| **M7** | Polish: motion, empty states, haptics, accessibility pass, export/import |

Ship M1–M2 as a genuinely usable app before starting M6. The AI is an accelerant, not the
product.

---

## 13. Risks

| Risk | Mitigation |
|---|---|
| `minSdk 36` excludes the overwhelming majority of devices | Confirmed as intentional. Revisit if distribution matters. |
| OEM battery managers killing alarms | Periodic self-heal worker + in-app restriction detection + guidance |
| On-device model unavailable or schema-less | Four-state availability model; cloud fallback; tolerant parsing; silent failure |
| Free-tier quota exhaustion | On-device default; per-session cap; dedupe; debounce |
| Cloud privacy expectations | On-device default, explicit disclosure in Settings, master toggle |
| AI overwriting user intent | `userEditedFields` provenance set, enforced client-side (§7.3) |

---

## 14. Definition of done for the AI feature

1. Typing a title, pausing 2.5s, and seeing chips populate — with no spinner, no dialog, no
   blocking.
2. Resuming typing before 2.5s cancels the pending call; the timer restarts.
3. Manually setting priority, then pausing again, never changes that priority.
4. Manually *clearing* a due date, then pausing again, never re-adds a due date.
5. Turning the master toggle off stops all calls immediately.
6. On a device without on-device support, the on-device option is visibly disabled with an
   explanation, and cloud is active.
7. In airplane mode with on-device active, enrichment still works.
8. In airplane mode with cloud active, enrichment fails silently and the task still saves.
