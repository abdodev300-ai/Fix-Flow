# FixFlow — Due-Diligence Document Checklist for Potential Buyers

To facilitate a smooth and secure technical due-diligence process, FixFlow provides the following verified audit documents and artifacts:

## 1. Codebase & Intellectual Property
- [x] Complete Android source tree (`app/src/main/java/` and `app/build.gradle.kts`)
- [x] Software Bill of Materials (SBOM) and third-party license inventory (SIL OFL 1.1 fonts, ORA CC BY-SA 4.0 dataset)
- [x] Room database schema export files (`app/schemas/`)

## 2. Quality Assurance & Test Reports
- [x] Android unit and Robolectric test suite execution report (79/79 passing)
- [x] Isolated Python ORA knowledge base test execution report (9/9 passing)
- [x] Static code analysis and architecture verification report

## 3. Security & Governance Review
- [x] RBAC policy implementation audit (`RbacPolicy.kt`)
- [x] Audit logger credential redaction audit (`AuditLogger.kt`)
- [x] Backup encryption and CSV formula-injection neutralization review (`BackupManager.kt`)

## 4. Knowledge Base & Datasets
- [x] Repairability index dataset (`fixflow_repairability_db.json`, 864 devices)
- [x] Fault taxonomy playbooks (`fixflow_faults_taxonomy_db.json`, 13 playbooks)
- [x] Spare part pricing and FX rate table (`fixflow_parts_pricing_db.json`, 26 entries)
- [x] ORA verified dataset summary (`ora_v03_verified_summary.json`)

## 5. Commercial & Legal Transfer
- [x] Intellectual property ownership declaration (100% original custom work)
- [x] Pre-revenue / zero-customer status attestation
- [x] Asset transfer and escrow agreement template
