const { describe, it } = require('node:test');
const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

describe('Apps Script runtime compatibility', () => {
  it('loads the crypto bundle without URL, TextEncoder, or btoa', () => {
    const source = fs.readFileSync(path.join(__dirname, '..', 'apps-script', 'webpush-crypto.js'), 'utf8');
    const context = {
      console,
      Uint8Array,
      ArrayBuffer,
      crypto: {
        getRandomValues(arr) {
          const bytes = crypto.randomBytes(arr.length);
          arr.set(bytes);
          return arr;
        }
      }
    };
    context.globalThis = context;
    vm.createContext(context);
    vm.runInContext(source, context);
    const keys = context.SelahWebPush.generateVapidKeys();
    const header = context.SelahWebPush.createVapidAuthorization({
      endpoint: 'https://web.push.apple.com/Qabc',
      publicKey: keys.publicKey,
      privateKey: keys.privateKey,
      subject: 'https://thomasthewise97.github.io/selah-bug/',
      nowSeconds: 1700000000
    });
    assert.match(header, /^vapid t=/);
    const ua = context.SelahWebPush.generateKeyPair();
    const encrypted = context.SelahWebPush.encryptPayload({
      plaintext: Array.from(Buffer.from('{"title":"Selah Bug"}')),
      uaPublic: Array.from(ua.publicKey),
      authSecret: Array.from(crypto.randomBytes(16))
    });
    assert.ok(encrypted.length > 86);
  });

  it('keeps the Settings buttons Tamara needs', () => {
    const html = fs.readFileSync(path.join(__dirname, '..', 'index.html'), 'utf8');
    assert.match(html, /Enable nap reminders/);
    assert.match(html, /Send test notification/);
    assert.match(html, /Turn off nap reminders/);
    assert.match(html, /Home Screen/);
    assert.match(html, /push-client\.js/);
  });
});
