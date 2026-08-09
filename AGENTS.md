# AGENTS.md

Working agreements for coding agents on Nova. Read this before touching code.

Nova is a dark-first, fully local Android to-do app with alarm-grade reminders and LLM-assisted
task property inference. [`SPEC.md`](SPEC.md) is the normative product spec; [`docs/`](docs/) is
the working documentation.

---

## 1. Commands

```bash
./gradlew :app:assembleDebug      # fast iteration build
./gradlew :app:assembleSideload   # small, installable build -> dist/
./gradlew test                    # all unit tests
./gradlew :feature:tasks:compileDebugKotlin   # fast feedback on one module
```

There are three build types. `debug` is unminified for build speed; `sideload` is minified and
debug-signed for putting on a real phone; `release` is minified and needs a real keystore. See
§1's `dist/` rule for which to hand over.

**The build must stay warning-free.** Warnings are treated as errors by convention, not by flag.
If you introduce one, fix it — deprecated APIs usually just moved package.

Gradle caches aggressively. When tests report `UP-TO-DATE` but you need real signal:

```bash
./gradlew test --rerun-tasks
```

### Always leave an installable in `dist/`

When a task is complete, a fresh installable **must** exist in the gitignored root-level `dist/`
directory so it can be sideloaded manually:

```bash
./gradlew :app:assembleSideload && ls -la dist/
```

`sideload` is the variant to hand over. It is minified like `release` (~5 MB rather than ~75 MB)
but signed with the debug key and using the debug App Check provider, so it actually installs and
its AI features work. `release` is unsigned without a keystore, and attests via Play Integrity,
which rejects a manually copied APK.

Only `sideload` and `release` are staged in `dist/`; the debug APK is deliberately excluded so
nobody installs the 75 MB one by mistake. The `copy<Variant>ApkToDist` tasks are wired as
`finalizedBy` on the assemble tasks — do not remove that wiring.

**Anything that changes app behaviour must be smoke-tested as a `sideload` build**, not only as
debug. R8 is only applied there, and it is what breaks reflective code paths — Hilt, Room,
kotlinx-serialization routes. A green debug build proves nothing about the shipped one.

---

## 2. Repository map

```
:app                  Application, DI graph, navigation host, MainActivity, AlarmRingActivity
:core:model           Pure Kotlin/JVM domain types — no Android dependencies, ever
:core:database        Room entities, DAOs, repositories, TaskFilterQueryBuilder, JSON archive
:core:designsystem    Theme, colour, Contrast, typography, motion, shared components, TaskFormat
:core:datastore       UserPreferences
:core:ai              TaskEnricher, providers, AiProviderResolver, validation, AiLog
:core:reminders       ReminderScheduler, receivers, RecurrenceEngine, channels, permissions
:feature:tasks        Today, lists, list detail, composer, detail, search, filter bar
:feature:calendar     Calendar and agenda
:feature:settings     Settings
```

**Dependency direction is strictly `feature → core`.** Features must never depend on each other;
`:app` is the only module that knows all of them. If two features need the same thing, it belongs
in a core module.

Expose types in a module's public API with `api(...)`, not `implementation(...)`, or consumers
get compile errors that look like missing dependencies.

---

## 3. Invariants — do not break these

Each of these has already caused a real bug. They are all in the "plausible wrong answer, green
build" category, so tests and review will not necessarily save you.

| Invariant | Why |
|---|---|
| `Task.userEditedFields` locks a field **permanently for the draft**, including when the user *clears* it | Clearing is an explicit choice. The AI must never resurrect a value (§7.3) |
| `Reminder.anchorAt` is the immutable origin for recurrence maths | Clamping from the anchor is what makes Jan 31 → Feb 28 → **Mar 31** instead of drifting to Mar 28 |
| Only the **next** occurrence is armed; firing advances the series | Re-arming a fired reminder causes an immediate infinite refire loop |
| `ReminderScheduler` is the only thing that touches `AlarmManager` | Deterministic request codes make cancellation reliable |
| Filtering happens in **SQL**, ordering in Kotlin | Enum names sort alphabetically, not semantically |
| Query values are always bound as `?` | Never concatenate user input into SQL |
| Deleting a list moves its tasks to Inbox | It must never delete tasks (§4.2) |
| `NovaTheme` wraps content in a `Surface` | Material3's default `LocalContentColor` is `Color.Black` — invisible on our canvas |

---

## 4. Conventions

### Architecture

`Repository (Flow) → ViewModel (single StateFlow<XxxUiState>) → Composable`, with a sealed
`XxxAction` going the other way. Composables are passive. No business logic in the UI layer.

### Compose

- Read `LocalReduceMotion` and use `NovaMotion` specs; never a linear/ease curve on
  user-initiated motion.
- Never hard-code a foreground colour on a coloured fill. Use `Contrast.onColor(background)` —
  list accents are **user-chosen**, so no fixed value can be right.
- Use `TaskFormat` for all user-facing formatting of task metadata, so the visible label and the
  TalkBack label agree.
- Interactive targets ≥ 48dp. Colour is never the only carrier of meaning.

### Comments

Explain **why**, not what. Load-bearing decisions, non-obvious constraints and spec references
earn a comment; restating the code does not. Reference spec sections (`§7.3`) where behaviour is
mandated.

### Silent-by-design features need logging

Enrichment fails silently in the UI on purpose (§7.2). That makes a swallowed exception
indistinguishable from "nothing to suggest". Any code path that fails silently to the user must
log through `AiLog` (or an equivalent gated logger) so it stays observable.

---

## 5. Verifying on a device

There is an emulator available; use it. A green build is not evidence that a screen renders.

```bash
export PATH=$PATH:~/Library/Android/sdk/platform-tools
adb devices
./gradlew :app:assembleDebug && adb install -r dist/nova-*-debug.apk
adb shell am force-stop com.nova.app
adb shell monkey -p com.nova.app -c android.intent.category.LAUNCHER 1
adb exec-out screencap -p > /tmp/shot.png
```

**Screenshot coordinates are scaled.** `screencap` captures at full physical resolution
(1080×2400 on the current emulator) but the image you view is downscaled. Multiply coordinates
read off the viewed image by `physical_width / viewed_width` before passing to `adb shell input
tap`, or every tap will land high and left. Check with `adb shell wm size`.

Typing: `adb shell input text "Some%stext"` — `%s` is a space.

### Logging

```bash
adb shell setprop log.tag.NovaAI VERBOSE   # AI pipeline: trigger, resolve, request, merge
adb logcat -s NovaAI
adb logcat -s DebugAppCheckProvider        # App Check debug token, needed per install
```

---

## 6. Toolchain traps

- **Do not flip `android.builtInKotlin` or `android.newDsl`** in `gradle.properties`. The
  `kotlin-android` plugin still casts to the legacy `BaseExtension` and breaks under AGP 9's new
  DSL.
- `compileSdk = 37` with `minSdk`/`targetSdk = 36` is intentional — AndroidX artifacts require
  it, and `compileSdk` does not affect device support.
- `Color` is a Kotlin value class, so it **cannot be a `vararg`**. Pass a `List<Color>`.
- In `.kts` build scripts, `java` resolves to Gradle's `java` extension — `import
  java.util.Properties` explicitly.
- `hiltViewModel` now lives in `androidx.hilt.lifecycle.viewmodel.compose`.
- Prefer `Icons.AutoMirrored.*` variants; the non-mirrored ones are deprecated.
- **`material-icons-extended` is 34 MB** — about 10,000 icons, of which the app uses ~45. R8
  strips it, so this only bloats unminified `debug`. If you add an icon, check whether the 0.8 MB
  `material-icons-core` already has it before reaching for the big one.
- Lint runs as `lintVitalRelease` during `assembleRelease` and can fail a build that `debug`
  compiles happily. Run a release or sideload build before declaring work done.

---

## 7. Testing

Focused unit tests exist for `RecurrenceEngine`, `TaskSuggestionValidator`, the tolerant JSON
parser, `TaskFilterQueryBuilder` and `Contrast`. There are **no instrumentation or Compose UI
tests** — see [docs/devs/testing.md](docs/devs/testing.md).

When you change behaviour-heavy logic, add a focused test next to the code you touched. Prioritise
logic that can be wrong without crashing: date maths, merge policies, query construction, contrast.

---

## 8. Secrets

Never commit `google-services.json`, `keystore.properties`, `*.jks`, `local.properties` or
`.env`. All are gitignored, with committed `.template` counterparts.

The API key in `google-services.json` is a client identifier rather than a credential — App Check
is what protects the backend — but it is still ignored, deliberately. Reasoning is in
[docs/devs/secrets-and-configuration.md](docs/devs/secrets-and-configuration.md).

---

## 9. Working style

- **The spec is normative.** If you deviate, that is allowed but must be deliberate and recorded
  in [docs/devs/decisions-and-deviations.md](docs/devs/decisions-and-deviations.md) with the
  reasoning. Silent deviation is not acceptable.
- **Report honestly.** State what was verified, what was assumed, and what is still missing.
  Do not describe unverified work as done. If a build passed but you never ran the screen, say so.
- **Investigate before agreeing.** If something looks wrong, check it rather than accepting an
  assertion — several bugs here were found precisely by not taking the code at face value.
- **Keep documentation in step.** README stays high-level; detail goes in `docs/`. A behaviour
  change that invalidates a doc is not finished until the doc is updated.
- **Prefer fixing the root cause.** The black-text bug had eight visible symptoms and one cause;
  patching the symptoms would have left the trap in place for the next screen.
