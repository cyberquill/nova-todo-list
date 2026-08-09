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

## First build

```bash
cp app/google-services.json.template app/google-services.json   # then fill it in
./gradlew :app:assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`. The build is warning-free; keep it that way.

Firebase console setup is required before the AI features do anything — see
[firebase-ai-logic-setup.md](firebase-ai-logic-setup.md).

## Running

```bash
./gradlew installDebug
adb shell monkey -p com.nova.app -c android.intent.category.LAUNCHER 1
```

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
