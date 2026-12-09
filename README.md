# Saffron

**A minimal, fast Android launcher.**

[![Build](https://img.shields.io/github/actions/workflow/status/adamveld12/saff/build.yml?branch=trunk)](https://github.com/adamveld12/saff/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
![Min SDK](https://img.shields.io/badge/min%20SDK-26-green)

Saffron replaces your home screen with a short list of named drawers. Tap a drawer to see the apps inside it, swipe up for everything else.

## Features

- **Drawers** with your own labels, emoji included, and configurable rows and columns
- **All apps** grid, one swipe up
- **Universal search** across apps, device actions and the web, with voice input, configurable results and search engine, and recent app suggestions
- **Device actions** such as brightness and Do Not Disturb
- **On-device assistant** powered by Gemini Nano, for questions and launcher actions on supported devices
- **Wallpaper** with adaptive text colour for readability

## Assistant

Saffron runs Gemini Nano AI on your device through the [ML Kit agent API](https://developers.google.com/ml-kit/genai/agent/android) and Android App Functions. Assistant prompts and model processing stay on your device; Saffron has no internet permission. If you ask it to search the web, your query is passed to your browser and chosen search engine.

Open search and select **Assistant** to chat. The assistant can:

- List installed apps and drawers, inspect drawer contents, search the launcher, open apps and start web searches in your browser.
- Create, rename, delete, reorder and configure drawers; add, remove and reorder apps within them.
- Read app launch history and search settings, and change supported search settings.

In Search settings, choose whether to approve every change, only deletions and renames (the default), or none; you can also add instructions for the assistant. Model responses and tool choices can be wrong, so review changes before approving them.

The assistant requires Android 16 (API 36) or later and a device with a supported Gemini Nano model; the model may need to download first. The ML Kit agent API is in preview, and Google says the device's Google account must be enrolled in the [AICore Developer Preview](https://developers.google.com/ml-kit/genai/aicore-dev-preview). The launcher itself supports Android 8.0 and later.

## Privacy

Saffron declares no internet permission and has no ads, tracking or analytics. Settings and launcher data stay on your device. Web searches open in your browser, and voice input uses the device's speech recognizer; those services handle data under their own policies. See the [privacy policy](https://adamveld12.github.io/saff/privacy).

## Install

Download the latest APK from [GitHub Releases](https://github.com/adamveld12/saff/releases) and install it. The `-foss` APK has no proprietary dependencies and no assistant; it is the build F-Droid ships. Requires Android 8.0 or newer. Then set Saffron as your default home app.

## Development

```sh
./bootstrap.sh        # once: installs mise, JDK 21 and the Android SDK
mise run build        # debug APK
mise run check        # debug build, Android lint, architecture tests and workflow lint
mise run install      # install the debug APK on a connected device
```

| Task | What it does |
| --- | --- |
| `setup` | Install the pinned Android SDK and prepare a fresh checkout |
| `build` | Build the debug APK |
| `build:share` | Build a debug-signed APK with the release package name for Play internal app sharing |
| `build:release`, `bundle:release` | Build the release APK or AAB |
| `check` | Build debug and release; run Android lint, Konsist architecture tests and workflow lint |
| `check:full` | `check` plus the release build (R8); run by CI |
| `lint:ci` | Lint the GitHub workflows with actionlint |
| `screenshot:record`, `screenshot:verify` | Record or verify app and design-system screenshot goldens |
| `install` | Build and install the debug APK on a connected device |
| `clean` | Remove build outputs |
| `keys:release`, `keys:debug` | Generate signing keystores and print their base64 |

## Tech stack

Kotlin and Jetpack Compose, with Room for drawer storage. State changes use MVI-style pure reducers (`(State, Event) -> State`); Android APIs and other stateful work sit behind service interfaces. The on-device assistant uses ML Kit's Gemini Nano agent API and app functions.

The `:designsystem` module owns UI tokens and components, which app screens compose. Custom Android lint rules and Konsist architecture tests enforce the design-system boundaries. Every build includes a component catalog under Search settings → Developer, shown with dev mode on.

## Project structure

```
app/             launcher, Compose screens, services and Room schemas
designsystem/    UI tokens and reusable components
lint-rules/      custom Android lint rules
konsist/         architecture tests
.github/         CI workflows and changelog script
mise.toml        tools and tasks
```

## Releasing

Every push to `trunk` publishes a signed pre-release APK and AAB. Pre-releases can be promoted to stable; see [RELEASING.md](RELEASING.md) for signing, Google Play and promotion details.

## Contributing

Use [Conventional Commits](https://www.conventionalcommits.org/), rebase onto `trunk`, and PRs are rebase-merged. See [AGENTS.md](AGENTS.md) for the project principles.

## License

[MIT](LICENSE)
