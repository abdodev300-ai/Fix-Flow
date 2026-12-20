import sys
import tempfile
import unittest
from pathlib import Path

TOOLS_DIR = Path(__file__).resolve().parent
if str(TOOLS_DIR) not in sys.path:
  sys.path.insert(0, str(TOOLS_DIR))

import engineering_hygiene_audit as audit  # noqa: E402


class EngineeringHygieneAuditTest(unittest.TestCase):

  def test_audit_passes_with_zero_comments_zero_bang_bang_zero_empty_catch_and_zero_leaks(self) -> None:
    report = audit.run_audit()
    self.assertEqual(report["non_url_line_comments"], 0)
    self.assertEqual(report["ai_smell_comments"], 0)
    self.assertEqual(report["non_null_assertions"], 0)
    self.assertEqual(report["empty_catch_blocks"], 0)
    self.assertEqual(report["forbidden_brand_leaks"], [])
    self.assertGreaterEqual(report["java_file_count"], 1)
    self.assertGreaterEqual(report["kotlin_file_count"], 90)
    self.assertGreaterEqual(report["knowledge_asset_counts"]["fixflow_fault_codes_db.json"], 36)
    self.assertGreaterEqual(report["knowledge_asset_counts"]["fixflow_repairability_db.json"], 1400)
    self.assertGreaterEqual(report["knowledge_asset_counts"]["fixflow_hardware_ids_db.json"], 1500)
    self.assertGreaterEqual(report["knowledge_asset_counts"]["fixflow_refurbished_market_db.json"], 200)
    self.assertGreaterEqual(report["knowledge_asset_counts"]["dataset_provenance.json"], 5)

  def test_detector_flags_synthetic_bang_bang_comment_empty_catch_and_brand_leak(self) -> None:
    with tempfile.TemporaryDirectory() as tmp:
      root = Path(tmp)
      bad_kt = root / "BadFixture.kt"
      bad_kt.write_text(
        "// 1. Trivial step\n"
        "fun test(x: String?) {\n"
        "  try { println(x!!) } catch (e: Exception) {}\n"
        "}\n"
        "val leak = \"Powered by ChatGPT\"\n",
        encoding="utf-8",
      )
      metrics = audit.inspect_source_tree(root)
      self.assertEqual(len(metrics), 1)
      m = metrics[0]
      self.assertEqual(m.comment_lines, 1)
      self.assertEqual(m.ai_smell_comments, 1)
      self.assertEqual(m.non_null_assertions, 1)
      self.assertEqual(m.empty_catch_blocks, 1)
      leaks = audit.scan_forbidden_brand_leaks([bad_kt])
      self.assertEqual(len(leaks), 1)


if __name__ == "__main__":
  unittest.main()
