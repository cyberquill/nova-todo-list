# AI enrichment

When typing halts in the composer's title field, an LLM proposes values for the properties the
user has not set. It is an accelerant, not the product: everything works with it switched off.

## Trigger policy (§7.1)

| Parameter | Value |
|---|---|
| Quiet period | 2500 ms since the last text change |
| Minimum input | ≥ 10 characters **and** ≥ 2 words |
| Also fires on | Title focus loss or IME action, if not already fired for this text |
| Never fires on | Blank input, or text unchanged since the last enrichment |

Implemented as `StateFlow<String>` → `debounce(2500)` → `filter` → `mapLatest { enrich() }`.
`mapLatest` gives the required cancel-and-restart semantics: resuming typing cancels any
in-flight request and restarts the timer from zero.

## Providers

`AiProviderResolver` picks the active `TaskEnricher` from user preference plus live availability.

- **Cloud** — Firebase AI Logic, Gemini Flash-Lite, free tier, protected by App Check.
- **On-device** — Gemini Nano. Currently a deliberate stub reporting `UNAVAILABLE`; the spec
  flags the AICore / ML Kit GenAI surface as still moving. The resolver falls through to cloud
  (§6.2 rule 4), so out of the box **cloud is the active provider**.

## The merge policy — the hard rule

> A value explicitly set by the user is never overwritten, replaced, or cleared by the AI.

Enforced by `userEditedFields` on the draft:

- Any direct interaction with a property control locks that field **permanently for the lifetime
  of the draft**, including if the user then clears it. Clearing is an explicit choice.
- The set is sent to the model as `lockedFields` so it does not waste tokens, **and** re-checked
  on merge. The client-side check is authoritative; a model that ignores `lockedFields` must
  still be unable to overwrite anything.
- AI-applied values do not enter the set, so a later enrichment may replace an earlier
  AI-applied value.
- Tags merge additively. If the user has touched tags at all, the AI contributes nothing.

One level of undo reverts everything the last enrichment touched and marks nothing as
user-edited.

## Cost discipline (§6.5)

One in-flight request per composer session; a new trigger cancels the old. Identical normalised
titles are skipped. Hard cap of 5 cloud calls per session, after which a manual "Suggest details"
button appears. On-device calls are exempt.

## Prompt design

The schema alone is not enough. With a bare "extract properties" instruction the model returned
`null` for priority, effort, duration and tags on essentially every title, populating only the
due date — technically valid, practically useless.

`buildPrompt` therefore does two things:

1. **Defines the vocabulary.** Effort is complexity and mental load; duration is wall-clock time;
   they are independent (§4.1). A long boring wait is low effort and high duration; a hard
   decision is the opposite. Without this the model conflates them.
2. **Says a considered estimate beats a null** for priority, effort and duration — while still
   requiring null for due dates and reminders the user did not ask for, so the app never invents
   deadlines.

The prompt is a quality lever, never a trust boundary. Everything remains subject to
post-validation.

## Post-validation is mandatory (§6.3)

Schema-valid does not mean semantically valid. `TaskSuggestionValidator` drops list and tag
values that do not match existing entries, rejects due dates in the past, clamps duration to
1–2880 minutes, caps tags at 4, and discards the whole suggestion below 0.35 confidence. A
suggestion can never set the title or notes — those belong to the user.

## Debugging

Enrichment fails *silently in the UI* by design (§7.2) — no toast, no dialog. That is right for
users and terrible for developers, because a swallowed exception looks exactly like "the model
had nothing to say". `AiLog` is the compensating control:

```bash
adb shell setprop log.tag.NovaAI VERBOSE
adb logcat -s NovaAI
```

It traces the trigger decision *with the rejection reason*, provider resolution, the outgoing
request, the raw response, post-validation rejections with the confidence score, and the final
merge including which fields were blocked by `userEditedFields`. Nothing is logged unless the tag
is loggable, so task titles never leak by default.
