# Decisions and deviations

Where the implementation knowingly differs from `SPEC.md`, and why. Everything here is a
considered choice — if you are about to "fix" one of these, read the reasoning first.

## Deliberate deviations from the spec

### On-device AI is a stub

`OnDeviceTaskEnricher` always reports `UNAVAILABLE`.

The spec itself flags the on-device generative API surface as moving and asks for verification
before implementation (§6.1: *"Verify before implementing… the package name, availability API,
and whether it accepts a JSON response schema has been moving"*). Guessing at an API that may
not match the artifact available at build time would be worse than not having it.

Everything around it is real: the four-state `AiAvailability` model, the tolerant parser, the
resolver's fallthrough (§6.2 rule 4), and Settings correctly rendering the option as disabled
with an explanation on tap (§8.1). **Out of the box this means cloud is the active provider.**
Wiring a real on-device enricher is a single-class change.

### Glass surfaces are simulated, not blurred

`Modifier.blur` cannot sample what is *behind* a composable on Android; a true backdrop blur
needs a `RenderEffect`-backed hierarchy. `GlassSurface` uses a translucent film plus a hairline
top highlight over the near-black canvas, which reads as frosted glass at this contrast level.

### Page transitions are spring-based, not shared-element

§9.2 asks for shared-element transitions between task row → detail and list card → list detail.
Navigation 3's shared-element support is still in flux, so screens use spring slide/scale
transforms that degrade to cross-fades under reduce-motion.

### The composer is a full-screen destination, not a modal bottom sheet

§10.1 describes a modal bottom sheet. It is currently a Navigation 3 destination with a grab
handle. Functionally complete, visually close, but not what the spec asked for. Converting it
means introducing a Nav3 sheet scene.

### Saved filters ("Smart lists") are not built

§10.3 marks them *"build only if time allows"*. The `TaskFilter` value object they would be
persisted from is complete, so this is additive work rather than a redesign.

## Regressions to never reintroduce

Each of these shipped at some point and was caught in review or on device. They share a
signature: **plausible-looking wrong behaviour rather than a crash**, which is exactly the class
of bug that survives a green build.

### Reminders fired in an infinite loop

`AlarmReceiver` re-armed the reminder it had just fired. Its `triggerAt` was already in the past,
so `AlarmManager` fired it again immediately, forever. Firing must go through
`ReminderScheduler.armNextOccurrence()`.

### The tolerant AI JSON parser returned `null` for every flat object

It sliced with `substringBeforeLast('}')`, dropping the closing brace, then rejected the result
for not ending in `}`. Any object without nesting failed. Because enrichment fails silently by
design, this was invisible. Pinned by `TaskSuggestionParsingTest`.

### Deleting a list orphaned its tasks

`TaskListRepository.delete` never rehomed them, contradicting §4.2. Tasks now move to Inbox
before the list row is removed.

### Tag `ALL` matching was silently `ANY`

`TaskFilterQueryBuilder` ignored `tagMode` entirely. Now emits a `HAVING COUNT(DISTINCT tagId)`
sub-select.

### Tasks due today appeared under Overdue *and* Today

A date-only task stores `dueAt` at local midnight, which is already in the past, so `dueAt < now`
matched immediately. The overdue predicate must distinguish `dueHasTime`, matching
`TaskFormat.isOverdue`.

### App Check could never pass on an emulator

`PlayIntegrityAppCheckProviderFactory` was installed unconditionally. Play Integrity cannot
attest an emulator or a debug-signed build, so every AI call failed. Debug builds now use
`DebugAppCheckProviderFactory`.

### Every unstyled `Text` rendered black on the near-black canvas

`NovaTheme` did not wrap content in a `Surface`, so Material3's default `LocalContentColor` —
which is `Color.Black` — applied to any `Text` without an explicit colour. The Today hero was
effectively invisible. The `Surface` in `NovaTheme` is load-bearing.

### AI suggestions only ever filled the due date

The prompt defined no field semantics, so the model returned `null` for priority, effort,
duration and tags on almost every title — schema-valid and useless. See the prompt design section
of [ai-enrichment.md](ai-enrichment.md).

### Release variant had never been compiled

`firebase-appcheck-debug` is a `debugImplementation` dependency, but `NovaApplication` referenced
`DebugAppCheckProviderFactory` from shared `src/main` behind a `BuildConfig.DEBUG` branch. That
compiles for debug and fails for release. Only ever building debug hid it. The provider now lives
in `src/debug` and `src/release` source sets, so a variant-only dependency can never leak onto the
wrong compile classpath.

### WorkManager's default initialiser was still in the manifest

`NovaApplication` implements `Configuration.Provider` for on-demand initialisation with the Hilt
worker factory, but `androidx.startup`'s `WorkManagerInitializer` was still merged in. It wins the
race, so `RescheduleWorker` could not be constructed — silently disabling the ~6h reminder
self-heal (§5.4). Caught by `lintVitalRelease`, which only runs on release builds. Removed via
`tools:node="remove"`.

## Size and R8

The debug APK is ~75 MB. Almost all of it is `material-icons-extended`: 34 MB of the 78 MB
dependency classpath, shipping roughly 10,000 icons so the app can use 45 of them.

R8 strips this almost entirely — minified builds are ~5 MB, a 93% reduction — so this is a build
configuration matter rather than a dependency problem, and it does not affect anything shipped.
`debug` is deliberately left unminified because R8 costs ~40s per build and destroys line numbers.

If debug size ever becomes painful, the fix is to drop `material-icons-extended` for the 0.8 MB
`material-icons-core` plus vendored vector drawables for the 29 icons core lacks. That was not done
because hand-transcribing 29 icon paths risks silent visual errors for a benefit that only affects
local iteration.

## Known gaps

Honest list of what is not done, roughly in value order:

1. No instrumentation tests — Room migrations, DAO queries and the `AlarmManager` integration are
   unverified by automation.
2. No Compose UI tests, so navigation and the composer's interaction rules are checked by hand.
3. No automated test of the AI merge policy end to end, which is the highest-risk logic in the
   app.
4. Launcher icon is still the platform placeholder.
5. Release signing is wired but no keystore exists.
