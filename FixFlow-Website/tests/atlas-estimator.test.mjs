import test from 'node:test';
import assert from 'node:assert/strict';
import {
  SUPPORTED_CURRENCIES,
  calculateIntegerMarginCents,
  computeRepairabilityBand,
  convertUsdAmount,
  lookupFaultSignature,
  renderTextSafely,
  sanitizeDisplayText,
} from '../assets/atlas-estimator.mjs';

test('integer cents margin arithmetic avoids floating-point drift across 250 seeded cases', () => {
  let seed = 133742;
  const nextInt = (max) => {
    seed = (seed * 1664525 + 1013904223) >>> 0;
    return seed % max;
  };
  for (let i = 0; i < 250; i++) {
    const rev = nextInt(5_000_000);
    const parts = nextInt(2_500_000);
    const labor = nextInt(500_000);
    const res = calculateIntegerMarginCents({ revenueCents: rev, partsCostCents: parts, laborCostCents: labor });
    assert.equal(res.grossProfitCents, rev - parts - labor);
    assert.equal(Number.isInteger(res.grossProfitCents), true);
  }
  const zeroRev = calculateIntegerMarginCents({ revenueCents: 0, partsCostCents: 500, laborCostCents: 200 });
  assert.equal(zeroRev.grossProfitCents, -700);
  assert.equal(zeroRev.marginPct, 0);
  assert.throws(() => calculateIntegerMarginCents({ revenueCents: -1, partsCostCents: 0 }), RangeError);
  assert.throws(() => calculateIntegerMarginCents({ revenueCents: 100, partsCostCents: -5 }), RangeError);
  assert.throws(() => calculateIntegerMarginCents({ revenueCents: 100, partsCostCents: 0, laborCostCents: -1 }), RangeError);
});

test('repairability bands classify boundary, clamped, and invalid inputs deterministically', () => {
  assert.equal(computeRepairabilityBand(150), 'FAVORABLE');
  assert.equal(computeRepairabilityBand(89), 'FAVORABLE');
  assert.equal(computeRepairabilityBand(75), 'FAVORABLE');
  assert.equal(computeRepairabilityBand(74.4), 'MODERATE');
  assert.equal(computeRepairabilityBand(45), 'MODERATE');
  assert.equal(computeRepairabilityBand(44), 'CRITICAL');
  assert.equal(computeRepairabilityBand(-25), 'CRITICAL');
  assert.equal(computeRepairabilityBand('not-a-number'), 'UNKNOWN');
  assert.equal(computeRepairabilityBand(Number.POSITIVE_INFINITY), 'UNKNOWN');
  assert.equal(computeRepairabilityBand(Number.NaN), 'UNKNOWN');
});

test('fault signature lookup handles case insensitivity, blank inputs, and injection payloads', () => {
  const hits = lookupFaultSignature('ppbus');
  assert.equal(hits.length, 1);
  assert.equal(hits[0].code, 'PPBUS_G3H');
  assert.equal(hits[0].probabilityPct, 78);
  assert.deepEqual(lookupFaultSignature(''), []);
  assert.deepEqual(lookupFaultSignature('   \t\n   '), []);
  assert.deepEqual(lookupFaultSignature('<script>alert(1)</script>'), []);
});

test('sanitizeDisplayText and renderTextSafely defend against control chars, null bytes, and HTML injection', () => {
  const fakeElement = { textContent: '' };
  const ok = renderTextSafely(fakeElement, '  <b>PS5-LM\u0007\u0000</b>  ');
  assert.equal(ok, true);
  assert.equal(fakeElement.textContent, 'bPS5-LM  /b');
  assert.equal(renderTextSafely(null, 'test'), false);
  assert.equal(sanitizeDisplayText(null), '');
  assert.equal(sanitizeDisplayText(undefined), '');
  assert.equal(sanitizeDisplayText('<img src=x onerror=alert(1)>').includes('<'), false);
  assert.equal(sanitizeDisplayText('<img src=x onerror=alert(1)>').includes('>'), false);
});

test('currency conversion handles all supported currencies and rejects invalid amounts', () => {
  assert.equal(convertUsdAmount(100, 'USD'), '$100');
  assert.equal(convertUsdAmount(100, 'CHF'), 'CHF 88');
  assert.equal(convertUsdAmount(1000, 'UNKNOWN_CODE'), '$1,000');
  for (const code of Object.keys(SUPPORTED_CURRENCIES)) {
    const out = convertUsdAmount(250, code);
    assert.equal(typeof out, 'string');
    assert.equal(out.length > 0, true);
  }
  assert.throws(() => convertUsdAmount(-5, 'EUR'), RangeError);
  assert.throws(() => convertUsdAmount(Number.NaN, 'USD'), RangeError);
  assert.throws(() => convertUsdAmount(Number.POSITIVE_INFINITY, 'USD'), RangeError);
});
