const { describe, it } = require('node:test');
const assert = require('node:assert/strict');
const crypto = require('node:crypto');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

function loadCrypto() {
  const bundled = path.join(__dirname, '..', 'apps-script', 'webpush-crypto.js');
  const source = fs.readFileSync(bundled, 'utf8');
  const context = { console, Uint8Array, ArrayBuffer, TextEncoder, TextDecoder, crypto: crypto.webcrypto };
  context.globalThis = context;
  vm.createContext(context);
  vm.runInContext(source, context);
  if (!context.SelahWebPush) {
    throw new Error('SelahWebPush global missing from apps-script/webpush-crypto.js');
  }
  return context.SelahWebPush;
}

function b64u(buf) {
  return Buffer.from(buf).toString('base64url');
}

function fromB64u(s) {
  return new Uint8Array(Buffer.from(s, 'base64url'));
}

describe('Selah Web Push crypto', () => {
  it('matches the RFC 8291 Appendix A aes128gcm vector', () => {
    const SelahWebPush = loadCrypto();
    const body = SelahWebPush.encryptPayload({
      plaintext: new TextEncoder().encode('When I grow up, I want to be a watermelon'),
      uaPublic: fromB64u('BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4'),
      authSecret: fromB64u('BTBZMqHH6r4Tts7J_aSIgg'),
      asPrivate: fromB64u('yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw'),
      asPublic: fromB64u('BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8'),
      salt: fromB64u('DGv6ra1nlYgDCS1FRnbzlw')
    });
    const expected = fromB64u(
      'DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPTpK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN'
    );
    assert.equal(b64u(body), b64u(expected));
  });

  it('round-trips a nap reminder payload with a generated ephemeral key', () => {
    const SelahWebPush = loadCrypto();
    const ua = SelahWebPush.generateKeyPair();
    const authSecret = crypto.webcrypto.getRandomValues(new Uint8Array(16));
    const plaintext = new TextEncoder().encode(JSON.stringify({
      title: 'Selah Bug',
      body: 'Nap time in ~15 min'
    }));
    const encrypted = SelahWebPush.encryptPayload({
      plaintext,
      uaPublic: ua.publicKey,
      authSecret
    });
    const decrypted = SelahWebPush.decryptPayload({
      body: encrypted,
      uaPrivate: ua.privateKey,
      uaPublic: ua.publicKey,
      authSecret
    });
    assert.equal(new TextDecoder().decode(decrypted), new TextDecoder().decode(plaintext));
  });

  it('signs a VAPID JWT that Node can verify as ES256', () => {
    const SelahWebPush = loadCrypto();
    const keys = SelahWebPush.generateVapidKeys();
    const header = SelahWebPush.createVapidAuthorization({
      endpoint: 'https://web.push.apple.com/Qabc',
      publicKey: keys.publicKey,
      privateKey: keys.privateKey,
      subject: 'mailto:selah-bug@example.com',
      nowSeconds: 1700000000
    });
    assert.match(header, /^vapid t=[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+, k=[A-Za-z0-9_-]+$/);
    const token = header.slice('vapid t='.length).split(', k=')[0];
    const [h, p, s] = token.split('.');
    const payload = JSON.parse(Buffer.from(p, 'base64url').toString('utf8'));
    assert.equal(payload.aud, 'https://web.push.apple.com');
    assert.equal(payload.sub, 'mailto:selah-bug@example.com');
    assert.equal(payload.exp, 1700000000 + 12 * 60 * 60);
    const key = crypto.createPublicKey({
      key: {
        kty: 'EC',
        crv: 'P-256',
        x: b64u(keys.publicKey.slice(1, 33)),
        y: b64u(keys.publicKey.slice(33, 65))
      },
      format: 'jwk'
    });
    const ok = crypto.verify(
      'sha256',
      Buffer.from(h + '.' + p),
      { key, dsaEncoding: 'ieee-p1363' },
      Buffer.from(s, 'base64url')
    );
    assert.equal(ok, true);
  });
});
