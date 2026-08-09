# Reminders

A reminder fires at an exact moment in one of two styles:

| Style | What happens |
|---|---|
| **Notification** | A normal notification with **Complete** and **Snooze** actions |
| **Alarm** | Takes over the screen, rings, vibrates, and works over the lock screen and through Do Not Disturb |

Use Alarm for things you genuinely cannot miss. Use Notification for everything else.

## Adding one

Open a task → **Add reminder** → pick a date and time → choose the style. A task can have several
reminders — for example a notification the day before and an alarm on the day.

## Repeating reminders

Turn on **Repeat** and choose daily, weekly or monthly, with an interval — "every 2 weeks", "every
3 days". Weekly lets you pick specific days. Monthly lets you choose:

- **Same date** — the 15th of every month
- **Last day** — month end, whatever length the month is
- **Same weekday** — the second Tuesday, and so on

Two details worth knowing:

- **Short months are handled sensibly.** A reminder on the 31st becomes the 28th in February and
  then goes *back* to the 31st in March. It does not drift down to the 28th forever.
- **Clock changes do not move it.** A 9:00 AM reminder stays at 9:00 AM across daylight saving.

Completing a repeating task does not cancel the reminder — it moves on to the next occurrence.
You can also **skip the next occurrence** from the task detail screen.

## Snoozing

Snooze from the notification or the alarm screen. The default is 10 minutes, changeable in
Settings → Reminders. Snoozing never disturbs a repeating schedule: the next real occurrence
still lands on its original slot.

## Permissions — please do not skip this

Android will not let Nova wake you unless you allow it. If something is missing, a red banner
appears on Today and **stays there** until it is fixed. It cannot be dismissed, on purpose:
silently missing an alarm you thought was set is the worst thing this app could do to you.

| Setting | Without it |
|---|---|
| **Notifications** | No reminder ever reaches you |
| **Exact alarms** | Reminders may be delayed by minutes or hours |
| **Full-screen alarms** | Alarms appear as an ordinary notification instead of taking over the screen |
| **Ignore battery optimisation** | Some phones kill alarms to save power |

Tap the banner, or go to Settings → Reminders, where each one has a **Fix** button.

The last one matters most on Samsung, Xiaomi, Huawei, OnePlus and Oppo devices, whose battery
managers are aggressive. Nova re-checks and re-arms its alarms every few hours and after every
restart, but it cannot fully defeat a system that has decided to stop it.

## Alarm sound

Settings → Reminders lets you pick the tone, set the volume and turn vibration on or off.
