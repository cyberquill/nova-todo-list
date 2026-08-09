package com.nova.app

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * Debug builds attest with the App Check *debug* provider, because Play Integrity cannot attest
 * an emulator or a debug-signed build — every AI call would fail with "project is inactive".
 *
 * The provider prints a token to logcat under `DebugAppCheckProvider` on first launch; register
 * it in the Firebase console (App Check → Apps → Manage debug tokens). Tokens are per install.
 *
 * This lives in `src/debug` rather than behind a `BuildConfig.DEBUG` branch so the debug-only
 * dependency is not even on the release compile classpath.
 */
internal fun appCheckProviderFactory(): AppCheckProviderFactory =
    DebugAppCheckProviderFactory.getInstance()
