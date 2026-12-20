"""Independent technical audit & scale-readiness tests for FixFlow Repair Knowledge Base."""

from __future__ import annotations

import json
import sqlite3
import tempfile
import time
import unittest
from pathlib import Path

from kb_engine.db import KnowledgeBaseDB
from kb_engine.ingestor import BundleIngestor
from kb_engine.scope_guard import LicensePolicyError, ScopeViolationError


KB_ROOT = Path(__file__).resolve().parent.parent


def _ephemeral_source(src_id: str = "src_lab_01", license_code: str = "INTERNAL-WORKSHOP-ORIGINAL") -> dict:
  return {
    "id": src_id,
    "title_en": "Internal Power Rail Verification Log",
    "title_ar": "سجل فحص خطوط التغذية الداخلي",
    "source_type": "LAB_VERIFIED_CASE",
    "publisher_name": "FixFlow Lab",
    "source_url": f"internal://lab/{src_id}",
    "publication_date": "2026-12-12",
    "retrieved_at": "2026-12-12T10:00:00Z",
    "license_code": license_code,
    "commercial_clearance_status": "VERIFIED",
  }


class TestFixFlowRepairKBAudit(unittest.TestCase):
  def setUp(self) -> None:
    self.tmp_dir = tempfile.TemporaryDirectory()
    self.db_path = Path(self.tmp_dir.name) / "audit_kb.sqlite"
    self.db = KnowledgeBaseDB(self.db_path)
    self.db.initialize()
    self.ingestor = BundleIngestor(self.db)

  def tearDown(self) -> None:
    self.tmp_dir.cleanup()

  def test_01_schema_integrity_foreign_keys_indexes_and_idempotent_migrations(self) -> None:
    second_run = self.db.initialize()
    self.assertEqual(second_run, [])

    tables = set(self.db.list_tables())
    expected = {
      "schema_migrations",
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
      "fault_cases_fts",
      "device_models_fts",
      "technical_documents_fts",
    }
    self.assertTrue(expected.issubset(tables))

    with self.db.connect() as conn:
      self.assertEqual(conn.execute("PRAGMA integrity_check").fetchone()[0], "ok")
      self.assertEqual(conn.execute("PRAGMA foreign_key_check").fetchall(), [])
      indexes = {
        r["name"]
        for r in conn.execute("SELECT name FROM sqlite_master WHERE type='index'").fetchall()
      }
      self.assertIn("idx_fault_revisions_fault", indexes)
      self.assertIn("idx_models_board", indexes)
      self.assertIn("idx_root_causes_certainty", indexes)
      self.assertIn("idx_faults_verified_severity", indexes)
      views = {
        r["name"]
        for r in conn.execute("SELECT name FROM sqlite_master WHERE type='view'").fetchall()
      }
      self.assertIn("v_verified_fault_playbooks", views)
      self.assertIn("v_fault_subsystem_rollup", views)

    stats = self.db.stats()
    self.assertEqual(stats["schema_version"], 4)
    self.assertEqual(stats["counts"]["device_categories"], 6)
    self.assertEqual(stats["counts"]["fault_cases"], 0)
    self.assertEqual(stats["counts"]["device_models"], 0)
    self.assertEqual(stats["counts"]["sources"], 0)

  def test_02_empty_templates_validate_cleanly(self) -> None:
    with self.db.connect() as conn:
      codes = set(self.db.get_commercial_license_map(conn).keys())
    for tpl in ("kb_bundle.template.json", "service_manual.template.json"):
      bundle = self.ingestor.load_json_file(KB_ROOT / "templates" / tpl)
      self.ingestor.validate_bundle(bundle, codes)

  def test_03_scope_and_license_blocking_on_insert_and_update(self) -> None:
    for banned in ("Arduino Uno", "ESP32 DevKit", "Raspberry Pi 4", "Breadboard DIY"):
      bad_bundle = {
        "bundle_version": "1.0",
        "sources": [_ephemeral_source()],
        "brands": [{"id": "b_bad", "slug": "bad", "name_en": banned, "name_ar": banned}],
      }
      with self.assertRaises(ScopeViolationError):
        self.ingestor.ingest_bundle(bad_bundle)

    with self.db.connect() as conn:
      with self.assertRaises(sqlite3.IntegrityError):
        conn.execute(
          "INSERT INTO brands (id, slug, name_en, name_ar) VALUES ('b1', 'arduino', 'Arduino', 'أردوينو')"
        )
      conn.execute(
        "INSERT INTO brands (id, slug, name_en, name_ar) VALUES ('b_ok', 'oem-ok', 'ValidOEM', 'شركة صالحة')"
      )
      with self.assertRaises(sqlite3.IntegrityError):
        conn.execute("UPDATE brands SET name_en = 'Arduino Pro' WHERE id = 'b_ok'")

      with self.assertRaises(sqlite3.IntegrityError):
        conn.execute(
          """
          INSERT INTO sources (
            id, title_en, title_ar, source_type, publisher_name, source_url,
            retrieved_at, license_id, commercial_clearance_status
          ) VALUES (
            's_nc', 'Blocked', 'محظور', 'OPEN_REPAIR_DOC', 'Pub',
            'https://example.com/nc', '2026-12-12T00:00:00Z',
            'lic_non_commercial_restricted', 'VERIFIED'
          )
          """
        )

  def test_04_malicious_oversized_corrupted_json_and_atomic_rollback(self) -> None:
    big_file = Path(self.tmp_dir.name) / "oversized.json"
    big_file.write_text("{}", encoding="utf-8")
    tiny_cap_ingestor = BundleIngestor(self.db, max_file_bytes=1)
    with self.assertRaises(ValueError):
      tiny_cap_ingestor.load_json_file(big_file)

    nan_file = Path(self.tmp_dir.name) / "nan.json"
    nan_file.write_text('{"bundle_version": "1.0", "sources": [], "x": NaN}', encoding="utf-8")
    with self.assertRaises(ValueError):
      self.ingestor.load_json_file(nan_file)

    with self.assertRaises(ValueError):
      self.ingestor.ingest_bundle({"bundle_version": "1.0", "sources": [], "rogue_key": 123})

    with self.assertRaises(ValueError):
      self.ingestor.ingest_bundle({
        "bundle_version": "1.0",
        "sources": [_ephemeral_source()],
        "technical_documents": [{
          "id": "doc_evil",
          "doc_type": "SCHEMATIC",
          "title_en": "Test Doc",
          "title_ar": "وثيقة",
          "category_code": "LAPTOPS_COMPUTERS",
          "file_format": "PDF",
          "file_path_or_ref": "../../etc/passwd",
          "source_id": "src_lab_01",
        }],
      })

    bundle_1 = {
      "bundle_version": "1.0",
      "sources": [_ephemeral_source("src_atomic_1")],
      "fault_cases": [{
        "id": "f_atomic_1",
        "fault_code": "KB-AT-001",
        "category_code": "BOARD_POWER_IC_SUBSYSTEMS",
        "title_en": "Primary Rail Short",
        "title_ar": "قصر في خط التغذية الرئيسي",
        "summary_en": "Main rail low resistance.",
        "summary_ar": "مقاومة منخفضة على الخط الرئيسي.",
        "severity": "HIGH",
        "repair_difficulty": "LEVEL_3_MICROSOLDERING",
        "source_id": "src_atomic_1",
      }],
    }
    self.ingestor.ingest_bundle(bundle_1)

    bundle_partial_fail = {
      "bundle_version": "1.0",
      "sources": [_ephemeral_source("src_atomic_2")],
      "brands": [{"id": "b_rollback", "slug": "rollback-oem", "name_en": "RollbackOEM", "name_ar": "تراجع"}],
      "fault_cases": [{
        "id": "f_atomic_different_id",
        "fault_code": "KB-AT-001",
        "category_code": "BOARD_POWER_IC_SUBSYSTEMS",
        "title_en": "Conflicting Duplicate Code",
        "title_ar": "تعارض كود مكرر",
        "summary_en": "Must trigger full rollback.",
        "summary_ar": "يجب التراجع عن كامل العملية.",
        "severity": "MEDIUM",
        "repair_difficulty": "LEVEL_2_BOARD_BASIC",
        "source_id": "src_atomic_2",
      }],
    }
    with self.assertRaises(sqlite3.IntegrityError):
      self.ingestor.ingest_bundle(bundle_partial_fail)

    counts = self.db.stats()["counts"]
    self.assertEqual(counts["sources"], 1)
    self.assertEqual(counts["brands"], 0)
    self.assertEqual(counts["fault_cases"], 1)

  def test_05_certainty_levels_revision_tracking_and_bilingual_fts5_precision(self) -> None:
    initial_bundle = {
      "bundle_version": "1.0",
      "sources": [_ephemeral_source("src_v1")],
      "brands": [{"id": "br_1", "slug": "apex-oem", "name_en": "ApexOEM", "name_ar": "أبيكس"}],
      "device_models": [{
        "id": "mod_1",
        "brand_id": "br_1",
        "category_code": "LAPTOPS_COMPUTERS",
        "model_name": "ProBook X1",
        "model_code": "PBX1-2026",
        "board_number": "LA-8842P",
        "soc_or_chipset": "SoC-Z9",
        "pmic_or_charging_ic": "BQ25713",
        "source_id": "src_v1",
      }],
      "fault_cases": [{
        "id": "flt_1",
        "fault_code": "KB-CHG-101",
        "category_code": "BOARD_POWER_IC_SUBSYSTEMS",
        "brand_id": "br_1",
        "model_id": "mod_1",
        "subsystem_code": "CHARGING_PD",
        "title_en": "No USB-C Charging on BQ25713",
        "title_ar": "توقف الشحن عبر منفذ USB-C",
        "summary_en": "Adapter stuck at 5V.",
        "summary_ar": "ثبات الشاحن عند 5 فولت.",
        "severity": "HIGH",
        "repair_difficulty": "LEVEL_3_MICROSOLDERING",
        "evidence_level": "DIAGNOSTIC_GUIDANCE",
        "source_id": "src_v1",
        "symptoms": [{
          "id": "sym_1",
          "symptom_en": "No charge LED",
          "symptom_ar": "عدم إضاءة مؤشر الشحن",
          "symptom_type": "CHARGING",
          "source_id": "src_v1",
        }],
        "root_causes": [
          {
            "id": "rc_confirmed",
            "cause_en": "Blown input protection MOSFET",
            "cause_ar": "تلف موسفت الحماية الرئيسي",
            "component_designator": "PQ101",
            "rail_or_line_name": "VIN_20V",
            "probability_rank": 1,
            "certainty_level": "LAB_VERIFIED_CAUSE",
            "confidence_percent": 95,
            "is_confirmed_by_measurement": True,
            "source_id": "src_v1",
          },
          {
            "id": "rc_hypothesis",
            "cause_en": "Possible BQ25713 charge IC internal fault",
            "cause_ar": "احتمال تلف آيسي الشحن BQ25713",
            "component_designator": "PU201",
            "rail_or_line_name": "REGN_6V",
            "probability_rank": 2,
            "certainty_level": "DIAGNOSTIC_HYPOTHESIS",
            "confidence_percent": 40,
            "is_confirmed_by_measurement": False,
            "source_id": "src_v1",
          },
        ],
        "diagnostic_steps": [
          {
            "id": "d_1",
            "step_order": 1,
            "title_en": "Check VIN_20V fuse",
            "title_ar": "فحص فيوز التغذية",
            "instruction_en": "Measure continuity",
            "instruction_ar": "قياس التوصيل",
            "test_point": "PF101",
            "evidence_classification": "OEM_TEST_SPEC",
            "source_id": "src_v1",
          },
          {
            "id": "d_2",
            "step_order": 2,
            "title_en": "Check REGN rail",
            "title_ar": "فحص خط REGN",
            "instruction_en": "Measure 6V LDO",
            "instruction_ar": "قياس 6 فولت",
            "test_point": "PC204",
            "evidence_classification": "HYPOTHESIS_TEST",
            "source_id": "src_v1",
          },
        ],
        "repair_procedures": [{
          "id": "r_1",
          "step_order": 1,
          "action_en": "Replace PQ101",
          "action_ar": "استبدال الموسفت PQ101",
          "source_id": "src_v1",
        }],
      }],
    }
    self.ingestor.ingest_bundle(initial_bundle)

    self.assertEqual(len(self.db.search_faults("شحن", lang="ar")), 1)
    self.assertEqual(len(self.db.search_faults("الشاحن", lang="ar")), 1)
    self.assertEqual(len(self.db.search_faults("LA-8842P", lang="en")), 1)
    self.assertEqual(len(self.db.search_faults("BQ25713", lang="en")), 1)
    self.assertEqual(len(self.db.search_faults("PF101", lang="en")), 1)
    self.assertEqual(len(self.db.search_models("PBX1-2026")), 1)

    correction_bundle = {
      "bundle_version": "1.0",
      "sources": [_ephemeral_source("src_v2_oem", "OEM-COMMERCIAL-AUTHORIZED")],
      "fault_cases": [{
        "id": "flt_1",
        "fault_code": "KB-CHG-101",
        "category_code": "BOARD_POWER_IC_SUBSYSTEMS",
        "brand_id": "br_1",
        "model_id": "mod_1",
        "subsystem_code": "CHARGING_PD",
        "title_en": "No USB-C Charging on BQ25713 (OEM Confirmed)",
        "title_ar": "توقف الشحن عبر منفذ USB-C (إصلاح مؤكد)",
        "summary_en": "Confirmed OEM service bulletin revision.",
        "summary_ar": "تحديث نشرة صيانة رسمية مؤكدة.",
        "severity": "HIGH",
        "repair_difficulty": "LEVEL_3_MICROSOLDERING",
        "evidence_level": "CONFIRMED_OEM_BULLETIN",
        "revision_notes": "Confirmed by OEM bulletin & swapped diagnostic order",
        "source_id": "src_v2_oem",
        "diagnostic_steps": [
          {
            "id": "d_2",
            "step_order": 1,
            "title_en": "Check REGN rail first",
            "title_ar": "فحص خط REGN أولًا",
            "instruction_en": "Measure 6V LDO",
            "instruction_ar": "قياس 6 فولت",
            "test_point": "PC204",
            "evidence_classification": "OEM_TEST_SPEC",
            "source_id": "src_v2_oem",
          },
          {
            "id": "d_1",
            "step_order": 2,
            "title_en": "Check VIN_20V fuse",
            "title_ar": "فحص فيوز التغذية",
            "instruction_en": "Measure continuity",
            "instruction_ar": "قياس التوصيل",
            "test_point": "PF101",
            "evidence_classification": "OEM_TEST_SPEC",
            "source_id": "src_v2_oem",
          },
        ],
      }],
    }
    rep = self.ingestor.ingest_bundle(correction_bundle)
    self.assertEqual(rep.fault_cases_revised, 1)

    detail = self.db.get_fault_detail("flt_1")
    self.assertIsNotNone(detail)
    assert detail is not None
    self.assertEqual(detail["revision_number"], 2)
    self.assertEqual(detail["evidence_level"], "CONFIRMED_OEM_BULLETIN")
    self.assertEqual(len(detail["revision_history"]), 2)
    self.assertEqual(detail["revision_history"][0]["change_type"], "SOURCE_UPDATED")
    self.assertEqual(detail["revision_history"][0]["previous_source_id"], "src_v1")
    self.assertEqual(detail["revision_history"][0]["new_source_id"], "src_v2_oem")
    self.assertEqual(detail["diagnostic_steps"][0]["id"], "d_2")
    self.assertEqual(detail["root_causes"][0]["certainty_level"], "LAB_VERIFIED_CAUSE")
    self.assertEqual(detail["root_causes"][1]["certainty_level"], "DIAGNOSTIC_HYPOTHESIS")

  def test_06_bulk_scale_benchmark_thousands_of_records_in_temp_db(self) -> None:
    total_faults = 2000
    total_models = 2000
    total_docs = 500

    bulk_bundle = {
      "bundle_version": "1.0",
      "sources": [_ephemeral_source("src_bulk")],
      "brands": [
        {"id": f"br_{i}", "slug": f"oem-{i}", "name_en": f"OEMBrand{i}", "name_ar": f"علامة{i}"}
        for i in range(10)
      ],
      "device_models": [
        {
          "id": f"mod_{i}",
          "brand_id": f"br_{i % 10}",
          "category_code": "SMARTPHONES_TABLETS" if i % 2 == 0 else "LAPTOPS_COMPUTERS",
          "model_name": f"Device Series {i}",
          "model_code": f"M-{1000 + i}",
          "board_number": f"PCB-REV-{i}",
          "soc_or_chipset": "SnapCore-8",
          "pmic_or_charging_ic": "PM8550" if i % 3 == 0 else "SN2611",
          "source_id": "src_bulk",
        }
        for i in range(total_models)
      ],
      "fault_cases": [
        {
          "id": f"flt_{i}",
          "fault_code": f"KB-BLK-{i:05d}",
          "category_code": "BOARD_POWER_IC_SUBSYSTEMS",
          "brand_id": f"br_{i % 10}",
          "model_id": f"mod_{i}",
          "subsystem_code": "PMIC",
          "title_en": f"PMIC Buck Rail Failure Case {i}",
          "title_ar": f"عطل منظم جهد الطاقة الرئيسي رقم {i}",
          "summary_en": "Buck converter output droop under load.",
          "summary_ar": "هبوط جهد الخرج تحت الحمل في دائرة الباور.",
          "severity": "HIGH",
          "repair_difficulty": "LEVEL_3_MICROSOLDERING",
          "evidence_level": "CONFIRMED_CASE" if i % 2 == 0 else "DIAGNOSTIC_GUIDANCE",
          "source_id": "src_bulk",
          "symptoms": [{
            "id": f"sym_{i}",
            "symptom_en": "Boot loop at 400mA",
            "symptom_ar": "إعادة تشغيل مستمرة عند سحب 400 مللي أمبير",
            "symptom_type": "POWER",
            "source_id": "src_bulk",
          }],
          "root_causes": [{
            "id": f"rc_{i}",
            "cause_en": "Degraded output coil or PMIC ball crack",
            "cause_ar": "تلف ملف الخرج أو فصل لحام المعالج",
            "component_designator": f"L{i}",
            "rail_or_line_name": f"VDD_CORE_{i % 5}",
            "certainty_level": "HIGH_PROBABILITY_HYPOTHESIS",
            "confidence_percent": 75,
            "source_id": "src_bulk",
          }],
          "diagnostic_steps": [{
            "id": f"dg_{i}",
            "step_order": 1,
            "title_en": "Thermal scan PMIC",
            "title_ar": "فحص حراري لمنظم الطاقة",
            "instruction_en": "Inject 1V current limited",
            "instruction_ar": "حقن 1 فولت مع تحديد التيار",
            "test_point": f"TP{i}",
            "source_id": "src_bulk",
          }],
          "repair_procedures": [{
            "id": f"rp_{i}",
            "step_order": 1,
            "action_en": "Reball or replace PMIC",
            "action_ar": "إعادة شبلنة أو تغيير آيسي الباور",
            "source_id": "src_bulk",
          }],
        }
        for i in range(total_faults)
      ],
      "technical_documents": [
        {
          "id": f"doc_{i}",
          "doc_type": "SCHEMATIC",
          "title_en": f"Motherboard Schematic PCB-REV-{i}",
          "title_ar": f"مخطط اللوحة الأم PCB-REV-{i}",
          "category_code": "LAPTOPS_COMPUTERS",
          "brand_id": f"br_{i % 10}",
          "model_id": f"mod_{i}",
          "file_format": "PDF",
          "file_path_or_ref": f"schematics_metadata/pcb_{i}.pdf",
          "language_code": "bilingual",
          "source_id": "src_bulk",
        }
        for i in range(total_docs)
      ],
    }

    t0 = time.perf_counter()
    report = self.ingestor.ingest_bundle(bulk_bundle)
    ingest_sec = time.perf_counter() - t0

    self.assertEqual(report.fault_cases_upserted, total_faults)
    self.assertEqual(report.models_upserted, total_models)
    self.assertEqual(report.technical_documents_upserted, total_docs)
    # 12,500+ total rows should ingest quickly (< 15s even on constrained container)
    self.assertLess(ingest_sec, 15.0)

    t1 = time.perf_counter()
    ar_results = self.db.search_faults("منظم الطاقة", lang="ar", limit=20)
    ar_ms = (time.perf_counter() - t1) * 1000.0
    self.assertEqual(len(ar_results), 20)
    self.assertLess(ar_ms, 200.0)

    t2 = time.perf_counter()
    model_results = self.db.search_faults("PCB-REV-1450", lang="en", limit=10)
    model_ms = (time.perf_counter() - t2) * 1000.0
    self.assertEqual(len(model_results), 1)
    self.assertEqual(model_results[0]["fault_code"], "KB-BLK-01450")
    self.assertLess(model_ms, 200.0)

    doc_results = self.db.search_documents("PCB-REV-450", limit=10)
    self.assertEqual(len(doc_results), 1)

    print(
      f"\n[SCALE_BENCHMARK] ingested 2000 models + 2000 faults + 8000 child rows + 500 docs "
      f"in {ingest_sec:.3f}s | AR FTS5={ar_ms:.2f}ms | ModelCode FTS5={model_ms:.2f}ms"
    )

  def test_07_adversarial_fts5_injection_diacritics_and_wal_mode(self) -> None:
    bundle = {
      "bundle_version": "1.0",
      "sources": [_ephemeral_source("src_adv")],
      "fault_cases": [{
        "id": "f_adv_1",
        "fault_code": "KB-ADV-001",
        "category_code": "BOARD_POWER_IC_SUBSYSTEMS",
        "title_en": "PPBUS_G3H Short Circuit Protection",
        "title_ar": "عطل قصر في خط التغذية الرئيسي",
        "summary_en": "Main power rail draws 3A under 1V injection.",
        "summary_ar": "سحب تيار 3 أمبير عند حقن 1 فولت على الخط الرئيسي.",
        "severity": "CRITICAL",
        "repair_difficulty": "LEVEL_3_MICROSOLDERING",
        "source_id": "src_adv",
      }],
    }
    self.ingestor.ingest_bundle(bundle)

    self.assertEqual(len(self.db.search_faults("تَغْذِيَة", lang="ar")), 1)
    self.assertEqual(len(self.db.search_faults("أمبير", lang="ar")), 1)
    self.assertEqual(len(self.db.search_faults("امبير", lang="ar")), 1)
    for adversarial in (
      "",
      "   ",
      "***",
      "NEAR(a b) OR \"unclosed quote",
      "title_en:NOT OR AND ()",
      "'; DROP TABLE fault_cases;--",
      "<script>alert(1)</script>",
      "ppbus\"*)",
    ):
      res = self.db.search_faults(adversarial, lang="en")
      self.assertIsInstance(res, list)

    with self.db.connect() as conn:
      mode = conn.execute("PRAGMA journal_mode;").fetchone()[0]
      self.assertEqual(str(mode).lower(), "wal")
      sync_mode = conn.execute("PRAGMA synchronous;").fetchone()[0]
      self.assertIn(int(sync_mode), (1, 2))


if __name__ == "__main__":
  unittest.main()
