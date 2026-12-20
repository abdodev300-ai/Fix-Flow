"""SQLite storage, versioned migration runner, and FTS5 bilingual search engine."""

from __future__ import annotations

import re
import sqlite3
from pathlib import Path
from typing import Any


DEFAULT_SQL_DIR = Path(__file__).resolve().parent.parent / "sql"
_ARABIC_CHAR_RE = re.compile(r"[\u0600-\u06FF]")
_ARABIC_DIACRITICS_RE = re.compile(r"[\u064B-\u065F\u0670]")


def _expand_arabic_token(tok: str) -> list[str]:
  """Produce normalized Arabic prefix variants (e.g., الـ prefix & Alef forms) for FTS5."""
  clean = _ARABIC_DIACRITICS_RE.sub("", tok)
  variants: list[str] = [clean]
  alef_norm = clean.replace("أ", "ا").replace("إ", "ا").replace("آ", "ا")
  if alef_norm not in variants:
    variants.append(alef_norm)
  if alef_norm.startswith("ا") and len(alef_norm) >= 2:
    for hamza_char in ("أ", "إ"):
      cand = hamza_char + alef_norm[1:]
      if cand not in variants:
        variants.append(cand)
  if clean.startswith("ال") and len(clean) > 4:
    stem = clean[2:]
    if stem not in variants:
      variants.append(stem)
  elif not clean.startswith("ال") and len(clean) >= 2:
    prefixed = f"ال{clean}"
    if prefixed not in variants:
      variants.append(prefixed)
  return [f'"{v}"*' for v in variants]


def _sanitize_fts_query(raw_query: str) -> str:
  """Convert free-text bilingual Arabic/English/model-code input into safe FTS5 query."""
  cleaned = re.sub(r"[^\w\u0600-\u06FF\-\s]+", " ", raw_query, flags=re.UNICODE)
  tokens = [tok.strip() for tok in cleaned.split() if tok.strip()]
  if not tokens:
    return ""

  clauses: list[str] = []
  for tok in tokens:
    if _ARABIC_CHAR_RE.search(tok):
      variants = _expand_arabic_token(tok)
      if len(variants) == 1:
        clauses.append(variants[0])
      else:
        clauses.append("(" + " OR ".join(variants) + ")")
    else:
      clauses.append(f'"{tok}"*')
  return " AND ".join(clauses)


def _migration_version_from_filename(path: Path) -> int:
  prefix = path.name.split("_", 1)[0]
  return int(prefix)


class KnowledgeBaseDB:
  """Manages SQLite schema initialization, versioned migrations, stats, and bilingual search."""

  def __init__(self, db_path: str | Path, sql_dir: Path | None = None) -> None:
    self.db_path = Path(db_path)
    self.sql_dir = sql_dir or DEFAULT_SQL_DIR

  def connect(self) -> sqlite3.Connection:
    if str(self.db_path) != ":memory:":
      self.db_path.parent.mkdir(parents=True, exist_ok=True)
    conn = sqlite3.connect(str(self.db_path))
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA foreign_keys = ON;")
    conn.execute("PRAGMA busy_timeout = 5000;")
    return conn

  def initialize(self) -> list[str]:
    """Apply pending ordered SQL schema & migration files idempotently via schema_migrations."""
    sql_files = sorted(self.sql_dir.glob("*.sql"))
    applied_now: list[str] = []
    with self.connect() as conn:
      has_migrations_table = conn.execute(
        "SELECT 1 FROM sqlite_master WHERE type='table' AND name='schema_migrations'"
      ).fetchone() is not None

      applied_versions: set[int] = set()
      if has_migrations_table:
        applied_versions = {
          int(r["version"])
          for r in conn.execute("SELECT version FROM schema_migrations").fetchall()
        }

      for path in sql_files:
        version = _migration_version_from_filename(path)
        if version in applied_versions:
          continue
        script = path.read_text(encoding="utf-8")
        conn.executescript(script)
        applied_now.append(path.name)
    return applied_now

  def get_commercial_license_map(self, conn: sqlite3.Connection) -> dict[str, str]:
    rows = conn.execute(
      "SELECT id, code FROM licenses WHERE commercial_use_allowed = 1"
    ).fetchall()
    return {row["code"]: row["id"] for row in rows}

  def get_verified_source_ids(self, conn: sqlite3.Connection) -> set[str]:
    rows = conn.execute(
      """
      SELECT s.id
      FROM sources s
      JOIN licenses l ON l.id = s.license_id
      WHERE s.commercial_clearance_status = 'VERIFIED' AND l.commercial_use_allowed = 1
      """
    ).fetchall()
    return {row["id"] for row in rows}

  def get_existing_brand_ids(self, conn: sqlite3.Connection) -> set[str]:
    return {r["id"] for r in conn.execute("SELECT id FROM brands").fetchall()}

  def get_existing_model_ids(self, conn: sqlite3.Connection) -> set[str]:
    return {r["id"] for r in conn.execute("SELECT id FROM device_models").fetchall()}

  def get_category_id_map(self, conn: sqlite3.Connection) -> dict[str, str]:
    rows = conn.execute("SELECT id, code FROM device_categories").fetchall()
    return {row["code"]: row["id"] for row in rows}

  def get_subsystem_id_map(self, conn: sqlite3.Connection) -> dict[str, str]:
    rows = conn.execute("SELECT id, code FROM hardware_subsystems").fetchall()
    return {row["code"]: row["id"] for row in rows}

  def list_tables(self) -> list[str]:
    with self.connect() as conn:
      rows = conn.execute(
        """
        SELECT name FROM sqlite_master
        WHERE type IN ('table', 'view')
          AND name NOT LIKE 'sqlite_%'
          AND name NOT LIKE '%_fts_%'
        ORDER BY name
        """
      ).fetchall()
      return [row["name"] for row in rows]

  def stats(self) -> dict[str, Any]:
    counts: dict[str, int] = {}
    tables = (
      "licenses",
      "sources",
      "device_categories",
      "hardware_subsystems",
      "brands",
      "device_models",
      "fault_cases",
      "symptoms",
      "root_causes",
      "diagnostic_steps",
      "repair_procedures",
      "technical_documents",
      "fault_revision_history",
      "source_audit_logs",
    )
    with self.connect() as conn:
      for table in tables:
        row = conn.execute(f"SELECT COUNT(*) AS c FROM {table}").fetchone()
        counts[table] = int(row["c"]) if row else 0
      unverified_sources = conn.execute(
        """
        SELECT COUNT(*) AS c
        FROM sources s
        JOIN licenses l ON l.id = s.license_id
        WHERE s.commercial_clearance_status != 'VERIFIED' OR l.commercial_use_allowed != 1
        """
      ).fetchone()["c"]
      schema_version = conn.execute(
        "SELECT COALESCE(MAX(version), 0) AS v FROM schema_migrations"
      ).fetchone()["v"]
    return {
      "db_path": str(self.db_path),
      "schema_version": int(schema_version),
      "counts": counts,
      "non_commercial_or_unverified_sources": int(unverified_sources),
    }

  def search_faults(
    self,
    query: str,
    lang: str = "ar",
    category_code: str | None = None,
    evidence_level: str | None = None,
    limit: int = 20,
  ) -> list[dict[str, Any]]:
    fts_expr = _sanitize_fts_query(query)
    if not fts_expr:
      return []

    sql = """
      SELECT
        fc.id,
        fc.fault_code,
        fc.title_en,
        fc.title_ar,
        fc.summary_en,
        fc.summary_ar,
        fc.severity,
        fc.repair_difficulty,
        fc.evidence_level,
        fc.revision_number,
        fc.estimated_repair_minutes,
        fc.requires_microsoldering,
        dc.code AS category_code,
        dc.name_en AS category_name_en,
        dc.name_ar AS category_name_ar,
        b.name_en AS brand_name_en,
        b.name_ar AS brand_name_ar,
        dm.model_name,
        dm.model_code,
        dm.board_number,
        s.id AS source_id,
        s.publisher_name,
        s.source_url,
        s.publication_date,
        s.retrieved_at,
        l.code AS license_code,
        bm25(fault_cases_fts) AS rank_score
      FROM fault_cases_fts
      JOIN fault_cases fc ON fc.id = fault_cases_fts.fault_id
      JOIN device_categories dc ON dc.id = fc.category_id
      LEFT JOIN brands b ON b.id = fc.brand_id
      LEFT JOIN device_models dm ON dm.id = fc.model_id
      JOIN sources s ON s.id = fc.source_id
      JOIN licenses l ON l.id = s.license_id
      WHERE fault_cases_fts MATCH ?
        AND fc.verified_status = 'VERIFIED'
        AND s.commercial_clearance_status = 'VERIFIED'
        AND l.commercial_use_allowed = 1
    """
    params: list[Any] = [fts_expr]
    if category_code:
      sql += " AND dc.code = ?"
      params.append(category_code)
    if evidence_level:
      sql += " AND fc.evidence_level = ?"
      params.append(evidence_level)
    sql += " ORDER BY rank_score ASC LIMIT ?"
    params.append(max(1, min(limit, 100)))

    with self.connect() as conn:
      rows = conn.execute(sql, params).fetchall()
      results: list[dict[str, Any]] = []
      for row in rows:
        item = dict(row)
        item["preferred_title"] = item["title_ar"] if lang == "ar" else item["title_en"]
        item["preferred_summary"] = item["summary_ar"] if lang == "ar" else item["summary_en"]
        results.append(item)
      return results

  def search_models(
    self,
    query: str,
    category_code: str | None = None,
    limit: int = 20,
  ) -> list[dict[str, Any]]:
    fts_expr = _sanitize_fts_query(query)
    if not fts_expr:
      return []
    sql = """
      SELECT
        dm.*,
        b.name_en AS brand_name_en,
        b.name_ar AS brand_name_ar,
        dc.code AS category_code,
        s.source_url,
        l.code AS license_code,
        bm25(device_models_fts) AS rank_score
      FROM device_models_fts
      JOIN device_models dm ON dm.id = device_models_fts.model_id
      JOIN brands b ON b.id = dm.brand_id
      JOIN device_categories dc ON dc.id = dm.category_id
      JOIN sources s ON s.id = dm.source_id
      JOIN licenses l ON l.id = s.license_id
      WHERE device_models_fts MATCH ?
        AND s.commercial_clearance_status = 'VERIFIED'
        AND l.commercial_use_allowed = 1
    """
    params: list[Any] = [fts_expr]
    if category_code:
      sql += " AND dc.code = ?"
      params.append(category_code)
    sql += " ORDER BY rank_score ASC LIMIT ?"
    params.append(max(1, min(limit, 100)))

    with self.connect() as conn:
      return [dict(r) for r in conn.execute(sql, params).fetchall()]

  def get_fault_detail(self, fault_id: str) -> dict[str, Any] | None:
    with self.connect() as conn:
      fault_row = conn.execute(
        """
        SELECT fc.*, dc.code AS category_code, dc.name_en AS category_name_en, dc.name_ar AS category_name_ar,
               b.name_en AS brand_name_en, b.name_ar AS brand_name_ar,
               dm.model_name, dm.model_code, dm.board_number,
               s.title_en AS source_title_en, s.title_ar AS source_title_ar,
               s.source_url, s.publication_date, s.retrieved_at,
               l.code AS license_code, l.commercial_use_allowed
        FROM fault_cases fc
        JOIN device_categories dc ON dc.id = fc.category_id
        LEFT JOIN brands b ON b.id = fc.brand_id
        LEFT JOIN device_models dm ON dm.id = fc.model_id
        JOIN sources s ON s.id = fc.source_id
        JOIN licenses l ON l.id = s.license_id
        WHERE fc.id = ?
        """,
        (fault_id,),
      ).fetchone()
      if not fault_row:
        return None

      detail = dict(fault_row)
      detail["symptoms"] = [
        dict(r)
        for r in conn.execute(
          "SELECT * FROM symptoms WHERE fault_id = ? ORDER BY sort_order, id", (fault_id,)
        ).fetchall()
      ]
      detail["root_causes"] = [
        dict(r)
        for r in conn.execute(
          "SELECT * FROM root_causes WHERE fault_id = ? ORDER BY probability_rank, id", (fault_id,)
        ).fetchall()
      ]
      detail["diagnostic_steps"] = [
        dict(r)
        for r in conn.execute(
          "SELECT * FROM diagnostic_steps WHERE fault_id = ? ORDER BY step_order", (fault_id,)
        ).fetchall()
      ]
      detail["repair_procedures"] = [
        dict(r)
        for r in conn.execute(
          "SELECT * FROM repair_procedures WHERE fault_id = ? ORDER BY step_order", (fault_id,)
        ).fetchall()
      ]
      detail["revision_history"] = [
        dict(r)
        for r in conn.execute(
          "SELECT * FROM fault_revision_history WHERE fault_id = ? ORDER BY revision_number DESC", (fault_id,)
        ).fetchall()
      ]
      return detail

  def search_documents(self, query: str, limit: int = 20) -> list[dict[str, Any]]:
    fts_expr = _sanitize_fts_query(query)
    if not fts_expr:
      return []
    with self.connect() as conn:
      rows = conn.execute(
        """
        SELECT td.*, s.source_url, s.publication_date, s.retrieved_at, l.code AS license_code
        FROM technical_documents_fts
        JOIN technical_documents td ON td.id = technical_documents_fts.doc_id
        JOIN sources s ON s.id = td.source_id
        JOIN licenses l ON l.id = s.license_id
        WHERE technical_documents_fts MATCH ?
          AND s.commercial_clearance_status = 'VERIFIED'
          AND l.commercial_use_allowed = 1
        ORDER BY bm25(technical_documents_fts) ASC
        LIMIT ?
        """,
        (fts_expr, max(1, min(limit, 100))),
      ).fetchall()
      return [dict(r) for r in rows]
