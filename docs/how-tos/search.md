# Search apps, actions and the web

Saffron's search finds apps, device actions and web results in one list.

## Open search

- Tap the **Search** bar at the bottom of the home screen.
- Swipe up on the home screen to open the **Apps** tab with every app.
- Swipe down on the home screen to open the **Assistant** tab (can be turned off in Search settings > Gestures).
- Tap the mic button to search by voice.

Swipe down on the results to close search.

## Tabs

- **All**: apps, actions, then a web row.
- **Apps**: only apps.
- **Actions**: only device actions.
- **Assistant**: shown only when the [assistant](assistant) is available. It lists your saved chats until you start one.

![Search for "app" showing the All, Apps and Actions tabs, app results and a "Search the web" row.](images/search.png)

## Apps

Results are ranked by how well the name matches, then by how much you use the app: every launch counts, and recent launches count more than old ones. With an empty query, **All** shows your four most used apps, four actions, then the rest of your apps A to Z. **Apps** sorts by use.

Tap an app to open it. Long-press an app for **New drawer with this app**, **Add to drawer…**, **App info** or **Uninstall**. Uninstall is hidden for system apps. If you cancel it or it fails, a short message says so (work-profile apps show no message).

## Device actions

Actions match word by word, so typing `navigate to home` finds Navigate. Short filler words such as "to", "the" and "my" are ignored, and results that match more of your words come first.

Actions: Launcher Settings, Flashlight, Brightness, Auto-rotate, Screen timeout, Touch vibration, Wi-Fi, Bluetooth, Airplane mode, Battery, Battery saver, Display, Sound, Notifications, Do Not Disturb, Location, Maps, Navigate, Dial, Text message, Email, Share text and Now playing. Tapping one does it in place when it can (the flashlight toggles, and Do Not Disturb toggles once you grant access). Otherwise it opens the matching Android settings page. 

Some actions show their controls in the result row, so you can change them without leaving search. The controls follow the device, so they update when you change the setting elsewhere (for example from the quick settings).

- **Flashlight** has an on/off switch, plus a strength slider on phones that support it. Moving the slider turns the flashlight on at that strength.
- **Brightness** has a slider and an **Auto** switch, once you grant **Modify system settings**. Moving the slider turns automatic brightness off.
- **Do Not Disturb** has an on/off switch once you grant **Do Not Disturb access**.
- **Launcher Settings** opens Saffron's own Search settings page, the same page a long press on the home search bar opens. Search `settings`, `launcher settings` or `search settings` to find it. The assistant can open it too.

- **Sound** shows a **Ringer** picker and a slider each for **Media**, **Ring**, **Alarm** and **Notifications** right in its row. The sliders follow the volume keys. Streams your phone doesn't let apps change are left out, and a phone with fixed volume shows no controls. The picker offers **Ring** and **Vibrate** (only if the phone can vibrate), and **Silent** once you grant **Do Not Disturb access**. Setting Ring or Notifications to 0 needs that access too; without it you see "Saffron needs Do Not Disturb access" instead. Press Go on the row to open the Sound settings page instead.
- **Auto-rotate** and **Touch vibration** are switches in the result row, and **Screen timeout** is a picker (15s, 30s, 1m, 2m, 5m, 10m). They need **Modify system settings**; until you grant it, they open Display settings (or the page for the permission) instead. If your timeout is not one of the choices, the nearest one is selected. Touch vibration only appears on a phone that can vibrate.

- **Airplane mode**, **Wi-Fi**, **Bluetooth**, **Battery**, **Battery saver** and **Location** show their current state on the title line, at the right end of the result row: On or Off, **Turning on…** or **Turning off…** for Bluetooth while it switches, and for Battery the charge with **Charging**, **Full** or **Plugged in** when the phone is plugged in, such as `82% · Charging`. If your phone refuses to tell Saffron one of these, only that row shows no state. Wi-Fi shows only whether it is on, never the network name. Android doesn't let apps change these, so tapping the row opens the matching settings page or panel. The state updates by itself when it changes. If the phone has no Bluetooth, that row shows no state.

- **Dial**, **Text message**, **Email**, **Maps** and **Navigate** open your phone, messages, email or maps app. They only appear when an app on your phone can handle them. Saffron never places a call or sends a message itself.
- **Now playing** has Previous, Play or Pause, and Next buttons, spread evenly across a row of their own at the bottom of its result, below the track and a seek bar. Search `play`, `pause`, `next`, `skip`, `music`, `song` or `track` to find it. Press Go to play or pause. Once you allow **Notification access (now playing)**, the title and artist show centred above the seek bar and buttons, the track's artwork shows as a rounded square at the right end of the row, as tall as the text, bar and buttons together, or a music note in the accent colour when the track has none, and the buttons control that player directly. The text, bar and buttons share the width left of it. Only artwork the player supplies as an image shows; Saffron does not load artwork that a player only links to. The seek bar shows how far into the track you are, moving once a second while it plays, and drag it to jump to another point (it has no time labels). It is left out when the player doesn't say how long the track is, and it only shows the position, without moving the track, when the player doesn't allow seeking. Without notification access, the buttons press the phone's media keys. Once you allow notification access, the Now playing result is left out of search while no player has a track loaded, and stays while a track is paused. Without it, Pause, Next and Previous say **Nothing is playing** when no player is running.
- **Bluetooth** also adds the names of connected Bluetooth devices to its state once you grant **Nearby devices (Bluetooth)**, such as `On · Pixel Buds`.
- Actions that need something typed (a number, an address, the text to share) open the **Assistant** tab with the action's name already in the box, such as `Navigate: `. Finish the sentence and press Go. These actions appear only when the [assistant](assistant) is available.

## Web

The last row in **All** reads **Search the web for "..."**. It opens your browser with your chosen search engine. Pressing Go runs the first result: an app opens, an action runs, or the web row searches.

## Voice

The mic button appears once you grant the microphone permission and the phone has a speech recognizer. Tap it, speak, and your words fill the search box. Tap it again to stop. Voice recognition is done by your phone's system speech recognizer.

## Search settings

Long-press the search bar on home to open the settings page. Tap **Back** to leave.

![The full Search settings page: Web search engine, Result types, App layout, Default tab, Keyboard, Recents, Hot bar, Assistant, Calendar, Developer and Permissions.](images/search-settings-full.png)

1. **Web search engine**: **Google**, **DuckDuckGo**, **Bing**, **Brave**, **Perplexity** or **Custom**. Custom takes a URL with `%s` where the query goes.
2. **Result types**: switch **Apps**, **Actions** and **Web** on or off.
3. **App layout**: **Rows** or **Columns** for app results.
4. **Default tab**: the tab search opens on, picked from a row of options.
5. **Keyboard**: **Show keyboard when opened by swiping** (on by default) focuses the search field when you swipe up or down to open search, as a tap does.
6. **Gestures**: **Swipe down for assistant** (on by default) opens search on the **Assistant** tab when you swipe down on home; this card appears only when the assistant is available.
7. **Recents**: The last 100 launches of each app are remembered for suggestions and ranking. Choose how fast old launches fade: a launch counts half as much after **3 days**, **7 days** (default) or **30 days**. **Clear recent apps** forgets all launches, so app order starts over A to Z.
8. **Hot bar**: **Show add button & hint**, **Most used** and **Edit apps** for the home [hot bar](hot-bar).
9. **Assistant**: only shown when the assistant is available. See [Use the on-device assistant](assistant).
10. **Calendar**: only shown when the assistant is available. **Allow calendar access** asks for the permission, then each calendar is listed with a checkbox to pick which ones the assistant may read. See [Calendar](assistant-calendar).
11. **Developer**: **Enable dev mode** shows diagnostics, the assistant backend and the assistant eval.
12. **Permissions**: **Modify system settings**, **Do Not Disturb access**, **Microphone**, **Calendar**, **Notification access (now playing)** and **Nearby devices (Bluetooth)**, each marked **Granted** or **Not granted**. Tap a missing one, or **Grant permissions**, to fix it.


[All How Tos](./)
