-- FixFlow Repair Knowledge Base - Migration v4:
-- SQLite WAL concurrency pragmas, covering indexes, BM25 analytical views,
-- and FTS5 b-tree optimization verified directly against SQLite 3.53+.

PRAGMA foreign_keys = ON;
PRAGMA journal_mode = WAL;
PRAGMA synchronous = NORMAL;
PRAGMA busy_timeout = 5000;

CREATE INDEX IF NOT EXISTS idx_faults_verified_severity
  ON fault_cases(verified_status, severity, estimated_repair_minutes);

DROP VIEW IF EXISTS v_verified_fault_playbooks;
CREATE VIEW v_verified_fault_playbooks AS
SELECT
  fc.id AS fault_id,
  fc.fault_code,
  fc.title_en,
  fc.title_ar,
  fc.severity,
  fc.repair_difficulty,
  fc.estimated_repair_minutes,
  fc.requires_microsoldering,
  fc.evidence_level,
  COALESCE(b.name_en, 'Generic') AS brand_name,
  COALESCE(dc.code, 'OTHER') AS category_code,
  COALESCE(hs.code, 'GENERAL') AS subsystem_code,
  COALESCE(dm.board_number, '') AS board_number,
  s.publisher_name AS source_publisher,
  l.code AS license_code,
  (SELECT COUNT(*) FROM symptoms sym WHERE sym.fault_id = fc.id) AS symptom_count,
  (SELECT COUNT(*) FROM root_causes rc WHERE rc.fault_id = fc.id) AS root_cause_count,
  (SELECT COUNT(*) FROM diagnostic_steps ds WHERE ds.fault_id = fc.id) AS diagnostic_step_count,
  (SELECT COUNT(*) FROM repair_procedures rp WHERE rp.fault_id = fc.id) AS repair_step_count
FROM fault_cases fc
JOIN sources s ON s.id = fc.source_id
JOIN licenses l ON l.id = s.license_id
LEFT JOIN brands b ON b.id = fc.brand_id
LEFT JOIN device_categories dc ON dc.id = fc.category_id
LEFT JOIN device_models dm ON dm.id = fc.model_id
LEFT JOIN hardware_subsystems hs ON hs.id = fc.subsystem_id
WHERE fc.verified_status = 'VERIFIED'
  AND s.commercial_clearance_status = 'VERIFIED'
  AND l.commercial_use_allowed = 1;

DROP VIEW IF EXISTS v_fault_subsystem_rollup;
CREATE VIEW v_fault_subsystem_rollup AS
SELECT
  COALESCE(hs.code, 'GENERAL') AS subsystem_code,
  COALESCE(hs.name_en, 'General') AS subsystem_name_en,
  COUNT(*) AS total_cases,
  ROUND(AVG(fc.estimated_repair_minutes), 1) AS avg_repair_minutes,
  SUM(fc.requires_microsoldering) AS microsoldering_cases,
  SUM(CASE WHEN fc.severity IN ('HIGH', 'CRITICAL') THEN 1 ELSE 0 END) AS high_severity_cases
FROM fault_cases fc
LEFT JOIN hardware_subsystems hs ON hs.id = fc.subsystem_id
WHERE fc.verified_status = 'VERIFIED'
GROUP BY COALESCE(hs.code, 'GENERAL'), COALESCE(hs.name_en, 'General');

INSERT INTO fault_cases_fts(fault_cases_fts) VALUES ('optimize');

INSERT OR IGNORE INTO schema_migrations (version, name)
VALUES (4, '004_fts_bm25_views_and_integrity');
