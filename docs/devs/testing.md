# Testing

```bash
./gradlew test
```

## What is covered

Unit tests target the logic most likely to break silently — the parts where a bug produces
plausible-looking wrong output rather than a crash.

| Suite | Covers |
|---|---|
| `RecurrenceEngineTest` | Monthly clamp-from-anchor (Jan 31 → Feb 28 → Mar 31), weekly day sets and intervals, last-day and same-weekday policies, wall-clock preservation across a DST boundary |
| `TaskSuggestionValidatorTest` | Confidence threshold, list and tag validation, past-date rejection, duration clamping |
| `TaskSuggestionParsingTest` | Code fences, surrounding prose, graceful parse failure, tag cap |
| `TaskFilterQueryBuilderTest` | Empty-set semantics, ANY vs ALL tag matching, argument binding, overdue vs date-only handling |
| `ContrastTest` | Every accent, palette and user-selectable swatch produces a readable foreground |

## What is not covered

Be honest about this when planning work:

- **No instrumentation tests.** Room migrations, DAO queries and the `AlarmManager` integration
  are unverified by automation.
- **No Compose UI tests.** Screens, navigation and the composer's interaction rules are checked
  by hand.
- **No test for the AI merge policy end to end.** The rules in §7.3 are the highest-risk logic in
  the app and currently rest on `AiLog` output plus manual checking against §14.
- **No screenshot tests**, so visual regressions are caught only by looking.

The highest-value additions, in order: a `TaskComposerViewModel` test for the merge and locking
rules, a Room migration test, then Compose tests for the composer.

## Manual verification checklist

Spec §14 defines done for the AI feature. Worth walking through after touching that path:

1. Type a title, pause 2.5s → chips populate with no spinner, no dialog, no blocking.
2. Resume typing before 2.5s → the pending call is cancelled and the timer restarts.
3. Set a priority manually, pause again → that priority never changes.
4. Clear a due date manually, pause again → no due date is re-added.
5. Turn the master toggle off → all calls stop immediately.
6. On a device without on-device support → the option is visibly disabled with an explanation.
7. Airplane mode with cloud active → enrichment fails silently and the task still saves.
