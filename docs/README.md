# Nova documentation

Two audiences, two directories. If a page would make a non-technical reader's eyes glaze over,
it belongs in `devs/`. If it explains what the app *does* for someone using it, it belongs in
`users/`.

## For developers — [`devs/`](devs/)

| Document | What it covers |
|---|---|
| [architecture.md](devs/architecture.md) | Module graph, dependency rules, data flow, and the invariants that must not be broken |
| [getting-started.md](devs/getting-started.md) | Toolchain, first build, running on a device or emulator |
| [secrets-and-configuration.md](devs/secrets-and-configuration.md) | What is secret, what only looks secret, and where each thing lives |
| [firebase-ai-logic-setup.md](devs/firebase-ai-logic-setup.md) | Console onboarding, App Check, and the debug-token dance for emulators |
| [ai-enrichment.md](devs/ai-enrichment.md) | Trigger policy, the merge rules, prompt design, and how to debug the whole path |
| [reminders-and-alarms.md](devs/reminders-and-alarms.md) | Scheduling contract, recurrence maths, permission gates, and the failure modes |
| [design-system.md](devs/design-system.md) | Colour, contrast rules, motion, and the components you should reach for |
| [testing.md](devs/testing.md) | What is covered, what is not, and how to run it |
| [troubleshooting.md](devs/troubleshooting.md) | Symptoms we have actually hit, with their causes |

## For users — [`users/`](users/)

| Document | What it covers |
|---|---|
| [getting-started.md](users/getting-started.md) | The first five minutes |
| [tasks-and-lists.md](users/tasks-and-lists.md) | Tasks, properties, lists and tags |
| [smart-details.md](users/smart-details.md) | What the AI does, what it will never do, and how to turn it off |
| [reminders.md](users/reminders.md) | Notifications, alarms, repeats, and the permissions they need |
| [calendar-and-search.md](users/calendar-and-search.md) | Planning by date, filtering and finding things |
| [settings.md](users/settings.md) | Every setting and what it changes |
| [your-data.md](users/your-data.md) | Where data lives, what leaves the device, export and import |
