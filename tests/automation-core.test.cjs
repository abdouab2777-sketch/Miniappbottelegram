const test = require('node:test');
const assert = require('node:assert/strict');
const core = require('../app/src/main/assets/automation/automation-core.js');

test('marks password, token-like and payment fields as sensitive', () => {
  const attr = (values) => ({ getAttribute: key => values[key] || '' });
  assert.equal(core.isSensitiveElement(attr({ type: 'password' })), true);
  assert.equal(core.isSensitiveElement(attr({ autocomplete: 'one-time-code' })), true);
  assert.equal(core.isSensitiveElement(attr({ name: 'credit_card_number' })), true);
  assert.equal(core.isSensitiveElement(attr({ name: 'query', type: 'search' })), false);
});

test('redacts common personal data patterns from labels', () => {
  const value = core.safeLabel('user@example.test +1 (415) 555-0182 paid');
  assert.match(value, /redacted email/);
  assert.match(value, /redacted number/);
  assert.doesNotMatch(value, /user@example|555-0182/);
});

test('keeps network diagnostics at URL metadata level and drops query/hash', () => {
  assert.equal(core.safeNetworkUrl('https://example.test/orders/550e8400-e29b-41d4-a716-446655440000?token=secret#account'), 'https://example.test/orders/[redacted]');
});

test('CSS selector escaping protects unusual identifiers', () => {
  assert.equal(core.cssEscape('id with spaces'), 'id\\20 with\\20 spaces');
});

test('selector generator prefers a unique stable id', () => {
  const element = { nodeType: 1, id: 'main-form' };
  global.document = { querySelectorAll: selector => selector === '#main-form' ? [element] : [] };
  assert.equal(core.uniqueCssSelector(element), '#main-form');
  delete global.document;
});
