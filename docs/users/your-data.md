# Your data

## Where it lives

On your phone. All of it.

Nova has no account system, no sync and no server of its own. Your tasks, lists, tags, notes and
reminders are stored in a database on the device and nowhere else. Uninstalling the app deletes
them.

## What leaves your device

Exactly one thing, and only when you have opted into it:

**If Smart details is set to Cloud, your task titles are sent to Google** to be turned into
suggestions. Google's free Gemini tier means that content may be used to improve their products.

Not sent: your notes, your lists, your tags, your reminders, your completed history, or anything
identifying you.

To stop even that:

- Settings → Smart details → **switch it off**, or
- Settings → Smart details → **On this device**, where supported. Suggestions are then generated
  on your phone and nothing leaves it at all.

## Export

Settings → Data → **Export JSON** produces a readable archive of everything — lists, tags, tasks
and reminders — and hands it to the share sheet, so you can put it in your own cloud storage,
email it to yourself, or save it to Files.

It is plain JSON. You can open it, read it, and it will still make sense in ten years.

## Import

Settings → Data → **Import JSON** merges an archive back in. It **adds**; it never wipes what you
already have. Lists and tags are matched by name, so importing into an install that already has a
"Work" list puts the tasks into that list rather than creating a duplicate.

This makes export/import a reasonable way to move to a new phone.

## Clearing things

| Action | Effect |
|---|---|
| **Clear completed tasks** | Permanently removes everything you have ticked off |
| **Delete everything** | Removes all tasks, lists, tags and reminders |

Neither can be undone, so export first if there is any doubt.
