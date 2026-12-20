"""Streaming, idempotent Open Repair Alliance (ORA) ORDS v0.3 ingestor with staging & rollback."""

from __future__ import annotations

import csv
import hashlib
import io
import json
import os
import shutil
import sqlite3
import time
import tracemalloc
import uuid
import zipfile
from dataclasses import dataclass
from pathlib import Path
from typing import Any

DEFAULT_ORA_SQL = Path(__file__).resolve().parent.parent / "ora_sql" / "ora_001_schema.sql"

EXPECTED_COLUMNS = [
  "id",
  "data_provider",
  "country",
  "partner_product_category",
  "product_category",
  "product_category_id",
  "brand",
  "year_of_manufacture",
  "product_age",
  "repair_status",
  "repair_barrier_if_end_of_life",
  "group_identifier",
  "event_date",
  "problem",
]

VALID_REPAIR_STATUSES = frozenset({"Fixed", "Repairable", "End of life", "Unknown"})

# Mapping from the 40 official ORDS v0.3 EEE categories to FixFlow taxonomy & Arabic labels
EEE_CATEGORY_TAXONOMY: dict[str, tuple[str, str]] = {
  "Aircon/dehumidifier": ("HOME_ELECTRONICS", "مكيف هواء / مزيل رطوبة"),
  "Battery/charger/adapter": ("BOARD_POWER_IC_SUBSYSTEMS", "بطارية / شاحن / محول طاقة"),
  "Decorative or safety lights": ("HOME_ELECTRONICS", "إضاءة ديكور أو أمان"),
  "Desktop computer": ("LAPTOPS_COMPUTERS", "كمبيوتر مكتبي"),
  "Digital compact camera": ("HOME_ELECTRONICS", "كاميرا رقمية مدمجة"),
  "DSLR/video camera": ("HOME_ELECTRONICS", "كاميرا احترافية / فيديو"),
  "Fan": ("HOME_ELECTRONICS", "مروحة"),
  "Flat screen": ("MONITORS_TVS", "شاشة مسطحة / تلفاز"),
  "Hair & beauty item": ("HOME_ELECTRONICS", "جهاز عناية شخصية وتجميل"),
  "Handheld entertainment device": ("GAMING_CONSOLES", "جهاز ترفيه محمول"),
  "Headphones": ("HOME_ELECTRONICS", "سماعات رأس"),
  "Hi-Fi integrated": ("HOME_ELECTRONICS", "نظام صوتي مدمج Hi-Fi"),
  "Hi-Fi separates": ("HOME_ELECTRONICS", "مكونات صوتية منفصلة Hi-Fi"),
  "Kettle": ("HOME_ELECTRONICS", "غلاية كهربائية"),
  "Lamp": ("HOME_ELECTRONICS", "مصباح كهربائي"),
  "Laptop": ("LAPTOPS_COMPUTERS", "لابتوب / حاسوب محمول"),
  "Large home electrical": ("HOME_ELECTRONICS", "جهاز منزلي كبير"),
  "Misc": ("HOME_ELECTRONICS", "أجهزة إلكترونية متنوعة"),
  "Mobile": ("SMARTPHONES_TABLETS", "هاتف محمول / ذكي"),
  "Musical instrument": ("HOME_ELECTRONICS", "آلة موسيقية إلكترونية"),
  "Paper shredder": ("HOME_ELECTRONICS", "مفرمة ورق"),
  "PC accessory": ("LAPTOPS_COMPUTERS", "ملحقات كمبيوتر"),
  "Portable radio": ("HOME_ELECTRONICS", "راديو محمول"),
  "Power tool": ("HOME_ELECTRONICS", "أداة كهربائية / دريل"),
  "Printer/scanner": ("LAPTOPS_COMPUTERS", "طابعة / ماسح ضوئي"),
  "Projector": ("MONITORS_TVS", "جهاز عرض بروجكتور"),
  "Sewing machine": ("HOME_ELECTRONICS", "ماكينة خياطة"),
  "Small home electrical": ("HOME_ELECTRONICS", "جهاز منزلي صغير"),
  "Small kitchen item": ("HOME_ELECTRONICS", "جهاز مطبخ صغير"),
  "Tablet": ("SMARTPHONES_TABLETS", "جهاز لوحي / تابلت"),
  "Toaster": ("HOME_ELECTRONICS", "محمصة خبز"),
  "Toy": ("HOME_ELECTRONICS", "لعبة إلكترونية"),
  "TV and gaming-related accessories": ("GAMING_CONSOLES", "ملحقات تلفاز وألعاب"),
  "Vacuum": ("HOME_ELECTRONICS", "مكنسة كهربائية"),
  "Watch/clock": ("HOME_ELECTRONICS", "ساعة يد / حائط"),
  "Coffee maker": ("HOME_ELECTRONICS", "ماكينة قهوة"),
  "Food processor": ("HOME_ELECTRONICS", "محضر طعام"),
  "Games console": ("GAMING_CONSOLES", "منصة ألعاب منزلية"),
  "Hair dryer": ("HOME_ELECTRONICS", "مجفف شعر"),
  "Iron": ("HOME_ELECTRONICS", "مكواة كهربائية"),
}

NON_EEE_ARABIC_LABELS: dict[str, str] = {
  "Unpowered - Textile": "منسوجات وملابس (غير كهربائي)",
  "Unpowered - Household": "أدوات منزلية غير كهربائية",
  "Unpowered - Bicycle": "دراجات هوائية (غير كهربائي)",
  "Unpowered - Jewellery": "مجوهرات وإكسسوارات (غير كهربائي)",
  "Unpowered - Furniture": "أثاث وأعمال خشبية (غير كهربائي)",
  "Unpowered - Other": "منتجات أخرى غير كهربائية",
}


@dataclass(frozen=True)
class ORAImportReport:
  batch_id: str
  release_id: str
  environment: str
  db_path: str
  archive_sha256: str
  archive_size_bytes: int
  eee_processed: int
  eee_inserted: int
  eee_updated: int
  eee_skipped_duplicate: int
  non_eee_processed: int
  non_eee_inserted: int
  non_eee_updated: int
  non_eee_skipped_duplicate: int
  anomalies_flagged: int
  malformed_rows: int
  elapsed_seconds: float
  peak_memory_mb: float
  db_size_bytes: int


def _sha256_file(path: Path) -> str:
  h = hashlib.sha256()
  with path.open("rb") as f:
    for chunk in iter(lambda: f.read(1024 * 1024), b""):
      h.update(chunk)
  return h.hexdigest()


def _sha256_zip_member(zf: zipfile.ZipFile, member_name: str) -> str:
  h = hashlib.sha256()
  with zf.open(member_name, "r") as f:
    for chunk in iter(lambda: f.read(1024 * 1024), b""):
      h.update(chunk)
  return h.hexdigest()


def _normalize_row_payload(
  row: list[str],
  release_id: str,
  is_eee: bool,
) -> tuple[tuple[Any, ...], bool]:
  """Convert raw CSV row into normalized DB tuple while preserving odd values and flagging anomalies."""
  rid = row[0].strip()
  data_provider = row[1].strip()
  country = row[2].strip()
  partner_cat = row[3].strip()
  product_cat = row[4].strip()
  cat_id_raw = row[5].strip()
  try:
    cat_id = int(cat_id_raw) if cat_id_raw else 0
  except ValueError:
    cat_id = 0

  brand = row[6].strip()
  brand_is_unknown = 1 if (brand == "" or brand.lower() == "unknown") else 0

  yom_raw = row[7].strip()
  yom_int: int | None = None
  year_anomaly = 0
  if yom_raw:
    try:
      yom_int = int(yom_raw)
      if yom_int < 1900 or yom_int > 2026:
        year_anomaly = 1
    except ValueError:
      year_anomaly = 1

  age_raw = row[8].strip()
  age_num: float | None = None
  age_anomaly = 0
  if age_raw:
    try:
      age_num = float(age_raw)
      if age_num < 0.0 or age_num > 120.0:
        age_anomaly = 1
    except ValueError:
      age_anomaly = 1

  repair_status = row[9].strip() or "Unknown"
  if repair_status not in VALID_REPAIR_STATUSES:
    repair_status = "Unknown"

  barrier = row[10].strip()
  group_id = row[11].strip()
  event_date = row[12].strip()
  event_year: int | None = None
  if len(event_date) >= 4 and event_date[:4].isdigit():
    event_year = int(event_date[:4])

  problem = row[13].strip()
  problem_is_missing = 1 if problem == "" else 0

  canonical = "\x1f".join(row)
  record_sha256 = hashlib.sha256(canonical.encode("utf-8")).hexdigest()
  has_anomaly = bool(year_anomaly or age_anomaly)

  if is_eee:
    fixflow_cat = EEE_CATEGORY_TAXONOMY.get(product_cat, ("HOME_ELECTRONICS", product_cat))[0]
    tup = (
      rid,
      release_id,
      data_provider,
      country,
      partner_cat,
      product_cat,
      cat_id,
      fixflow_cat,
      brand,
      brand_is_unknown,
      yom_raw,
      yom_int,
      year_anomaly,
      age_raw,
      age_num,
      age_anomaly,
      repair_status,
      barrier,
      group_id,
      event_date,
      event_year,
      problem,
      problem_is_missing,
      record_sha256,
    )
  else:
    tup = (
      rid,
      release_id,
      data_provider,
      country,
      partner_cat,
      product_cat,
      cat_id,
      brand,
      brand_is_unknown,
      yom_raw,
      yom_int,
      year_anomaly,
      age_raw,
      age_num,
      age_anomaly,
      repair_status,
      barrier,
      group_id,
      event_date,
      event_year,
      problem,
      problem_is_missing,
      record_sha256,
    )
  return tup, has_anomaly


class ORAIngestor:
  """Streaming chunked ingestor for Open Repair Alliance ORDS v0.3 zip packages."""

  def __init__(self, sql_schema_path: Path = DEFAULT_ORA_SQL) -> None:
    self.sql_schema_path = sql_schema_path

  def _connect(self, db_path: Path) -> sqlite3.Connection:
    db_path.parent.mkdir(parents=True, exist_ok=True)
    conn = sqlite3.connect(str(db_path))
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA foreign_keys = ON;")
    conn.execute("PRAGMA busy_timeout = 10000;")
    return conn

  def init_schema(self, db_path: Path) -> None:
    script = self.sql_schema_path.read_text(encoding="utf-8")
    with self._connect(db_path) as conn:
      conn.executescript(script)

  def _validate_archive_and_metadata(self, zip_path: Path) -> dict[str, Any]:
    if not zip_path.exists():
      raise FileNotFoundError(f"ORA archive not found: {zip_path}")

    archive_size = zip_path.stat().st_size
    archive_sha = _sha256_file(zip_path)

    with zipfile.ZipFile(zip_path, "r") as zf:
      names = set(zf.namelist())
      required_files = {
        "tableschema.json",
        "OpenRepairData_v0.3_Product_Categories_eee.csv",
      }
      eee_csvs = [n for n in names if n.endswith("_eee.csv") and "Product_Categories" not in n]
      non_eee_csvs = [n for n in names if n.endswith("_non-eee.csv")]
      if not required_files.issubset(names) or len(eee_csvs) != 1 or len(non_eee_csvs) != 1:
        raise ValueError(f"Archive does not match expected ORDS v0.3 layout: {sorted(names)}")

      tableschema = json.loads(zf.read("tableschema.json").decode("utf-8"))
      licenses = tableschema.get("licenses", [])
      if not licenses or licenses[0].get("name") != "CC-BY-SA-4.0":
        raise ValueError(f"Unexpected or missing license in tableschema.json: {licenses}")

      eee_name = eee_csvs[0]
      non_eee_name = non_eee_csvs[0]
      cat_name = "OpenRepairData_v0.3_Product_Categories_eee.csv"

      return {
        "archive_size": archive_size,
        "archive_sha256": archive_sha,
        "tableschema": tableschema,
        "eee_csv": eee_name,
        "eee_sha256": _sha256_zip_member(zf, eee_name),
        "non_eee_csv": non_eee_name,
        "non_eee_sha256": _sha256_zip_member(zf, non_eee_name),
        "categories_csv": cat_name,
        "categories_sha256": _sha256_zip_member(zf, cat_name),
      }

  def _upsert_batch_eee(
    self,
    conn: sqlite3.Connection,
    rows: list[tuple[Any, ...]],
  ) -> tuple[int, int, int]:
    """Insert or update changed rows idempotently; returns (inserted, updated, skipped_dup)."""
    ids = [r[0] for r in rows]
    existing: dict[str, str] = {}
    # Query in sub-chunks of 900 to respect SQLite max host parameters (999)
    for i in range(0, len(ids), 900):
      sub = ids[i : i + 900]
      placeholders = ",".join("?" for _ in sub)
      for rec in conn.execute(
        f"SELECT id, record_sha256 FROM ora_eee_repairs WHERE id IN ({placeholders})",
        sub,
      ).fetchall():
        existing[rec["id"]] = rec["record_sha256"]

    to_insert: list[tuple[Any, ...]] = []
    to_update: list[tuple[Any, ...]] = []
    skipped = 0
    for tup in rows:
      rid = tup[0]
      sha = tup[-1]
      old_sha = existing.get(rid)
      if old_sha is None:
        to_insert.append(tup)
      elif old_sha != sha:
        to_update.append(tup)
      else:
        skipped += 1

    if to_insert:
      conn.executemany(
        """
        INSERT INTO ora_eee_repairs (
          id, release_id, data_provider, country, partner_product_category,
          product_category, product_category_id, fixflow_category_code,
          brand, brand_is_unknown, year_of_manufacture, year_of_manufacture_int,
          year_anomaly_flag, product_age, product_age_num, age_anomaly_flag,
          repair_status, repair_barrier_if_end_of_life, group_identifier,
          event_date, event_year, problem, problem_is_missing, record_sha256
        ) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
        """,
        to_insert,
      )
    if to_update:
      conn.executemany(
        """
        UPDATE ora_eee_repairs SET
          release_id=?, data_provider=?, country=?, partner_product_category=?,
          product_category=?, product_category_id=?, fixflow_category_code=?,
          brand=?, brand_is_unknown=?, year_of_manufacture=?, year_of_manufacture_int=?,
          year_anomaly_flag=?, product_age=?, product_age_num=?, age_anomaly_flag=?,
          repair_status=?, repair_barrier_if_end_of_life=?, group_identifier=?,
          event_date=?, event_year=?, problem=?, problem_is_missing=?, record_sha256=?,
          imported_at=strftime('%Y-%m-%dT%H:%M:%SZ', 'now')
        WHERE id=?
        """,
        [(*tup[1:], tup[0]) for tup in to_update],
      )
    return len(to_insert), len(to_update), skipped

  def _upsert_batch_non_eee(
    self,
    conn: sqlite3.Connection,
    rows: list[tuple[Any, ...]],
  ) -> tuple[int, int, int]:
    ids = [r[0] for r in rows]
    existing: dict[str, str] = {}
    for i in range(0, len(ids), 900):
      sub = ids[i : i + 900]
      placeholders = ",".join("?" for _ in sub)
      for rec in conn.execute(
        f"SELECT id, record_sha256 FROM ora_non_eee_repairs WHERE id IN ({placeholders})",
        sub,
      ).fetchall():
        existing[rec["id"]] = rec["record_sha256"]

    to_insert: list[tuple[Any, ...]] = []
    to_update: list[tuple[Any, ...]] = []
    skipped = 0
    for tup in rows:
      rid = tup[0]
      sha = tup[-1]
      old_sha = existing.get(rid)
      if old_sha is None:
        to_insert.append(tup)
      elif old_sha != sha:
        to_update.append(tup)
      else:
        skipped += 1

    if to_insert:
      conn.executemany(
        """
        INSERT INTO ora_non_eee_repairs (
          id, release_id, data_provider, country, partner_product_category,
          product_category, product_category_id,
          brand, brand_is_unknown, year_of_manufacture, year_of_manufacture_int,
          year_anomaly_flag, product_age, product_age_num, age_anomaly_flag,
          repair_status, repair_barrier_if_end_of_life, group_identifier,
          event_date, event_year, problem, problem_is_missing, record_sha256
        ) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
        """,
        to_insert,
      )
    if to_update:
      conn.executemany(
        """
        UPDATE ora_non_eee_repairs SET
          release_id=?, data_provider=?, country=?, partner_product_category=?,
          product_category=?, product_category_id=?,
          brand=?, brand_is_unknown=?, year_of_manufacture=?, year_of_manufacture_int=?,
          year_anomaly_flag=?, product_age=?, product_age_num=?, age_anomaly_flag=?,
          repair_status=?, repair_barrier_if_end_of_life=?, group_identifier=?,
          event_date=?, event_year=?, problem=?, problem_is_missing=?, record_sha256=?,
          imported_at=strftime('%Y-%m-%dT%H:%M:%SZ', 'now')
        WHERE id=?
        """,
        [(*tup[1:], tup[0]) for tup in to_update],
      )
    return len(to_insert), len(to_update), skipped

  def _rebuild_aggregates(self, conn: sqlite3.Connection) -> None:
    conn.execute("DELETE FROM ora_aggregated_stats")
    for scope, table in (("EEE", "ora_eee_repairs"), ("NON_EEE", "ora_non_eee_repairs")):
      conn.execute(
        f"""
        INSERT INTO ora_aggregated_stats (
          scope, dimension, dim_key, sub_key,
          total_count, fixed_count, repairable_count, end_of_life_count, unknown_count,
          with_problem_count, with_brand_count, with_age_count, anomaly_count,
          fixed_rate_pct, recoverable_rate_pct
        )
        SELECT
          ?, 'overall', 'ALL', '',
          COUNT(*),
          SUM(CASE WHEN repair_status = 'Fixed' THEN 1 ELSE 0 END),
          SUM(CASE WHEN repair_status = 'Repairable' THEN 1 ELSE 0 END),
          SUM(CASE WHEN repair_status = 'End of life' THEN 1 ELSE 0 END),
          SUM(CASE WHEN repair_status = 'Unknown' THEN 1 ELSE 0 END),
          SUM(CASE WHEN problem_is_missing = 0 THEN 1 ELSE 0 END),
          SUM(CASE WHEN brand_is_unknown = 0 THEN 1 ELSE 0 END),
          SUM(CASE WHEN product_age_num IS NOT NULL THEN 1 ELSE 0 END),
          SUM(CASE WHEN year_anomaly_flag = 1 OR age_anomaly_flag = 1 THEN 1 ELSE 0 END),
          ROUND(100.0 * SUM(CASE WHEN repair_status = 'Fixed' THEN 1 ELSE 0 END) / MAX(COUNT(*), 1), 2),
          ROUND(100.0 * SUM(CASE WHEN repair_status IN ('Fixed', 'Repairable') THEN 1 ELSE 0 END) / MAX(COUNT(*), 1), 2)
        FROM {table}
        """,
        (scope,),
      )
      conn.execute(
        f"""
        INSERT INTO ora_aggregated_stats (
          scope, dimension, dim_key, sub_key,
          total_count, fixed_count, repairable_count, end_of_life_count, unknown_count,
          with_problem_count, with_brand_count, with_age_count, anomaly_count,
          fixed_rate_pct, recoverable_rate_pct
        )
        SELECT
          ?, 'category', product_category, '',
          COUNT(*),
          SUM(CASE WHEN repair_status = 'Fixed' THEN 1 ELSE 0 END),
          SUM(CASE WHEN repair_status = 'Repairable' THEN 1 ELSE 0 END),
          SUM(CASE WHEN repair_status = 'End of life' THEN 1 ELSE 0 END),
          SUM(CASE WHEN repair_status = 'Unknown' THEN 1 ELSE 0 END),
          SUM(CASE WHEN problem_is_missing = 0 THEN 1 ELSE 0 END),
          SUM(CASE WHEN brand_is_unknown = 0 THEN 1 ELSE 0 END),
          SUM(CASE WHEN product_age_num IS NOT NULL THEN 1 ELSE 0 END),
          SUM(CASE WHEN year_anomaly_flag = 1 OR age_anomaly_flag = 1 THEN 1 ELSE 0 END),
          ROUND(100.0 * SUM(CASE WHEN repair_status = 'Fixed' THEN 1 ELSE 0 END) / MAX(COUNT(*), 1), 2),
          ROUND(100.0 * SUM(CASE WHEN repair_status IN ('Fixed', 'Repairable') THEN 1 ELSE 0 END) / MAX(COUNT(*), 1), 2)
        FROM {table}
        GROUP BY product_category
        """,
        (scope,),
      )
      conn.execute(
        f"""
        INSERT INTO ora_aggregated_stats (
          scope, dimension, dim_key, sub_key,
          total_count, fixed_count, repairable_count, end_of_life_count, unknown_count,
          with_problem_count, with_brand_count, with_age_count, anomaly_count,
          fixed_rate_pct, recoverable_rate_pct
        )
        SELECT
          ?, 'brand', CASE WHEN brand_is_unknown = 1 THEN 'Unknown' ELSE brand END, '',
          COUNT(*),
          SUM(CASE WHEN repair_status = 'Fixed' THEN 1 ELSE 0 END),
          SUM(CASE WHEN repair_status = 'Repairable' THEN 1 ELSE 0 END),
          SUM(CASE WHEN repair_status = 'End of life' THEN 1 ELSE 0 END),
          SUM(CASE WHEN repair_status = 'Unknown' THEN 1 ELSE 0 END),
          SUM(CASE WHEN problem_is_missing = 0 THEN 1 ELSE 0 END),
          SUM(CASE WHEN brand_is_unknown = 0 THEN 1 ELSE 0 END),
          SUM(CASE WHEN product_age_num IS NOT NULL THEN 1 ELSE 0 END),
          SUM(CASE WHEN year_anomaly_flag = 1 OR age_anomaly_flag = 1 THEN 1 ELSE 0 END),
          ROUND(100.0 * SUM(CASE WHEN repair_status = 'Fixed' THEN 1 ELSE 0 END) / MAX(COUNT(*), 1), 2),
          ROUND(100.0 * SUM(CASE WHEN repair_status IN ('Fixed', 'Repairable') THEN 1 ELSE 0 END) / MAX(COUNT(*), 1), 2)
        FROM {table}
        GROUP BY CASE WHEN brand_is_unknown = 1 THEN 'Unknown' ELSE brand END
        """,
        (scope,),
      )
      conn.execute(
        f"""
        INSERT INTO ora_aggregated_stats (
          scope, dimension, dim_key, sub_key,
          total_count, fixed_count, repairable_count, end_of_life_count, unknown_count,
          with_problem_count, with_brand_count, with_age_count, anomaly_count,
          fixed_rate_pct, recoverable_rate_pct
        )
        SELECT
          ?, 'country', country, '',
          COUNT(*),
          SUM(CASE WHEN repair_status = 'Fixed' THEN 1 ELSE 0 END),
          SUM(CASE WHEN repair_status = 'Repairable' THEN 1 ELSE 0 END),
          SUM(CASE WHEN repair_status = 'End of life' THEN 1 ELSE 0 END),
          SUM(CASE WHEN repair_status = 'Unknown' THEN 1 ELSE 0 END),
          SUM(CASE WHEN problem_is_missing = 0 THEN 1 ELSE 0 END),
          SUM(CASE WHEN brand_is_unknown = 0 THEN 1 ELSE 0 END),
          SUM(CASE WHEN product_age_num IS NOT NULL THEN 1 ELSE 0 END),
          SUM(CASE WHEN year_anomaly_flag = 1 OR age_anomaly_flag = 1 THEN 1 ELSE 0 END),
          ROUND(100.0 * SUM(CASE WHEN repair_status = 'Fixed' THEN 1 ELSE 0 END) / MAX(COUNT(*), 1), 2),
          ROUND(100.0 * SUM(CASE WHEN repair_status IN ('Fixed', 'Repairable') THEN 1 ELSE 0 END) / MAX(COUNT(*), 1), 2)
        FROM {table}
        GROUP BY country
        """,
        (scope,),
      )
      conn.execute(
        f"""
        INSERT INTO ora_aggregated_stats (
          scope, dimension, dim_key, sub_key,
          total_count, fixed_count, repairable_count, end_of_life_count, unknown_count,
          with_problem_count, with_brand_count, with_age_count, anomaly_count,
          fixed_rate_pct, recoverable_rate_pct
        )
        SELECT
          ?, 'barrier', repair_barrier_if_end_of_life, '',
          COUNT(*),
          0, 0, COUNT(*), 0,
          SUM(CASE WHEN problem_is_missing = 0 THEN 1 ELSE 0 END),
          SUM(CASE WHEN brand_is_unknown = 0 THEN 1 ELSE 0 END),
          SUM(CASE WHEN product_age_num IS NOT NULL THEN 1 ELSE 0 END),
          SUM(CASE WHEN year_anomaly_flag = 1 OR age_anomaly_flag = 1 THEN 1 ELSE 0 END),
          0.0, 0.0
        FROM {table}
        WHERE repair_barrier_if_end_of_life != ''
        GROUP BY repair_barrier_if_end_of_life
        """,
        (scope,),
      )
      conn.execute(
        f"""
        INSERT INTO ora_aggregated_stats (
          scope, dimension, dim_key, sub_key,
          total_count, fixed_count, repairable_count, end_of_life_count, unknown_count,
          with_problem_count, with_brand_count, with_age_count, anomaly_count,
          fixed_rate_pct, recoverable_rate_pct
        )
        SELECT
          ?, 'year', CAST(event_year AS TEXT), '',
          COUNT(*),
          SUM(CASE WHEN repair_status = 'Fixed' THEN 1 ELSE 0 END),
          SUM(CASE WHEN repair_status = 'Repairable' THEN 1 ELSE 0 END),
          SUM(CASE WHEN repair_status = 'End of life' THEN 1 ELSE 0 END),
          SUM(CASE WHEN repair_status = 'Unknown' THEN 1 ELSE 0 END),
          SUM(CASE WHEN problem_is_missing = 0 THEN 1 ELSE 0 END),
          SUM(CASE WHEN brand_is_unknown = 0 THEN 1 ELSE 0 END),
          SUM(CASE WHEN product_age_num IS NOT NULL THEN 1 ELSE 0 END),
          SUM(CASE WHEN year_anomaly_flag = 1 OR age_anomaly_flag = 1 THEN 1 ELSE 0 END),
          ROUND(100.0 * SUM(CASE WHEN repair_status = 'Fixed' THEN 1 ELSE 0 END) / MAX(COUNT(*), 1), 2),
          ROUND(100.0 * SUM(CASE WHEN repair_status IN ('Fixed', 'Repairable') THEN 1 ELSE 0 END) / MAX(COUNT(*), 1), 2)
        FROM {table}
        WHERE event_year IS NOT NULL
        GROUP BY event_year
        """,
        (scope,),
      )
      conn.execute(
        f"""
        INSERT INTO ora_aggregated_stats (
          scope, dimension, dim_key, sub_key,
          total_count, fixed_count, repairable_count, end_of_life_count, unknown_count,
          with_problem_count, with_brand_count, with_age_count, anomaly_count,
          fixed_rate_pct, recoverable_rate_pct
        )
        SELECT
          ?, 'provider', data_provider, '',
          COUNT(*),
          SUM(CASE WHEN repair_status = 'Fixed' THEN 1 ELSE 0 END),
          SUM(CASE WHEN repair_status = 'Repairable' THEN 1 ELSE 0 END),
          SUM(CASE WHEN repair_status = 'End of life' THEN 1 ELSE 0 END),
          SUM(CASE WHEN repair_status = 'Unknown' THEN 1 ELSE 0 END),
          SUM(CASE WHEN problem_is_missing = 0 THEN 1 ELSE 0 END),
          SUM(CASE WHEN brand_is_unknown = 0 THEN 1 ELSE 0 END),
          SUM(CASE WHEN product_age_num IS NOT NULL THEN 1 ELSE 0 END),
          SUM(CASE WHEN year_anomaly_flag = 1 OR age_anomaly_flag = 1 THEN 1 ELSE 0 END),
          ROUND(100.0 * SUM(CASE WHEN repair_status = 'Fixed' THEN 1 ELSE 0 END) / MAX(COUNT(*), 1), 2),
          ROUND(100.0 * SUM(CASE WHEN repair_status IN ('Fixed', 'Repairable') THEN 1 ELSE 0 END) / MAX(COUNT(*), 1), 2)
        FROM {table}
        GROUP BY data_provider
        """,
        (scope,),
      )

    conn.execute(
      """
      UPDATE ora_eee_categories SET record_count = COALESCE(
        (SELECT COUNT(*) FROM ora_eee_repairs r WHERE r.product_category_id = ora_eee_categories.product_category_id), 0
      )
      """
    )
    conn.execute("DELETE FROM ora_non_eee_categories")
    conn.execute(
      """
      INSERT INTO ora_non_eee_categories (product_category, product_category_id, name_ar, record_count)
      SELECT product_category, MIN(product_category_id), '', COUNT(*)
      FROM ora_non_eee_repairs
      GROUP BY product_category
      """
    )
    for cat_name, ar_label in NON_EEE_ARABIC_LABELS.items():
      conn.execute(
        "UPDATE ora_non_eee_categories SET name_ar = ? WHERE product_category = ?",
        (ar_label, cat_name),
      )

  def ingest_zip(
    self,
    zip_path: Path,
    db_path: Path,
    *,
    environment: str = "STAGING",
    chunk_size: int = 5000,
    max_rows_per_file: int | None = None,
  ) -> ORAImportReport:
    """Stream-import ORA ZIP archive into isolated SQLite DB in chunks."""
    tracemalloc.start()
    start_t = time.perf_counter()
    meta = self._validate_archive_and_metadata(zip_path)
    self.init_schema(db_path)

    release_id = f"ora_v0.3_{meta['archive_sha256'][:12]}"
    batch_id = f"batch_{uuid.uuid4().hex[:12]}"

    eee_proc = eee_ins = eee_upd = eee_skip = 0
    neee_proc = neee_ins = neee_upd = neee_skip = 0
    anomalies = 0
    malformed = 0

    with self._connect(db_path) as conn:
      conn.execute("PRAGMA temp_store = MEMORY;")
      conn.execute("PRAGMA cache_size = -32000;")

      conn.execute(
        """
        INSERT INTO ora_dataset_releases (
          release_id, dataset_name, dataset_version, snapshot_tag, data_updated_label,
          license_code, license_name, license_url, source_url, attribution_text,
          archive_filename, archive_size_bytes, archive_sha256,
          eee_csv_filename, eee_csv_sha256,
          non_eee_csv_filename, non_eee_csv_sha256,
          categories_csv_filename, categories_csv_sha256,
          announced_eee_count, announced_non_eee_count
        ) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)
        ON CONFLICT(release_id) DO UPDATE SET
          archive_size_bytes=excluded.archive_size_bytes
        """,
        (
          release_id,
          "Open Repair Data v0.3",
          "ORDS v0.3",
          "202607",
          "October 2026 (including data to end of July 2026)",
          "CC-BY-SA-4.0",
          "Creative Commons Attribution-ShareAlike 4.0 International",
          "https://creativecommons.org/licenses/by-sa/4.0/",
          "https://openrepair.org/open-data/downloads/",
          "Data source: Open Repair Alliance. Dataset: Open Repair Data v0.3. License: CC BY-SA 4.0. Source: https://openrepair.org/open-data/downloads/",
          zip_path.name,
          meta["archive_size"],
          meta["archive_sha256"],
          meta["eee_csv"],
          meta["eee_sha256"],
          meta["non_eee_csv"],
          meta["non_eee_sha256"],
          meta["categories_csv"],
          meta["categories_sha256"],
          416282,
          203591,
        ),
      )

      conn.execute(
        """
        INSERT INTO ora_import_batches (batch_id, release_id, environment, status)
        VALUES (?, ?, ?, 'RUNNING')
        """,
        (batch_id, release_id, environment),
      )
      conn.commit()

      with zipfile.ZipFile(zip_path, "r") as zf:
        with zf.open(meta["categories_csv"], "r") as raw_cat:
          cat_reader = csv.DictReader(io.TextIOWrapper(raw_cat, encoding="utf-8-sig", newline=""))
          for crow in cat_reader:
            cid = int(crow["product_category_id"].strip())
            cname = crow["product_category"].strip()
            ff_cat, ar_lbl = EEE_CATEGORY_TAXONOMY.get(cname, ("HOME_ELECTRONICS", cname))
            conn.execute(
              """
              INSERT INTO ora_eee_categories (product_category_id, product_category, fixflow_category_code, name_ar)
              VALUES (?, ?, ?, ?)
              ON CONFLICT(product_category_id) DO UPDATE SET
                product_category=excluded.product_category,
                fixflow_category_code=excluded.fixflow_category_code,
                name_ar=excluded.name_ar
              """,
              (cid, cname, ff_cat, ar_lbl),
            )
        conn.commit()

        with zf.open(meta["eee_csv"], "r") as raw_eee:
          reader = csv.reader(io.TextIOWrapper(raw_eee, encoding="utf-8-sig", errors="replace", newline=""))
          header = [h.strip() for h in next(reader)]
          if header != EXPECTED_COLUMNS:
            raise ValueError(f"Unexpected EEE header: {header}")

          buf: list[tuple[Any, ...]] = []
          for row in reader:
            if max_rows_per_file is not None and eee_proc >= max_rows_per_file:
              break
            if len(row) != 14 or not row[0].strip():
              malformed += 1
              continue
            eee_proc += 1
            tup, has_anom = _normalize_row_payload(row, release_id, is_eee=True)
            if has_anom:
              anomalies += 1
            buf.append(tup)
            if len(buf) >= chunk_size:
              ins, upd, sk = self._upsert_batch_eee(conn, buf)
              conn.commit()
              eee_ins += ins
              eee_upd += upd
              eee_skip += sk
              buf.clear()
          if buf:
            ins, upd, sk = self._upsert_batch_eee(conn, buf)
            conn.commit()
            eee_ins += ins
            eee_upd += upd
            eee_skip += sk
            buf.clear()

        with zf.open(meta["non_eee_csv"], "r") as raw_neee:
          reader = csv.reader(io.TextIOWrapper(raw_neee, encoding="utf-8-sig", errors="replace", newline=""))
          header = [h.strip() for h in next(reader)]
          if header != EXPECTED_COLUMNS:
            raise ValueError(f"Unexpected Non-EEE header: {header}")

          buf = []
          for row in reader:
            if max_rows_per_file is not None and neee_proc >= max_rows_per_file:
              break
            if len(row) != 14 or not row[0].strip():
              malformed += 1
              continue
            neee_proc += 1
            tup, has_anom = _normalize_row_payload(row, release_id, is_eee=False)
            if has_anom:
              anomalies += 1
            buf.append(tup)
            if len(buf) >= chunk_size:
              ins, upd, sk = self._upsert_batch_non_eee(conn, buf)
              conn.commit()
              neee_ins += ins
              neee_upd += upd
              neee_skip += sk
              buf.clear()
          if buf:
            ins, upd, sk = self._upsert_batch_non_eee(conn, buf)
            conn.commit()
            neee_ins += ins
            neee_upd += upd
            neee_skip += sk
            buf.clear()

      self._rebuild_aggregates(conn)

      actual_eee = conn.execute("SELECT COUNT(*) FROM ora_eee_repairs").fetchone()[0]
      actual_neee = conn.execute("SELECT COUNT(*) FROM ora_non_eee_repairs").fetchone()[0]
      conn.execute(
        """
        UPDATE ora_dataset_releases
        SET imported_eee_count = ?, imported_non_eee_count = ?
        WHERE release_id = ?
        """,
        (actual_eee, actual_neee, release_id),
      )

      elapsed = time.perf_counter() - start_t
      _, peak_bytes = tracemalloc.get_traced_memory()
      tracemalloc.stop()
      peak_mb = round(peak_bytes / (1024 * 1024), 2)

      conn.execute(
        """
        UPDATE ora_import_batches SET
          status = 'VERIFIED',
          eee_processed = ?, eee_inserted = ?, eee_updated = ?, eee_skipped_duplicate = ?,
          non_eee_processed = ?, non_eee_inserted = ?, non_eee_updated = ?, non_eee_skipped_duplicate = ?,
          anomalies_flagged = ?, malformed_rows = ?, elapsed_seconds = ?, peak_memory_mb = ?,
          finished_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now')
        WHERE batch_id = ?
        """,
        (
          eee_proc, eee_ins, eee_upd, eee_skip,
          neee_proc, neee_ins, neee_upd, neee_skip,
          anomalies, malformed, round(elapsed, 3), peak_mb,
          batch_id,
        ),
      )
      conn.commit()
      conn.execute("PRAGMA wal_checkpoint(TRUNCATE);")

    return ORAImportReport(
      batch_id=batch_id,
      release_id=release_id,
      environment=environment,
      db_path=str(db_path),
      archive_sha256=meta["archive_sha256"],
      archive_size_bytes=meta["archive_size"],
      eee_processed=eee_proc,
      eee_inserted=eee_ins,
      eee_updated=eee_upd,
      eee_skipped_duplicate=eee_skip,
      non_eee_processed=neee_proc,
      non_eee_inserted=neee_ins,
      non_eee_updated=neee_upd,
      non_eee_skipped_duplicate=neee_skip,
      anomalies_flagged=anomalies,
      malformed_rows=malformed,
      elapsed_seconds=round(elapsed, 3),
      peak_memory_mb=peak_mb,
      db_size_bytes=db_path.stat().st_size,
    )

  def verify_staging(self, db_path: Path, expected_eee: int = 416282, expected_non_eee: int = 203591) -> dict[str, Any]:
    """Run strict integrity, count, uniqueness, FTS5, and license checks on DB."""
    with self._connect(db_path) as conn:
      integrity = conn.execute("PRAGMA integrity_check;").fetchone()[0]
      fk_errors = conn.execute("PRAGMA foreign_key_check;").fetchall()
      eee_count = conn.execute("SELECT COUNT(*) FROM ora_eee_repairs").fetchone()[0]
      neee_count = conn.execute("SELECT COUNT(*) FROM ora_non_eee_repairs").fetchone()[0]
      eee_fts_count = conn.execute("SELECT COUNT(*) FROM ora_eee_repairs_fts").fetchone()[0]
      neee_fts_count = conn.execute("SELECT COUNT(*) FROM ora_non_eee_repairs_fts").fetchone()[0]
      cat_count = conn.execute("SELECT COUNT(*) FROM ora_eee_categories").fetchone()[0]
      release = conn.execute("SELECT * FROM ora_dataset_releases LIMIT 1").fetchone()
      overlap_ids = conn.execute(
        """
        SELECT COUNT(*) FROM ora_eee_repairs e
        JOIN ora_non_eee_repairs n ON n.id = e.id
        """
      ).fetchone()[0]

    checks = {
      "integrity_check": integrity,
      "foreign_key_errors": len(fk_errors),
      "eee_count": int(eee_count),
      "non_eee_count": int(neee_count),
      "eee_fts_count": int(eee_fts_count),
      "non_eee_fts_count": int(neee_fts_count),
      "eee_categories_count": int(cat_count),
      "cross_scope_id_overlap": int(overlap_ids),
      "license_code": release["license_code"] if release else "",
      "attribution_present": bool(release and "Open Repair Alliance" in release["attribution_text"]),
    }

    ok = (
      integrity == "ok"
      and len(fk_errors) == 0
      and eee_count == expected_eee
      and neee_count == expected_non_eee
      and eee_fts_count == expected_eee
      and neee_fts_count == expected_non_eee
      and cat_count == 40
      and overlap_ids == 0
      and checks["license_code"] == "CC-BY-SA-4.0"
      and checks["attribution_present"]
    )
    checks["passed"] = ok
    if not ok:
      raise RuntimeError(f"Staging verification failed: {checks}")
    return checks

  def promote_staging_to_production(
    self,
    staging_db: Path,
    production_db: Path,
    backup_dir: Path,
  ) -> dict[str, Any]:
    """Verify staging DB, snapshot existing production DB if present, and atomically promote."""
    verification = self.verify_staging(staging_db)
    backup_dir.mkdir(parents=True, exist_ok=True)
    backup_path: Path | None = None

    if production_db.exists():
      ts = time.strftime("%Y%m%dT%H%M%SZ", time.gmtime())
      backup_path = backup_dir / f"{production_db.stem}.{ts}.bak.sqlite"
      with self._connect(production_db) as old_conn:
        old_conn.execute("PRAGMA wal_checkpoint(TRUNCATE);")
      shutil.copy2(production_db, backup_path)

    with self._connect(staging_db) as st_conn:
      st_conn.execute("PRAGMA wal_checkpoint(TRUNCATE);")
      st_conn.execute("UPDATE ora_import_batches SET environment = 'PRODUCTION', status = 'PROMOTED' WHERE status = 'VERIFIED'")
      st_conn.commit()
      st_conn.execute("PRAGMA wal_checkpoint(TRUNCATE);")

    production_db.parent.mkdir(parents=True, exist_ok=True)
    tmp_target = production_db.with_suffix(".tmp_promote.sqlite")
    shutil.copy2(staging_db, tmp_target)
    os.replace(tmp_target, production_db)
    for suffix in ("-wal", "-shm"):
      sidecar = Path(str(production_db) + suffix)
      if sidecar.exists():
        sidecar.unlink()

    prod_verification = self.verify_staging(production_db)
    return {
      "promoted": True,
      "production_db": str(production_db),
      "production_size_bytes": production_db.stat().st_size,
      "backup_path": str(backup_path) if backup_path else None,
      "verification": prod_verification,
    }

  def rollback_production(self, production_db: Path, backup_path: Path) -> dict[str, Any]:
    """Restore production DB cleanly from verified backup snapshot or remove unbacked DB."""
    for suffix in ("-wal", "-shm"):
      sidecar = Path(str(production_db) + suffix)
      if sidecar.exists():
        sidecar.unlink()

    if backup_path.exists():
      tmp_target = production_db.with_suffix(".tmp_rollback.sqlite")
      shutil.copy2(backup_path, tmp_target)
      os.replace(tmp_target, production_db)
      return {"restored": True, "production_db": str(production_db), "from_backup": str(backup_path)}
    else:
      if production_db.exists():
        production_db.unlink()
      return {"restored": False, "removed_new_db": True, "production_db": str(production_db)}
