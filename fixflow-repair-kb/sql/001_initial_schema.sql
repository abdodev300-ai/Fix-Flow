-- FixFlow Repair Knowledge Base - Initial SQLite Schema (v1)
-- Scope: Commercial & consumer finished electronics repair ONLY.
-- Explicitly excludes hobbyist dev-boards/DIY kits (Arduino, ESP32, Raspberry Pi, etc.).
-- Strictly enforces source provenance & commercial-use licensing.

PRAGMA foreign_keys = ON;
PRAGMA journal_mode = WAL;
PRAGMA synchronous = NORMAL;

CREATE TABLE IF NOT EXISTS schema_migrations (
  version INTEGER PRIMARY KEY,
  name TEXT NOT NULL UNIQUE,
  applied_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
);

CREATE TABLE IF NOT EXISTS licenses (
  id TEXT PRIMARY KEY,
  code TEXT NOT NULL UNIQUE,
  name_en TEXT NOT NULL,
  name_ar TEXT NOT NULL,
  commercial_use_allowed INTEGER NOT NULL CHECK (commercial_use_allowed IN (0, 1)),
  attribution_required INTEGER NOT NULL CHECK (attribution_required IN (0, 1)),
  share_alike INTEGER NOT NULL CHECK (share_alike IN (0, 1)),
  redistribution_allowed INTEGER NOT NULL CHECK (redistribution_allowed IN (0, 1)),
  summary_url TEXT NOT NULL DEFAULT '',
  notes TEXT NOT NULL DEFAULT '',
  created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
);

CREATE TABLE IF NOT EXISTS sources (
  id TEXT PRIMARY KEY,
  title_en TEXT NOT NULL,
  title_ar TEXT NOT NULL,
  source_type TEXT NOT NULL CHECK (
    source_type IN (
      'OEM_SERVICE_MANUAL',
      'SCHEMATIC_BOARDVIEW',
      'TECHNICAL_BULLETIN',
      'LAB_VERIFIED_CASE',
      'OPEN_REPAIR_DOC',
      'FIELD_ENGINEERING_REPORT'
    )
  ),
  publisher_name TEXT NOT NULL,
  source_url TEXT NOT NULL CHECK (
    source_url LIKE 'https://%' OR
    source_url LIKE 'http://%' OR
    source_url LIKE 'internal://%' OR
    source_url LIKE 'manual://%'
  ),
  publication_date TEXT NOT NULL DEFAULT '',
  retrieved_at TEXT NOT NULL,
  author_or_maintainer TEXT NOT NULL DEFAULT '',
  license_id TEXT NOT NULL REFERENCES licenses(id) ON UPDATE CASCADE ON DELETE RESTRICT,
  license_evidence_note TEXT NOT NULL DEFAULT '',
  commercial_clearance_status TEXT NOT NULL CHECK (
    commercial_clearance_status IN ('VERIFIED', 'PENDING_REVIEW', 'RESTRICTED')
  ),
  attribution_text TEXT NOT NULL DEFAULT '',
  checksum_sha256 TEXT NOT NULL DEFAULT '',
  created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
);

CREATE INDEX IF NOT EXISTS idx_sources_license ON sources(license_id);
CREATE INDEX IF NOT EXISTS idx_sources_clearance ON sources(commercial_clearance_status);

CREATE TRIGGER IF NOT EXISTS trg_sources_require_commercial_license_insert
BEFORE INSERT ON sources
FOR EACH ROW
WHEN NEW.commercial_clearance_status = 'VERIFIED'
  AND COALESCE((SELECT commercial_use_allowed FROM licenses WHERE id = NEW.license_id), 0) != 1
BEGIN
  SELECT RAISE(ABORT, 'POLICY_ERROR: Verified sources must use a commercial-allowed license.');
END;

CREATE TRIGGER IF NOT EXISTS trg_sources_require_commercial_license_update
BEFORE UPDATE ON sources
FOR EACH ROW
WHEN NEW.commercial_clearance_status = 'VERIFIED'
  AND COALESCE((SELECT commercial_use_allowed FROM licenses WHERE id = NEW.license_id), 0) != 1
BEGIN
  SELECT RAISE(ABORT, 'POLICY_ERROR: Verified sources must use a commercial-allowed license.');
END;

CREATE TABLE IF NOT EXISTS device_categories (
  id TEXT PRIMARY KEY,
  code TEXT NOT NULL UNIQUE,
  name_en TEXT NOT NULL,
  name_ar TEXT NOT NULL,
  description_en TEXT NOT NULL DEFAULT '',
  description_ar TEXT NOT NULL DEFAULT '',
  sort_order INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS hardware_subsystems (
  id TEXT PRIMARY KEY,
  code TEXT NOT NULL UNIQUE,
  name_en TEXT NOT NULL,
  name_ar TEXT NOT NULL,
  description_en TEXT NOT NULL DEFAULT '',
  description_ar TEXT NOT NULL DEFAULT '',
  sort_order INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS brands (
  id TEXT PRIMARY KEY,
  slug TEXT NOT NULL UNIQUE,
  name_en TEXT NOT NULL,
  name_ar TEXT NOT NULL,
  official_support_url TEXT NOT NULL DEFAULT '',
  country_code TEXT NOT NULL DEFAULT '',
  created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now')),
  updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
);

CREATE INDEX IF NOT EXISTS idx_brands_name_en ON brands(name_en);
CREATE INDEX IF NOT EXISTS idx_brands_name_ar ON brands(name_ar);

CREATE TABLE IF NOT EXISTS device_models (
  id TEXT PRIMARY KEY,
  brand_id TEXT NOT NULL REFERENCES brands(id) ON UPDATE CASCADE ON DELETE RESTRICT,
  category_id TEXT NOT NULL REFERENCES device_categories(id) ON UPDATE CASCADE ON DELETE RESTRICT,
  model_name TEXT NOT NULL,
  model_code TEXT NOT NULL DEFAULT '',
  board_number TEXT NOT NULL DEFAULT '',
  soc_or_chipset TEXT NOT NULL DEFAULT '',
  pmic_or_charging_ic TEXT NOT NULL DEFAULT '',
  release_year INTEGER,
  notes_en TEXT NOT NULL DEFAULT '',
  notes_ar TEXT NOT NULL DEFAULT '',
  source_id TEXT NOT NULL REFERENCES sources(id) ON UPDATE CASCADE ON DELETE RESTRICT,
  created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now')),
  updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now')),
  UNIQUE(brand_id, model_name, model_code, board_number)
);

CREATE INDEX IF NOT EXISTS idx_models_brand_cat ON device_models(brand_id, category_id);
CREATE INDEX IF NOT EXISTS idx_models_code ON device_models(model_code);
CREATE INDEX IF NOT EXISTS idx_models_board ON device_models(board_number);

CREATE TABLE IF NOT EXISTS fault_cases (
  id TEXT PRIMARY KEY,
  fault_code TEXT NOT NULL UNIQUE,
  category_id TEXT NOT NULL REFERENCES device_categories(id) ON UPDATE CASCADE ON DELETE RESTRICT,
  brand_id TEXT REFERENCES brands(id) ON UPDATE CASCADE ON DELETE RESTRICT,
  model_id TEXT REFERENCES device_models(id) ON UPDATE CASCADE ON DELETE RESTRICT,
  subsystem_id TEXT REFERENCES hardware_subsystems(id) ON UPDATE CASCADE ON DELETE SET NULL,
  title_en TEXT NOT NULL,
  title_ar TEXT NOT NULL,
  summary_en TEXT NOT NULL,
  summary_ar TEXT NOT NULL,
  severity TEXT NOT NULL CHECK (severity IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
  repair_difficulty TEXT NOT NULL CHECK (
    repair_difficulty IN (
      'LEVEL_1_MODULAR',
      'LEVEL_2_BOARD_BASIC',
      'LEVEL_3_MICROSOLDERING',
      'LEVEL_4_REBALL_BGA'
    )
  ),
  estimated_repair_minutes INTEGER NOT NULL DEFAULT 0 CHECK (estimated_repair_minutes >= 0),
  requires_microsoldering INTEGER NOT NULL DEFAULT 0 CHECK (requires_microsoldering IN (0, 1)),
  requires_programmer INTEGER NOT NULL DEFAULT 0 CHECK (requires_programmer IN (0, 1)),
  safety_warnings_en TEXT NOT NULL DEFAULT '',
  safety_warnings_ar TEXT NOT NULL DEFAULT '',
  source_id TEXT NOT NULL REFERENCES sources(id) ON UPDATE CASCADE ON DELETE RESTRICT,
  verified_status TEXT NOT NULL DEFAULT 'VERIFIED' CHECK (
    verified_status IN ('DRAFT', 'VERIFIED', 'DEPRECATED')
  ),
  created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now')),
  updated_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
);

CREATE INDEX IF NOT EXISTS idx_faults_cat ON fault_cases(category_id);
CREATE INDEX IF NOT EXISTS idx_faults_brand_model ON fault_cases(brand_id, model_id);
CREATE INDEX IF NOT EXISTS idx_faults_subsystem ON fault_cases(subsystem_id);
CREATE INDEX IF NOT EXISTS idx_faults_status ON fault_cases(verified_status);

CREATE TRIGGER IF NOT EXISTS trg_fault_cases_verified_source
BEFORE INSERT ON fault_cases
FOR EACH ROW
WHEN NEW.verified_status = 'VERIFIED'
  AND COALESCE((
    SELECT CASE WHEN s.commercial_clearance_status = 'VERIFIED' AND l.commercial_use_allowed = 1 THEN 1 ELSE 0 END
    FROM sources s
    JOIN licenses l ON l.id = s.license_id
    WHERE s.id = NEW.source_id
  ), 0) != 1
BEGIN
  SELECT RAISE(ABORT, 'POLICY_ERROR: Fault case source must have VERIFIED commercial clearance.');
END;

CREATE TABLE IF NOT EXISTS symptoms (
  id TEXT PRIMARY KEY,
  fault_id TEXT NOT NULL REFERENCES fault_cases(id) ON UPDATE CASCADE ON DELETE CASCADE,
  symptom_en TEXT NOT NULL,
  symptom_ar TEXT NOT NULL,
  symptom_type TEXT NOT NULL CHECK (
    symptom_type IN (
      'POWER',
      'CHARGING',
      'DISPLAY',
      'THERMAL',
      'AUDIO',
      'CONNECTIVITY',
      'BOOT_POST',
      'MECHANICAL_ELECTRICAL'
    )
  ),
  measurable_indicator TEXT NOT NULL DEFAULT '',
  source_id TEXT NOT NULL REFERENCES sources(id) ON UPDATE CASCADE ON DELETE RESTRICT,
  sort_order INTEGER NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_symptoms_fault ON symptoms(fault_id);

CREATE TABLE IF NOT EXISTS root_causes (
  id TEXT PRIMARY KEY,
  fault_id TEXT NOT NULL REFERENCES fault_cases(id) ON UPDATE CASCADE ON DELETE CASCADE,
  cause_en TEXT NOT NULL,
  cause_ar TEXT NOT NULL,
  component_designator TEXT NOT NULL DEFAULT '',
  rail_or_line_name TEXT NOT NULL DEFAULT '',
  failure_mechanism TEXT NOT NULL DEFAULT '',
  probability_rank INTEGER NOT NULL DEFAULT 1 CHECK (probability_rank >= 1),
  source_id TEXT NOT NULL REFERENCES sources(id) ON UPDATE CASCADE ON DELETE RESTRICT
);

CREATE INDEX IF NOT EXISTS idx_root_causes_fault ON root_causes(fault_id);
CREATE INDEX IF NOT EXISTS idx_root_causes_rail ON root_causes(rail_or_line_name);

CREATE TABLE IF NOT EXISTS diagnostic_steps (
  id TEXT PRIMARY KEY,
  fault_id TEXT NOT NULL REFERENCES fault_cases(id) ON UPDATE CASCADE ON DELETE CASCADE,
  step_order INTEGER NOT NULL CHECK (step_order >= 1),
  title_en TEXT NOT NULL,
  title_ar TEXT NOT NULL,
  instruction_en TEXT NOT NULL,
  instruction_ar TEXT NOT NULL,
  test_point TEXT NOT NULL DEFAULT '',
  expected_reading TEXT NOT NULL DEFAULT '',
  faulty_reading TEXT NOT NULL DEFAULT '',
  required_tool TEXT NOT NULL DEFAULT 'MULTIMETER' CHECK (
    required_tool IN (
      'MULTIMETER',
      'DC_POWER_SUPPLY',
      'THERMAL_CAMERA',
      'OSCILLOSCOPE',
      'USB_C_METER',
      'PROGRAMMER',
      'VISUAL_MICROSCOPE',
      'ESR_METER',
      'SOFTWARE_DIAGNOSTIC'
    )
  ),
  source_id TEXT NOT NULL REFERENCES sources(id) ON UPDATE CASCADE ON DELETE RESTRICT,
  UNIQUE(fault_id, step_order)
);

CREATE INDEX IF NOT EXISTS idx_diagnostics_fault ON diagnostic_steps(fault_id);

CREATE TABLE IF NOT EXISTS repair_procedures (
  id TEXT PRIMARY KEY,
  fault_id TEXT NOT NULL REFERENCES fault_cases(id) ON UPDATE CASCADE ON DELETE CASCADE,
  step_order INTEGER NOT NULL CHECK (step_order >= 1),
  action_en TEXT NOT NULL,
  action_ar TEXT NOT NULL,
  replacement_part_spec TEXT NOT NULL DEFAULT '',
  torque_or_temp_spec TEXT NOT NULL DEFAULT '',
  post_repair_verification_en TEXT NOT NULL DEFAULT '',
  post_repair_verification_ar TEXT NOT NULL DEFAULT '',
  source_id TEXT NOT NULL REFERENCES sources(id) ON UPDATE CASCADE ON DELETE RESTRICT,
  UNIQUE(fault_id, step_order)
);

CREATE INDEX IF NOT EXISTS idx_repairs_fault ON repair_procedures(fault_id);

CREATE TABLE IF NOT EXISTS technical_documents (
  id TEXT PRIMARY KEY,
  doc_type TEXT NOT NULL CHECK (
    doc_type IN (
      'SERVICE_MANUAL',
      'SCHEMATIC',
      'BOARDVIEW',
      'IC_DATASHEET',
      'REPAIR_BULLETIN'
    )
  ),
  title_en TEXT NOT NULL,
  title_ar TEXT NOT NULL,
  category_id TEXT NOT NULL REFERENCES device_categories(id) ON UPDATE CASCADE ON DELETE RESTRICT,
  brand_id TEXT REFERENCES brands(id) ON UPDATE CASCADE ON DELETE RESTRICT,
  model_id TEXT REFERENCES device_models(id) ON UPDATE CASCADE ON DELETE SET NULL,
  file_format TEXT NOT NULL CHECK (file_format IN ('PDF', 'BRD', 'BV', 'CAD', 'JSON')),
  file_path_or_ref TEXT NOT NULL,
  file_sha256 TEXT NOT NULL DEFAULT '',
  language_code TEXT NOT NULL DEFAULT 'en' CHECK (language_code IN ('en', 'ar', 'bilingual')),
  page_count INTEGER NOT NULL DEFAULT 0 CHECK (page_count >= 0),
  revision TEXT NOT NULL DEFAULT '',
  published_date TEXT NOT NULL DEFAULT '',
  source_id TEXT NOT NULL REFERENCES sources(id) ON UPDATE CASCADE ON DELETE RESTRICT,
  created_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
);

CREATE INDEX IF NOT EXISTS idx_docs_brand_model ON technical_documents(brand_id, model_id);
CREATE INDEX IF NOT EXISTS idx_docs_type ON technical_documents(doc_type);

CREATE TRIGGER IF NOT EXISTS trg_technical_documents_verified_source
BEFORE INSERT ON technical_documents
FOR EACH ROW
WHEN COALESCE((
  SELECT CASE WHEN s.commercial_clearance_status = 'VERIFIED' AND l.commercial_use_allowed = 1 THEN 1 ELSE 0 END
  FROM sources s
  JOIN licenses l ON l.id = s.license_id
  WHERE s.id = NEW.source_id
), 0) != 1
BEGIN
  SELECT RAISE(ABORT, 'POLICY_ERROR: Technical documents require a VERIFIED commercial-allowed source.');
END;

CREATE TABLE IF NOT EXISTS source_audit_logs (
  id TEXT PRIMARY KEY,
  source_id TEXT REFERENCES sources(id) ON UPDATE CASCADE ON DELETE SET NULL,
  action TEXT NOT NULL,
  actor TEXT NOT NULL DEFAULT 'kb_engine',
  details TEXT NOT NULL DEFAULT '',
  logged_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
);

CREATE TRIGGER IF NOT EXISTS trg_scope_guard_brands_insert
BEFORE INSERT ON brands
FOR EACH ROW
WHEN LOWER(NEW.name_en || ' ' || NEW.name_ar || ' ' || NEW.slug) LIKE '%arduino%'
  OR LOWER(NEW.name_en || ' ' || NEW.name_ar || ' ' || NEW.slug) LIKE '%espressif%'
  OR LOWER(NEW.name_en || ' ' || NEW.name_ar || ' ' || NEW.slug) LIKE '%raspberry pi%'
BEGIN
  SELECT RAISE(ABORT, 'SCOPE_ERROR: Hobbyist development board brands are excluded from FixFlow Repair KB.');
END;

CREATE TRIGGER IF NOT EXISTS trg_scope_guard_models_insert
BEFORE INSERT ON device_models
FOR EACH ROW
WHEN LOWER(NEW.model_name || ' ' || NEW.model_code || ' ' || NEW.board_number || ' ' || NEW.notes_en || ' ' || NEW.notes_ar) LIKE '%arduino%'
  OR LOWER(NEW.model_name || ' ' || NEW.model_code || ' ' || NEW.board_number || ' ' || NEW.notes_en || ' ' || NEW.notes_ar) LIKE '%esp32%'
  OR LOWER(NEW.model_name || ' ' || NEW.model_code || ' ' || NEW.board_number || ' ' || NEW.notes_en || ' ' || NEW.notes_ar) LIKE '%esp8266%'
  OR LOWER(NEW.model_name || ' ' || NEW.model_code || ' ' || NEW.board_number || ' ' || NEW.notes_en || ' ' || NEW.notes_ar) LIKE '%raspberry pi%'
BEGIN
  SELECT RAISE(ABORT, 'SCOPE_ERROR: Arduino/ESP32/Raspberry Pi models are excluded from FixFlow Repair KB.');
END;

CREATE TRIGGER IF NOT EXISTS trg_scope_guard_faults_insert
BEFORE INSERT ON fault_cases
FOR EACH ROW
WHEN LOWER(NEW.title_en || ' ' || NEW.title_ar || ' ' || NEW.summary_en || ' ' || NEW.summary_ar) LIKE '%arduino%'
  OR LOWER(NEW.title_en || ' ' || NEW.title_ar || ' ' || NEW.summary_en || ' ' || NEW.summary_ar) LIKE '%esp32%'
  OR LOWER(NEW.title_en || ' ' || NEW.title_ar || ' ' || NEW.summary_en || ' ' || NEW.summary_ar) LIKE '%esp8266%'
  OR LOWER(NEW.title_en || ' ' || NEW.title_ar || ' ' || NEW.summary_en || ' ' || NEW.summary_ar) LIKE '%raspberry pi%'
  OR LOWER(NEW.title_en || ' ' || NEW.title_ar || ' ' || NEW.summary_en || ' ' || NEW.summary_ar) LIKE '%breadboard%'
BEGIN
  SELECT RAISE(ABORT, 'SCOPE_ERROR: Hobbyist DIY / general electronics tutorial content is excluded.');
END;

CREATE TRIGGER IF NOT EXISTS trg_scope_guard_docs_insert
BEFORE INSERT ON technical_documents
FOR EACH ROW
WHEN LOWER(NEW.title_en || ' ' || NEW.title_ar || ' ' || NEW.file_path_or_ref) LIKE '%arduino%'
  OR LOWER(NEW.title_en || ' ' || NEW.title_ar || ' ' || NEW.file_path_or_ref) LIKE '%esp32%'
  OR LOWER(NEW.title_en || ' ' || NEW.title_ar || ' ' || NEW.file_path_or_ref) LIKE '%esp8266%'
  OR LOWER(NEW.title_en || ' ' || NEW.title_ar || ' ' || NEW.file_path_or_ref) LIKE '%raspberry pi%'
BEGIN
  SELECT RAISE(ABORT, 'SCOPE_ERROR: Hobbyist dev-board documentation is excluded.');
END;

CREATE VIRTUAL TABLE IF NOT EXISTS fault_cases_fts USING fts5(
  fault_id UNINDEXED,
  fault_code,
  title_en,
  title_ar,
  summary_en,
  summary_ar,
  symptoms_text,
  causes_text,
  repairs_text,
  tokenize = 'unicode61 remove_diacritics 2'
);

CREATE VIRTUAL TABLE IF NOT EXISTS device_models_fts USING fts5(
  model_id UNINDEXED,
  model_name,
  model_code,
  board_number,
  soc_or_chipset,
  pmic_or_charging_ic,
  notes_en,
  notes_ar,
  tokenize = 'unicode61 remove_diacritics 2'
);

CREATE VIRTUAL TABLE IF NOT EXISTS technical_documents_fts USING fts5(
  doc_id UNINDEXED,
  doc_type,
  title_en,
  title_ar,
  revision,
  tokenize = 'unicode61 remove_diacritics 2'
);

CREATE TRIGGER IF NOT EXISTS trg_faults_fts_insert AFTER INSERT ON fault_cases
BEGIN
  INSERT INTO fault_cases_fts (
    fault_id, fault_code, title_en, title_ar, summary_en, summary_ar,
    symptoms_text, causes_text, repairs_text
  ) VALUES (
    NEW.id, NEW.fault_code, NEW.title_en, NEW.title_ar, NEW.summary_en, NEW.summary_ar,
    '', '', ''
  );
END;

CREATE TRIGGER IF NOT EXISTS trg_faults_fts_update AFTER UPDATE ON fault_cases
BEGIN
  DELETE FROM fault_cases_fts WHERE fault_id = OLD.id;
  INSERT INTO fault_cases_fts (
    fault_id, fault_code, title_en, title_ar, summary_en, summary_ar,
    symptoms_text, causes_text, repairs_text
  ) VALUES (
    NEW.id,
    NEW.fault_code,
    NEW.title_en,
    NEW.title_ar,
    NEW.summary_en,
    NEW.summary_ar,
    COALESCE((SELECT group_concat(symptom_en || ' ' || symptom_ar, ' | ') FROM symptoms WHERE fault_id = NEW.id), ''),
    COALESCE((SELECT group_concat(cause_en || ' ' || cause_ar || ' ' || component_designator || ' ' || rail_or_line_name, ' | ') FROM root_causes WHERE fault_id = NEW.id), ''),
    COALESCE((SELECT group_concat(action_en || ' ' || action_ar || ' ' || replacement_part_spec, ' | ') FROM repair_procedures WHERE fault_id = NEW.id), '')
  );
END;

CREATE TRIGGER IF NOT EXISTS trg_faults_fts_delete AFTER DELETE ON fault_cases
BEGIN
  DELETE FROM fault_cases_fts WHERE fault_id = OLD.id;
END;

CREATE TRIGGER IF NOT EXISTS trg_models_fts_insert AFTER INSERT ON device_models
BEGIN
  INSERT INTO device_models_fts (
    model_id, model_name, model_code, board_number, soc_or_chipset, pmic_or_charging_ic, notes_en, notes_ar
  ) VALUES (
    NEW.id, NEW.model_name, NEW.model_code, NEW.board_number, NEW.soc_or_chipset, NEW.pmic_or_charging_ic, NEW.notes_en, NEW.notes_ar
  );
END;

CREATE TRIGGER IF NOT EXISTS trg_models_fts_update AFTER UPDATE ON device_models
BEGIN
  DELETE FROM device_models_fts WHERE model_id = OLD.id;
  INSERT INTO device_models_fts (
    model_id, model_name, model_code, board_number, soc_or_chipset, pmic_or_charging_ic, notes_en, notes_ar
  ) VALUES (
    NEW.id, NEW.model_name, NEW.model_code, NEW.board_number, NEW.soc_or_chipset, NEW.pmic_or_charging_ic, NEW.notes_en, NEW.notes_ar
  );
END;

CREATE TRIGGER IF NOT EXISTS trg_models_fts_delete AFTER DELETE ON device_models
BEGIN
  DELETE FROM device_models_fts WHERE model_id = OLD.id;
END;

CREATE TRIGGER IF NOT EXISTS trg_docs_fts_insert AFTER INSERT ON technical_documents
BEGIN
  INSERT INTO technical_documents_fts (doc_id, doc_type, title_en, title_ar, revision)
  VALUES (NEW.id, NEW.doc_type, NEW.title_en, NEW.title_ar, NEW.revision);
END;

CREATE TRIGGER IF NOT EXISTS trg_docs_fts_update AFTER UPDATE ON technical_documents
BEGIN
  DELETE FROM technical_documents_fts WHERE doc_id = OLD.id;
  INSERT INTO technical_documents_fts (doc_id, doc_type, title_en, title_ar, revision)
  VALUES (NEW.id, NEW.doc_type, NEW.title_en, NEW.title_ar, NEW.revision);
END;

CREATE TRIGGER IF NOT EXISTS trg_docs_fts_delete AFTER DELETE ON technical_documents
BEGIN
  DELETE FROM technical_documents_fts WHERE doc_id = OLD.id;
END;

CREATE TRIGGER IF NOT EXISTS trg_models_verified_source
BEFORE INSERT ON device_models
FOR EACH ROW
WHEN COALESCE((
  SELECT CASE WHEN s.commercial_clearance_status = 'VERIFIED' AND l.commercial_use_allowed = 1 THEN 1 ELSE 0 END
  FROM sources s
  JOIN licenses l ON l.id = s.license_id
  WHERE s.id = NEW.source_id
), 0) != 1
BEGIN
  SELECT RAISE(ABORT, 'POLICY_ERROR: Device model source must have VERIFIED commercial clearance.');
END;

CREATE TRIGGER IF NOT EXISTS trg_symptoms_fts_sync_insert AFTER INSERT ON symptoms
BEGIN
  UPDATE fault_cases SET updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now') WHERE id = NEW.fault_id;
END;

CREATE TRIGGER IF NOT EXISTS trg_symptoms_fts_sync_delete AFTER DELETE ON symptoms
BEGIN
  UPDATE fault_cases SET updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now') WHERE id = OLD.fault_id;
END;

CREATE TRIGGER IF NOT EXISTS trg_causes_fts_sync_insert AFTER INSERT ON root_causes
BEGIN
  UPDATE fault_cases SET updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now') WHERE id = NEW.fault_id;
END;

CREATE TRIGGER IF NOT EXISTS trg_causes_fts_sync_delete AFTER DELETE ON root_causes
BEGIN
  UPDATE fault_cases SET updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now') WHERE id = OLD.fault_id;
END;

CREATE TRIGGER IF NOT EXISTS trg_repairs_fts_sync_insert AFTER INSERT ON repair_procedures
BEGIN
  UPDATE fault_cases SET updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now') WHERE id = NEW.fault_id;
END;

CREATE TRIGGER IF NOT EXISTS trg_repairs_fts_sync_delete AFTER DELETE ON repair_procedures
BEGIN
  UPDATE fault_cases SET updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now') WHERE id = OLD.fault_id;
END;

INSERT OR IGNORE INTO schema_migrations (version, name) VALUES (1, '001_initial_schema');
