(function (root) {
  function isIos(userAgent) {
    return /iPhone|iPad|iPod/i.test(userAgent || '');
  }

  function iosInstallHint(env) {
    if (!isIos(env.userAgent)) return '';
    if (env.standalone && env.hasPushManager && env.hasNotification) return '';
    return 'On iPhone, open Selah Bug from the Home Screen icon first, then tap Enable nap reminders. Safari tabs cannot receive lock-screen alerts.';
  }

  function urlBase64ToUint8Array(base64String) {
    var padding = '='.repeat((4 - (base64String.length % 4)) % 4);
    var base64 = (base64String + padding).replace(/-/g, '+').replace(/_/g, '/');
    var raw = (typeof atob === 'function' ? atob(base64) : Buffer.from(base64, 'base64').toString('binary'));
    var output = new Uint8Array(raw.length);
    for (var i = 0; i < raw.length; i++) output[i] = raw.charCodeAt(i);
    return output;
  }

  function napPayload(opts) {
    var name = (opts && opts.name) || 'Selah';
    var leadMin = Number(opts && opts.leadMin) || 15;
    return {
      title: 'Selah Bug',
      body: 'Nap time in ~' + leadMin + ' min — ' + name + ' may be ready for sleep soon',
      url: './',
      tag: 'selah-nap'
    };
  }

  root.SelahPushClient = {
    isIos: isIos,
    iosInstallHint: iosInstallHint,
    urlBase64ToUint8Array: urlBase64ToUint8Array,
    napPayload: napPayload
  };
})(typeof window !== 'undefined' ? window : globalThis);
