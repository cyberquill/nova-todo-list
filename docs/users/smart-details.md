# Smart details

When you stop typing a task title, Nova reads it and fills in the properties you have not set —
due date, priority, effort, duration, tags, and sometimes a reminder.

Type *"Renew the car insurance before Friday"*, pause, and you get a due date of Friday, High
priority, a small effort estimate, 30 minutes, and the tags `#car` and `#insurance`.

## How it behaves

- It fires about **2.5 seconds** after you stop typing.
- It needs at least **10 characters and 2 words** — it will not guess from "buy".
- If you start typing again, the pending request is cancelled and the timer restarts.
- **It never blocks you.** There is no spinner and no dialog. You can save at any moment.
- If it fails or has nothing to add, nothing happens. No error, no interruption.

Suggested values are marked with a **✦**. A single **Undo AI suggestions** button reverses
everything the last suggestion touched.

## The one rule it will never break

> **Anything you set yourself is never changed by Nova.**

Choose a priority and it stays. Clear a due date and it stays cleared — Nova will not helpfully
put one back. This holds even if the suggestion "disagrees", and it holds for the whole life of
the task.

Tags are additive: Nova may add tags, never remove yours. If you have touched tags at all, it
leaves them alone entirely.

Nova will also never write your **title** or your **notes**. Those are yours.

## Where the thinking happens

Settings → Smart details lets you choose:

- **On this device** — runs offline, nothing leaves your phone. Only available on devices that
  support on-device AI; where it is not supported the option is greyed out and tapping it
  explains why.
- **Cloud** — uses Google's free Gemini tier. **Your task titles are sent to Google and may be
  used to improve their products.** Your notes, lists and everything else stay on your phone.

The status line always tells you which one is actually running.

## Turning it off

Settings → Smart details → toggle off. All requests stop immediately, the ✦ affordances
disappear, and the app works exactly as before — you just fill things in yourself.

## Limits

To stay within the free tier, Nova makes at most **5 cloud requests per task you are composing**.
After that a **Suggest details** button appears so you can ask explicitly. On-device suggestions
are unlimited.
