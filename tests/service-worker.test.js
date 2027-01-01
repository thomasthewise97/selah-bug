const { describe, it } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

function loadWorker() {
  const listeners = {};
  const shown = [];
  const opened = [];
  const self = {
    addEventListener(type, fn) { listeners[type] = fn; },
    skipWaiting() {},
    clients: {
      claim() {},
      matchAll: async () => [],
      openWindow: async (url) => { opened.push(url); return { url }; }
    },
    registration: {
      showNotification: async (title, options) => { shown.push({ title, options }); }
    },
    location: { origin: 'https://thomasthewise97.github.io' }
  };
  const context = {
    self,
    caches: {
      open: async () => ({ addAll: async () => {}, put: async () => {} }),
      keys: async () => [],
      match: async () => null,
      delete: async () => true
    },
    fetch: async () => ({ ok: true, clone() { return this; } }),
    URL,
    console
  };
  vm.createContext(context);
  vm.runInContext(fs.readFileSync(path.join(__dirname, '..', 'sw.js'), 'utf8'), context);
  return { listeners, shown, opened, self };
}

describe('Selah Bug service worker cache', () => {
  it('uses the bumped cache name for the theme update', () => {
    const source = fs.readFileSync(path.join(__dirname, '..', 'sw.js'), 'utf8');
    assert.match(source, /const CACHE_NAME = 'selah-bug-v9'/);
  });
});

describe('Selah Bug service worker push', () => {
  it('shows a Selah Bug notification when a push arrives', async () => {
    const worker = loadWorker();
    assert.equal(typeof worker.listeners.push, 'function');
    let waited;
    worker.listeners.push({
      data: { json: () => ({ title: 'Selah Bug', body: 'Nap time in ~15 min' }) },
      waitUntil(p) { waited = p; }
    });
    await waited;
    assert.equal(worker.shown.length, 1);
    assert.equal(worker.shown[0].title, 'Selah Bug');
    assert.match(worker.shown[0].options.body, /Nap time/);
    assert.equal(worker.shown[0].options.icon, './icons/icon-192.png');
  });

  it('opens Selah Bug when the notification is tapped', async () => {
    const worker = loadWorker();
    assert.equal(typeof worker.listeners.notificationclick, 'function');
    let waited;
    let closed = false;
    worker.listeners.notificationclick({
      notification: { close() { closed = true; }, data: { url: './' } },
      waitUntil(p) { waited = p; }
    });
    await waited;
    assert.equal(closed, true);
    assert.deepEqual(worker.opened, ['./']);
  });
});
