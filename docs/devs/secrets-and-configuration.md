# Secrets and configuration

Nova is a fully local app with no backend of its own, so the surface area is small. The
important thing is knowing which files are genuinely sensitive, which merely *look* sensitive,
and where each kind belongs.

## The short version

| File | Committed? | Why |
|---|---|---|
| `local.properties` | No | Machine-specific SDK path. Android's conventional `.env` equivalent. |
| `keystore.properties` | No | Release signing passwords. Genuinely secret. |
| `*.jks` / `*.keystore` | No | The signing key itself. Losing or leaking it is unrecoverable. |
| `app/google-services.json` | No | Not a credential, but it binds the checkout to one Firebase project. |
| `app/google-services.json.template` | Yes | Shows what shape the real file takes. |
| `keystore.properties.template` | Yes | Documents the required keys. |
| `.env.template` | Yes | A home for any future secret, so nothing gets pasted into tracked files. |

All of the "No" rows are covered by `.gitignore`.

## What Android actually does here

Android has no built-in `.env`. The established conventions are:

1. **`local.properties`** — the closest analogue. Gradle already ignores it by convention, and
   it is the normal place for machine-specific values. Read it from `build.gradle.kts` and
   surface values through `BuildConfig` when the app needs them at runtime.
2. **A dedicated gitignored properties file** (`keystore.properties`, `secrets.properties`) read
   by the build script. This is what Nova uses for signing, and it is the pattern Google's own
   [Secrets Gradle Plugin](https://github.com/google/secrets-gradle-plugin) formalises for
   things like Maps API keys.
3. **CI environment variables** injected at build time, for anything that must never touch a
   developer machine.

Nova uses (2) for signing and (1) implicitly for the SDK path. There is deliberately no
`BuildConfig` secret pipeline yet, because there is no runtime secret to put in it — adding one
speculatively would be an unused abstraction. `.env.template` exists so that when one does
appear, it has an obvious gitignored home.

## Why `google-services.json` is ignored even though it is not secret

This trips people up, so it is worth being precise.

The API key inside `google-services.json` is a **client identifier, not a credential**. Firebase
documents that it is safe to include in a shipped APK — anyone can extract it from a downloaded
app anyway. What protects the backend is:

- **Firebase App Check**, which attests that calls come from a genuine build of your app. This is
  what makes calling Gemini directly from the client acceptable without running a key-holding
  proxy (spec §6.4).
- **API key restrictions** in the Google Cloud console, scoping the key to this package name and
  signing certificate.

So the file is not ignored because it is a secret. It is ignored because:

- it ties a checkout to one specific Firebase project, which is wrong for anyone forking or
  running their own project;
- it makes it trivially easy to point a debug build at production by accident;
- a public repo advertising a project ID invites quota-burning abuse even when it cannot
  actually authenticate.

If your team shares a single Firebase project and the repo is private, committing it is a
defensible choice — just make that decision deliberately rather than by omission.

## Setting up a fresh checkout

```bash
cp app/google-services.json.template app/google-services.json
# then replace the placeholders with the file from the Firebase console
```

Release signing is optional; without `keystore.properties` the release variant assembles
unsigned rather than failing, so CI and fresh checkouts are never blocked:

```bash
cp keystore.properties.template keystore.properties
# fill in the keystore path and passwords
```

See [firebase-ai-logic-setup.md](firebase-ai-logic-setup.md) for the console steps that have to
follow, without which the AI features are inert.

## If a secret is ever leaked

1. Revoke first, tidy the history second. Rotating the credential is what actually protects you;
   rewriting history without rotating protects nothing, because the old value is already cloned.
2. For a leaked signing keystore, there is no rotation — you cannot update an app signed with a
   different key unless you are enrolled in Play App Signing. Treat the keystore as the single
   most valuable file in the project.
3. For a Firebase API key, restrict it in the Google Cloud console and confirm App Check is
   *enforced* rather than merely configured.
