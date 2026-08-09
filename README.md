# Nova

A dark-first Android to-do app with alarm-grade reminders, rich task metadata, calendar
planning, and LLM-assisted task property inference.

Fully local — no accounts, no sync, no backend of its own. The only thing that ever leaves the
device is a task title, and only when cloud AI suggestions are switched on.

Built to [`SPEC.md`](SPEC.md).

## What it does

- **Tasks** with priority, effort, duration, due date, tags and notes — where *effort* is
  cognitive load and *duration* is wall-clock time, tracked separately on purpose.
- **Reminders** that fire as a notification or a full-screen alarm, with a small, correct subset
  of recurrence (including Jan 31 → Feb 28 → **Mar 31**, and wall-clock stability across DST).
- **Lists, tags, filtering and search**, all driven by one `TaskFilter` value object resolved in
  SQL.
- **Calendar** with density dots and drag-to-reschedule.
- **Smart details** — pause while typing a title and an LLM fills in the properties you haven't
  set. It can never overwrite anything you set yourself.

## Stack

Kotlin · Jetpack Compose (Material 3, dark-only) · Hilt · Room · DataStore · Navigation 3 ·
WorkManager + AlarmManager · kotlinx-datetime · Firebase AI Logic.

Multi-module: `:app` composition root, `:core:{model,database,datastore,designsystem,ai,reminders}`,
`:feature:{tasks,calendar,settings}`. Dependency direction is strictly `feature → core`.

## Build

```bash
cp app/google-services.json.template app/google-services.json   # then fill it in
./gradlew :app:assembleDebug
./gradlew test
```

The AI features need Firebase console setup before they do anything — see
[docs/devs/firebase-ai-logic-setup.md](docs/devs/firebase-ai-logic-setup.md).

Installable APKs are written to `dist/` (gitignored).

## Status

All spec milestones (M0–M7) are implemented, with the on-device AI provider left as a deliberate
stub so the cloud provider is active by default. Deviations, known gaps and the regressions worth
never reintroducing are documented in
[docs/devs/decisions-and-deviations.md](docs/devs/decisions-and-deviations.md).

## Documentation

| | |
|---|---|
| [`docs/devs/`](docs/devs/) | Architecture, setup, secrets, AI pipeline, reminders, design system, testing, troubleshooting |
| [`docs/users/`](docs/users/) | What the app does, in plain language |
| [`AGENTS.md`](AGENTS.md) | Working agreements for coding agents |
| [`SPEC.md`](SPEC.md) | The original product and design spec |

Start at [docs/devs/getting-started.md](docs/devs/getting-started.md).
