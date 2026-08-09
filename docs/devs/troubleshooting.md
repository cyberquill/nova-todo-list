# Troubleshooting

Symptoms we have actually hit, and what caused them.

## AI suggestions never appear

Work down this list; `adb shell setprop log.tag.NovaAI VERBOSE && adb logcat -s NovaAI` answers
all of it.

| Log evidence | Cause |
|---|---|
| No `trigger:` line | Input under 10 characters or 2 words, or unchanged since last enrichment |
| `trigger: skipping ... AI master toggle is off` | Smart details disabled in Settings |
| `resolve: ... -> active=NONE` | No provider available |
| `This AI Logic Project is inactive` | Firebase console onboarding or App Check debug token missing — see [firebase-ai-logic-setup.md](firebase-ai-logic-setup.md) |
| `post-validation rejected the suggestion` | Model confidence below 0.35 |
| `merge: applied=[]` | Everything proposed was locked by `userEditedFields`, which is correct behaviour |

## Only the due date populates

The prompt is too thin. The model defaults to `null` for anything it is not explicitly asked to
reason about. See the prompt design section of [ai-enrichment.md](ai-enrichment.md).

## Text is invisible / renders black

Material3's default `LocalContentColor` is `Color.Black`. Any `Text` without an explicit colour
outside a `Surface` will render black on the near-black canvas. `NovaTheme` wraps content in a
`Surface` to prevent this — if you see black text, something has escaped that wrapper or is
overriding the content colour.

## A reminder fires repeatedly, immediately

The reminder was re-armed without advancing it, so its trigger time is still in the past. Firing
must go through `ReminderScheduler.armNextOccurrence()`.

## A task appears in two sections at once

Date-only tasks store `dueAt` at local midnight, which is already in the past for "today". Any
overdue predicate must distinguish `dueHasTime = 1` from `dueHasTime = 0`, matching
`TaskFormat.isOverdue`.

## Alarms do not fire on a physical device

Check the Settings → Reminders section. Exact alarms and notifications must both be allowed; OEM
battery managers additionally need the battery-optimisation exemption. The ~6h self-heal worker
mitigates but does not eliminate OEM alarm killing.

## `Prohibited vararg parameter type 'Color'`

`Color` is a value class and cannot be a vararg. Pass a `List<Color>`.

## Build fails on `android-37`

Install the platform via the SDK Manager, or extract the platform zip into
`$ANDROID_HOME/platforms/android-37`. See [getting-started.md](getting-started.md).
