import { p256 } from '@noble/curves/nist.js';
import { gcm } from '@noble/ciphers/aes.js';
import { hkdf } from '@noble/hashes/hkdf.js';
import { sha256 } from '@noble/hashes/sha2.js';

function concatBytes(...parts) {
  const total = parts.reduce((n, p) => n + p.length, 0);
  const out = new Uint8Array(total);
  let offset = 0;
  for (const part of parts) {
    out.set(part, offset);
    offset += part.length;
  }
  return out;
}

function utf8(text) {
  return new TextEncoder().encode(text);
}

function randomBytes(length) {
  const out = new Uint8Array(length);
  crypto.getRandomValues(out);
  return out;
}

function b64uEncode(bytes) {
  let bin = '';
  for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
  const b64 = typeof btoa === 'function'
    ? btoa(bin)
    : Buffer.from(bytes).toString('base64');
  return b64.replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/g, '');
}

function asBytes(value) {
  if (!value) throw new Error('Expected bytes');
  if (value instanceof Uint8Array) return value;
  if (Array.isArray(value) || typeof value.length === 'number') return Uint8Array.from(value);
  throw new Error('Expected bytes');
}

function generateKeyPair() {
  const pair = p256.keygen();
  return {
    privateKey: pair.secretKey,
    publicKey: p256.getPublicKey(pair.secretKey, false)
  };
}

function generateVapidKeys() {
  const pair = generateKeyPair();
  return {
    privateKey: pair.privateKey,
    publicKey: pair.publicKey,
    privateKeyB64: b64uEncode(pair.privateKey),
    publicKeyB64: b64uEncode(pair.publicKey)
  };
}

function ecdhSecret(privateKey, publicKey) {
  const shared = p256.getSharedSecret(asBytes(privateKey), asBytes(publicKey), true);
  return shared.slice(1, 33);
}

function deriveContentKeys(uaPublic, asPublic, localPrivate, remotePublic, authSecret, salt) {
  const shared = ecdhSecret(localPrivate, remotePublic);
  const ikm = hkdf(
    sha256,
    shared,
    authSecret,
    concatBytes(utf8('WebPush: info'), new Uint8Array([0]), uaPublic, asPublic),
    32
  );
  const cek = hkdf(
    sha256,
    ikm,
    salt,
    concatBytes(utf8('Content-Encoding: aes128gcm'), new Uint8Array([0])),
    16
  );
  const nonce = hkdf(
    sha256,
    ikm,
    salt,
    concatBytes(utf8('Content-Encoding: nonce'), new Uint8Array([0])),
    12
  );
  return { cek, nonce };
}

function encryptPayload(opts) {
  const plaintext = asBytes(opts.plaintext);
  const uaPublic = asBytes(opts.uaPublic);
  const authSecret = asBytes(opts.authSecret);
  let asPrivate = opts.asPrivate ? asBytes(opts.asPrivate) : null;
  let asPublic = opts.asPublic ? asBytes(opts.asPublic) : null;
  if (!asPrivate || !asPublic) {
    const pair = generateKeyPair();
    asPrivate = pair.privateKey;
    asPublic = pair.publicKey;
  }
  const salt = opts.salt ? asBytes(opts.salt) : randomBytes(16);
  const { cek, nonce } = deriveContentKeys(uaPublic, asPublic, asPrivate, uaPublic, authSecret, salt);
  const padded = concatBytes(plaintext, new Uint8Array([2]));
  const ciphertext = gcm(cek, nonce).encrypt(padded);
  const rs = 4096;
  const header = concatBytes(
    salt,
    new Uint8Array([(rs >>> 24) & 255, (rs >>> 16) & 255, (rs >>> 8) & 255, rs & 255, asPublic.length]),
    asPublic
  );
  return concatBytes(header, ciphertext);
}

function decryptPayload(opts) {
  const body = asBytes(opts.body);
  const uaPrivate = asBytes(opts.uaPrivate);
  const uaPublic = asBytes(opts.uaPublic);
  const authSecret = asBytes(opts.authSecret);
  const salt = body.slice(0, 16);
  const idLen = body[20];
  const asPublic = body.slice(21, 21 + idLen);
  const ciphertext = body.slice(21 + idLen);
  const { cek, nonce } = deriveContentKeys(uaPublic, asPublic, uaPrivate, asPublic, authSecret, salt);
  const padded = gcm(cek, nonce).decrypt(ciphertext);
  let end = padded.length - 1;
  while (end >= 0 && padded[end] === 0) end--;
  if (end < 0 || padded[end] !== 2) throw new Error('Invalid web push padding');
  return padded.slice(0, end);
}

function endpointOrigin(endpoint) {
  const match = String(endpoint).match(/^(https:\/\/[^/?#]+)/i);
  if (!match) throw new Error('Invalid push endpoint');
  return match[1];
}

function createVapidAuthorization(opts) {
  const origin = endpointOrigin(opts.endpoint);
  const now = opts.nowSeconds || Math.floor(Date.now() / 1000);
  const header = b64uEncode(utf8(JSON.stringify({ typ: 'JWT', alg: 'ES256' })));
  const payload = b64uEncode(utf8(JSON.stringify({
    aud: origin,
    exp: now + 12 * 60 * 60,
    sub: opts.subject
  })));
  const unsigned = header + '.' + payload;
  const signature = p256.sign(utf8(unsigned), asBytes(opts.privateKey));
  return 'vapid t=' + unsigned + '.' + b64uEncode(signature) + ', k=' + b64uEncode(asBytes(opts.publicKey));
}

export {
  generateKeyPair,
  generateVapidKeys,
  encryptPayload,
  decryptPayload,
  createVapidAuthorization,
  b64uEncode
};
