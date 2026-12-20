-- FixFlow Repair Knowledge Base - Migration v3:
-- 1. Distinguishes confirmed facts vs diagnostic hypotheses/probabilities
-- 2. Adds fault revision tracking & correction history
-- 3. Adds missing UPDATE security/scope/license triggers
-- 4. Expands fault_cases_fts to index brand/model/board numbers & diagnostic test points

PRAGMA foreign_keys = ON;

ALTER TABLE fault_cases
  ADD COLUMN revision_number INTEGER NOT NULL DEFAULT 1 CHECK (revision_number >= 1);

ALTER TABLE fault_cases
  ADD COLUMN revision_notes TEXT NOT NULL DEFAULT '';

ALTER TABLE fault_cases
  ADD COLUMN evidence_level TEXT NOT NULL DEFAULT 'CONFIRMED_CASE'
  CHECK (evidence_level IN ('CONFIRMED_OEM_BULLETIN', 'CONFIRMED_CASE', 'DIAGNOSTIC_GUIDANCE'));

ALTER TABLE root_causes
  ADD COLUMN certainty_level TEXT NOT NULL DEFAULT 'DIAGNOSTIC_HYPOTHESIS'
  CHECK (certainty_level IN ('CONFIRMED_OEM_SPEC', 'LAB_VERIFIED_CAUSE', 'HIGH_PROBABILITY_HYPOTHESIS', 'DIAGNOSTIC_HYPOTHESIS'));

ALTER TABLE root_causes
  ADD COLUMN confidence_percent INTEGER
  CHECK (confidence_percent IS NULL OR (confidence_percent BETWEEN 1 AND 100));

ALTER TABLE root_causes
  ADD COLUMN is_confirmed_by_measurement INTEGER NOT NULL DEFAULT 0
  CHECK (is_confirmed_by_measurement IN (0, 1));

ALTER TABLE diagnostic_steps
  ADD COLUMN evidence_classification TEXT NOT NULL DEFAULT 'MEASUREMENT_CHECK'
  CHECK (evidence_classification IN ('OEM_TEST_SPEC', 'MEASUREMENT_CHECK', 'HYPOTHESIS_TEST'));

CREATE TABLE IF NOT EXISTS fault_revision_history (
  id TEXT PRIMARY KEY,
  fault_id TEXT NOT NULL REFERENCES fault_cases(id) ON UPDATE CASCADE ON DELETE CASCADE,
  revision_number INTEGER NOT NULL CHECK (revision_number >= 1),
  previous_source_id TEXT REFERENCES sources(id) ON UPDATE CASCADE ON DELETE SET NULL,
  new_source_id TEXT NOT NULL REFERENCES sources(id) ON UPDATE CASCADE ON DELETE RESTRICT,
  change_type TEXT NOT NULL CHECK (change_type IN ('CREATED', 'CORRECTED', 'SOURCE_UPDATED', 'DEPRECATED')),
  change_summary TEXT NOT NULL DEFAULT '',
  previous_snapshot_json TEXT NOT NULL DEFAULT '',
  changed_by TEXT NOT NULL DEFAULT 'kb_engine',
  changed_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
);

CREATE INDEX IF NOT EXISTS idx_fault_revisions_fault ON fault_revision_history(fault_id, revision_number);
CREATE INDEX IF NOT EXISTS idx_faults_evidence ON fault_cases(evidence_level);
CREATE INDEX IF NOT EXISTS idx_root_causes_certainty ON root_causes(certainty_level, is_confirmed_by_measurement);
CREATE INDEX IF NOT EXISTS idx_docs_sha256 ON technical_documents(file_sha256);
CREATE INDEX IF NOT EXISTS idx_audit_source_time ON source_audit_logs(source_id, logged_at);

CREATE TRIGGER IF NOT EXISTS trg_fault_cases_verified_source_update
BEFORE UPDATE ON fault_cases
FOR EACH ROW
WHEN NEW.verified_status = 'VERIFIED'
  AND COALESCE((
    SELECT CASE WHEN s.commercial_clearance_status = 'VERIFIED' AND l.commercial_use_allowed = 1 THEN 1 ELSE 0 END
    FROM sources s
    JOIN licenses l ON l.id = s.license_id
    WHERE s.id = NEW.source_id
  ), 0) != 1
BEGIN
  SELECT RAISE(ABORT, 'POLICY_ERROR: Updated fault case source must have VERIFIED commercial clearance.');
END;

CREATE TRIGGER IF NOT EXISTS trg_models_verified_source_update
BEFORE UPDATE ON device_models
FOR EACH ROW
WHEN COALESCE((
  SELECT CASE WHEN s.commercial_clearance_status = 'VERIFIED' AND l.commercial_use_allowed = 1 THEN 1 ELSE 0 END
  FROM sources s
  JOIN licenses l ON l.id = s.license_id
  WHERE s.id = NEW.source_id
), 0) != 1
BEGIN
  SELECT RAISE(ABORT, 'POLICY_ERROR: Updated device model source must have VERIFIED commercial clearance.');
END;

CREATE TRIGGER IF NOT EXISTS trg_technical_documents_verified_source_update
BEFORE UPDATE ON technical_documents
FOR EACH ROW
WHEN COALESCE((
  SELECT CASE WHEN s.commercial_clearance_status = 'VERIFIED' AND l.commercial_use_allowed = 1 THEN 1 ELSE 0 END
  FROM sources s
  JOIN licenses l ON l.id = s.license_id
  WHERE s.id = NEW.source_id
), 0) != 1
BEGIN
  SELECT RAISE(ABORT, 'POLICY_ERROR: Updated technical document source must have VERIFIED commercial clearance.');
END;

CREATE TRIGGER IF NOT EXISTS trg_scope_guard_brands_update
BEFORE UPDATE ON brands
FOR EACH ROW
WHEN LOWER(NEW.name_en || ' ' || NEW.name_ar || ' ' || NEW.slug) LIKE '%arduino%'
  OR LOWER(NEW.name_en || ' ' || NEW.name_ar || ' ' || NEW.slug) LIKE '%espressif%'
  OR LOWER(NEW.name_en || ' ' || NEW.name_ar || ' ' || NEW.slug) LIKE '%raspberry pi%'
BEGIN
  SELECT RAISE(ABORT, 'SCOPE_ERROR: Hobbyist development board brands are excluded from FixFlow Repair KB.');
END;

CREATE TRIGGER IF NOT EXISTS trg_scope_guard_models_update
BEFORE UPDATE ON device_models
FOR EACH ROW
WHEN LOWER(NEW.model_name || ' ' || NEW.model_code || ' ' || NEW.board_number || ' ' || NEW.notes_en || ' ' || NEW.notes_ar) LIKE '%arduino%'
  OR LOWER(NEW.model_name || ' ' || NEW.model_code || ' ' || NEW.board_number || ' ' || NEW.notes_en || ' ' || NEW.notes_ar) LIKE '%esp32%'
  OR LOWER(NEW.model_name || ' ' || NEW.model_code || ' ' || NEW.board_number || ' ' || NEW.notes_en || ' ' || NEW.notes_ar) LIKE '%esp8266%'
  OR LOWER(NEW.model_name || ' ' || NEW.model_code || ' ' || NEW.board_number || ' ' || NEW.notes_en || ' ' || NEW.notes_ar) LIKE '%raspberry pi%'
BEGIN
  SELECT RAISE(ABORT, 'SCOPE_ERROR: Arduino/ESP32/Raspberry Pi models are excluded from FixFlow Repair KB.');
END;

CREATE TRIGGER IF NOT EXISTS trg_scope_guard_faults_update
BEFORE UPDATE ON fault_cases
FOR EACH ROW
WHEN LOWER(NEW.title_en || ' ' || NEW.title_ar || ' ' || NEW.summary_en || ' ' || NEW.summary_ar) LIKE '%arduino%'
  OR LOWER(NEW.title_en || ' ' || NEW.title_ar || ' ' || NEW.summary_en || ' ' || NEW.summary_ar) LIKE '%esp32%'
  OR LOWER(NEW.title_en || ' ' || NEW.title_ar || ' ' || NEW.summary_en || ' ' || NEW.summary_ar) LIKE '%esp8266%'
  OR LOWER(NEW.title_en || ' ' || NEW.title_ar || ' ' || NEW.summary_en || ' ' || NEW.summary_ar) LIKE '%raspberry pi%'
  OR LOWER(NEW.title_en || ' ' || NEW.title_ar || ' ' || NEW.summary_en || ' ' || NEW.summary_ar) LIKE '%breadboard%'
BEGIN
  SELECT RAISE(ABORT, 'SCOPE_ERROR: Hobbyist DIY / general electronics tutorial content is excluded.');
END;

DROP TRIGGER IF EXISTS trg_faults_fts_insert;
DROP TRIGGER IF EXISTS trg_faults_fts_update;
DROP TRIGGER IF EXISTS trg_faults_fts_delete;
DROP TRIGGER IF EXISTS trg_symptoms_fts_sync_insert;
DROP TRIGGER IF EXISTS trg_symptoms_fts_sync_delete;
DROP TRIGGER IF EXISTS trg_causes_fts_sync_insert;
DROP TRIGGER IF EXISTS trg_causes_fts_sync_delete;
DROP TRIGGER IF EXISTS trg_repairs_fts_sync_insert;
DROP TRIGGER IF EXISTS trg_repairs_fts_sync_delete;
DROP TABLE IF EXISTS fault_cases_fts;

CREATE VIRTUAL TABLE fault_cases_fts USING fts5(
  fault_id UNINDEXED,
  fault_code,
  title_en,
  title_ar,
  summary_en,
  summary_ar,
  brand_model_text,
  symptoms_text,
  causes_text,
  diagnostics_text,
  repairs_text,
  tokenize = 'unicode61 remove_diacritics 2'
);

CREATE TRIGGER trg_faults_fts_insert AFTER INSERT ON fault_cases
BEGIN
  INSERT INTO fault_cases_fts (
    fault_id, fault_code, title_en, title_ar, summary_en, summary_ar,
    brand_model_text, symptoms_text, causes_text, diagnostics_text, repairs_text
  ) VALUES (
    NEW.id,
    NEW.fault_code,
    NEW.title_en,
    NEW.title_ar,
    NEW.summary_en,
    NEW.summary_ar,
    COALESCE((SELECT name_en || ' ' || name_ar FROM brands WHERE id = NEW.brand_id), '') || ' ' ||
      COALESCE((SELECT model_name || ' ' || model_code || ' ' || board_number || ' ' || soc_or_chipset || ' ' || pmic_or_charging_ic FROM device_models WHERE id = NEW.model_id), ''),
    '', '', '', ''
  );
END;

CREATE TRIGGER trg_faults_fts_update AFTER UPDATE ON fault_cases
BEGIN
  DELETE FROM fault_cases_fts WHERE fault_id = OLD.id;
  INSERT INTO fault_cases_fts (
    fault_id, fault_code, title_en, title_ar, summary_en, summary_ar,
    brand_model_text, symptoms_text, causes_text, diagnostics_text, repairs_text
  ) VALUES (
    NEW.id,
    NEW.fault_code,
    NEW.title_en,
    NEW.title_ar,
    NEW.summary_en,
    NEW.summary_ar,
    COALESCE((SELECT name_en || ' ' || name_ar FROM brands WHERE id = NEW.brand_id), '') || ' ' ||
      COALESCE((SELECT model_name || ' ' || model_code || ' ' || board_number || ' ' || soc_or_chipset || ' ' || pmic_or_charging_ic FROM device_models WHERE id = NEW.model_id), ''),
    COALESCE((SELECT group_concat(symptom_en || ' ' || symptom_ar || ' ' || measurable_indicator, ' | ') FROM symptoms WHERE fault_id = NEW.id), ''),
    COALESCE((SELECT group_concat(cause_en || ' ' || cause_ar || ' ' || component_designator || ' ' || rail_or_line_name, ' | ') FROM root_causes WHERE fault_id = NEW.id), ''),
    COALESCE((SELECT group_concat(title_en || ' ' || title_ar || ' ' || test_point || ' ' || instruction_en || ' ' || instruction_ar, ' | ') FROM diagnostic_steps WHERE fault_id = NEW.id), ''),
    COALESCE((SELECT group_concat(action_en || ' ' || action_ar || ' ' || replacement_part_spec, ' | ') FROM repair_procedures WHERE fault_id = NEW.id), '')
  );
END;

CREATE TRIGGER trg_faults_fts_delete AFTER DELETE ON fault_cases
BEGIN
  DELETE FROM fault_cases_fts WHERE fault_id = OLD.id;
END;

CREATE TRIGGER trg_symptoms_fts_sync_insert AFTER INSERT ON symptoms
BEGIN
  UPDATE fault_cases SET updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now') WHERE id = NEW.fault_id;
END;
CREATE TRIGGER trg_symptoms_fts_sync_update AFTER UPDATE ON symptoms
BEGIN
  UPDATE fault_cases SET updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now') WHERE id = NEW.fault_id;
END;
CREATE TRIGGER trg_symptoms_fts_sync_delete AFTER DELETE ON symptoms
BEGIN
  UPDATE fault_cases SET updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now') WHERE id = OLD.fault_id;
END;

CREATE TRIGGER trg_causes_fts_sync_insert AFTER INSERT ON root_causes
BEGIN
  UPDATE fault_cases SET updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now') WHERE id = NEW.fault_id;
END;
CREATE TRIGGER trg_causes_fts_sync_update AFTER UPDATE ON root_causes
BEGIN
  UPDATE fault_cases SET updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now') WHERE id = NEW.fault_id;
END;
CREATE TRIGGER trg_causes_fts_sync_delete AFTER DELETE ON root_causes
BEGIN
  UPDATE fault_cases SET updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now') WHERE id = OLD.fault_id;
END;

CREATE TRIGGER trg_diagnostics_fts_sync_insert AFTER INSERT ON diagnostic_steps
BEGIN
  UPDATE fault_cases SET updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now') WHERE id = NEW.fault_id;
END;
CREATE TRIGGER trg_diagnostics_fts_sync_update AFTER UPDATE ON diagnostic_steps
BEGIN
  UPDATE fault_cases SET updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now') WHERE id = NEW.fault_id;
END;
CREATE TRIGGER trg_diagnostics_fts_sync_delete AFTER DELETE ON diagnostic_steps
BEGIN
  UPDATE fault_cases SET updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now') WHERE id = OLD.fault_id;
END;

CREATE TRIGGER trg_repairs_fts_sync_insert AFTER INSERT ON repair_procedures
BEGIN
  UPDATE fault_cases SET updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now') WHERE id = NEW.fault_id;
END;
CREATE TRIGGER trg_repairs_fts_sync_update AFTER UPDATE ON repair_procedures
BEGIN
  UPDATE fault_cases SET updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now') WHERE id = NEW.fault_id;
END;
CREATE TRIGGER trg_repairs_fts_sync_delete AFTER DELETE ON repair_procedures
BEGIN
  UPDATE fault_cases SET updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now') WHERE id = OLD.fault_id;
END;

INSERT INTO fault_cases_fts (
  fault_id, fault_code, title_en, title_ar, summary_en, summary_ar,
  brand_model_text, symptoms_text, causes_text, diagnostics_text, repairs_text
)
SELECT
  fc.id,
  fc.fault_code,
  fc.title_en,
  fc.title_ar,
  fc.summary_en,
  fc.summary_ar,
  COALESCE((SELECT name_en || ' ' || name_ar FROM brands WHERE id = fc.brand_id), '') || ' ' ||
    COALESCE((SELECT model_name || ' ' || model_code || ' ' || board_number || ' ' || soc_or_chipset || ' ' || pmic_or_charging_ic FROM device_models WHERE id = fc.model_id), ''),
  COALESCE((SELECT group_concat(symptom_en || ' ' || symptom_ar || ' ' || measurable_indicator, ' | ') FROM symptoms WHERE fault_id = fc.id), ''),
  COALESCE((SELECT group_concat(cause_en || ' ' || cause_ar || ' ' || component_designator || ' ' || rail_or_line_name, ' | ') FROM root_causes WHERE fault_id = fc.id), ''),
  COALESCE((SELECT group_concat(title_en || ' ' || title_ar || ' ' || test_point || ' ' || instruction_en || ' ' || instruction_ar, ' | ') FROM diagnostic_steps WHERE fault_id = fc.id), ''),
  COALESCE((SELECT group_concat(action_en || ' ' || action_ar || ' ' || replacement_part_spec, ' | ') FROM repair_procedures WHERE fault_id = fc.id), '')
FROM fault_cases fc;

INSERT OR IGNORE INTO schema_migrations (version, name) VALUES (3, '003_provenance_certainty_and_fts_upgrade');
