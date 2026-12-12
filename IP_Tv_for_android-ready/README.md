# TELUGU TV – Android TV IPTV player

Kotlin · Jetpack Compose · Media3 ExoPlayer · MVVM · Android 8.0+ (API 26)

Plays the channels found in an M3U playlist (default:
https://iptv-org.github.io/iptv/languages/tel.m3u). No channel or stream URL is hardcoded.
It does not bypass DRM, subscriptions, logins or geo-blocks.

## Remote control
| Where | Key | Action |
|---|---|---|
| Home | D-pad | move; tabs switch content |
| Card | OK | play |
| Card | hold OK (or Menu) | add / remove favourite |
| Player | Up / Channel+ | next channel |
| Player | Down / Channel- | previous channel |
| Player | Left / OK / Menu | open channel list overlay |
| Player | Right | add / remove favourite |
| Player | Play/Pause | pause |
| Anywhere | Back | go back / close overlay |

## Build WITHOUT installing anything on your PC (GitHub builds the APK)
1. Create a free account at github.com, click **New repository** (name: `TeluguTV`, **Public**).
2. **Add file → Upload files**, drag the *contents* of this folder in (including `.github`), **Commit**.
   If `.github` is skipped: **Add file → Create new file**, name it
   `.github/workflows/build-apk.yml`, paste the file's contents, commit.
3. Open the **Actions** tab → "Build Telugu TV APK" → wait ~5–8 min for the green tick
   (first run may need **Run workflow**).
4. Download: **Releases** (right side of repo) → `TeluguTV.apk`, or the run page → Artifacts.

## Install on the TV (does not touch the TV's OS)
* **Pen drive:** copy `TeluguTV.apk` to a USB stick, plug into TV, open a file manager app on the TV,
  allow "Install unknown apps" for it when asked, open the APK, Install.
* **Downloader app (no PC needed):** install "Downloader" from the TV's Play Store, enter the
  Releases URL of `TeluguTV.apk`, allow unknown apps for Downloader, install.
Uninstall any time from Settings → Apps like any other app.

## Optional: Android Studio / ADB
Open this folder in Android Studio (Koala+), let Gradle sync, Build → Build APK(s).
ADB: `adb connect <tv-ip>:5555` then `adb install -r TeluguTV.apk`.
For a properly signed release: Build → Generate Signed Bundle / APK → APK → create keystore.

## Troubleshooting
* Build red in Actions: open the failed step, copy the red error text, send it to me.
* "App not installed": uninstall any older copy first; for "parse error" re-download the APK.
* Channel won't play: many free streams are offline/geo-blocked – try another or press Retry.
* Slow/buffering: Settings → Playback → "Stable (slow internet)".
* Empty list: Settings → Refresh playlist / Reset to default.
