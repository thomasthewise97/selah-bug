const esbuild = require('esbuild');
const path = require('path');

const banner = `
(function (g) {
  if (typeof g.TextEncoder === 'undefined') {
    g.TextEncoder = function TextEncoder() {};
    g.TextEncoder.prototype.encode = function (str) {
      str = String(str);
      var bytes = [];
      for (var i = 0; i < str.length; i++) {
        var c = str.charCodeAt(i);
        if (c < 128) bytes.push(c);
        else if (c < 2048) bytes.push(192 | (c >> 6), 128 | (c & 63));
        else if (c >= 55296 && c <= 56319 && i + 1 < str.length) {
          var c2 = str.charCodeAt(++i);
          var u = 65536 + ((c & 1023) << 10) + (c2 & 1023);
          bytes.push(240 | (u >> 18), 128 | ((u >> 12) & 63), 128 | ((u >> 6) & 63), 128 | (u & 63));
        } else {
          bytes.push(224 | (c >> 12), 128 | ((c >> 6) & 63), 128 | (c & 63));
        }
      }
      return new Uint8Array(bytes);
    };
  }
  if (typeof g.TextDecoder === 'undefined') {
    g.TextDecoder = function TextDecoder() {};
    g.TextDecoder.prototype.decode = function (buf) {
      var u8 = buf instanceof Uint8Array ? buf : new Uint8Array(buf);
      var out = '';
      for (var i = 0; i < u8.length; i++) out += String.fromCharCode(u8[i]);
      return out;
    };
  }
  if (typeof g.btoa === 'undefined') {
    g.btoa = function (bin) {
      var chars = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/';
      var out = '';
      for (var i = 0; i < bin.length; i += 3) {
        var a = bin.charCodeAt(i);
        var b = i + 1 < bin.length ? bin.charCodeAt(i + 1) : 0;
        var c = i + 2 < bin.length ? bin.charCodeAt(i + 2) : 0;
        var n = (a << 16) | (b << 8) | c;
        out += chars[(n >> 18) & 63] + chars[(n >> 12) & 63] + (i + 1 < bin.length ? chars[(n >> 6) & 63] : '=') + (i + 2 < bin.length ? chars[n & 63] : '=');
      }
      return out;
    };
  }
})(typeof globalThis !== 'undefined' ? globalThis : this);
`.trim();

esbuild.buildSync({
  entryPoints: [path.join(__dirname, '..', 'src', 'webpush-entry.js')],
  bundle: true,
  format: 'iife',
  globalName: 'SelahWebPush',
  outfile: path.join(__dirname, '..', 'apps-script', 'webpush-crypto.js'),
  target: ['es2019'],
  banner: { js: banner },
  legalComments: 'none'
});

console.log('Wrote apps-script/webpush-crypto.js');
