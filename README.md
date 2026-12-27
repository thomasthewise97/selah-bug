# Selah Bug

Selah Bug is a shared baby sleep tracker. The web app syncs through a private Google Apps Script URL saved on each phone.

## Web push nap reminders

Lock-screen nap reminders are sent by the existing Apps Script after a device taps **Enable nap reminders** in Settings.

The live Apps Script is not stored in this public repo. Add the files in [`apps-script/`](apps-script/) to the current Baby Tracker Sync project and follow [`apps-script/README.md`](apps-script/README.md). Do not commit the sync URL, ntfy topic, VAPID private key, or Sheet data.

## Tests

```bash
npm test
```
