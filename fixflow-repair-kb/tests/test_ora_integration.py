"""Tests for Open Repair Alliance (ORA) isolated KB ingestion, search, isolation, idempotency, and rollback."""

from __future__ import annotations

import csv
import io
import json
import sqlite3
import tempfile
import unittest
import zipfile
from pathlib import Path

from kb_engine.ora_ingestor import ORAIngestor
from kb_engine.ora_store import ORAKnowledgeStore


def _build_sample_ora_zip(dest: Path) -> Path:
  tableschema = {
    "profile": "tabular-data-package",
    "title": "Open Repair Data test fixture",
    "licenses": [
      {
        "name": "CC-BY-SA-4.0",
        "title": "Creative Commons Attribution Share-Alike 4.0",
        "path": "https://creativecommons.org/licenses/by-sa/4.0/",
      }
    ],
  }
  cats_csv = (
    "product_category_id,product_category\n"
    + "\n".join(
      [f"{i},{name}" for i, name in enumerate(
        [
          "Aircon/dehumidifier", "Battery/charger/adapter", "Decorative or safety lights",
          "Desktop computer", "Digital compact camera", "DSLR/video camera", "Fan",
          "Flat screen", "Hair & beauty item", "Handheld entertainment device",
          "Headphones", "Hi-Fi integrated", "Hi-Fi separates", "Kettle", "Lamp",
          "Laptop", "Large home electrical", "Misc", "Mobile", "Musical instrument",
          "Paper shredder", "PC accessory", "Portable radio", "Power tool",
          "Printer/scanner", "Projector", "Sewing machine", "Small home electrical",
          "Small kitchen item", "Tablet", "Toaster", "Toy",
          "TV and gaming-related accessories", "Vacuum", "Watch/clock", "Coffee maker",
          "Food processor", "Games console", "Hair dryer", "Iron",
        ],
        start=1,
      )]
    )
    + "\n"
  )
  header = [
    "id", "data_provider", "country", "partner_product_category",
    "product_category", "product_category_id", "brand", "year_of_manufacture",
    "product_age", "repair_status", "repair_barrier_if_end_of_life",
    "group_identifier", "event_date", "problem",
  ]
  eee_rows = [
    ["anstiftung_1001", "anstiftung", "DEU", "Laptop", "Laptop", "16", "Lenovo", "2019", "7", "Fixed", "", "grp1", "2026-05-10", "USB-C charging port solder joint reflowed"],
    ["restart_2002", "The Restart Project", "GBR", "Mobile", "Mobile", "19", "Apple", "1850", "176", "End of life", "Spare parts not available", "grp2", "2026-04-02", "No power after drop; battery swollen"],
    ["rc_3003", "Repair Café International", "NLD", "Vacuum", "Vacuum", "34", "Unknown", "", "", "Repairable", "", "grp3", "2026-03-14", ""],
  ]
  non_eee_rows = [
    ["rc_ne_9001", "Repair Café International", "NLD", "Textile", "Unpowered - Textile", "0", "Unknown", "", "", "Fixed", "", "grp3", "2026-03-14", "Zipper slider replaced on winter jacket"],
    ["restart_ne_9002", "The Restart Project", "GBR", "Bicycle", "Unpowered - Bicycle", "0", "Brompton", "2015", "11", "Fixed", "", "grp2", "2026-05-01", "Rear brake cable tension adjusted"],
  ]

  def to_csv(rows: list[list[str]]) -> bytes:
    buf = io.StringIO()
    w = csv.writer(buf, lineterminator="\n")
    w.writerow(header)
    w.writerows(rows)
    return buf.getvalue().encode("utf-8")

  with zipfile.ZipFile(dest, "w", compression=zipfile.ZIP_DEFLATED) as zf:
    zf.writestr("tableschema.json", json.dumps(tableschema))
    zf.writestr("OpenRepairData_v0.3_Product_Categories_eee.csv", cats_csv)
    zf.writestr("OpenRepairData_v0.3_aggregate_202607_eee.csv", to_csv(eee_rows))
    zf.writestr("OpenRepairData_v0.3_aggregate_202607_non-eee.csv", to_csv(non_eee_rows))
  return dest


class ORAIntegrationTests(unittest.TestCase):
  def setUp(self) -> None:
    self.tmpdir = tempfile.TemporaryDirectory()
    self.root = Path(self.tmpdir.name)
    self.zip_path = _build_sample_ora_zip(self.root / "ora_sample.zip")
    self.staging_db = self.root / "ora_staging.sqlite"
    self.prod_db = self.root / "open_repair_kb.sqlite"
    self.backup_dir = self.root / "backups"
    self.ingestor = ORAIngestor()

  def tearDown(self) -> None:
    self.tmpdir.cleanup()

  def test_ingest_anomaly_preservation_and_idempotency(self) -> None:
    rep1 = self.ingestor.ingest_zip(self.zip_path, self.staging_db, environment="STAGING", chunk_size=2)
    self.assertEqual(rep1.eee_inserted, 3)
    self.assertEqual(rep1.non_eee_inserted, 2)
    self.assertEqual(rep1.anomalies_flagged, 1)
    self.assertEqual(rep1.malformed_rows, 0)

    with sqlite3.connect(self.staging_db) as conn:
      conn.row_factory = sqlite3.Row
      odd = conn.execute("SELECT * FROM ora_eee_repairs WHERE id = 'restart_2002'").fetchone()
      self.assertIsNotNone(odd)
      self.assertEqual(odd["year_of_manufacture"], "1850")
      self.assertEqual(odd["year_anomaly_flag"], 1)
      self.assertEqual(odd["product_age"], "176")
      self.assertEqual(odd["age_anomaly_flag"], 1)

      unk = conn.execute("SELECT * FROM ora_eee_repairs WHERE id = 'rc_3003'").fetchone()
      self.assertEqual(unk["brand_is_unknown"], 1)
      self.assertEqual(unk["problem_is_missing"], 1)

      cols = {r[1] for r in conn.execute("PRAGMA table_info(ora_eee_repairs)").fetchall()}
      self.assertFalse({"customer_name", "phone_number", "mobile_no", "email", "imei"}.intersection(cols))

    rep2 = self.ingestor.ingest_zip(self.zip_path, self.staging_db, environment="STAGING", chunk_size=2)
    self.assertEqual(rep2.eee_inserted, 0)
    self.assertEqual(rep2.eee_updated, 0)
    self.assertEqual(rep2.eee_skipped_duplicate, 3)
    self.assertEqual(rep2.non_eee_inserted, 0)
    self.assertEqual(rep2.non_eee_skipped_duplicate, 2)

  def test_strict_eee_non_eee_separation_search_and_ai_evidence(self) -> None:
    self.ingestor.ingest_zip(self.zip_path, self.staging_db, environment="STAGING")
    store = ORAKnowledgeStore(self.staging_db)

    eee_res = store.search(query="zipper", scope="EEE")
    self.assertEqual(eee_res["total_matching"], 0)

    non_eee_res = store.search(query="zipper", scope="NON_EEE")
    self.assertEqual(non_eee_res["total_matching"], 1)
    self.assertEqual(non_eee_res["results"][0]["product_category"], "Unpowered - Textile")

    laptop_res = store.search(query="charging", scope="EEE", product_category="Laptop", brand="Lenovo", country="DEU", repair_status="Fixed")
    self.assertEqual(laptop_res["total_matching"], 1)
    self.assertEqual(laptop_res["fixed_rate_pct"], 100.0)
    self.assertEqual(laptop_res["attribution"]["license_code"], "CC-BY-SA-4.0")

    ev = store.build_ai_evidence_context(device_category="Mobile", brand="Apple", symptom_query="power")
    self.assertEqual(ev["evidence_nature"], "HISTORICAL_COMMUNITY_REPAIR_RECORDS_ONLY")
    self.assertEqual(ev["matched_records_count"], 1)
    self.assertEqual(ev["top_end_of_life_barriers"][0]["barrier"], "Spare parts not available")

  def test_promotion_and_rollback(self) -> None:
    self.ingestor.ingest_zip(self.zip_path, self.staging_db, environment="STAGING")
    check = self.ingestor.verify_staging(self.staging_db, expected_eee=3, expected_non_eee=2)
    self.assertTrue(check["passed"])

    self.ingestor.ingest_zip(self.zip_path, self.prod_db, environment="PRODUCTION")
    with sqlite3.connect(self.prod_db) as conn:
      conn.execute("DELETE FROM ora_eee_repairs WHERE id = 'rc_3003'")
      conn.commit()
      self.assertEqual(conn.execute("SELECT COUNT(*) FROM ora_eee_repairs").fetchone()[0], 2)

    self.ingestor.verify_staging = lambda p, **kw: ORAIngestor.verify_staging(self.ingestor, p, expected_eee=3, expected_non_eee=2)
    prom = self.ingestor.promote_staging_to_production(self.staging_db, self.prod_db, self.backup_dir)
    self.assertTrue(prom["promoted"])
    self.assertIsNotNone(prom["backup_path"])

    with sqlite3.connect(self.prod_db) as conn:
      self.assertEqual(conn.execute("SELECT COUNT(*) FROM ora_eee_repairs").fetchone()[0], 3)

    rb = self.ingestor.rollback_production(self.prod_db, Path(prom["backup_path"]))
    self.assertTrue(rb["restored"])
    with sqlite3.connect(self.prod_db) as conn:
      self.assertEqual(conn.execute("SELECT COUNT(*) FROM ora_eee_repairs").fetchone()[0], 2)


if __name__ == "__main__":
  unittest.main()
