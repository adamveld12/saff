# Saffron Launcher

Saffron Launcher replaces your Android home screen with a short list of named drawers. Tap a drawer to see the apps inside, or swipe up for all your apps.

## Make your home screen yours

- Name drawers anything you like, including emoji, and choose their rows and columns.
- Search apps, device actions and the web from one bar, or use voice search.
- Keep your wallpaper and let text colors adapt for readability.
- Reach quick device actions such as brightness and Do Not Disturb.

## An assistant on your device

Chat with Gemini Nano AI running on your device through [Google's ML Kit agent API](https://developers.google.com/ml-kit/genai/agent/android). Your assistant prompts and model processing stay on your device; Saffron has no internet permission.

Ask the assistant to find or open apps, search the launcher or web, organize apps into drawers, adjust drawer layouts, or change search settings. Web searches pass your query to your browser and chosen search engine.

Choose whether to approve every change, only deletions and renames, or none. The assistant can make mistakes, so review its proposed changes. It requires Android 16 or later and a supported Gemini Nano model, which may need to download. The API is in preview; Google requires the device's account to join the [AICore Developer Preview](https://developers.google.com/ml-kit/genai/aicore-dev-preview).

## Private by design

Saffron has no internet permission, analytics, ads or tracking. Settings stay on your device and are deleted when you uninstall. Web searches open in your browser.

Voice search, brightness and Do Not Disturb use optional permissions that you can grant when needed. See the [privacy policy](privacy) for details.

## Download

Every successful trunk release is published on GitHub, initially as a prerelease. Download the signed APK to install it on your Android device.

<p id="release-links">
  <a id="apk-link" href="https://github.com/adamveld12/saff/releases">Find an APK on GitHub</a>
  · <a id="release-link" href="https://github.com/adamveld12/saff/releases">Browse releases</a>
</p>
<p id="release-status">Visit GitHub for the latest release.</p>

<script src="{{ '/latest-release.js' | relative_url }}" defer></script>

## How Tos

New to Saffron? Read the [How Tos](how-tos/), starting with [setting Saffron as your default home app](how-tos/set-default-home-app). More guides cover the [on-device assistant](how-tos/assistant), [search](how-tos/search) and [setting up your drawers](how-tos/drawers-setup).

## Open source

Explore the [source code](https://github.com/adamveld12/saff) or [report an issue](https://github.com/adamveld12/saff/issues).
