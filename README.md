# FixFlow — Repair Shop Management

FixFlow is an offline-first Android application built with Kotlin, Jetpack Compose (Material 3), and Room SQLite for mobile phone, laptop, electronics, and appliance repair workshops.

## Capabilities

- **Dashboard & Live Metrics**: Monthly billed revenue, collected payments, received today, active workshop queue, ready-for-pickup jobs, overdue alerts, low-stock warnings, and global search.
- **Orders & Kanban Board**: Sequential order IDs (`FF-YYYY-XXXX`), 8 device categories, 7-stage repair lifecycle, list and Kanban board views, 7-point intake inspection, Photo Picker attachments (`PickVisualMedia`), liability risk grading, warranty tracking, and status timeline.
- **Customers**: Directory with search by name or phone, lifetime billing, balance tracking, and full repair history.
- **Inventory & Suppliers**: Unique SKU tracking, cost/selling prices, low-stock thresholds, movement ledger, transactional stock deduction/restoration, negative-stock role guard, and supplier records.
- **Quotations, Invoices, Refunds & PDF**: Quotation-to-invoice conversion (`QT-YYYY-XXXX` → `INV-YYYY-XXXX`), cents-precision (`Long`) tax and discount math, partial/full payments, refund guardrails, native A4 `PdfDocument` export/print/share, and Digital Repair Passports.
- **Reports & Simulator**: Date-range filters (`7 Days`, `30 Days`, `This Month`, `All Time`), turnaround/SLA metrics, gross profit estimates, shop expenses, inventory valuation, category breakdown, 6-month chart, and quote margin simulator.
- **Localization & Currencies**: 25 languages (LTR/RTL mirroring), 10 currencies (`USD`, `CHF`, `EUR`, `GBP`, `CAD`, `AUD`, `SAR`, `AED`, `JPY`, `EGP`), regional tax presets, and light/dark themes.
- **Security, Integrity & Cloud**: 6-role RBAC policy (`RbacPolicy`), credential-redacting `AuditLogger`, SHA-256 tamper-evident hash chain with Merkle root (`AuditHashChain`), ECDSA P-256 passport signing (`PassportSigner`), Hybrid Logical Clock conflict resolution (`HybridLogicalClock`), atomic JSON backup/restore, formula-safe CSV export, optional Google Sign-In (`CredentialManager`) + Firestore sync, and optional Firebase AI Logic photo triage.
- **Accounting, Diagnostics & Right-to-Repair**: Immutable 8-account double-entry ledger (`DoubleEntryLedger`) with balanced trial balance and CSV export, formal 7-stage `OrderStateMachine` with RBAC guards and field-level JSON diff, normalized vector damage-pin map (`DamagePinCodec`), serialized parts lineage with GS1 Digital Link (`PartsPairingCodec`), live `BatteryManager`/NFC/`SensorManager` hardware bench with an 8x10 digitizer touch grid (`HardwareDiagnosticBenchScreen`), and the 3-tab `EngineeringConsoleScreen`.
- **Reference Knowledge Assets**: 864 repairability scores, 13 bilingual fault playbooks, 26 spare-part pricing references, plus an isolated Open Repair Alliance (`CC BY-SA 4.0`) Python KB and summary dataset (`EEE` / `Non-EEE` separated).

## Project Structure

```
app/src/main/java/com/example/
├── MainActivity.kt                  # Edge-to-edge host activity
├── ai/                              # ImageDownsampler & Firebase AI Logic diagnostics
├── cloud/                           # Google Credential Manager auth, HLC clock & Firestore sync
├── data/
│   ├── backup/                      # Validated JSON backup & sanitized CSV export
│   ├── demo/                        # Isolated sample workshop dataset
│   ├── local/                       # FixFlowDatabase (Room v2, 14 entities) & DAO
│   ├── ora/                         # Isolated ORA CC BY-SA 4.0 reader
│   └── repository/                  # Transactional repository, RBAC & ledger sync
├── diagnostics/                     # Live BatteryManager, NFC & SensorManager telemetry
├── domain/                          # FinancialCalculator, DoubleEntryLedger, OrderStateMachine, DamagePinCodec, PartsPairingCodec
├── i18n/                            # 25-language localization engine (LTR/RTL)
├── knowledge/                       # Local repairability, faults & parts pricing loaders
├── passport/                        # Signed Digital Repair Passport (GS1 + ECDSA) & dialog
├── pdf/                             # A4 PDF receipt, quotation & invoice generator
├── security/                        # TenantContext, RbacPolicy, AuditLogger, AuditHashChain & PassportSigner
└── ui/                              # Compose Theme, DamagePinMapCard, EngineeringConsole, DiagnosticBench & screens
```

## Build & Test

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
PYTHONPATH=fixflow-repair-kb python3 -m unittest discover -s fixflow-repair-kb/tests
```

Current automated suite: **79 Android JUnit/Robolectric tests** and **9 Python ORA tests**.

## Licenses

- AndroidX, Jetpack Compose, Navigation, Room, Kotlin, Coroutines, Coil: Apache License 2.0
- Bundled Fonts (`Plus Jakarta Sans`, `Inter`, `JetBrains Mono`, `Cairo`): SIL Open Font License 1.1
- Open Repair Alliance dataset (`app/src/main/assets/ora/`, `fixflow-repair-kb/`): CC BY-SA 4.0
