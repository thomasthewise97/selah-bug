const { describe, it } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

function loadClient() {
  const source = fs.readFileSync(path.join(__dirname, '..', 'push-client.js'), 'utf8');
  const context = { console, Uint8Array, atob: (s) => Buffer.from(s, 'base64').toString('binary') };
  context.globalThis = context;
  context.window = context;
  vm.createContext(context);
  vm.runInContext(source, context);
  return context.SelahPushClient;
}

describe('Selah push client helpers', () => {
  it('asks iPhone users to open the Home Screen app when PushManager is missing', () => {
    const client = loadClient();
    const hint = client.iosInstallHint({
      userAgent: 'Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X)',
      standalone: false,
      hasPushManager: false,
      hasNotification: false
    });
    assert.match(hint, /Home Screen/i);
  });

  it('does not show the Home Screen hint inside the installed iPhone app', () => {
    const client = loadClient();
    const hint = client.iosInstallHint({
      userAgent: 'Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X)',
      standalone: true,
      hasPushManager: true,
      hasNotification: true
    });
    assert.equal(hint, '');
  });

  it('converts a VAPID public key into the subscribe() applicationServerKey bytes', () => {
    const client = loadClient();
    const key = 'BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8';
    const bytes = client.urlBase64ToUint8Array(key);
    assert.equal(bytes.length, 65);
    assert.equal(bytes[0], 4);
  });

  it('builds the nap reminder copy used by lock-screen notifications', () => {
    const client = loadClient();
    const payload = client.napPayload({ name: 'Selah', leadMin: 15 });
    assert.equal(payload.title, 'Selah Bug');
    assert.match(payload.body, /15 min/);
    assert.match(payload.body, /Selah/);
  });
});
