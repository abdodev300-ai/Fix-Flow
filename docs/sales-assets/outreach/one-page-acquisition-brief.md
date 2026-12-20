# FixFlow — One-Page Acquisition Brief

## Executive Summary
**FixFlow** is an offline-first Android repair-shop operations application built with Kotlin and Jetpack Compose, covering customer intake, Kanban dispatch, minor-unit accounting, inventory control, liability records, and optional cloud sync.

## Verified Implemented Features vs. Planned Scope
| Verified Implemented Features (Production-Ready) | Planned / Unverified Scope (Future Roadmap) |
|---|---|
| • Offline-first SQLite persistence (Room v2, 14 entities)<br>• 25 languages (LTR + RTL mirroring)<br>• 10 international currencies & regional tax presets<br>• Interactive Kanban board & repair order workflow<br>• Inventory SKU tracking & stock movement ledger<br>• Cents-precision invoicing, refunds & expense ledger<br>• Built-in FixFlow Atlas (live web search, photo scan, repairability % & full control)<br>• 4 bundled knowledge DBs (864 devices, 28 fault codes, 13 playbooks, 26 parts)<br>• 6-role RBAC security matrix & audit log redaction<br>• Native A4 PDF document generator & Repair Passports | • Multi-tenant cloud SaaS billing portal (Stripe/PayPal)<br>• Real-time multi-branch socket sync conflict resolution<br>• Native thermal BLE printer (ESC/POS) direct dispatch<br>• Automated customer SMS/WhatsApp webhook gateway |

## Platform & Technical Architecture
- **Tech Stack:** Kotlin, Jetpack Compose, Material 3, Coroutines, Room, Navigation Compose, Firebase BOM.
- **Data Integrity:** Double-entry minor-unit integer arithmetic (`Long` cents) eliminating floating-point rounding errors.
- **Testing:** 79 automated Android JUnit / Robolectric tests and 9 Python ORA tests (100% passing).

## Source Code Ownership Transfer Opportunity
- **Asset Transfer:** 100% intellectual property and source code ownership transfer.
- **Target Buyer:** Field service software companies, hardware repair franchises, or technology acquirers seeking an advanced ready-to-deploy mobile operations core.

## Commercial Status & Valuation
- **Current Traction:** Pre-revenue / zero active recurring customers (clean IP transfer with zero legacy debt).
- **Asking Price:** **$7,000 USD** (Negotiable upon technical due diligence).
