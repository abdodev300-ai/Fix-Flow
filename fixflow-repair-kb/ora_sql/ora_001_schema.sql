-- Open Repair Alliance (ORA) Isolated Knowledge Base Schema (v1)
-- License: Creative Commons Attribution-ShareAlike 4.0 International (CC BY-SA 4.0)
-- Attribution: Data source: Open Repair Alliance | Dataset: Open Repair Data v0.3 | https://openrepair.org/open-data/downloads/
-- STRICT ISOLATION: Stored in its own SQLite database (open_repair_kb.sqlite), separate from fixflow_kb.sqlite and fixflow_workshop.db.
-- STRICT CATEGORY SEPARATION: EEE and Non-EEE records are separated in storage, indexing, FTS5, and analytics.

PRAGMA foreign_keys = ON;
PRAGMA journal_mode = WAL;
PRAGMA synchronous = NORMAL;

CREATE TABLE IF NOT EXISTS ora_schema_migrations (
  version INTEGER PRIMARY KEY,
  name TEXT NOT NULL UNIQUE,
  applied_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
);

-- Dataset provenance, version, checksums, and CC BY-SA 4.0 attribution metadata
CREATE TABLE IF NOT EXISTS ora_dataset_releases (
  release_id TEXT PRIMARY KEY,
  dataset_name TEXT NOT NULL,
  dataset_version TEXT NOT NULL,
  snapshot_tag TEXT NOT NULL,
  data_updated_label TEXT NOT NULL,
  license_code TEXT NOT NULL CHECK (license_code = 'CC-BY-SA-4.0'),
  license_name TEXT NOT NULL,
  license_url TEXT NOT NULL,
  source_url TEXT NOT NULL,
  attribution_text TEXT NOT NULL,
  archive_filename TEXT NOT NULL,
  archive_size_bytes INTEGER NOT NULL CHECK (archive_size_bytes > 0),
  archive_sha256 TEXT NOT NULL,
  eee_csv_filename TEXT NOT NULL,
  eee_csv_sha256 TEXT NOT NULL,
  non_eee_csv_filename TEXT NOT NULL,
  non_eee_csv_sha256 TEXT NOT NULL,
  categories_csv_filename TEXT NOT NULL,
  categories_csv_sha256 TEXT NOT NULL,
  announced_eee_count INTEGER NOT NULL,
  announced_non_eee_count INTEGER NOT NULL,
  imported_eee_count INTEGER NOT NULL DEFAULT 0,
  imported_non_eee_count INTEGER NOT NULL DEFAULT 0,
  imported_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
);

-- Audit log for every staging/production import batch & rollback event
CREATE TABLE IF NOT EXISTS ora_import_batches (
  batch_id TEXT PRIMARY KEY,
  release_id TEXT NOT NULL REFERENCES ora_dataset_releases(release_id) ON UPDATE CASCADE ON DELETE CASCADE,
  environment TEXT NOT NULL CHECK (environment IN ('STAGING', 'PRODUCTION')),
  status TEXT NOT NULL CHECK (status IN ('RUNNING', 'VERIFIED', 'PROMOTED', 'FAILED', 'ROLLED_BACK')),
  eee_processed INTEGER NOT NULL DEFAULT 0,
  eee_inserted INTEGER NOT NULL DEFAULT 0,
  eee_updated INTEGER NOT NULL DEFAULT 0,
  eee_skipped_duplicate INTEGER NOT NULL DEFAULT 0,
  non_eee_processed INTEGER NOT NULL DEFAULT 0,
  non_eee_inserted INTEGER NOT NULL DEFAULT 0,
  non_eee_updated INTEGER NOT NULL DEFAULT 0,
  non_eee_skipped_duplicate INTEGER NOT NULL DEFAULT 0,
  anomalies_flagged INTEGER NOT NULL DEFAULT 0,
  malformed_rows INTEGER NOT NULL DEFAULT 0,
  elapsed_seconds REAL NOT NULL DEFAULT 0.0,
  peak_memory_mb REAL NOT NULL DEFAULT 0.0,
  notes TEXT NOT NULL DEFAULT '',
  started_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now')),
  finished_at TEXT
);

-- Official ORDS v0.3 EEE categories mapped cleanly to FixFlow domain taxonomy
CREATE TABLE IF NOT EXISTS ora_eee_categories (
  product_category_id INTEGER PRIMARY KEY,
  product_category TEXT NOT NULL UNIQUE,
  fixflow_category_code TEXT NOT NULL,
  name_ar TEXT NOT NULL DEFAULT '',
  record_count INTEGER NOT NULL DEFAULT 0
);

-- Non-EEE categories kept strictly separate from EEE electronics categories
CREATE TABLE IF NOT EXISTS ora_non_eee_categories (
  product_category TEXT PRIMARY KEY,
  product_category_id INTEGER NOT NULL DEFAULT 0,
  name_ar TEXT NOT NULL DEFAULT '',
  record_count INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS ora_eee_repairs (
  id TEXT PRIMARY KEY,
  release_id TEXT NOT NULL REFERENCES ora_dataset_releases(release_id) ON UPDATE CASCADE ON DELETE RESTRICT,
  data_provider TEXT NOT NULL,
  country TEXT NOT NULL,
  partner_product_category TEXT NOT NULL DEFAULT '',
  product_category TEXT NOT NULL,
  product_category_id INTEGER NOT NULL,
  fixflow_category_code TEXT NOT NULL,
  brand TEXT NOT NULL DEFAULT '',
  brand_is_unknown INTEGER NOT NULL DEFAULT 0 CHECK (brand_is_unknown IN (0, 1)),
  year_of_manufacture TEXT NOT NULL DEFAULT '',
  year_of_manufacture_int INTEGER,
  year_anomaly_flag INTEGER NOT NULL DEFAULT 0 CHECK (year_anomaly_flag IN (0, 1)),
  product_age TEXT NOT NULL DEFAULT '',
  product_age_num REAL,
  age_anomaly_flag INTEGER NOT NULL DEFAULT 0 CHECK (age_anomaly_flag IN (0, 1)),
  repair_status TEXT NOT NULL CHECK (repair_status IN ('Fixed', 'Repairable', 'End of life', 'Unknown')),
  repair_barrier_if_end_of_life TEXT NOT NULL DEFAULT '',
  group_identifier TEXT NOT NULL DEFAULT '',
  event_date TEXT NOT NULL,
  event_year INTEGER,
  problem TEXT NOT NULL DEFAULT '',
  problem_is_missing INTEGER NOT NULL DEFAULT 0 CHECK (problem_is_missing IN (0, 1)),
  record_sha256 TEXT NOT NULL,
  imported_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
);

CREATE INDEX IF NOT EXISTS idx_eee_category_status ON ora_eee_repairs(product_category, repair_status);
CREATE INDEX IF NOT EXISTS idx_eee_fixflow_cat ON ora_eee_repairs(fixflow_category_code, repair_status);
CREATE INDEX IF NOT EXISTS idx_eee_brand ON ora_eee_repairs(brand);
CREATE INDEX IF NOT EXISTS idx_eee_country ON ora_eee_repairs(country);
CREATE INDEX IF NOT EXISTS idx_eee_status ON ora_eee_repairs(repair_status);
CREATE INDEX IF NOT EXISTS idx_eee_barrier ON ora_eee_repairs(repair_barrier_if_end_of_life);
CREATE INDEX IF NOT EXISTS idx_eee_event_date ON ora_eee_repairs(event_date);
CREATE INDEX IF NOT EXISTS idx_eee_provider ON ora_eee_repairs(data_provider);

CREATE VIRTUAL TABLE IF NOT EXISTS ora_eee_repairs_fts USING fts5(
  product_category,
  partner_product_category,
  brand,
  country,
  repair_status,
  repair_barrier_if_end_of_life,
  problem,
  content='ora_eee_repairs',
  content_rowid='rowid',
  tokenize='unicode61 remove_diacritics 2'
);

CREATE TRIGGER IF NOT EXISTS trg_eee_ai AFTER INSERT ON ora_eee_repairs BEGIN
  INSERT INTO ora_eee_repairs_fts(
    rowid, product_category, partner_product_category, brand, country,
    repair_status, repair_barrier_if_end_of_life, problem
  ) VALUES (
    new.rowid, new.product_category, new.partner_product_category, new.brand, new.country,
    new.repair_status, new.repair_barrier_if_end_of_life, new.problem
  );
END;

CREATE TRIGGER IF NOT EXISTS trg_eee_ad AFTER DELETE ON ora_eee_repairs BEGIN
  INSERT INTO ora_eee_repairs_fts(
    ora_eee_repairs_fts, rowid, product_category, partner_product_category, brand, country,
    repair_status, repair_barrier_if_end_of_life, problem
  ) VALUES (
    'delete', old.rowid, old.product_category, old.partner_product_category, old.brand, old.country,
    old.repair_status, old.repair_barrier_if_end_of_life, old.problem
  );
END;

CREATE TRIGGER IF NOT EXISTS trg_eee_au AFTER UPDATE ON ora_eee_repairs BEGIN
  INSERT INTO ora_eee_repairs_fts(
    ora_eee_repairs_fts, rowid, product_category, partner_product_category, brand, country,
    repair_status, repair_barrier_if_end_of_life, problem
  ) VALUES (
    'delete', old.rowid, old.product_category, old.partner_product_category, old.brand, old.country,
    old.repair_status, old.repair_barrier_if_end_of_life, old.problem
  );
  INSERT INTO ora_eee_repairs_fts(
    rowid, product_category, partner_product_category, brand, country,
    repair_status, repair_barrier_if_end_of_life, problem
  ) VALUES (
    new.rowid, new.product_category, new.partner_product_category, new.brand, new.country,
    new.repair_status, new.repair_barrier_if_end_of_life, new.problem
  );
END;

CREATE TABLE IF NOT EXISTS ora_non_eee_repairs (
  id TEXT PRIMARY KEY,
  release_id TEXT NOT NULL REFERENCES ora_dataset_releases(release_id) ON UPDATE CASCADE ON DELETE RESTRICT,
  data_provider TEXT NOT NULL,
  country TEXT NOT NULL,
  partner_product_category TEXT NOT NULL DEFAULT '',
  product_category TEXT NOT NULL,
  product_category_id INTEGER NOT NULL DEFAULT 0,
  brand TEXT NOT NULL DEFAULT '',
  brand_is_unknown INTEGER NOT NULL DEFAULT 0 CHECK (brand_is_unknown IN (0, 1)),
  year_of_manufacture TEXT NOT NULL DEFAULT '',
  year_of_manufacture_int INTEGER,
  year_anomaly_flag INTEGER NOT NULL DEFAULT 0 CHECK (year_anomaly_flag IN (0, 1)),
  product_age TEXT NOT NULL DEFAULT '',
  product_age_num REAL,
  age_anomaly_flag INTEGER NOT NULL DEFAULT 0 CHECK (age_anomaly_flag IN (0, 1)),
  repair_status TEXT NOT NULL CHECK (repair_status IN ('Fixed', 'Repairable', 'End of life', 'Unknown')),
  repair_barrier_if_end_of_life TEXT NOT NULL DEFAULT '',
  group_identifier TEXT NOT NULL DEFAULT '',
  event_date TEXT NOT NULL,
  event_year INTEGER,
  problem TEXT NOT NULL DEFAULT '',
  problem_is_missing INTEGER NOT NULL DEFAULT 0 CHECK (problem_is_missing IN (0, 1)),
  record_sha256 TEXT NOT NULL,
  imported_at TEXT NOT NULL DEFAULT (strftime('%Y-%m-%dT%H:%M:%SZ', 'now'))
);

CREATE INDEX IF NOT EXISTS idx_noneee_category_status ON ora_non_eee_repairs(product_category, repair_status);
CREATE INDEX IF NOT EXISTS idx_noneee_brand ON ora_non_eee_repairs(brand);
CREATE INDEX IF NOT EXISTS idx_noneee_country ON ora_non_eee_repairs(country);
CREATE INDEX IF NOT EXISTS idx_noneee_status ON ora_non_eee_repairs(repair_status);
CREATE INDEX IF NOT EXISTS idx_noneee_event_date ON ora_non_eee_repairs(event_date);

CREATE VIRTUAL TABLE IF NOT EXISTS ora_non_eee_repairs_fts USING fts5(
  product_category,
  partner_product_category,
  brand,
  country,
  repair_status,
  problem,
  content='ora_non_eee_repairs',
  content_rowid='rowid',
  tokenize='unicode61 remove_diacritics 2'
);

CREATE TRIGGER IF NOT EXISTS trg_noneee_ai AFTER INSERT ON ora_non_eee_repairs BEGIN
  INSERT INTO ora_non_eee_repairs_fts(
    rowid, product_category, partner_product_category, brand, country, repair_status, problem
  ) VALUES (
    new.rowid, new.product_category, new.partner_product_category, new.brand, new.country, new.repair_status, new.problem
  );
END;

CREATE TRIGGER IF NOT EXISTS trg_noneee_ad AFTER DELETE ON ora_non_eee_repairs BEGIN
  INSERT INTO ora_non_eee_repairs_fts(
    ora_non_eee_repairs_fts, rowid, product_category, partner_product_category, brand, country, repair_status, problem
  ) VALUES (
    'delete', old.rowid, old.product_category, old.partner_product_category, old.brand, old.country, old.repair_status, old.problem
  );
END;

CREATE TRIGGER IF NOT EXISTS trg_noneee_au AFTER UPDATE ON ora_non_eee_repairs BEGIN
  INSERT INTO ora_non_eee_repairs_fts(
    ora_non_eee_repairs_fts, rowid, product_category, partner_product_category, brand, country, repair_status, problem
  ) VALUES (
    'delete', old.rowid, old.product_category, old.partner_product_category, old.brand, old.country, old.repair_status, old.problem
  );
  INSERT INTO ora_non_eee_repairs_fts(
    rowid, product_category, partner_product_category, brand, country, repair_status, problem
  ) VALUES (
    new.rowid, new.product_category, new.partner_product_category, new.brand, new.country, new.repair_status, new.problem
  );
END;

CREATE TABLE IF NOT EXISTS ora_aggregated_stats (
  scope TEXT NOT NULL CHECK (scope IN ('EEE', 'NON_EEE')),
  dimension TEXT NOT NULL,
  dim_key TEXT NOT NULL,
  sub_key TEXT NOT NULL DEFAULT '',
  total_count INTEGER NOT NULL,
  fixed_count INTEGER NOT NULL DEFAULT 0,
  repairable_count INTEGER NOT NULL DEFAULT 0,
  end_of_life_count INTEGER NOT NULL DEFAULT 0,
  unknown_count INTEGER NOT NULL DEFAULT 0,
  with_problem_count INTEGER NOT NULL DEFAULT 0,
  with_brand_count INTEGER NOT NULL DEFAULT 0,
  with_age_count INTEGER NOT NULL DEFAULT 0,
  anomaly_count INTEGER NOT NULL DEFAULT 0,
  fixed_rate_pct REAL NOT NULL DEFAULT 0.0,
  recoverable_rate_pct REAL NOT NULL DEFAULT 0.0,
  PRIMARY KEY (scope, dimension, dim_key, sub_key)
);

CREATE INDEX IF NOT EXISTS idx_agg_scope_dim ON ora_aggregated_stats(scope, dimension, total_count DESC);

INSERT OR IGNORE INTO ora_schema_migrations (version, name) VALUES (1, 'ora_001_schema');
