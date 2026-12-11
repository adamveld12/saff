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

## Debug signing key

PR debug APKs are signed with a shared key so a newer PR build installs over an older one. Without it each CI runner generates a fresh debug key and the install fails with a signature mismatch.

Generate it locally (never commit it):

```sh
keytool -genkeypair -v -keystore saff-debug.jks -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
```

Base64 it as above and add it as the secret `SAFF_DEBUG_KEYSTORE_BASE64`. Without the secret (forks, or not yet configured) the build logs a warning and falls back to the default debug key.

Phones with an older PR build must uninstall it once after this lands, since the old build used a different key.

## Flow

- Pull requests build a debug APK (`com.vdhsn.saff.launcher.debug`, "Saffron debug"), which installs next to the release app.
- Every push to `trunk` builds a signed, minified release APK and AAB (`saff-<tag>.apk` and `saff-<tag>.aab`) and publishes them as a pre-release `v<YYYY.MM.DD>-<run_number>.<run_attempt>`. The build fails if any secret is missing. Releases are immutable once published, so the assets cannot be replaced.
- Pre-release notes start with a `<!-- changelog -->` line followed by the grouped changelog.

## Promoting to stable

Edit the pre-release, write a summary above the `<!-- changelog -->` line, untick "Set as a pre-release", and save. The Promote workflow rewrites the notes as your summary, the marker, and a changelog of commits since the previous stable release.

## Google Play

Package: `com.vdhsn.saff.launcher`. One-time setup:

1. Create the app in Play Console and upload the first release by hand (download `saff-<tag>.aab` from a pre-release). The API cannot create the first release.
2. Enable Play App Signing with a Google-managed key. The release keystore above becomes the upload key.
3. In Google Cloud, create a service account and a JSON key for it. Enable the Google Play Android Developer API on that project.
4. In Play Console under Users and permissions, invite the service account's email and grant it release permissions for this app.
5. Add the JSON as the repo secret `SAFF_PLAY_SERVICE_ACCOUNT_JSON`. Without it the Play steps log a warning and are skipped.

Flow:

- Every trunk pre-release uploads its AAB to the **closed testing (alpha)** track (status completed) together with the R8 mapping file for crash deobfuscation. The versionCode is `run_number * 10 + run_attempt`, so re-runs get a fresh, higher value (the tag carries both numbers).
- Promoting a release moves that same versionCode from alpha to the **production** track as a **draft**, with the release notes (cut at the last whole line under Play's 500 characters) as en-US notes. The AAB is not uploaded again, since Play rejects a duplicate versionCode.
- Open Play Console, review the production draft and send it for review manually.

## Internal app sharing

Same-repo PRs also upload a `share` build (`com.vdhsn.saff.launcher`, "Saffron share", debug-signed) to Play internal app sharing, and the sticky PR comment links the result next to the debug APK. Play re-signs the upload with its own key.

- The service account from the Google Play section needs access to the app (it already does if it can release). Without `SAFF_PLAY_SERVICE_ACCOUNT_JSON` the step logs a warning and is skipped.
- One-time phone setting: Play Store -> Settings -> About -> tap "Play Store version" 7 times, then Settings -> General -> enable Internal app sharing.
- A shared build has the same package as the Play internal-test install but a different signing key, so they cannot be installed over each other. Uninstall one to switch to the other.
- Fork PRs skip it (no secrets); use the debug APK link there.
