# Saffron

**A minimal, fast Android launcher.**

[![Build](https://img.shields.io/github/actions/workflow/status/adamveld12/saff/build.yml?branch=trunk)](https://github.com/adamveld12/saff/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
![Min SDK](https://img.shields.io/badge/min%20SDK-26-green)

Saffron replaces your home screen with a short list of named drawers. Tap a drawer to see the apps inside it, swipe up for everything else.

## Features

- **Drawers** with your own labels, emoji included
- **Configurable rows and columns** per drawer
- **All apps** grid, one swipe up
- **Wallpaper** with adaptive text colour for readability
- **Universal search** across apps, device actions and the web, with a configurable web engine and voice input

## Privacy

Saffron declares no internet permission, has no tracking and no analytics. Nothing leaves your device. See the [privacy policy](https://adamveld12.github.io/saff/privacy).

## Install

Download the latest APK from [GitHub Releases](https://github.com/adamveld12/saff/releases) and install it. Requires Android 8.0 or newer. Then set Saffron as your default home app.

## Development

```sh
./bootstrap.sh        # once: installs mise, JDK 21 and the Android SDK
mise run build        # debug APK
mise run check        # debug + release builds and workflow lint
mise run install      # install the debug APK on a connected device
```

| Task | What it does |
| --- | --- |
| `setup` | Prepare a fresh checkout (Android SDK) |
| `build` | Build the debug APK |
| `build:release` | Build the release APK |
| `check` | Per-commit check: debug and release builds plus lint |
| `lint:ci` | Lint the GitHub workflows with actionlint |
| `install` | `adb install -r` the debug APK |
| `clean` | Remove build outputs |
| `keys:release`, `keys:debug` | Generate signing keystores and print their base64 |

## Tech stack

Kotlin, Jetpack Compose (Material 3), Room, and MVI with pure reducers (`(State, Event) -> State`). Stateful things sit behind small service interfaces.

## Project structure

```
app/src/main/java/com/vdhsn/saff/launcher/     reducers, view model, services
app/src/main/java/com/vdhsn/saff/launcher/ui/  Compose screens
.github/                                 CI workflows and changelog script
mise.toml                                tools and tasks
```

## Releasing

Every push to `trunk` publishes a signed pre-release APK. See [RELEASING.md](RELEASING.md) for signing setup and promotion to stable.

## Contributing

Use [Conventional Commits](https://www.conventionalcommits.org/), rebase onto `trunk`, and PRs are rebase-merged. See [AGENTS.md](AGENTS.md) for the project principles.

## License

[MIT](LICENSE)
