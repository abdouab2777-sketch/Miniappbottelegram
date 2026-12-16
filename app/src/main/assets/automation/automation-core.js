/* Small, dependency-free helpers shared by the extension and Node tests. */
(function (root) {
  'use strict';
  const SENSITIVE = /password|passwd|secret|token|auth|credential|credit.?card|cvv|otp|one.?time.?code/i;
  function cssEscape(value) {
    return String(value).replace(/[^a-zA-Z0-9_-]/g, ch => `\\${ch.codePointAt(0).toString(16)} `);
  }
  function isSensitiveElement(el) {
    if (!el || !el.getAttribute) return false;
    const type = (el.getAttribute('type') || '').toLowerCase();
    const autocomplete = (el.getAttribute('autocomplete') || '').toLowerCase();
    const hints = ['name', 'id', 'placeholder', 'aria-label', 'title', 'autocomplete'].map(k => el.getAttribute(k) || '').join(' ');
    const labelText = el.labels ? Array.from(el.labels).map(label => label.textContent || '').join(' ') : '';
    return type === 'password' || SENSITIVE.test(`${autocomplete} ${hints} ${labelText}`);
  }
  function safeLabel(value) {
    return String(value || '')
      .replace(/[\u0000-\u001f\u007f]/g, ' ')
      .replace(/\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\.[A-Z]{2,}\b/gi, '[redacted email]')
      .replace(/\bBearer\s+[A-Z0-9._~+/-]+=*/gi, 'Bearer [redacted]')
      .replace(/\beyJ[A-Za-z0-9_-]{10,}\.[A-Za-z0-9_-]{10,}(?:\.[A-Za-z0-9_-]+)?\b/g, '[redacted token]')
      .replace(/\b(?:\+?\d[\d .()-]{7,}\d)\b/g, '[redacted number]')
      .replace(/\s+/g, ' ').trim().slice(0, 180);
  }
  function safeNetworkUrl(raw) {
    try {
      const url = new URL(raw);
      return `${url.protocol}//${url.host}${url.pathname.split('/').map(part => (/^[a-f\d-]{24,}$/i.test(part) ? '[redacted]' : part)).join('/')}`.slice(0, 240);
    } catch (_) { return 'invalid-url'; }
  }
  function uniqueCssSelector(el) {
    if (!el || el.nodeType !== 1) return '';
    if (el.id && document.querySelectorAll(`#${cssEscape(el.id)}`).length === 1) return `#${cssEscape(el.id)}`;
    const parts = [];
    let node = el;
    while (node && node.nodeType === 1 && node !== document.documentElement) {
      let part = node.localName;
      const testId = node.getAttribute('data-testid');
      if (testId) part += `[data-testid="${testId.replace(/["\\]/g, '\\$&')}"]`;
      else if (node.getAttribute('name')) part += `[name="${node.getAttribute('name').replace(/["\\]/g, '\\$&')}"]`;
      else if (node.id) { part = `#${cssEscape(node.id)}`; parts.unshift(part); break; }
      else {
        const siblings = node.parentElement ? Array.from(node.parentElement.children).filter(s => s.localName === node.localName) : [];
        if (siblings.length > 1) part += `:nth-of-type(${siblings.indexOf(node) + 1})`;
      }
      parts.unshift(part);
      const selector = parts.join(' > ');
      try { if (document.querySelectorAll(selector).length === 1) return selector; } catch (_) { /* continue building */ }
      node = node.parentElement;
    }
    return parts.join(' > ');
  }
  const api = { isSensitiveElement, safeLabel, safeNetworkUrl, uniqueCssSelector, cssEscape };
  if (typeof module !== 'undefined' && module.exports) module.exports = api;
  root.YakoobAutomationCore = api;
})(typeof globalThis === 'undefined' ? this : globalThis);
