# saff — a minimal Android launcher

## Goal
A home screen with a simple list down the left side. Each item is a user-named "drawer"
(labels can include emojis). Tapping a drawer expands it to show the apps inside it.

## Decisions
| Topic | Decision |
|---|---|
| Language / UI | Kotlin + Jetpack Compose (Material 3, custom minimal theme) |
| Storage | Room |
| State | Single `ViewModel` + `StateFlow`, manual wiring (no DI framework) |
| Min SDK | 26 (Android 8) |
| Background | Solid black |
| Drawer expansion | One drawer open at a time (accordion) |
| Apps in a drawer | Vertical list: small icon + app name |
| Duplicates | An app can be in more than one drawer |
| All apps | Separate screen, opened by swiping up |
| Editing | Long-press menus on drawers and apps; drag to reorder |
| Extras | Clock + date at the top of the home screen |

## Data model
```
Drawer(id, label: String, position: Int)
DrawerApp(drawerId, componentName: String, userSerial: Long, position: Int)
```
- Apps are identified by `ComponentName` (package + activity) and user, not package name alone.
- Emoji labels need no special handling; they are plain Unicode strings.

## Screens
1. **Home**: clock/date on top, then a `LazyColumn` of drawer labels on the left.
   Tap expands one drawer (others collapse) and shows its apps as icon + name rows.
   Swipe up opens All apps.
2. **All apps**: alphabetical list of every launchable app. Tap to launch.
3. **Add / edit drawer**: dialog with a label text field (system keyboard provides emoji).
4. **App picker**: searchable list of installed apps with checkboxes, to fill a drawer.
5. **Long-press menus**
   - Drawer: rename, add apps, delete, reorder (drag).
   - App in a drawer: remove from drawer, App info, uninstall.

## Launcher essentials
- Manifest: `MAIN` + `HOME` + `DEFAULT` intent filter on the main activity, plus `LAUNCHER`
  during development. `launchMode="singleTask"`.
- Android 11+ package visibility: `<queries>` for `MAIN`/`LAUNCHER` intents.
- List apps with `LauncherApps.getActivityList(null, user)`; launch with
  `LauncherApps.startMainActivity(...)`, passing icon bounds for the open animation.
- `LauncherApps.Callback` to react to installs, uninstalls and updates; drop or flag
  drawer entries whose app was uninstalled.
- Home pressed while showing (`onNewIntent`): collapse drawers, close All apps, scroll to top.
- Back: collapse / close overlays, never exit the home screen.
- Edge-to-edge, black window background, light text.
- Fast cold start (launchers get killed often): read drawers from Room first, load icons
  lazily into an in-memory cache, never touch the package manager on the main thread.

## Out of scope (for now)
Widgets, notification dots, icon packs, gesture/recents integration, wallpaper.

## Build order
1. **Skeleton**: project setup, launcher manifest, list + launch apps, swipe-up All apps screen.
2. **Drawers**: Room storage, create/rename/delete, accordion expand/collapse, clock/date.
3. **Drawer contents**: app picker, remove apps, drag to reorder drawers and apps.
4. **Hardening**: package change callback, Home/Back handling, icon cache.
5. **Polish**: Baseline Profile, R8 release build, startup testing on a low-end phone.

## Testing
Builds can be verified with Gradle in CI or locally. Real behavior is tested by installing
the APK on a phone and setting saff as the default home app.
