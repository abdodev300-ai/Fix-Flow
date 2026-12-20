#!/usr/bin/env python3
"""Static architecture, hygiene, i18n, and knowledge-asset auditor for FixFlow."""

from __future__ import annotations

import json
import re
import sys
from dataclasses import asdict, dataclass
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MAIN_JAVA_ROOT = ROOT / "app" / "src" / "main" / "java"
ASSETS_KB_ROOT = ROOT / "app" / "src" / "main" / "assets" / "knowledge"
WEBSITE_HTML = ROOT / "FixFlow-Website" / "index.html"

AI_SMELL_COMMENT_RE = re.compile(
  r"//\s*(?:[0-9]+\.|Header\b|Messages stream\b|Step [0-9]+|TODO\b|FIXME\b|Helper\b)",
)
EMPTY_CATCH_RE = re.compile(r"catch\s*\([^)]*\)\s*\{\s*\}")
URL_PREFIX_RE = re.compile(r"https?://")
FORBIDDEN_UI_BRAND_RE = re.compile(
  r"\b(chatgpt|openai|claude|anthropic|bard|copilot|jumanai)\b|fixflow\s+atlas|عَوْن|مساعد عون|جوماناي",
  re.IGNORECASE,
)


@dataclass
class SourceFileMetric:
  path: str
  lines: int
  comment_lines: int
  non_null_assertions: int
  ai_smell_comments: int
  empty_catch_blocks: int


def count_non_url_line_comments(lines: list[str]) -> int:
  count = 0
  for ln in lines:
    stripped = ln.lstrip()
    if stripped.startswith("//"):
      count += 1
      continue
    cleaned = URL_PREFIX_RE.sub("", ln)
    if "//" in cleaned and not re.search(r'"[^"]*//[^"]*"', cleaned):
      count += 1
  return count


def inspect_source_tree(source_root: Path) -> list[SourceFileMetric]:
  metrics: list[SourceFileMetric] = []
  for ext in ("*.kt", "*.java"):
    for path in sorted(source_root.rglob(ext)):
      text = path.read_text(encoding="utf-8")
      lines = text.splitlines()
      comment_count = count_non_url_line_comments(lines)
      bang_bang = text.count("!!")
      empty_catches = len(EMPTY_CATCH_RE.findall(text))
      ai_smells = sum(
        1
        for ln in lines
        if ln.lstrip().startswith("//") and AI_SMELL_COMMENT_RE.search(ln)
      )
      rel_path = str(path.relative_to(ROOT)) if path.is_relative_to(ROOT) else str(path.relative_to(source_root))
      metrics.append(
        SourceFileMetric(
          path=rel_path,
          lines=len(lines),
          comment_lines=comment_count,
          non_null_assertions=bang_bang,
          ai_smell_comments=ai_smells,
          empty_catch_blocks=empty_catches,
        )
      )
  return metrics


def scan_forbidden_brand_leaks(targets: list[Path] | None = None) -> list[str]:
  leaks: list[str] = []
  scan_targets: list[Path] = targets or [
    WEBSITE_HTML,
    *ASSETS_KB_ROOT.glob("*.json"),
    *MAIN_JAVA_ROOT.rglob("*.kt"),
    *MAIN_JAVA_ROOT.rglob("*.java"),
  ]
  for path in scan_targets:
    if path.name == "AtlasCommandEngine.kt":
      continue
    content = path.read_text(encoding="utf-8")
    for line_no, line in enumerate(content.splitlines(), start=1):
      if FORBIDDEN_UI_BRAND_RE.search(line):
        leaks.append(f"{path.name}:{line_no}")
  return leaks


def validate_knowledge_assets() -> dict[str, int]:
  expected_files = {
    "fixflow_fault_codes_db.json": ("records", 36),
    "fixflow_repairability_db.json": ("records", 1400),
    "fixflow_faults_taxonomy_db.json": ("faults", 10),
    "fixflow_parts_pricing_db.json": ("items", 20),
    "fixflow_hardware_ids_db.json": ("devices", 1500),
    "fixflow_refurbished_market_db.json": ("records", 200),
    "dataset_provenance.json": ("datasets", 5),
  }
  summary: dict[str, int] = {}
  for filename, (list_key, min_count) in expected_files.items():
    data = json.loads((ASSETS_KB_ROOT / filename).read_text(encoding="utf-8"))
    if isinstance(data, dict):
      items = data.get(list_key)
      if not isinstance(items, list):
        for candidate in data.values():
          if isinstance(candidate, list):
            items = candidate
            break
    elif isinstance(data, list):
      items = data
    else:
      items = []
    count = len(items or [])
    if count < min_count:
      raise AssertionError(f"{filename} has {count} items (< {min_count})")
    summary[filename] = count
  return summary


def run_audit() -> dict:
  metrics = inspect_source_tree(MAIN_JAVA_ROOT)
  leaks = scan_forbidden_brand_leaks()
  kb_counts = validate_knowledge_assets()

  kt_files = [m for m in metrics if m.path.endswith(".kt")]
  java_files = [m for m in metrics if m.path.endswith(".java")]
  total_lines = sum(m.lines for m in metrics)
  total_line_comments = sum(m.comment_lines for m in metrics)
  total_ai_smells = sum(m.ai_smell_comments for m in metrics)
  total_bang_bang = sum(m.non_null_assertions for m in metrics)
  total_empty_catches = sum(m.empty_catch_blocks for m in metrics)
  top_largest = sorted(metrics, key=lambda m: m.lines, reverse=True)[:10]

  return {
    "kotlin_file_count": len(kt_files),
    "java_file_count": len(java_files),
    "total_jvm_lines": total_lines,
    "non_url_line_comments": total_line_comments,
    "ai_smell_comments": total_ai_smells,
    "non_null_assertions": total_bang_bang,
    "empty_catch_blocks": total_empty_catches,
    "forbidden_brand_leaks": leaks,
    "knowledge_asset_counts": kb_counts,
    "top_largest_files": [asdict(m) for m in top_largest],
  }


def main() -> int:
  report = run_audit()
  print(json.dumps(report, indent=2, ensure_ascii=False))
  if report["non_url_line_comments"] != 0:
    print(f"FAIL: found {report['non_url_line_comments']} trivial line comments", file=sys.stderr)
    return 1
  if report["ai_smell_comments"] != 0:
    print(f"FAIL: found {report['ai_smell_comments']} AI-smell comments", file=sys.stderr)
    return 2
  if report["non_null_assertions"] != 0:
    print(f"FAIL: found {report['non_null_assertions']} non-null (!!) assertions", file=sys.stderr)
    return 3
  if report["empty_catch_blocks"] != 0:
    print(f"FAIL: found {report['empty_catch_blocks']} empty catch blocks", file=sys.stderr)
    return 4
  if report["forbidden_brand_leaks"]:
    print(f"FAIL: forbidden brand leaks: {report['forbidden_brand_leaks']}", file=sys.stderr)
    return 5
  if report["java_file_count"] < 1:
    print("FAIL: expected >= 1 production Java file", file=sys.stderr)
    return 6
  return 0


if __name__ == "__main__":
  raise SystemExit(main())
