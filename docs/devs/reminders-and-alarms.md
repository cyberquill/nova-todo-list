# Reminders and alarms

Users silently losing alarms is the worst failure mode this app has. Everything here is shaped by
that.

## Scheduling contract

`ReminderScheduler` is the single entry point and owns all `AlarmManager` interaction:

```kotlin
schedule(reminder)          // arms the next occurrence only
cancel(reminderId)
armNextOccurrence(reminder) // advance a series after firing, or retire it
rescheduleAll()             // idempotent self-heal
```

**Only the next occurrence is ever armed.** When it fires, the receiver computes and arms the
following one. This keeps the alarm slot count bounded and avoids drift.

| Style | Mechanism |
|---|---|
| `ALARM` | `setAlarmClock()` — exact, ignores Doze, shows the system alarm icon |
| `NOTIFICATION` | `setExactAndAllowWhileIdle()` |

Request codes derive deterministically from the reminder id so cancellation and replacement are
reliable. All pending intents are `FLAG_IMMUTABLE`.

> **The bug to never reintroduce.** `AlarmReceiver` originally re-armed the reminder it had just
> fired. Its `triggerAt` was already in the past, so `AlarmManager` fired it again immediately,
> forever. Firing must go through `armNextOccurrence()`, which advances a repeating series past
> "now" and retires one-shot reminders.

## Recurrence

A deliberately small subset of RRULE — daily, weekly, monthly, with an interval and an end
condition. Do not grow it towards full iCalendar.

Two properties matter and are pinned by `RecurrenceEngineTest`:

- **Clamping measures from the anchor.** Monthly on the 31st gives Jan 31 → Feb 28 → **Mar 31**,
  not Mar 28.
- **DST preserves wall-clock time.** All maths runs in local `LocalDateTime` and converts to an
  instant at schedule time, so a 9:00 AM daily reminder stays 9:00 AM across a DST boundary even
  though only 23 real hours elapsed.

Recurrence lives on the reminder, not the task. Completing a task does not delete a repeating
reminder; it advances it. "Skip next occurrence" is offered in task detail.

Snoozing arms a transient alarm at `now + snooze` without touching `anchorAt` or
`occurrenceIndex`, so the next real occurrence still lands on its original slot.

## Permissions

| Permission | Handling |
|---|---|
| `POST_NOTIFICATIONS` | Runtime request, surfaced from the Today banner |
| `SCHEDULE_EXACT_ALARM` | Check `canScheduleExactAlarms()`, deep-link to settings if false |
| `USE_FULL_SCREEN_INTENT` | Check `canUseFullScreenIntent()`, degrade to heads-up if false |
| `RECEIVE_BOOT_COMPLETED` | `BootReceiver` enqueues a one-shot `rescheduleAll()` worker |

`USE_EXACT_ALARM` is deliberately **not** used. It is auto-granted, but Play restricts it to apps
whose core function is alarms or calendaring; a TODO app is a grey area and risks rejection.

Permission state is surfaced as a **persistent, non-dismissible banner** on Today plus a section
in Settings — not a one-shot dialog users dismiss and forget. `ReminderPermissions.currentState`
is re-read on every resume, which is the only way to notice a grant made in system settings.

Battery optimisation is deliberately excluded from the banner's "needs attention" test: it is
offered from Settings only, never on first launch.

## Reliability

- A periodic ~6h `WorkManager` job calls `rescheduleAll()` as a self-heal for OEM alarm killers.
- Re-arm on `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED` and `TIMEZONE_CHANGED`.
- `rescheduleAll()` is idempotent and advances any reminder whose trigger time has passed, with a
  bounded loop so a pathological anchor cannot spin forever.

## Channels

| Channel | Importance | Traits |
|---|---|---|
| `alarms` | HIGH | Alarm audio attributes, vibration, bypasses DND |
| `reminders` | DEFAULT | Default sound, no full-screen intent |

## Alarm ring

`AlarmForegroundService` (type `specialUse`, subtype `alarm-clock-ringing`) plays the tone and
posts a full-screen-intent notification to `AlarmRingActivity`, which shows over the lockscreen
with oversized Complete / Snooze / Dismiss targets. Every action routes through
`ReminderActionReceiver`, so the ring screen and the notification actions share one code path.
