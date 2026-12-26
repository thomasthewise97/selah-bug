# Selah Bug native apps

Multi-module Android project for the Selah Bug sleep tracker:

- `:shared` — JSON state, field-preserving merge, Google Apps Script sync, SweetSpot nap prediction
- `:app` — Wear OS companion for a round Pixel Watch
- `:phone` — Android phone app with a live lock-screen sleep timer

The GitHub Pages web app at the repo root is unchanged.

## Sync URL (never commit)

Committed source defaults `BuildConfig.DEFAULT_SYNC_URL` to an empty string.

Pass the URL only at build time:

```bash
./gradlew :app:assembleRelease :phone:assembleRelease \
  -PSELAH_SYNC_URL="https://script.google.com/macros/s/YOUR_DEPLOYMENT_ID/exec"
```

Or put `SELAH_SYNC_URL=...` in gitignored `local.properties`.

## Build

```bash
cd wear
./gradlew :shared:test :app:assembleRelease :phone:assembleRelease
```

Outputs:

- Wear: `app/build/outputs/apk/release/app-release.apk`
- Phone: `phone/build/outputs/apk/release/phone-release.apk`

## Sideload

Wear OS (Wi-Fi ADB):

```bash
adb connect WATCH_IP:5555
adb install -r selah-bug-wear.apk
```

Or use WatchPush / Wear Installer. Phone:

```bash
adb install -r selah-bug-phone.apk
```
