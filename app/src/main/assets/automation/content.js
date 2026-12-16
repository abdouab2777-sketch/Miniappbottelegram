/* Content-script bridge. DOM is read locally; the app never gets form values or page credentials. */
(function () {
  'use strict';
  const core = globalThis.YakoobAutomationCore;
  if (!core) return;
  let polling = false;
  const send = payload => {
    try { return browser.runtime.sendNativeMessage('browser', payload).catch(() => null); }
    catch (_) { return Promise.resolve(null); }
  };
  function visible(el) {
    if (!el || !el.isConnected || el.hidden || el.getAttribute('aria-hidden') === 'true') return false;
    const style = getComputedStyle(el);
    return style.display !== 'none' && style.visibility !== 'hidden' && Number(style.opacity) !== 0 && el.getClientRects().length > 0;
  }
  function resolve(selector) {
    if (!selector) return null;
    try {
      if (selector.startsWith('xpath=')) return document.evaluate(selector.slice(6), document, null, XPathResult.FIRST_ORDERED_NODE_TYPE, null).singleNodeValue;
      if (selector.startsWith('//') || selector.startsWith('(//')) return document.evaluate(selector, document, null, XPathResult.FIRST_ORDERED_NODE_TYPE, null).singleNodeValue;
      return document.querySelector(selector);
    } catch (_) { return null; }
  }
  function labelFor(el) {
    if (core.isSensitiveElement(el)) return '[sensitive element]';
    const aria = el.getAttribute('aria-label') || el.getAttribute('title') || '';
    const labelledBy = (el.getAttribute('aria-labelledby') || '').split(/\s+/).map(id => document.getElementById(id)?.innerText || '').join(' ');
    const labels = el.labels ? Array.from(el.labels).map(x => x.innerText).join(' ') : '';
    const text = ['BUTTON', 'A', 'SUMMARY'].includes(el.tagName) ? (el.innerText || el.textContent || '') : '';
    return core.safeLabel(aria || labelledBy || labels || text || el.getAttribute('placeholder') || el.getAttribute('name') || el.getAttribute('type') || el.tagName.toLowerCase());
  }
  function inspect() {
    const nodes = Array.from(document.querySelectorAll('button,a,input,textarea,select,[role="button"],[role="link"],[tabindex]:not([tabindex="-1"])')).slice(0, 450);
    const elements = nodes.map((el, index) => ({
      index, tag: el.tagName.toLowerCase(), role: core.safeLabel(el.getAttribute('role') || ''),
      name: labelFor(el), selector: core.isSensitiveElement(el) ? '' : core.uniqueCssSelector(el), visible: visible(el),
      enabled: !el.disabled && el.getAttribute('aria-disabled') !== 'true',
      type: core.isSensitiveElement(el) ? 'sensitive' : core.safeLabel(el.getAttribute('type') || '')
    }));
    return { title: core.safeLabel(document.title), url: location.origin, readyState: document.readyState,
      elementCount: nodes.length, elements };
  }
  function waitFor(selector, wantVisible, timeoutMs) {
    return new Promise(resolvePromise => {
      const started = Date.now();
      const timer = setInterval(() => {
        const el = resolve(selector);
        if (el && visible(el) === wantVisible) { clearInterval(timer); resolvePromise({ ok: true, message: wantVisible ? 'Element became visible' : 'Element is hidden' }); }
        else if (Date.now() - started >= timeoutMs) { clearInterval(timer); resolvePromise({ ok: false, message: 'Timed out waiting for element state' }); }
      }, 120);
    });
  }
  function setValue(el, value) {
    if (core.isSensitiveElement(el)) return { ok: false, message: 'Sensitive fields are not automated by this engine' };
    el.focus();
    if (el instanceof HTMLSelectElement) {
      el.value = value;
    } else if (el instanceof HTMLInputElement || el instanceof HTMLTextAreaElement) {
      const proto = el instanceof HTMLTextAreaElement ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
      const setter = Object.getOwnPropertyDescriptor(proto, 'value')?.set;
      if (setter) setter.call(el, value); else el.value = value;
    } else if (el.isContentEditable) el.textContent = value;
    else return { ok: false, message: 'Element is not an editable field' };
    el.dispatchEvent(new InputEvent('input', { bubbles: true, inputType: 'insertText', data: value }));
    el.dispatchEvent(new Event('change', { bubbles: true }));
    return { ok: true, message: 'Text entered' };
  }
  async function perform(command) {
    const action = String(command.action || '').toLowerCase();
    if (action === 'inspect') return { ok: true, message: 'DOM snapshot ready', data: inspect() };
    if (action === 'page_text') return { ok: true, message: 'Visible page text read for local condition checks', data: core.safeLabel(document.body?.innerText || '').slice(0, 5000) };
    if (action === 'wait_for' || action === 'wait_for_hidden') return waitFor(command.selector, action === 'wait_for', Number(command.timeoutMs) || 10000);
    const el = resolve(command.selector);
    if (!el) return { ok: false, message: 'No element matched the selector' };
    if (!visible(el) && !['wait_for_hidden', 'focus'].includes(action)) return { ok: false, message: 'Matched element is not visible' };
    if (el.disabled || el.getAttribute('aria-disabled') === 'true') return { ok: false, message: 'Matched element is disabled' };
    try {
      switch (action) {
        case 'click': el.scrollIntoView({ block: 'center', behavior: 'instant' }); el.click(); return { ok: true, message: 'Clicked element' };
        case 'double_click': el.scrollIntoView({ block: 'center' }); el.click(); el.click(); el.dispatchEvent(new MouseEvent('dblclick', { bubbles: true, cancelable: true, view: window })); return { ok: true, message: 'Double-clicked element' };
        case 'type': return setValue(el, String(command.value || ''));
        case 'select': if (!(el instanceof HTMLSelectElement)) return { ok: false, message: 'Target is not a select menu' }; return setValue(el, String(command.value || ''));
        case 'focus': el.focus(); return { ok: true, message: 'Focused element' };
        case 'hover': el.dispatchEvent(new MouseEvent('mouseover', { bubbles: true, view: window })); el.dispatchEvent(new MouseEvent('mouseenter', { bubbles: true, view: window })); return { ok: true, message: 'Hover events dispatched' };
        case 'scroll': el.scrollIntoView({ block: 'center', behavior: 'smooth' }); return { ok: true, message: 'Scrolled to element' };
        case 'assert_text': if (core.isSensitiveElement(el)) return { ok: false, message: 'Sensitive values are not inspected' }; return { ok: String(el.innerText || el.textContent || '').includes(String(command.value || '')), message: 'Text assertion evaluated' };
        default: return { ok: false, message: 'Unsupported automation action' };
      }
    } catch (_) { return { ok: false, message: 'The page rejected the requested interaction' }; }
  }
  async function poll() {
    if (polling) return;
    polling = true;
    try {
      const response = await send({ type: 'poll' });
      if (response?.type === 'execute' && response.command) {
        const command = response.command;
        const result = await perform(command);
        await send({ type: 'result', requestId: command.requestId, ok: !!result.ok, message: core.safeLabel(result.message), data: result.data || null });
      }
    } catch (_) { /* short-lived navigation/extension restarts are recoverable */ }
    finally { polling = false; }
  }
  setInterval(poll, 220);
  window.addEventListener('error', () => { send({ type: 'jsError' }); });
  window.addEventListener('unhandledrejection', () => { send({ type: 'jsError', message: 'Unhandled page promise rejection' }); });
  const observer = new MutationObserver(() => { /* Mutation observation enables event-driven future waits without retaining DOM. */ });
  observer.observe(document.documentElement, { childList: true, subtree: true });
})();
