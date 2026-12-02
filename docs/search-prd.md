# PRD: Universal search bar

Status: draft for review. Search is saff's main feature.

## Goal
One search, always one tap away on the home screen, for apps, quick device actions and the web.

## Out of scope for v1
- Contacts, files, calendar or notification search.
- Search suggestions from the web engine (autocomplete).
- Google branding of any kind. The bar matches the familiar pill look only.

## 1. The bar (home screen)
- A **pinned pill** at the bottom of home, above the navigation bar, always above the drawers. The drawer list scrolls behind it and is padded so the last drawer clears it.
- **Translucent style:** a frosted or translucent pill that blends with the wallpaper, using the adaptive light or dark content color.
- **Contents, left to right:**
  - a search icon;
  - the placeholder "Search";
  - a **mic** button;
  - a **web search** button, which sends the current query to the web.
- **Gestures:**
  - Tap opens the search screen with the keyboard up.
  - Mic opens the search screen and starts listening.
  - Long-press opens the **Search settings** page.
  - Swipe up, on the bar or anywhere on home, opens All apps as today.
- The first-run "⌃ Swipe up for all apps" hint moves to just above the bar.

## 2. The search screen
- On open, the bar **animates to the top** of the screen and the results list fills the space below it. The wallpaper is dimmed behind it, the same as All apps.
- **Tabs** sit under the bar: **All**, **Apps** and **Actions**. They're small and low-key, like text chips. The tab you open on is a setting, All by default. Switching tabs keeps the query.
- **Before typing,** it shows up to 4 **recent apps** and 4 **suggested actions**, each limited by the current tab.
- **While typing,** results update on every keystroke.
  - **Ranking** is a setting:
    - **Mixed by relevance** (the default) is one list ranked by match quality and then recency. Match quality runs from exact, to prefix, to word start, to substring.
    - **Grouped by type** shows apps, then actions, then the web row.
  - **Apps** use the existing matcher, which ignores accents, matches labels and matches the start of package-name segments.
  - **Actions** match on their name and keywords. For example "torch", "light" and "flash" all find Flashlight.
  - **Web row:** "Search the web for "…"" is always last in All. It isn't shown in the Apps or Actions tabs.
- **Enter** launches the first result. If nothing matches, it searches the web.
- **Back** closes the search screen and clears the query. **Home** does the same.
- The **All apps top search bar is removed.** All apps becomes a plain grid, so there's only one search.

## 3. Actions (v1)
Each action does the job in place when Android allows it and saff has permission. Otherwise it opens the matching settings page.

| Action | In place (with permission) | Fallback |
|---|---|---|
| Flashlight | Inline switch, plus a strength slider when supported (no permission needed) | — |
| Brightness | Inline slider and Auto switch in the result row ("Modify system settings") | Display settings |
| Auto-rotate | Inline switch in the result row ("Modify system settings") | Display settings |
| Screen timeout | Inline picker, 15s to 10m ("Modify system settings") | Display settings |
| Touch vibration | Inline switch, only on a phone that can vibrate ("Modify system settings") | Display settings |
| Wi-Fi | Shows On or Off; quick panel slides up (Android 10+) | Wi-Fi settings |
| Bluetooth | Shows On or Off, with the names of connected devices ("Nearby devices") | Bluetooth settings |
| Airplane mode | Shows On or Off | Airplane mode settings |
| Battery | Shows charge and charging | Battery settings or usage |
| Battery saver | Shows On or Off | Battery saver settings |
| Now playing | Previous, play or pause, and next buttons; title and artist ("Notification access") | Media keys |
| Display | — | Display settings |
| Sound / volume | Inline ringer picker (Ring, Vibrate, Silent) and Media, Ring, Alarm and Notifications sliders in the result row; Silent needs "Do Not Disturb access" | Volume quick panel (Android 10+), Sound settings |
| Notifications | — | Notification settings |
| Do Not Disturb | Inline switch ("Do Not Disturb access") | DND settings |
| Location | Shows On or Off | Location settings |

- Rows show their controls inline (switches and sliders) and keep them in step with the device; tapping the row still runs the action. Rows with a state to report show it as a status in the row.
- Android doesn't let apps switch Wi-Fi, Bluetooth or airplane mode directly, so those show their state in the result row and open a panel or a settings page when tapped.

## 4. Voice
- **In-bar listening** uses Android's `SpeechRecognizer`, with a live level or waveform shown in the bar.
- Partial results fill the query as you speak. The final result stays in the bar, and results update.
- It needs the **microphone permission**, which is requested from Search settings (see below). Without it, the mic button opens Search settings.
- If no speech recognizer is available, the mic button is hidden.

## 5. Search settings (long-press the bar)
A full-screen page, styled like the drawer Settings page.
- **Web search engine:** Google (default), DuckDuckGo, Bing, Brave, Startpage, Ecosia, or a custom URL with `%s` for the query. Results open in the default browser.
- **Result types:** separate switches for Apps, Actions and Web.
- **Ranking:** Mixed by relevance (default) or Grouped by type.
- **Default tab:** All (default), Apps or Actions.
- **Recents:** a switch to track recent apps, plus "Clear recent apps".
- **Permissions:** one section that lists every optional permission with its status and a single **"Grant permissions"** button that walks through them in order:
  - Modify system settings (brightness, auto-rotate, screen timeout, touch vibration);
  - Do Not Disturb access;
  - Microphone (voice);
  - Notification access (the track playing), granted on Android's notification access page;
  - Nearby devices (Bluetooth device names).

  saff never asks at the point of use. Without a permission, the action falls back to opening the settings page.

## 6. Data and architecture
- **Search is pure:** `search(query, tab, apps, actions, recents, settings) -> results` is a pure function, reusing `filterApps` and the collator.
- **Actions** are a static catalog: id, label, keywords, kind (toggle, slider or open), the inline controls it shows for the device state and how a change maps to an effect, required permission and fallback intent. An `ActionsService` interface hides the Android APIs: `CameraManager` torch, `Settings.System` brightness, `AudioManager` volumes and ringer, `NotificationManager` DND, `Settings.Panel` intents, `MediaSessionManager` for the track playing (through a minimal `NotificationListenerService`), `BluetoothAdapter` profile proxies for connected devices, and the settings intents.
- **Settings and recents** persist through a `SearchSettingsService`. This is a small Room table, or a new Room version with a migration. Recents record the launch time of each app.
- **Voice** runs through a `VoiceService` interface wrapping `SpeechRecognizer`, emitting partial and final text and its level.
- **State** follows MVI: everything goes through the reducer, including the query, tab, overlay state, listening state and permission states.

## 7. Milestones (one stacked PR off trunk, small buildable commits)
1. This PRD.
2. Pinned bar on home (visual only), with the hint moved above it and the All apps search removed.
3. Search screen: bar animates to the top, tabs, app results, Enter and Back.
4. Actions catalog with open-settings fallbacks.
5. In-place actions: flashlight, brightness slider, DND, and the Wi-Fi and volume panels.
6. Web search row and button, plus the engine setting.
7. Search settings page: types, ranking, default tab, recents, permissions.
8. Recents and the empty state.
9. In-bar voice.

## Open risks
- `SpeechRecognizer` quality and availability vary by phone, and some phones have no recognizer.
- Android 14+ can ask for the torch to be used only in the foreground. That's fine for a launcher.
