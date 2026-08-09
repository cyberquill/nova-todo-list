# Firebase AI Logic setup

Without these console steps the cloud AI provider is inert: every call returns
`This AI Logic Project is inactive` and the composer silently populates nothing. The client code
is fine — this is entirely configuration.

## 1. Enable AI Logic on the Firebase project

Firebase console → **AI Logic** → complete onboarding. This enables the Gemini Developer API for
the project and is what clears the "project is inactive" error.

Nova targets the **free Gemini Developer API tier** with a Flash-Lite class model
(`CloudTaskEnricher.MODEL_NAME`).

## 2. Register the app for App Check

Spec §6.4 is blunt about this: *"Enable Firebase App Check (Play Integrity) — this is what makes
shipping without our own proxy acceptable. Do not ship without it."*

Console → **App Check** → register the Android app with the **Play Integrity** provider.

## 3. Add a debug token so emulators can work

This is the step people miss.

**Play Integrity cannot attest an emulator or a debug-signed build.** `NovaApplication`
therefore installs `DebugAppCheckProviderFactory` for debug builds and Play Integrity only for
release. The debug provider prints a token on first launch:

```bash
adb logcat -s DebugAppCheckProvider
```

You will see something like:

```
Enter this debug secret (7aeb5648-...-046fc5a1f8eb) into the allow list in the
Firebase Console for your project: ...
```

Copy that UUID into console → **App Check** → **Apps** → ⋮ → **Manage debug tokens**.

The token is per app-install. Wiping the emulator or reinstalling to a fresh data directory
generates a new one, which then has to be registered again.

> Debug tokens bypass attestation entirely. Never register one generated on a build you intend
> to distribute, and prune stale tokens periodically.

## 4. Verify

```bash
adb shell setprop log.tag.NovaAI VERBOSE
adb logcat -s NovaAI
```

Open the composer, type a title of at least 10 characters and 2 words, then stop typing. A
healthy run looks like:

```
D/NovaAI: trigger: "Renew the car insurance before Friday" is eligible after 2500ms quiet period
D/NovaAI: resolve: preferred=CLOUD, onDevice=UNAVAILABLE -> active=CLOUD
D/NovaAI: enrich: sending to CLOUD (call #1), lists=[Inbox], tags=[], locked=[]
D/NovaAI: cloud: calling gemini-flash-lite-latest for "Renew the car insurance before Friday"
D/NovaAI: cloud: raw response in 3052ms -> { ... }
D/NovaAI: merge: applied=[LIST, PRIORITY, EFFORT, DURATION, DUE_AT, TAGS], blocked-by-user-edit=[]
```

## Errors you will actually see

| Log line | Cause |
|---|---|
| `This AI Logic Project is inactive` | Step 1 not done, or step 3 token not registered |
| `403` / `PERMISSION_DENIED` | App Check enforced but attestation failed — usually a missing debug token |
| `resolve: ... -> active=NONE` | Master toggle off in Settings, or no provider available |
| `enrich failed ... UnknownHostException` | No network. Expected and handled: the task still saves |
| No `trigger:` line at all | Input did not meet the 10-character / 2-word minimum, or the title was unchanged |

## Why on-device shows as unavailable

`OnDeviceTaskEnricher` deliberately reports `UNAVAILABLE`. The spec flags the AICore / ML Kit
GenAI surface as still moving and asks for verification before implementation, so rather than
guess at an API the resolver falls through to cloud (§6.2 rule 4). Settings correctly renders
the "On this device" option as disabled and explains why when tapped.
