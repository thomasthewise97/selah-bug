# Selah Bug Apps Script web push add-on

The live Apps Script project is **not** in this GitHub repo. These files are a compatible addition for the existing **Baby Tracker Sync** script. They do not replace sync, the Google Sheet, or the current nap trigger schedule.

## Why this approach

Standard Web Push needs ECDH, HKDF, AES-GCM, and ES256 VAPID signatures. Apps Script can `UrlFetchApp` to Apple/Google push services, but it has no Web Crypto. This add-on vendors a tested pure-JS crypto bundle so the existing free Apps Script can send the notifications. Firebase or a Cloudflare Worker would also work, but they add another account and more secrets for a phone-only setup.

VAPID keys are generated on first use and stored in Script Properties. You do not paste a private key.

## Files to add

In the existing Apps Script project, add three script files and paste the matching repo files:

| Apps Script file | Repo file |
| --- | --- |
| `WebPush.gs` | `apps-script/WebPush.gs` |
| `push-core.js` | `apps-script/push-core.js` |
| `webpush-crypto.js` | `apps-script/webpush-crypto.js` |

Keep every existing file. Do not create a second web-app deployment unless you want a new URL.

## Wire it into the current `doPost`

The web app and native apps POST JSON with `action: "sync"`. Push setup uses new actions: `pushPublicKey`, `pushSubscribe`, `pushUnsubscribe`, and `pushTest`.

At the **start** of the existing `doPost(e)`, before any Sheet write, add:

```javascript
function doPost(e) {
  var pushResponse = handleSelahPushPost_(e);
  if (pushResponse) return pushResponse;

  // existing sync code stays here, unchanged
}
```

If `doPost` currently treats every POST as a tracker save, this guard is required. A subscribe request has no sleep data and must not overwrite the Sheet.

Leave `doGet` unchanged so the Android phone and watch apps keep working.

## Keep the current nap timing

Find the function that already runs from the time-based trigger and sends the ntfy alert. After the existing ntfy send, add:

```javascript
sendSelahNapWebPush();
```

Do not change how that trigger is created, cancelled, or rescheduled. The existing code still decides **when** the alert fires, including the synced “Notify Before Next Nap” lead time.

ntfy can stay in place as a fallback. Subscribed Selah Bug devices will also get a lock-screen notification named Selah Bug.

## First run

1. Save the project.
2. Run `setupSelahWebPush` once from the editor and approve the extra permission prompts (`UrlFetchApp` to push services, Script Properties).
3. Deploy → Manage deployments → edit the existing web app → New version → Deploy. Keep the same `/exec` URL.
4. Publish the updated GitHub Pages files from `main` after this PR is merged.

Until both the web app and Apps Script are updated, the Settings buttons will explain that the sync script needs the push update.

## What stays private

Never commit Script Properties, the `/exec` URL, ntfy topic, VAPID private key, or Sheet contents. The public key is fetched at runtime by the phone.
