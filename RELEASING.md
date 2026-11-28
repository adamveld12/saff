# Releasing

## One-time setup: signing keystore

Generate it locally (never commit it):

```sh
keytool -genkeypair -v -keystore saff-release.jks -alias saff -keyalg RSA -keysize 4096 -validity 10000
```

Base64 it:

```sh
base64 -w0 saff-release.jks      # Linux
base64 -i saff-release.jks       # macOS
```

Add four secrets in the repo under Settings -> Secrets and variables -> Actions:

| Secret | Value |
| --- | --- |
| `SAFF_KEYSTORE_BASE64` | the base64 output above |
| `SAFF_KEYSTORE_PASSWORD` | keystore password |
| `SAFF_KEY_ALIAS` | `saff` (or the alias you chose) |
| `SAFF_KEY_PASSWORD` | key password |

Back the keystore and passwords up somewhere safe. Losing them means users can no longer update the app.

## Flow

- Pull requests build a debug APK (`com.saff.launcher.debug`, "saff debug"), which installs next to the release app.
- Every push to `trunk` builds a signed, minified release APK and publishes it as a pre-release `v<YYYY.MM.DD>-<run_number>`. The build fails if any secret is missing. Releases are immutable once published, so the APK cannot be replaced.
- Pre-release notes start with a `<!-- changelog -->` line followed by the grouped changelog.

## Promoting to stable

Edit the pre-release, write a summary above the `<!-- changelog -->` line, untick "Set as a pre-release", and save. The Promote workflow rewrites the notes as your summary, the marker, and a changelog of commits since the previous stable release.
