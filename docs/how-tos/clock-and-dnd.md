# Timers, alarms and Do Not Disturb

The [assistant](assistant) can set timers and alarms in your default clock app and switch Do Not Disturb. Ask in plain words, for example "set a 10 minute timer for pasta", "wake me at 7:30 on weekdays" or "turn on Do Not Disturb".

## Timers and alarms

- **Set a timer** starts a countdown of 1 second to 24 hours, with an optional label. The clock app doesn't open.
- **Set an alarm** takes a time in 24 hour form, an optional label and optional weekdays (Mon, Tue, ...) to repeat on. Without weekdays it rings once.
- **Show timers** and **Show alarms** open the clock app. The assistant can't list or cancel timers and alarms itself, so cancel them there.

If no clock app can handle a request, the assistant says so.

## Do Not Disturb

- Turning it on lets only priority interruptions through; turning it off lets everything through.
- The assistant can also say whether it is on.
- Saffron needs Do Not Disturb access first. Without it, the assistant opens the **Do Not Disturb access** settings page. Allow Saffron there and ask again.

## Approvals

Setting a timer or alarm and changing Do Not Disturb count as changes: with **Ask before every change** in **Search settings** → **Assistant** → **Approvals**, an approval card asks first.
