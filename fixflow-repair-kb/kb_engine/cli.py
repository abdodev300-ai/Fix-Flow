"""CLI tool for FixFlow Repair Knowledge Base."""

from __future__ import annotations

import argparse
import json
from dataclasses import asdict
from pathlib import Path

from .db import KnowledgeBaseDB
from .ingestor import BundleIngestor
from .ora_ingestor import ORAIngestor
from .ora_store import ORAKnowledgeStore


def build_parser() -> argparse.ArgumentParser:
  parser = argparse.ArgumentParser(description="FixFlow Repair Knowledge Base CLI")
  sub = parser.add_subparsers(dest="command", required=True)

  p_init = sub.add_parser("init", help="Initialize SQLite database schema and structural taxonomy")
  p_init.add_argument("--db", default="data/fixflow_kb.sqlite")

  p_validate = sub.add_parser("validate", help="Validate a commercial JSON bundle without modifying DB")
  p_validate.add_argument("--db", default="data/fixflow_kb.sqlite")
  p_validate.add_argument("--input", required=True)

  p_ingest = sub.add_parser("ingest", help="Validate and ingest a commercial JSON bundle into SQLite")
  p_ingest.add_argument("--db", default="data/fixflow_kb.sqlite")
  p_ingest.add_argument("--input", required=True)

  p_search = sub.add_parser("search", help="Bilingual FTS5 search over verified repair faults")
  p_search.add_argument("--db", default="data/fixflow_kb.sqlite")
  p_search.add_argument("--query", required=True)
  p_search.add_argument("--lang", choices=("ar", "en"), default="ar")
  p_search.add_argument("--category")

  p_stats = sub.add_parser("stats", help="Show table counts and license compliance audit")
  p_stats.add_argument("--db", default="data/fixflow_kb.sqlite")

  p_ora_ingest = sub.add_parser("ora-ingest", help="Stream-import Open Repair Alliance ZIP into isolated ORA SQLite DB")
  p_ora_ingest.add_argument("--zip", default="data/ora_raw/OpenRepairData_v0.3_aggregate_202607.zip")
  p_ora_ingest.add_argument("--db", default="data/ora_staging.sqlite")
  p_ora_ingest.add_argument("--env", choices=("STAGING", "PRODUCTION"), default="STAGING")
  p_ora_ingest.add_argument("--chunk-size", type=int, default=5000)

  p_ora_verify = sub.add_parser("ora-verify", help="Verify counts, integrity, FTS5, and CC BY-SA 4.0 compliance")
  p_ora_verify.add_argument("--db", default="data/ora_staging.sqlite")

  p_ora_promote = sub.add_parser("ora-promote", help="Verify staging DB and atomically promote to production ORA DB")
  p_ora_promote.add_argument("--staging-db", default="data/ora_staging.sqlite")
  p_ora_promote.add_argument("--prod-db", default="data/open_repair_kb.sqlite")
  p_ora_promote.add_argument("--backup-dir", default="data/backups")

  p_ora_rollback = sub.add_parser("ora-rollback", help="Restore production ORA DB from backup snapshot")
  p_ora_rollback.add_argument("--prod-db", default="data/open_repair_kb.sqlite")
  p_ora_rollback.add_argument("--backup", required=True)

  p_ora_search = sub.add_parser("ora-search", help="Search isolated ORA KB (strictly separated EEE / NON_EEE)")
  p_ora_search.add_argument("--db", default="data/open_repair_kb.sqlite")
  p_ora_search.add_argument("--query", default="")
  p_ora_search.add_argument("--scope", choices=("EEE", "NON_EEE"), default="EEE")
  p_ora_search.add_argument("--category")
  p_ora_search.add_argument("--brand")
  p_ora_search.add_argument("--country")
  p_ora_search.add_argument("--status")
  p_ora_search.add_argument("--limit", type=int, default=10)

  p_ora_analytics = sub.add_parser("ora-analytics", help="Show precomputed ORA repair analytics & data quality caveats")
  p_ora_analytics.add_argument("--db", default="data/open_repair_kb.sqlite")
  p_ora_analytics.add_argument("--scope", choices=("EEE", "NON_EEE"), default="EEE")

  p_ora_evidence = sub.add_parser("ora-evidence", help="Build grounded AI historical evidence context from ORA KB")
  p_ora_evidence.add_argument("--db", default="data/open_repair_kb.sqlite")
  p_ora_evidence.add_argument("--category")
  p_ora_evidence.add_argument("--brand")
  p_ora_evidence.add_argument("--symptom", default="")

  return parser


def main(argv: list[str] | None = None) -> int:
  parser = build_parser()
  args = parser.parse_args(argv)
  db = KnowledgeBaseDB(args.db) if hasattr(args, "db") else None

  if args.command == "init":
    scripts = db.initialize()
    print(json.dumps({"status": "ok", "applied_scripts": scripts, "stats": db.stats()}, ensure_ascii=False, indent=2))
    return 0

  if args.command == "validate":
    if not Path(args.db).exists():
      db.initialize()
    ingestor = BundleIngestor(db)
    bundle = ingestor.load_json_file(args.input)
    with db.connect() as conn:
      commercial_codes = set(db.get_commercial_license_map(conn).keys())
      existing_sources = db.get_verified_source_ids(conn)
      existing_brands = db.get_existing_brand_ids(conn)
      existing_models = db.get_existing_model_ids(conn)
    ingestor.validate_bundle(
      bundle,
      commercial_license_codes=commercial_codes,
      existing_verified_sources=existing_sources,
      existing_brand_ids=existing_brands,
      existing_model_ids=existing_models,
    )
    print(json.dumps({"status": "valid", "input": str(args.input)}, ensure_ascii=False, indent=2))
    return 0

  if args.command == "ingest":
    db.initialize()
    ingestor = BundleIngestor(db)
    report = ingestor.ingest_file(args.input)
    print(json.dumps({"status": "ingested", "report": asdict(report)}, ensure_ascii=False, indent=2))
    return 0

  if args.command == "search":
    results = db.search_faults(args.query, lang=args.lang, category_code=args.category)
    print(json.dumps({"count": len(results), "results": results}, ensure_ascii=False, indent=2))
    return 0

  if args.command == "stats":
    print(json.dumps(db.stats(), ensure_ascii=False, indent=2))
    return 0

  if args.command == "ora-ingest":
    ora_ing = ORAIngestor()
    report = ora_ing.ingest_zip(Path(args.zip), Path(args.db), environment=args.env, chunk_size=args.chunk_size)
    print(json.dumps(asdict(report), ensure_ascii=False, indent=2))
    return 0

  if args.command == "ora-verify":
    ora_ing = ORAIngestor()
    res = ora_ing.verify_staging(Path(args.db))
    print(json.dumps(res, ensure_ascii=False, indent=2))
    return 0

  if args.command == "ora-promote":
    ora_ing = ORAIngestor()
    res = ora_ing.promote_staging_to_production(Path(args.staging_db), Path(args.prod_db), Path(args.backup_dir))
    print(json.dumps(res, ensure_ascii=False, indent=2))
    return 0

  if args.command == "ora-rollback":
    ora_ing = ORAIngestor()
    res = ora_ing.rollback_production(Path(args.prod_db), Path(args.backup))
    print(json.dumps(res, ensure_ascii=False, indent=2))
    return 0

  if args.command == "ora-search":
    store = ORAKnowledgeStore(args.db)
    res = store.search(
      query=args.query,
      scope=args.scope,
      product_category=args.category,
      brand=args.brand,
      country=args.country,
      repair_status=args.status,
      limit=args.limit,
    )
    print(json.dumps(res, ensure_ascii=False, indent=2))
    return 0

  if args.command == "ora-analytics":
    store = ORAKnowledgeStore(args.db)
    print(json.dumps(store.get_analytics(scope=args.scope), ensure_ascii=False, indent=2))
    return 0

  if args.command == "ora-evidence":
    store = ORAKnowledgeStore(args.db)
    print(
      json.dumps(
        store.build_ai_evidence_context(
          device_category=args.category,
          brand=args.brand,
          symptom_query=args.symptom,
        ),
        ensure_ascii=False,
        indent=2,
      )
    )
    return 0

  return 1


if __name__ == "__main__":
  raise SystemExit(main())
