# Play Store listing draft

## App name (max 30)
Saffron Launcher

## Short description (max 80)
Minimal home screen with emoji drawers and search. No internet, no tracking.

## Full description (max 4000)
Saffron Launcher replaces your home screen with a short list of named drawers. Tap a drawer to see the apps inside, swipe up for everything else.

Minimal drawers
- Name drawers anything you like, emoji labels included
- Choose rows and columns for each drawer
- All apps grid, one swipe up

Universal search
- One search bar for apps, device actions and the web
- Voice search with the mic button
- Web searches open your browser with the search engine you choose

Make it yours
- Use your wallpaper, with text color that adapts for readability
- Quick device actions such as brightness and Do Not Disturb

Private by design
- No internet permission: the app cannot send anything off your device
- No analytics, no ads, no tracking
- Your settings stay on the device and are deleted when you uninstall

Permissions, all optional and used only when you grant them
- Microphone: voice search through Android's speech recognizer
- Modify system settings: screen brightness
- Do Not Disturb access: toggling Do Not Disturb
- Calendar: the assistant reads events from calendars you choose

Source code: https://github.com/adamveld12/saff

## Category
Personalization (type: App)

## Tag ideas
Launcher, Home screen, Minimal, Productivity, Customization, Privacy

## Contact details
- Website: https://adamveld12.github.io/saff/
- Privacy policy URL: https://adamveld12.github.io/saff/privacy
- Source / support: https://github.com/adamveld12/saff (issues for support)
- Email: required by Play, add your own

## Graphics to prepare (not included)
- App icon: 512 x 512 PNG, 32-bit, up to 1 MB
- Feature graphic: 1024 x 500 PNG or JPEG
- Phone screenshots: 2 to 8, JPEG or PNG, 16:9 or 9:16, each side 320 to 3840 px
- Optional: 7-inch and 10-inch tablet screenshots

## Data safety form guide
- Does the app collect or share any required user data types? No.
- Is all data encrypted in transit? Not applicable, no data is transmitted (no internet permission).
- Can users request data deletion? Not applicable, no data is collected; local data is removed on uninstall.
- Audio / voice: do not declare as collected. The app does not receive or store audio. Voice search is handled by Android's system speech recognizer, which is outside the app's own data handling. If Play review asks, explain that the app only starts the system recognizer and receives the resulting text on-device.
- App access, ads, content rating: no ads; no login needed; answer the rating questionnaire (expect Everyone).
- Permissions declaration: justify RECORD_AUDIO (voice search), WRITE_SETTINGS (brightness), ACCESS_NOTIFICATION_POLICY (Do Not Disturb), READ_CALENDAR (assistant calendar questions). Package visibility: the app is a launcher and must list installed apps (declared via queries, not QUERY_ALL_PACKAGES).
