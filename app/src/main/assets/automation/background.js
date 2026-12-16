/* Observe only request metadata; never inspect headers, payloads, or response bodies. */
(function () {
  'use strict';
  let lastSentAt = 0;
  let pending = null;
  function flush() {
    if (!pending) return;
    const event = pending;
    pending = null;
    lastSentAt = Date.now();
    try { browser.runtime.sendNativeMessage('browser', event).catch(() => {}); } catch (_) { /* app may not be listening yet */ }
  }
  browser.webRequest.onBeforeRequest.addListener(details => {
    let origin = 'invalid-origin';
    try { origin = new URL(details.url).origin; } catch (_) { /* discard malformed request URL */ }
    pending = { type: 'network', url: origin, method: details.method, resourceType: details.type, timestamp: Date.now() };
    const wait = Math.max(0, 350 - (Date.now() - lastSentAt));
    setTimeout(flush, wait);
  }, { urls: ['http://*/*', 'https://*/*'] });
})();
