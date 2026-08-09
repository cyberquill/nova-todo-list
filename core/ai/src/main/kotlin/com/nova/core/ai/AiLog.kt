package com.nova.core.ai

import android.util.Log

/**
 * Diagnostics for the enrichment pipeline.
 *
 * §7.2 requires enrichment to fail *silently in the UI* — no toast, no dialog, no error state.
 * That is right for users and miserable for developers: a swallowed exception looks identical
 * to "the model had nothing to say". These logs are the compensating control, so the silent
 * path is still observable from logcat.
 *
 * Enable with:
 * ```
 * adb shell setprop log.tag.NovaAI VERBOSE
 * ```
 * Nothing is logged unless the tag is loggable, so this costs nothing in production and never
 * leaks task titles by default.
 */
object AiLog {
    const val TAG = "NovaAI"

    val enabled: Boolean get() = Log.isLoggable(TAG, Log.DEBUG)

    inline fun d(message: () -> String) {
        if (enabled) Log.d(TAG, message())
    }

    inline fun w(throwable: Throwable? = null, message: () -> String) {
        if (enabled) Log.w(TAG, message(), throwable)
    }
}
