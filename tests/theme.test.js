const { describe, it } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');
const html = fs.readFileSync(path.join(root, 'index.html'), 'utf8');
const sw = fs.readFileSync(path.join(root, 'sw.js'), 'utf8');

describe('Selah Bug appearance theme', () => {
  it('applies the saved theme before the stylesheet so the page does not flash light', () => {
    const boot = html.indexOf("localStorage.getItem(KEY)");
    const style = html.indexOf('<style>');
    assert.ok(boot > 0 && style > boot);
    assert.match(html, /data-theme/);
    assert.match(html, /selahTheme/);
  });

  it('keeps the current light rose colors and adds a dark background', () => {
    assert.match(html, /--bg: #f8f5f2;/);
    assert.match(html, /--primary: #a86f78;/);
    assert.match(html, /--sleep: #9b646d;/);
    assert.match(html, /linear-gradient\(135deg, #c08b92, #9b646d\)/);
    assert.match(html, /linear-gradient\(160deg, #b47b84, #8d5760\)/);
    assert.match(html, /html\[data-theme="dark"\]/);
    assert.match(html, /--bg: #161214;/);
  });

  it('offers System, Light, and Dark in Settings and stores the choice on the device', () => {
    assert.match(html, /name="themePref" value="system"/);
    assert.match(html, /name="themePref" value="light"/);
    assert.match(html, /name="themePref" value="dark"/);
    assert.match(html, /localStorage\.setItem\(THEME_KEY, choice\)/);
    assert.doesNotMatch(html, /data\.themePref/);
  });

  it('bumps the service worker cache so installed phones pick up the theme', () => {
    assert.match(sw, /selah-bug-v9/);
    assert.doesNotMatch(sw, /selah-bug-v8/);
  });
});
