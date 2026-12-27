const { describe, it } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

function loadPushCore() {
  const source = fs.readFileSync(path.join(__dirname, '..', 'apps-script', 'push-core.js'), 'utf8');
  const context = { console };
  context.globalThis = context;
  vm.createContext(context);
  vm.runInContext(source, context);
  return context;
}

describe('Selah push actions', () => {
  it('leaves ordinary sync POSTs alone', () => {
    const core = loadPushCore();
    assert.equal(core.isSelahPushAction({ action: 'sync', data: { sleeps: [] } }), false);
    assert.equal(core.isSelahPushAction({ data: { sleeps: [] } }), false);
  });

  it('stores a device subscription and returns the public VAPID key', () => {
    const core = loadPushCore();
    const store = core.createMemoryPushStore({
      publicKey: 'BPublic',
      privateKey: 'private'
    });
    const keyRes = core.handleSelahPushAction({ action: 'pushPublicKey' }, store);
    assert.equal(keyRes.success, true);
    assert.equal(keyRes.publicKey, 'BPublic');

    const subRes = core.handleSelahPushAction({
      action: 'pushSubscribe',
      subscription: {
        endpoint: 'https://web.push.apple.com/device-a',
        keys: { p256dh: 'p256', auth: 'auth' }
      },
      device: 'iPhone'
    }, store);
    assert.equal(subRes.success, true);
    assert.equal(store.listSubscriptions().length, 1);
    assert.equal(store.listSubscriptions()[0].endpoint, 'https://web.push.apple.com/device-a');
  });

  it('sends a test notification only to the requesting device', () => {
    const core = loadPushCore();
    const sent = [];
    const store = core.createMemoryPushStore({ publicKey: 'BPublic', privateKey: 'private' });
    store.saveSubscription({
      endpoint: 'https://web.push.apple.com/tamara',
      keys: { p256dh: 'p', auth: 'a' }
    });
    store.saveSubscription({
      endpoint: 'https://fcm.googleapis.com/aaron',
      keys: { p256dh: 'p', auth: 'a' }
    });
    store.sendPush = (sub, payload) => {
      sent.push({ endpoint: sub.endpoint, payload });
      return { ok: true, status: 201 };
    };
    const res = core.handleSelahPushAction({
      action: 'pushTest',
      endpoint: 'https://web.push.apple.com/tamara'
    }, store);
    assert.equal(res.success, true);
    assert.equal(sent.length, 1);
    assert.equal(sent[0].endpoint, 'https://web.push.apple.com/tamara');
    assert.equal(sent[0].payload.title, 'Selah Bug');
  });

  it('removes only the device that turns notifications off', () => {
    const core = loadPushCore();
    const store = core.createMemoryPushStore({ publicKey: 'BPublic', privateKey: 'private' });
    store.saveSubscription({
      endpoint: 'https://web.push.apple.com/tamara',
      keys: { p256dh: 'p', auth: 'a' }
    });
    store.saveSubscription({
      endpoint: 'https://fcm.googleapis.com/aaron',
      keys: { p256dh: 'p', auth: 'a' }
    });
    const res = core.handleSelahPushAction({
      action: 'pushUnsubscribe',
      endpoint: 'https://web.push.apple.com/tamara'
    }, store);
    assert.equal(res.success, true);
    assert.equal(
      JSON.stringify(store.listSubscriptions().map((s) => s.endpoint)),
      JSON.stringify(['https://fcm.googleapis.com/aaron'])
    );
  });

  it('drops expired subscriptions after a 404 or 410 from the push service', () => {
    const core = loadPushCore();
    const store = core.createMemoryPushStore({ publicKey: 'BPublic', privateKey: 'private' });
    store.saveSubscription({
      endpoint: 'https://web.push.apple.com/gone',
      keys: { p256dh: 'p', auth: 'a' }
    });
    store.sendPush = () => ({ ok: false, status: 410 });
    const result = core.sendSelahWebPushToAll({ title: 'Selah Bug', body: 'Nap time' }, store);
    assert.equal(result.sent, 0);
    assert.equal(store.listSubscriptions().length, 0);
  });
});
