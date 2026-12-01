# Timers, alarms and Do Not Disturb

The [assistant](assistant) can set timers and alarms in your default clock app and switch Do Not Disturb. Ask in plain words, for example "set a 10 minute timer for pasta", "wake me at 7:30 on weekdays" or "turn on Do Not Disturb".

## Timers and alarms

- **Set a timer** sends a countdown of 1 second to 24 hours, with an optional label, to the clock app without opening it.
- **Set an alarm** takes a time in 24 hour form, an optional label and optional days to repeat on: full names (Monday), 3 letter abbreviations (Mon), or `weekdays`, `weekends` and `daily`. Without days it rings once.
- Asking for the exact same timer or alarm again within one reply is refused ("Already sent that this turn"), so a confused assistant can't set it twice.
- The assistant says it "sent" the timer or alarm to the clock app: Android can silently block the clock app from starting in the background, so check the clock app if it matters.
- **Show timers** and **Show alarms** open the clock app. The assistant can't list or cancel timers and alarms itself, so cancel them there.

If no clock app can handle a request, the assistant says so.

## Do Not Disturb

- Turning it on lets only priority interruptions through; turning it off lets everything through.
- The assistant can also say whether it is on.
- Saffron needs Do Not Disturb access first. Without it, the assistant tries to open the **Do Not Disturb access** settings page. Allow Saffron there and ask again.

## Approvals

Setting a timer or alarm asks for approval in the default mode (**Ask before deleting or renaming**) and in **Ask before every change**, because the clock app may start them silently. Changing Do Not Disturb asks only with **Ask before every change**. Pick the mode in **Search settings** → **Assistant** → **Approvals**.
