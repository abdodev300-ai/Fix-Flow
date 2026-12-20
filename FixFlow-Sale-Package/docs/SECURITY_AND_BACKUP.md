# FixFlow Security, Backup & Room Schema Architecture

## 1. On-Device Backup & Recovery
- `BackupManager` exports and restores workshop JSON atomically with structural, foreign-key, path-traversal, duplicate-number, enum, currency, and language validation.
- CSV exports neutralize spreadsheet formula-injection prefixes (`=`, `+`, `-`, `@`, `\t`, `\r`).

## 2. Room Database & Non-Destructive Migrations
- **Location:** `app/src/main/java/com/example/data/local/FixFlowDatabase.kt`
- **Database:** `fixflow_workshop.db`, Room `2.7.0`, `version = 2`, **14 entities**, `exportSchema = true`.
- **Schema Snapshots:** `app/schemas/com.example.data.local.FixFlowDatabase/1.json` and `2.json`.
- **Migration Policy:** `fallbackToDestructiveMigration()` is never used. Migrations and backup restores run inside `db.withTransaction { ... }`.

## 3. App Check & Secrets Hygiene
- **Firebase App Check (`AppCheckHelper.kt`):**
  - Debug builds install `DebugAppCheckProviderFactory` (optional debug token stored in private `SharedPreferences`).
  - Release builds read `recaptcha_site_key` from string resources for `RecaptchaAppCheckProviderFactory` with no hardcoded keys.
- Production keystores, `.env`, and `google-services.json` are excluded from buyer-facing handover archives.

## 4. Access Control & Audit Logging (`com.example.security`)
1. **`TenantContext.kt`**:
   - Defines `StaffRole` (`OWNER`, `MANAGER`, `TECHNICIAN`, `CASHIER`, `INVENTORY_CLERK`, `VIEWER`), `WorkshopPlan`, and `TenantSession` (defaults to local offline `OWNER`).
   - Enforces `validateTenantBoundary()` and `validateBranchBoundary()`.
2. **`RbacPolicy.kt`**:
   - Defines 24 granular `FixFlowPermission` capabilities covering orders, customers, inventory/negative-stock overrides, payments/refunds, financial margins, backups, settings, staff roles, audit logs, AI diagnostics, and cloud sync.
   - Default-deny policy per role via `hasPermission(...)` and `requirePermission(...)`.
3. **`AuditLogger.kt`**:
   - Append-only `AuditSink` abstraction (`InMemoryAuditSink` ring buffer and `FileAuditSink` JSON-lines sink).
   - Strips sensitive keys (`password`, `token`, `secret`, `api_key`, `apikey`) and redacts credential patterns (`AIza...`, `Bearer ...`) before persisting entries.

## 5. Offline-First Sign-In & Sync
- Workshop flows run immediately offline without requiring login.
- Optional cloud synchronization uses Google Sign-In via Jetpack `CredentialManager` and Firebase Firestore.
