/**
 * Pure ES module for FixFlow technical repairability lookup, margin calculation,
 * and defensive DOM text formatting. Designed to run identically in browsers
 * and Node.js ESM test runners with zero external runtime dependencies.
 */

export const SUPPORTED_CURRENCIES = Object.freeze({
  USD: Object.freeze({ symbol: '$', rate: 1 }),
  EUR: Object.freeze({ symbol: '€', rate: 0.92 }),
  GBP: Object.freeze({ symbol: '£', rate: 0.79 }),
  CHF: Object.freeze({ symbol: 'CHF ', rate: 0.88 }),
  SAR: Object.freeze({ symbol: 'SAR ', rate: 3.75 }),
  AED: Object.freeze({ symbol: 'AED ', rate: 3.67 }),
  EGP: Object.freeze({ symbol: 'EGP ', rate: 49.5 }),
});

export const CORE_FAULT_SIGNATURES = Object.freeze([
  Object.freeze({ code: 'PPBUS_G3H', device: 'MacBook Pro Logic Board', subsystem: 'Power Rail', probabilityPct: 78, difficulty: 'HIGH' }),
  Object.freeze({ code: 'CD3215 / CD3217', device: 'MacBook USB-C Controller', subsystem: 'USB-C PD', probabilityPct: 84, difficulty: 'HIGH' }),
  Object.freeze({ code: 'M92T36', device: 'Nintendo Switch / OLED', subsystem: 'USB-C / PD IC', probabilityPct: 82, difficulty: 'HIGH' }),
  Object.freeze({ code: 'PS5-LM-SHUTDOWN', device: 'PlayStation 5 APU', subsystem: 'Thermal Interface', probabilityPct: 89, difficulty: 'MEDIUM' }),
  Object.freeze({ code: 'TRISTAR / HYDRA', device: 'iPhone Charging Path', subsystem: 'U2 / Hydra IC', probabilityPct: 86, difficulty: 'HIGH' }),
]);

export function sanitizeDisplayText(value) {
  if (value === null || value === undefined) return '';
  return String(value)
    .replace(/[\u0000-\u001F\u007F]/g, ' ')
    .replace(/[<>]/g, '')
    .trim();
}

export function computeRepairabilityBand(probabilityPct) {
  const pct = Number(probabilityPct);
  if (!Number.isFinite(pct)) return 'UNKNOWN';
  const clamped = Math.max(0, Math.min(100, Math.round(pct)));
  if (clamped >= 75) return 'FAVORABLE';
  if (clamped >= 45) return 'MODERATE';
  return 'CRITICAL';
}

export function calculateIntegerMarginCents({ revenueCents, partsCostCents, laborCostCents = 0 }) {
  const rev = Math.trunc(Number(revenueCents) || 0);
  const parts = Math.trunc(Number(partsCostCents) || 0);
  const labor = Math.trunc(Number(laborCostCents) || 0);
  if (rev < 0 || parts < 0 || labor < 0) {
    throw new RangeError('Financial inputs must be non-negative integer cents.');
  }
  const grossProfitCents = rev - parts - labor;
  const marginPct = rev === 0 ? 0 : Number(((grossProfitCents / rev) * 100).toFixed(2));
  return Object.freeze({ revenueCents: rev, partsCostCents: parts, laborCostCents: labor, grossProfitCents, marginPct });
}

export function convertUsdAmount(usdAmount, currencyCode) {
  const amount = Number(usdAmount);
  if (!Number.isFinite(amount) || amount < 0) {
    throw new RangeError('USD amount must be a finite non-negative number.');
  }
  const spec = SUPPORTED_CURRENCIES[currencyCode] ?? SUPPORTED_CURRENCIES.USD;
  const converted = Math.round(amount * spec.rate);
  return `${spec.symbol}${converted.toLocaleString('en-US')}`;
}

export function lookupFaultSignature(query) {
  const clean = sanitizeDisplayText(query).toLowerCase();
  if (!clean) return [];
  return CORE_FAULT_SIGNATURES.filter((entry) =>
    entry.code.toLowerCase().includes(clean) ||
    entry.device.toLowerCase().includes(clean) ||
    entry.subsystem.toLowerCase().includes(clean),
  );
}

export function renderTextSafely(element, text) {
  if (!element || typeof element !== 'object') return false;
  element.textContent = sanitizeDisplayText(text);
  return true;
}
