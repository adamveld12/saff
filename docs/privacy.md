# Privacy Policy

Saffron Launcher ("the app", on-phone label "Saffron") is an Android launcher by Adam Veldhousen (package `com.vdhsn.saff.launcher`).

Effective date: 2026-11-28

## Summary

The app does not collect, store off-device, sell or share any personal data. It has no internet permission, no analytics, no advertising and no tracking.

## Data stays on your device

Your drawers, labels, layout settings and preferences are stored locally on your device only. The app cannot send them anywhere because it does not declare the `INTERNET` permission. Uninstalling the app deletes all of its data.

## Permissions

The app declares only these permissions, used only when you grant them:

- `RECORD_AUDIO`: for voice search only. When you tap the mic button, the app asks Android's speech recognizer to listen. The app itself does not record, keep or transmit audio. The speech recognizer is a system service provided by your device (for example Google), and it may process audio under its own provider's privacy policy.
- `WRITE_SETTINGS`: to change screen brightness from device actions you trigger.
- `READ_CALENDAR`: lets the on-device assistant read events from the calendars you pick, to answer calendar questions. Events are read on demand and are not stored or transmitted by the app.
- `ACCESS_NOTIFICATION_POLICY`: to turn Do Not Disturb on or off from device actions you trigger.

Package visibility queries (`<queries>`) let the app see which apps are installed so it can list and launch them, find the wallpaper picker, and find the system speech recognizer. This list is used on-device only and is never sent anywhere.

## Web searches

When you search the web, the app opens your browser with your chosen search engine and your query. From that point your browser and the search engine handle your data under their own policies. The app does not see the results.

## Children's privacy

The app collects no data from anyone, including children under 13.

## Changes

If this policy changes, the updated version will be posted here with a new effective date.

## Contact

Open an issue at [github.com/adamveld12/saff/issues](https://github.com/adamveld12/saff/issues).
