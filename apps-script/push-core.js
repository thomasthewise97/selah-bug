/**
 * Shared Selah Bug web-push request handling.
 * Loaded by Apps Script and by Node tests. Does not touch tracker sync data.
 */
function isSelahPushAction(req) {
  return !!(req && typeof req.action === 'string' && req.action.indexOf('push') === 0);
}

function createMemoryPushStore(vapid) {
  var subscriptions = [];
  return {
    getVapidPublicKey: function () { return vapid.publicKey; },
    listSubscriptions: function () { return subscriptions.slice(); },
    saveSubscription: function (sub) {
      subscriptions = subscriptions.filter(function (item) { return item.endpoint !== sub.endpoint; });
      subscriptions.push({
        endpoint: sub.endpoint,
        keys: { p256dh: sub.keys.p256dh, auth: sub.keys.auth },
        device: sub.device || '',
        updated: Date.now()
      });
    },
    removeSubscription: function (endpoint) {
      subscriptions = subscriptions.filter(function (item) { return item.endpoint !== endpoint; });
    },
    sendPush: function () { return { ok: true, status: 201 }; }
  };
}

function napPushPayload(name, leadMin) {
  var baby = name || 'Selah';
  var lead = Number(leadMin) || 15;
  return {
    title: 'Selah Bug',
    body: 'Nap time in ~' + lead + ' min — ' + baby + ' may be ready for sleep soon',
    url: './',
    tag: 'selah-nap'
  };
}

function testPushPayload() {
  return {
    title: 'Selah Bug',
    body: 'Test notification from Selah Bug. Nap reminders will look like this.',
    url: './',
    tag: 'selah-test'
  };
}

function validSubscription(sub) {
  return !!(sub && typeof sub.endpoint === 'string' && /^https:\/\//.test(sub.endpoint)
    && sub.keys && sub.keys.p256dh && sub.keys.auth);
}

function sendSelahWebPushToAll(payload, store) {
  var sent = 0;
  var failed = 0;
  var list = store.listSubscriptions();
  for (var i = 0; i < list.length; i++) {
    var result = store.sendPush(list[i], payload) || {};
    if (result.ok) {
      sent++;
    } else {
      failed++;
      if (result.status === 404 || result.status === 410) {
        store.removeSubscription(list[i].endpoint);
      }
    }
  }
  return { success: failed === 0, sent: sent, failed: failed };
}

function handleSelahPushAction(req, store) {
  var action = req && req.action;
  if (action === 'pushPublicKey') {
    return { success: true, publicKey: store.getVapidPublicKey() };
  }
  if (action === 'pushSubscribe') {
    if (!validSubscription(req.subscription)) {
      return { success: false, error: 'Invalid subscription' };
    }
    store.saveSubscription({
      endpoint: req.subscription.endpoint,
      keys: req.subscription.keys,
      device: req.device || ''
    });
    return { success: true };
  }
  if (action === 'pushUnsubscribe') {
    if (!req.endpoint) return { success: false, error: 'Missing endpoint' };
    store.removeSubscription(req.endpoint);
    return { success: true };
  }
  if (action === 'pushTest') {
    if (!req.endpoint) return { success: false, error: 'Missing endpoint' };
    var match = store.listSubscriptions().filter(function (item) { return item.endpoint === req.endpoint; })[0];
    if (!match) return { success: false, error: 'This device is not subscribed' };
    var result = store.sendPush(match, testPushPayload()) || {};
    if (!result.ok && (result.status === 404 || result.status === 410)) {
      store.removeSubscription(match.endpoint);
    }
    return { success: !!result.ok, status: result.status || 0 };
  }
  if (action === 'pushNap') {
    return sendSelahWebPushToAll(napPushPayload(req.name, req.leadMin), store);
  }
  return { success: false, error: 'Unknown push action' };
}

if (typeof module !== 'undefined' && module.exports) {
  module.exports = {
    isSelahPushAction: isSelahPushAction,
    createMemoryPushStore: createMemoryPushStore,
    handleSelahPushAction: handleSelahPushAction,
    sendSelahWebPushToAll: sendSelahWebPushToAll,
    napPushPayload: napPushPayload,
    testPushPayload: testPushPayload
  };
}
