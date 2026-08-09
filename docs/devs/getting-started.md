# Getting started

## Toolchain

| Tool | Version | Notes |
|---|---|---|
| JDK | 17 | |
| Android Gradle Plugin | 9.3.1 | |
| Kotlin | 2.2.20 | |
| Gradle | 9.7.0 | via the wrapper |
| `compileSdk` | 37 | |
| `minSdk` / `targetSdk` | 36 | Android 16+, per spec §1 |

### Why `compileSdk` is higher than `targetSdk`

Several current AndroidX artifacts declare `minCompileSdk = 37` in their AAR metadata.
`compileSdk` only controls which APIs you can compile against and is independent of
`minSdk`/`targetSdk`, so raising it changes nothing about which devices are supported.

If your SDK lacks the platform, install `android-37` via Android Studio's SDK Manager, or
extract `https://dl.google.com/android/repository/platform-37.1_r01.zip` into
`$ANDROID_HOME/platforms/android-37`.

### Why AGP 9's built-in Kotlin is disabled

`gradle.properties` sets `android.builtInKotlin=false` and `android.newDsl=false`. This keeps
the standard `org.jetbrains.kotlin.android` + Compose compiler + Hilt + KSP stack, which is the
well-documented path. The `kotlin-android` plugin is also incompatible with AGP 9's new DSL
interfaces, since it still casts to the legacy `BaseExtension` type. Do not flip these casually.

## Build types

| Variant | Minified | Signing | App Check | Size | Use for |
|---|---|---|---|---|---|
| `debug` | No | Debug | Debug provider | ~75 MB | The edit-run loop |
| `sideload` | Yes | Debug | Debug provider | ~5 MB | Putting on a real phone |
| `release` | Yes | `keystore.properties` | Play Integrity | ~5 MB | Distribution |

`debug` is left unminified on purpose: R8 adds ~40s per build and destroys line numbers, which is
the wrong trade for iteration. The cost is size — almost entirely `material-icons-extended`, which
ships ~10,000 icons so that the app can use 45 of them. R8 strips it in the other two variants.

`sideload` exists because neither of the others can be handed to a phone: `release` is unsigned
without a keystore and attests via Play Integrity, which rejects a manually copied APK, so its AI
features would fail.

## First build

```bash
cp app/google-services.json.template app/google-services.json   # then fill it in
./gradlew :app:assembleDebug        # iterate
./gradlew :app:assembleSideload     # installable, lands in dist/
```

The build is warning-free; keep it that way. Note that `assembleRelease` also runs
`lintVitalRelease`, which fails on issues `debug` never surfaces.

Firebase console setup is required before the AI features do anything — see
[firebase-ai-logic-setup.md](firebase-ai-logic-setup.md).

## Running

```bash
./gradlew installDebug
adb shell monkey -p com.nova.app -c android.intent.category.LAUNCHER 1
```

Smoke-test behaviour changes against a `sideload` build too — R8 only runs there, and it is what
breaks reflective paths (Hilt, Room, serialized navigation routes).

## Tests

```bash
./gradlew test
```

See [testing.md](testing.md) for what is and is not covered.

## Useful logging

```bash
adb shell setprop log.tag.NovaAI VERBOSE   # AI enrichment pipeline
adb logcat -s NovaAI
adb logcat -s DebugAppCheckProvider        # App Check debug token
```
