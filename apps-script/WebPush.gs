/**
 * Selah Bug web push add-on for the existing Baby Tracker Sync Apps Script.
 *
 * Add these files to the existing project:
 *   - WebPush.gs
 *   - push-core.js
 *   - webpush-crypto.js
 *
 * Then follow apps-script/README.md. Do not paste secrets into the public repo.
 */

var SELAH_PUSH_SUBS_KEY = 'SELAH_PUSH_SUBS';
var SELAH_VAPID_PUBLIC_KEY = 'SELAH_VAPID_PUBLIC';
var SELAH_VAPID_PRIVATE_KEY = 'SELAH_VAPID_PRIVATE';
var SELAH_PUSH_SUBJECT = 'https://thomasthewise97.github.io/selah-bug/';

function selahEnsurePushRuntime_() {
  selahEnsureCrypto_();
  selahEnsureVapidKeys_();
}

function selahEnsureCrypto_() {
  var g = (typeof globalThis !== 'undefined') ? globalThis : this;
  if (!g.crypto) g.crypto = {};
  if (typeof g.crypto.getRandomValues !== 'function') {
    g.crypto.getRandomValues = function (arr) {
      var bytes = selahRandomBytes_(arr.length);
      for (var i = 0; i < arr.length; i++) arr[i] = bytes[i];
      return arr;
    };
  }
}

function selahRandomBytes_(length) {
  var out = [];
  while (out.length < length) {
    var uuid = Utilities.getUuid().replace(/-/g, '');
    var digest = Utilities.computeDigest(Utilities.DigestAlgorithm.SHA_256, uuid + ':' + Date.now() + ':' + Math.random());
    for (var i = 0; i < digest.length && out.length < length; i++) {
      out.push(digest[i] < 0 ? digest[i] + 256 : digest[i]);
    }
  }
  return out;
}

function selahB64uToBytes_(text) {
  var padded = String(text).replace(/-/g, '+').replace(/_/g, '/');
  while (padded.length % 4) padded += '=';
  var signed = Utilities.base64Decode(padded);
  var out = [];
  for (var i = 0; i < signed.length; i++) out.push(signed[i] < 0 ? signed[i] + 256 : signed[i]);
  return out;
}

function selahBytesToSigned_(bytes) {
  var out = [];
  for (var i = 0; i < bytes.length; i++) {
    var n = bytes[i] & 255;
    out.push(n > 127 ? n - 256 : n);
  }
  return out;
}

function selahEnsureVapidKeys_() {
  var props = PropertiesService.getScriptProperties();
  if (props.getProperty(SELAH_VAPID_PUBLIC_KEY) && props.getProperty(SELAH_VAPID_PRIVATE_KEY)) return;
  selahEnsureCrypto_();
  var keys = SelahWebPush.generateVapidKeys();
  props.setProperty(SELAH_VAPID_PUBLIC_KEY, keys.publicKeyB64);
  props.setProperty(SELAH_VAPID_PRIVATE_KEY, keys.privateKeyB64);
}

function selahReadSubscriptions_() {
  var raw = PropertiesService.getScriptProperties().getProperty(SELAH_PUSH_SUBS_KEY);
  if (!raw) return [];
  try {
    var parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed : [];
  } catch (e) {
    return [];
  }
}

function selahWriteSubscriptions_(list) {
  PropertiesService.getScriptProperties().setProperty(SELAH_PUSH_SUBS_KEY, JSON.stringify(list));
}

function selahPushStore_() {
  selahEnsurePushRuntime_();
  var props = PropertiesService.getScriptProperties();
  return {
    getVapidPublicKey: function () {
      return props.getProperty(SELAH_VAPID_PUBLIC_KEY);
    },
    listSubscriptions: function () {
      return selahReadSubscriptions_();
    },
    saveSubscription: function (sub) {
      var list = selahReadSubscriptions_().filter(function (item) { return item.endpoint !== sub.endpoint; });
      list.push({
        endpoint: sub.endpoint,
        keys: { p256dh: sub.keys.p256dh, auth: sub.keys.auth },
        device: sub.device || '',
        updated: Date.now()
      });
      selahWriteSubscriptions_(list);
    },
    removeSubscription: function (endpoint) {
      selahWriteSubscriptions_(selahReadSubscriptions_().filter(function (item) { return item.endpoint !== endpoint; }));
    },
    sendPush: function (sub, payload) {
      return selahSendOnePush_(sub, payload);
    }
  };
}

function selahSendOnePush_(sub, payload) {
  selahEnsurePushRuntime_();
  var props = PropertiesService.getScriptProperties();
  var publicKey = selahB64uToBytes_(props.getProperty(SELAH_VAPID_PUBLIC_KEY));
  var privateKey = selahB64uToBytes_(props.getProperty(SELAH_VAPID_PRIVATE_KEY));
  var bodyObj = typeof payload === 'string' ? payload : JSON.stringify(payload);
  var plaintext = [];
  var encoded = Utilities.newBlob(bodyObj).getBytes();
  for (var i = 0; i < encoded.length; i++) plaintext.push(encoded[i] < 0 ? encoded[i] + 256 : encoded[i]);
  var encrypted = SelahWebPush.encryptPayload({
    plaintext: plaintext,
    uaPublic: selahB64uToBytes_(sub.keys.p256dh),
    authSecret: selahB64uToBytes_(sub.keys.auth)
  });
  var authorization = SelahWebPush.createVapidAuthorization({
    endpoint: sub.endpoint,
    publicKey: publicKey,
    privateKey: privateKey,
    subject: SELAH_PUSH_SUBJECT
  });
  var response = UrlFetchApp.fetch(sub.endpoint, {
    method: 'post',
    muteHttpExceptions: true,
    contentType: 'application/octet-stream',
    payload: selahBytesToSigned_(encrypted),
    headers: {
      Authorization: authorization,
      'Content-Encoding': 'aes128gcm',
      TTL: '3600',
      Urgency: 'high'
    }
  });
  var status = response.getResponseCode();
  return { ok: status >= 200 && status < 300, status: status };
}

function selahPushJson_(obj) {
  return ContentService.createTextOutput(JSON.stringify(obj)).setMimeType(ContentService.MimeType.JSON);
}

function handleSelahPushPost_(e) {
  var parsed = {};
  try {
    parsed = JSON.parse((e && e.postData && e.postData.contents) || '{}');
  } catch (err) {
    return null;
  }
  if (!isSelahPushAction(parsed)) return null;
  return selahPushJson_(handleSelahPushAction(parsed, selahPushStore_()));
}

/**
 * Call this from the existing nap-alert trigger, after or instead of ntfy.
 * Keeps the current lead time / reschedule behavior because the existing
 * trigger still decides WHEN to fire.
 */
function sendSelahNapWebPush() {
  var store = selahPushStore_();
  var name = 'Selah';
  var leadMin = 15;
  try {
    if (typeof readSelahTrackerData_ === 'function') {
      var data = readSelahTrackerData_() || {};
      if (data.name) name = data.name;
      if (data.notifyLeadMin) leadMin = data.notifyLeadMin;
    }
  } catch (e) {}
  return sendSelahWebPushToAll(napPushPayload(name, leadMin), store);
}

/**
 * Optional one-time setup helper. Safe to run from the Apps Script editor.
 * Creates VAPID keys in Script Properties if they do not exist yet.
 */
function setupSelahWebPush() {
  selahEnsurePushRuntime_();
  Logger.log('Selah Bug web push is ready. Public key starts with ' +
    PropertiesService.getScriptProperties().getProperty(SELAH_VAPID_PUBLIC_KEY).slice(0, 8));
}
