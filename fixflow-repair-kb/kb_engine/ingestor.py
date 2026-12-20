"""Transactional, license-enforced JSON bundle & technical manual ingestor."""

from __future__ import annotations

import json
import uuid
from dataclasses import dataclass
from pathlib import Path
from typing import Any, Mapping

from .db import KnowledgeBaseDB
from .scope_guard import (
  LicensePolicyError,
  validate_category_code,
  validate_commercial_source,
  validate_optional_url,
  validate_scope_text,
)

MAX_BUNDLE_FILE_BYTES = 25 * 1024 * 1024  # 25 MiB safeguard per JSON bundle
MAX_RECORDS_PER_BUNDLE = 50_000

ALLOWED_TOP_LEVEL_KEYS = frozenset({
  "bundle_version",
  "generated_at",
  "sources",
  "brands",
  "device_models",
  "fault_cases",
  "technical_documents",
})
ALLOWED_SOURCE_TYPES = frozenset({
  "OEM_SERVICE_MANUAL",
  "SCHEMATIC_BOARDVIEW",
  "TECHNICAL_BULLETIN",
  "LAB_VERIFIED_CASE",
  "OPEN_REPAIR_DOC",
  "FIELD_ENGINEERING_REPORT",
})
ALLOWED_SEVERITIES = frozenset({"LOW", "MEDIUM", "HIGH", "CRITICAL"})
ALLOWED_DIFFICULTIES = frozenset({
  "LEVEL_1_MODULAR",
  "LEVEL_2_BOARD_BASIC",
  "LEVEL_3_MICROSOLDERING",
  "LEVEL_4_REBALL_BGA",
})
ALLOWED_EVIDENCE_LEVELS = frozenset({"CONFIRMED_OEM_BULLETIN", "CONFIRMED_CASE", "DIAGNOSTIC_GUIDANCE"})
ALLOWED_SYMPTOM_TYPES = frozenset({
  "POWER",
  "CHARGING",
  "DISPLAY",
  "THERMAL",
  "AUDIO",
  "CONNECTIVITY",
  "BOOT_POST",
  "MECHANICAL_ELECTRICAL",
})
ALLOWED_CERTAINTY_LEVELS = frozenset({
  "CONFIRMED_OEM_SPEC",
  "LAB_VERIFIED_CAUSE",
  "HIGH_PROBABILITY_HYPOTHESIS",
  "DIAGNOSTIC_HYPOTHESIS",
})
ALLOWED_TOOLS = frozenset({
  "MULTIMETER",
  "DC_POWER_SUPPLY",
  "THERMAL_CAMERA",
  "OSCILLOSCOPE",
  "USB_C_METER",
  "PROGRAMMER",
  "VISUAL_MICROSCOPE",
  "ESR_METER",
  "SOFTWARE_DIAGNOSTIC",
})
ALLOWED_DIAG_EVIDENCE = frozenset({"OEM_TEST_SPEC", "MEASUREMENT_CHECK", "HYPOTHESIS_TEST"})
ALLOWED_DOC_TYPES = frozenset({"SERVICE_MANUAL", "SCHEMATIC", "BOARDVIEW", "IC_DATASHEET", "REPAIR_BULLETIN"})
ALLOWED_FILE_FORMATS = frozenset({"PDF", "BRD", "BV", "CAD", "JSON"})
ALLOWED_LANG_CODES = frozenset({"en", "ar", "bilingual"})


@dataclass(frozen=True)
class IngestionReport:
  sources_upserted: int
  brands_upserted: int
  models_upserted: int
  fault_cases_upserted: int
  fault_cases_revised: int
  symptoms_upserted: int
  root_causes_upserted: int
  diagnostic_steps_upserted: int
  repair_procedures_upserted: int
  technical_documents_upserted: int


def _reject_json_constant(constant: str) -> Any:
  raise ValueError(f"Invalid non-standard JSON constant '{constant}' rejected.")


def _require_non_empty_str(obj: Mapping[str, Any], field: str, ctx: str) -> str:
  val = obj.get(field)
  if not isinstance(val, str) or not val.strip():
    raise ValueError(f"{ctx} missing required non-empty string field '{field}'.")
  return val.strip()


class BundleIngestor:
  """Validates and ingests verified commercial repair JSON bundles atomically."""

  def __init__(self, db: KnowledgeBaseDB, max_file_bytes: int = MAX_BUNDLE_FILE_BYTES) -> None:
    self.db = db
    self.max_file_bytes = max_file_bytes

  def load_json_file(self, json_path: str | Path) -> dict[str, Any]:
    raw_path = Path(json_path)
    if ".." in raw_path.parts:
      raise ValueError(f"Unsafe path traversal in '{json_path}'.")
    path = raw_path.resolve()
    if not path.is_file():
      raise FileNotFoundError(f"JSON bundle file not found: {path}")
    size = path.stat().st_size
    if size > self.max_file_bytes:
      raise ValueError(
        f"JSON bundle exceeds maximum allowed size ({size} bytes > {self.max_file_bytes} bytes)."
      )
    raw = path.read_text(encoding="utf-8")
    data = json.loads(raw, parse_constant=_reject_json_constant)
    if not isinstance(data, dict):
      raise ValueError("JSON bundle root must be an object.")
    return data

  def validate_bundle(
    self,
    bundle: Mapping[str, Any],
    commercial_license_codes: set[str],
    existing_verified_sources: set[str] | None = None,
    existing_brand_ids: set[str] | None = None,
    existing_model_ids: set[str] | None = None,
  ) -> None:
    if not isinstance(bundle, Mapping):
      raise ValueError("Bundle must be a JSON object.")

    unknown_keys = set(bundle.keys()) - ALLOWED_TOP_LEVEL_KEYS
    if unknown_keys:
      raise ValueError(f"Unexpected top-level JSON keys not permitted by schema: {sorted(unknown_keys)}")

    if bundle.get("bundle_version") != "1.0":
      raise ValueError("bundle_version must be '1.0'.")

    sources = bundle.get("sources")
    if not isinstance(sources, list):
      raise ValueError("'sources' must be a list.")

    brands = bundle.get("brands") or []
    models = bundle.get("device_models") or []
    faults = bundle.get("fault_cases") or []
    docs = bundle.get("technical_documents") or []
    for name, coll in (("brands", brands), ("device_models", models), ("fault_cases", faults), ("technical_documents", docs)):
      if not isinstance(coll, list):
        raise ValueError(f"'{name}' must be a list.")

    total_records = len(sources) + len(brands) + len(models) + len(faults) + len(docs)
    if total_records > MAX_RECORDS_PER_BUNDLE:
      raise ValueError(f"Bundle record count {total_records} exceeds cap {MAX_RECORDS_PER_BUNDLE}.")

    has_payload_records = any(bool(coll) for coll in (brands, models, faults, docs))
    available_sources: set[str] = set(existing_verified_sources or set())

    seen_source_ids: set[str] = set()
    for idx, src in enumerate(sources):
      if not isinstance(src, Mapping):
        raise ValueError(f"sources[{idx}] must be an object.")
      sid = _require_non_empty_str(src, "id", f"sources[{idx}]")
      if sid in seen_source_ids:
        raise ValueError(f"Duplicate source id '{sid}' inside bundle.")
      seen_source_ids.add(sid)
      _require_non_empty_str(src, "title_en", f"source '{sid}'")
      _require_non_empty_str(src, "title_ar", f"source '{sid}'")
      _require_non_empty_str(src, "publisher_name", f"source '{sid}'")
      stype = _require_non_empty_str(src, "source_type", f"source '{sid}'")
      if stype not in ALLOWED_SOURCE_TYPES:
        raise ValueError(f"Invalid source_type '{stype}' in source '{sid}'.")
      validate_commercial_source(src, commercial_license_codes)
      validate_scope_text(f"{src.get('title_en', '')} {src.get('title_ar', '')}", f"source '{sid}'")
      available_sources.add(sid)

    if has_payload_records and not available_sources:
      raise LicensePolicyError("At least one verified commercial source is required when importing records.")

    available_brands: set[str] = set(existing_brand_ids or set())
    seen_brand_ids: set[str] = set()
    seen_brand_slugs: set[str] = set()
    for idx, brand in enumerate(brands):
      if not isinstance(brand, Mapping):
        raise ValueError(f"brands[{idx}] must be an object.")
      bid = _require_non_empty_str(brand, "id", f"brands[{idx}]")
      slug = _require_non_empty_str(brand, "slug", f"brand '{bid}'").lower()
      _require_non_empty_str(brand, "name_en", f"brand '{bid}'")
      _require_non_empty_str(brand, "name_ar", f"brand '{bid}'")
      if bid in seen_brand_ids:
        raise ValueError(f"Duplicate brand id '{bid}' inside bundle.")
      if slug in seen_brand_slugs:
        raise ValueError(f"Duplicate brand slug '{slug}' inside bundle.")
      seen_brand_ids.add(bid)
      seen_brand_slugs.add(slug)
      validate_optional_url(str(brand.get("official_support_url", "")), f"brand '{bid}' official_support_url")
      validate_scope_text(f"{slug} {brand.get('name_en', '')} {brand.get('name_ar', '')}", f"brand '{bid}'")
      available_brands.add(bid)

    available_models: set[str] = set(existing_model_ids or set())
    seen_model_ids: set[str] = set()
    for idx, model in enumerate(models):
      if not isinstance(model, Mapping):
        raise ValueError(f"device_models[{idx}] must be an object.")
      mid = _require_non_empty_str(model, "id", f"device_models[{idx}]")
      if mid in seen_model_ids:
        raise ValueError(f"Duplicate device_model id '{mid}' inside bundle.")
      seen_model_ids.add(mid)
      brand_id = _require_non_empty_str(model, "brand_id", f"device_model '{mid}'")
      if brand_id not in available_brands:
        raise ValueError(f"device_model '{mid}' references unknown brand_id '{brand_id}'.")
      cat_code = _require_non_empty_str(model, "category_code", f"device_model '{mid}'")
      validate_category_code(cat_code)
      _require_non_empty_str(model, "model_name", f"device_model '{mid}'")
      src_id = _require_non_empty_str(model, "source_id", f"device_model '{mid}'")
      if src_id not in available_sources:
        raise LicensePolicyError(f"Device model '{mid}' references unknown or unverified source_id '{src_id}'.")
      validate_scope_text(
        " ".join(
          str(model.get(k, ""))
          for k in ("model_name", "model_code", "board_number", "soc_or_chipset", "pmic_or_charging_ic", "notes_en", "notes_ar")
        ),
        f"device_model '{mid}'",
      )
      available_models.add(mid)

    seen_fault_ids: set[str] = set()
    seen_fault_codes: set[str] = set()
    for idx, fault in enumerate(faults):
      if not isinstance(fault, Mapping):
        raise ValueError(f"fault_cases[{idx}] must be an object.")
      fid = _require_non_empty_str(fault, "id", f"fault_cases[{idx}]")
      fcode = _require_non_empty_str(fault, "fault_code", f"fault '{fid}'")
      if fid in seen_fault_ids:
        raise ValueError(f"Duplicate fault_case id '{fid}' inside bundle.")
      if fcode in seen_fault_codes:
        raise ValueError(f"Duplicate fault_code '{fcode}' inside bundle.")
      seen_fault_ids.add(fid)
      seen_fault_codes.add(fcode)

      validate_category_code(_require_non_empty_str(fault, "category_code", f"fault '{fid}'"))
      _require_non_empty_str(fault, "title_en", f"fault '{fid}'")
      _require_non_empty_str(fault, "title_ar", f"fault '{fid}'")
      _require_non_empty_str(fault, "summary_en", f"fault '{fid}'")
      _require_non_empty_str(fault, "summary_ar", f"fault '{fid}'")

      sev = _require_non_empty_str(fault, "severity", f"fault '{fid}'")
      if sev not in ALLOWED_SEVERITIES:
        raise ValueError(f"Invalid severity '{sev}' in fault '{fid}'.")
      diff = _require_non_empty_str(fault, "repair_difficulty", f"fault '{fid}'")
      if diff not in ALLOWED_DIFFICULTIES:
        raise ValueError(f"Invalid repair_difficulty '{diff}' in fault '{fid}'.")
      ev_level = str(fault.get("evidence_level") or "CONFIRMED_CASE")
      if ev_level not in ALLOWED_EVIDENCE_LEVELS:
        raise ValueError(f"Invalid evidence_level '{ev_level}' in fault '{fid}'.")

      if fault.get("brand_id") is not None and fault["brand_id"] not in available_brands:
        raise ValueError(f"fault '{fid}' references unknown brand_id '{fault['brand_id']}'.")
      if fault.get("model_id") is not None and fault["model_id"] not in available_models:
        raise ValueError(f"fault '{fid}' references unknown model_id '{fault['model_id']}'.")

      fsrc = _require_non_empty_str(fault, "source_id", f"fault '{fid}'")
      if fsrc not in available_sources:
        raise LicensePolicyError(f"Fault case '{fid}' references unknown or unverified source_id '{fsrc}'.")

      validate_scope_text(
        " ".join(
          str(fault.get(k, ""))
          for k in ("title_en", "title_ar", "summary_en", "summary_ar", "safety_warnings_en", "safety_warnings_ar")
        ),
        f"fault_case '{fid}'",
      )

      seen_sym_ids: set[str] = set()
      for sym in fault.get("symptoms") or []:
        sid = _require_non_empty_str(sym, "id", f"fault '{fid}' symptom")
        if sid in seen_sym_ids:
          raise ValueError(f"Duplicate symptom id '{sid}' in fault '{fid}'.")
        seen_sym_ids.add(sid)
        _require_non_empty_str(sym, "symptom_en", f"symptom '{sid}'")
        _require_non_empty_str(sym, "symptom_ar", f"symptom '{sid}'")
        stype = _require_non_empty_str(sym, "symptom_type", f"symptom '{sid}'")
        if stype not in ALLOWED_SYMPTOM_TYPES:
          raise ValueError(f"Invalid symptom_type '{stype}' in symptom '{sid}'.")
        if _require_non_empty_str(sym, "source_id", f"symptom '{sid}'") not in available_sources:
          raise LicensePolicyError(f"Symptom '{sid}' references unverified source_id.")
        validate_scope_text(f"{sym.get('symptom_en', '')} {sym.get('symptom_ar', '')}", f"symptom '{sid}'")

      seen_cause_ids: set[str] = set()
      for cause in fault.get("root_causes") or []:
        cid = _require_non_empty_str(cause, "id", f"fault '{fid}' root_cause")
        if cid in seen_cause_ids:
          raise ValueError(f"Duplicate root_cause id '{cid}' in fault '{fid}'.")
        seen_cause_ids.add(cid)
        _require_non_empty_str(cause, "cause_en", f"root_cause '{cid}'")
        _require_non_empty_str(cause, "cause_ar", f"root_cause '{cid}'")
        cert = str(cause.get("certainty_level") or "DIAGNOSTIC_HYPOTHESIS")
        if cert not in ALLOWED_CERTAINTY_LEVELS:
          raise ValueError(f"Invalid certainty_level '{cert}' in root_cause '{cid}'.")
        conf = cause.get("confidence_percent")
        if conf is not None and (not isinstance(conf, int) or isinstance(conf, bool) or conf < 1 or conf > 100):
          raise ValueError(f"confidence_percent must be 1..100 or null in root_cause '{cid}'.")
        if _require_non_empty_str(cause, "source_id", f"root_cause '{cid}'") not in available_sources:
          raise LicensePolicyError(f"Root cause '{cid}' references unverified source_id.")
        validate_scope_text(
          f"{cause.get('cause_en', '')} {cause.get('cause_ar', '')} {cause.get('component_designator', '')}",
          f"root_cause '{cid}'",
        )

      seen_diag_ids: set[str] = set()
      seen_diag_orders: set[int] = set()
      for diag in fault.get("diagnostic_steps") or []:
        did = _require_non_empty_str(diag, "id", f"fault '{fid}' diagnostic_step")
        if did in seen_diag_ids:
          raise ValueError(f"Duplicate diagnostic_step id '{did}' in fault '{fid}'.")
        seen_diag_ids.add(did)
        order = diag.get("step_order")
        if not isinstance(order, int) or isinstance(order, bool) or order < 1:
          raise ValueError(f"Invalid step_order '{order}' in diagnostic_step '{did}'.")
        if order in seen_diag_orders:
          raise ValueError(f"Duplicate diagnostic step_order '{order}' in fault '{fid}'.")
        seen_diag_orders.add(order)
        _require_non_empty_str(diag, "title_en", f"diagnostic_step '{did}'")
        _require_non_empty_str(diag, "title_ar", f"diagnostic_step '{did}'")
        _require_non_empty_str(diag, "instruction_en", f"diagnostic_step '{did}'")
        _require_non_empty_str(diag, "instruction_ar", f"diagnostic_step '{did}'")
        tool = str(diag.get("required_tool") or "MULTIMETER")
        if tool not in ALLOWED_TOOLS:
          raise ValueError(f"Invalid required_tool '{tool}' in diagnostic_step '{did}'.")
        ev_cls = str(diag.get("evidence_classification") or "MEASUREMENT_CHECK")
        if ev_cls not in ALLOWED_DIAG_EVIDENCE:
          raise ValueError(f"Invalid evidence_classification '{ev_cls}' in diagnostic_step '{did}'.")
        if _require_non_empty_str(diag, "source_id", f"diagnostic_step '{did}'") not in available_sources:
          raise LicensePolicyError(f"Diagnostic step '{did}' references unverified source_id.")
        validate_scope_text(
          f"{diag.get('title_en', '')} {diag.get('title_ar', '')} {diag.get('instruction_en', '')} {diag.get('instruction_ar', '')} {diag.get('test_point', '')}",
          f"diagnostic_step '{did}'",
        )

      seen_rep_ids: set[str] = set()
      seen_rep_orders: set[int] = set()
      for rep in fault.get("repair_procedures") or []:
        rid = _require_non_empty_str(rep, "id", f"fault '{fid}' repair_procedure")
        if rid in seen_rep_ids:
          raise ValueError(f"Duplicate repair_procedure id '{rid}' in fault '{fid}'.")
        seen_rep_ids.add(rid)
        order = rep.get("step_order")
        if not isinstance(order, int) or isinstance(order, bool) or order < 1:
          raise ValueError(f"Invalid step_order '{order}' in repair_procedure '{rid}'.")
        if order in seen_rep_orders:
          raise ValueError(f"Duplicate repair step_order '{order}' in fault '{fid}'.")
        seen_rep_orders.add(order)
        _require_non_empty_str(rep, "action_en", f"repair_procedure '{rid}'")
        _require_non_empty_str(rep, "action_ar", f"repair_procedure '{rid}'")
        if _require_non_empty_str(rep, "source_id", f"repair_procedure '{rid}'") not in available_sources:
          raise LicensePolicyError(f"Repair step '{rid}' references unverified source_id.")
        validate_scope_text(
          f"{rep.get('action_en', '')} {rep.get('action_ar', '')} {rep.get('replacement_part_spec', '')}",
          f"repair_procedure '{rid}'",
        )

    seen_doc_ids: set[str] = set()
    for idx, doc in enumerate(docs):
      if not isinstance(doc, Mapping):
        raise ValueError(f"technical_documents[{idx}] must be an object.")
      doc_id = _require_non_empty_str(doc, "id", f"technical_documents[{idx}]")
      if doc_id in seen_doc_ids:
        raise ValueError(f"Duplicate technical_document id '{doc_id}' inside bundle.")
      seen_doc_ids.add(doc_id)
      dtype = _require_non_empty_str(doc, "doc_type", f"technical_document '{doc_id}'")
      if dtype not in ALLOWED_DOC_TYPES:
        raise ValueError(f"Invalid doc_type '{dtype}' in technical_document '{doc_id}'.")
      fmt = _require_non_empty_str(doc, "file_format", f"technical_document '{doc_id}'")
      if fmt not in ALLOWED_FILE_FORMATS:
        raise ValueError(f"Invalid file_format '{fmt}' in technical_document '{doc_id}'.")
      lang = str(doc.get("language_code") or "en")
      if lang not in ALLOWED_LANG_CODES:
        raise ValueError(f"Invalid language_code '{lang}' in technical_document '{doc_id}'.")
      validate_category_code(_require_non_empty_str(doc, "category_code", f"technical_document '{doc_id}'"))
      _require_non_empty_str(doc, "title_en", f"technical_document '{doc_id}'")
      _require_non_empty_str(doc, "title_ar", f"technical_document '{doc_id}'")
      ref = _require_non_empty_str(doc, "file_path_or_ref", f"technical_document '{doc_id}'")
      if ".." in ref or "\x00" in ref:
        raise ValueError(f"Unsafe file_path_or_ref in technical document '{doc_id}'.")
      if doc.get("brand_id") is not None and doc["brand_id"] not in available_brands:
        raise ValueError(f"technical_document '{doc_id}' references unknown brand_id '{doc['brand_id']}'.")
      if doc.get("model_id") is not None and doc["model_id"] not in available_models:
        raise ValueError(f"technical_document '{doc_id}' references unknown model_id '{doc['model_id']}'.")
      if _require_non_empty_str(doc, "source_id", f"technical_document '{doc_id}'") not in available_sources:
        raise LicensePolicyError(f"Technical document '{doc_id}' references unverified source_id.")
      validate_scope_text(f"{doc.get('title_en', '')} {doc.get('title_ar', '')} {ref}", f"technical_document '{doc_id}'")

  def ingest_bundle(self, bundle: Mapping[str, Any]) -> IngestionReport:
    with self.db.connect() as conn:
      license_map = self.db.get_commercial_license_map(conn)
      category_map = self.db.get_category_id_map(conn)
      subsystem_map = self.db.get_subsystem_id_map(conn)
      existing_sources = self.db.get_verified_source_ids(conn)
      existing_brands = self.db.get_existing_brand_ids(conn)
      existing_models = self.db.get_existing_model_ids(conn)

      self.validate_bundle(
        bundle,
        commercial_license_codes=set(license_map.keys()),
        existing_verified_sources=existing_sources,
        existing_brand_ids=existing_brands,
        existing_model_ids=existing_models,
      )

      s_count = b_count = m_count = f_count = f_revised = sym_count = cause_count = diag_count = rep_count = doc_count = 0

      with conn:
        for src in bundle.get("sources") or []:
          license_id = license_map[src["license_code"]]
          conn.execute(
            """
            INSERT INTO sources (
              id, title_en, title_ar, source_type, publisher_name, source_url,
              publication_date, retrieved_at, author_or_maintainer, license_id,
              license_evidence_note, commercial_clearance_status, attribution_text, checksum_sha256
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
              title_en = excluded.title_en,
              title_ar = excluded.title_ar,
              source_type = excluded.source_type,
              publisher_name = excluded.publisher_name,
              source_url = excluded.source_url,
              publication_date = excluded.publication_date,
              retrieved_at = excluded.retrieved_at,
              author_or_maintainer = excluded.author_or_maintainer,
              license_id = excluded.license_id,
              license_evidence_note = excluded.license_evidence_note,
              commercial_clearance_status = excluded.commercial_clearance_status,
              attribution_text = excluded.attribution_text,
              checksum_sha256 = excluded.checksum_sha256
            """,
            (
              src["id"].strip(),
              src["title_en"].strip(),
              src["title_ar"].strip(),
              src["source_type"],
              src["publisher_name"].strip(),
              src["source_url"].strip(),
              str(src.get("publication_date", "")).strip(),
              src["retrieved_at"].strip(),
              str(src.get("author_or_maintainer", "")).strip(),
              license_id,
              str(src.get("license_evidence_note", "")).strip(),
              src["commercial_clearance_status"],
              str(src.get("attribution_text", "")).strip(),
              str(src.get("checksum_sha256", "")).strip(),
            ),
          )
          conn.execute(
            """
            INSERT INTO source_audit_logs (id, source_id, action, actor, details)
            VALUES (?, ?, 'INGEST_VERIFIED_SOURCE', 'bundle_ingestor', ?)
            """,
            (str(uuid.uuid4()), src["id"].strip(), f"License {src['license_code']} verified"),
          )
          s_count += 1

        for brand in bundle.get("brands") or []:
          conn.execute(
            """
            INSERT INTO brands (id, slug, name_en, name_ar, official_support_url, country_code)
            VALUES (?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
              slug = excluded.slug,
              name_en = excluded.name_en,
              name_ar = excluded.name_ar,
              official_support_url = excluded.official_support_url,
              country_code = excluded.country_code,
              updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now')
            """,
            (
              brand["id"].strip(),
              brand["slug"].strip().lower(),
              brand["name_en"].strip(),
              brand["name_ar"].strip(),
              str(brand.get("official_support_url", "")).strip(),
              str(brand.get("country_code", "")).strip().upper(),
            ),
          )
          b_count += 1

        for model in bundle.get("device_models") or []:
          cat_id = category_map[model["category_code"]]
          conn.execute(
            """
            INSERT INTO device_models (
              id, brand_id, category_id, model_name, model_code, board_number,
              soc_or_chipset, pmic_or_charging_ic, release_year, notes_en, notes_ar, source_id
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
              brand_id = excluded.brand_id,
              category_id = excluded.category_id,
              model_name = excluded.model_name,
              model_code = excluded.model_code,
              board_number = excluded.board_number,
              soc_or_chipset = excluded.soc_or_chipset,
              pmic_or_charging_ic = excluded.pmic_or_charging_ic,
              release_year = excluded.release_year,
              notes_en = excluded.notes_en,
              notes_ar = excluded.notes_ar,
              source_id = excluded.source_id,
              updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now')
            """,
            (
              model["id"].strip(),
              model["brand_id"].strip(),
              cat_id,
              model["model_name"].strip(),
              str(model.get("model_code", "")).strip(),
              str(model.get("board_number", "")).strip(),
              str(model.get("soc_or_chipset", "")).strip(),
              str(model.get("pmic_or_charging_ic", "")).strip(),
              model.get("release_year"),
              str(model.get("notes_en", "")).strip(),
              str(model.get("notes_ar", "")).strip(),
              model["source_id"].strip(),
            ),
          )
          m_count += 1

        for fault in bundle.get("fault_cases") or []:
          fid = fault["id"].strip()
          cat_id = category_map[fault["category_code"]]
          sub_code = fault.get("subsystem_code")
          sub_id = subsystem_map.get(sub_code) if sub_code else None
          evidence_level = str(fault.get("evidence_level") or "CONFIRMED_CASE")
          revision_notes = str(fault.get("revision_notes", "")).strip()

          existing_row = conn.execute(
            "SELECT revision_number, source_id, title_en, title_ar, summary_en, summary_ar, evidence_level FROM fault_cases WHERE id = ?",
            (fid,),
          ).fetchone()

          if existing_row is None:
            rev_num = 1
            conn.execute(
              """
              INSERT INTO fault_cases (
                id, fault_code, category_id, brand_id, model_id, subsystem_id,
                title_en, title_ar, summary_en, summary_ar, severity, repair_difficulty,
                estimated_repair_minutes, requires_microsoldering, requires_programmer,
                safety_warnings_en, safety_warnings_ar, source_id, verified_status,
                revision_number, revision_notes, evidence_level
              ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'VERIFIED', ?, ?, ?)
              """,
              (
                fid,
                fault["fault_code"].strip(),
                cat_id,
                fault.get("brand_id"),
                fault.get("model_id"),
                sub_id,
                fault["title_en"].strip(),
                fault["title_ar"].strip(),
                fault["summary_en"].strip(),
                fault["summary_ar"].strip(),
                fault["severity"],
                fault["repair_difficulty"],
                int(fault.get("estimated_repair_minutes", 0)),
                1 if fault.get("requires_microsoldering") else 0,
                1 if fault.get("requires_programmer") else 0,
                str(fault.get("safety_warnings_en", "")).strip(),
                str(fault.get("safety_warnings_ar", "")).strip(),
                fault["source_id"].strip(),
                rev_num,
                revision_notes or "Initial verified ingestion",
                evidence_level,
              ),
            )
            conn.execute(
              """
              INSERT INTO fault_revision_history (
                id, fault_id, revision_number, previous_source_id, new_source_id,
                change_type, change_summary, previous_snapshot_json, changed_by
              ) VALUES (?, ?, ?, NULL, ?, 'CREATED', ?, '', 'bundle_ingestor')
              """,
              (str(uuid.uuid4()), fid, rev_num, fault["source_id"].strip(), revision_notes or "Initial verified ingestion"),
            )
            f_count += 1
          else:
            rev_num = int(existing_row["revision_number"]) + 1
            prev_source_id = str(existing_row["source_id"])
            new_source_id = fault["source_id"].strip()
            change_type = "SOURCE_UPDATED" if prev_source_id != new_source_id else "CORRECTED"
            prev_snapshot = json.dumps(dict(existing_row), ensure_ascii=False)
            conn.execute(
              """
              UPDATE fault_cases SET
                fault_code = ?,
                category_id = ?,
                brand_id = ?,
                model_id = ?,
                subsystem_id = ?,
                title_en = ?,
                title_ar = ?,
                summary_en = ?,
                summary_ar = ?,
                severity = ?,
                repair_difficulty = ?,
                estimated_repair_minutes = ?,
                requires_microsoldering = ?,
                requires_programmer = ?,
                safety_warnings_en = ?,
                safety_warnings_ar = ?,
                source_id = ?,
                revision_number = ?,
                revision_notes = ?,
                evidence_level = ?,
                updated_at = strftime('%Y-%m-%dT%H:%M:%SZ', 'now')
              WHERE id = ?
              """,
              (
                fault["fault_code"].strip(),
                cat_id,
                fault.get("brand_id"),
                fault.get("model_id"),
                sub_id,
                fault["title_en"].strip(),
                fault["title_ar"].strip(),
                fault["summary_en"].strip(),
                fault["summary_ar"].strip(),
                fault["severity"],
                fault["repair_difficulty"],
                int(fault.get("estimated_repair_minutes", 0)),
                1 if fault.get("requires_microsoldering") else 0,
                1 if fault.get("requires_programmer") else 0,
                str(fault.get("safety_warnings_en", "")).strip(),
                str(fault.get("safety_warnings_ar", "")).strip(),
                new_source_id,
                rev_num,
                revision_notes or f"Updated to revision {rev_num}",
                evidence_level,
                fid,
              ),
            )
            conn.execute(
              """
              INSERT INTO fault_revision_history (
                id, fault_id, revision_number, previous_source_id, new_source_id,
                change_type, change_summary, previous_snapshot_json, changed_by
              ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'bundle_ingestor')
              """,
              (
                str(uuid.uuid4()),
                fid,
                rev_num,
                prev_source_id,
                new_source_id,
                change_type,
                revision_notes or f"Revision {rev_num} update",
                prev_snapshot,
              ),
            )
            f_revised += 1

          if "symptoms" in fault:
            conn.execute("DELETE FROM symptoms WHERE fault_id = ?", (fid,))
            for idx, sym in enumerate(fault.get("symptoms") or [], start=1):
              conn.execute(
                """
                INSERT INTO symptoms (
                  id, fault_id, symptom_en, symptom_ar, symptom_type, measurable_indicator, source_id, sort_order
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                  sym["id"].strip(),
                  fid,
                  sym["symptom_en"].strip(),
                  sym["symptom_ar"].strip(),
                  sym["symptom_type"],
                  str(sym.get("measurable_indicator", "")).strip(),
                  sym["source_id"].strip(),
                  int(sym.get("sort_order", idx)),
                ),
              )
              sym_count += 1

          if "root_causes" in fault:
            conn.execute("DELETE FROM root_causes WHERE fault_id = ?", (fid,))
            for cause in fault.get("root_causes") or []:
              conn.execute(
                """
                INSERT INTO root_causes (
                  id, fault_id, cause_en, cause_ar, component_designator,
                  rail_or_line_name, failure_mechanism, probability_rank,
                  certainty_level, confidence_percent, is_confirmed_by_measurement, source_id
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                  cause["id"].strip(),
                  fid,
                  cause["cause_en"].strip(),
                  cause["cause_ar"].strip(),
                  str(cause.get("component_designator", "")).strip(),
                  str(cause.get("rail_or_line_name", "")).strip(),
                  str(cause.get("failure_mechanism", "")).strip(),
                  int(cause.get("probability_rank", 1)),
                  str(cause.get("certainty_level") or "DIAGNOSTIC_HYPOTHESIS"),
                  cause.get("confidence_percent"),
                  1 if cause.get("is_confirmed_by_measurement") else 0,
                  cause["source_id"].strip(),
                ),
              )
              cause_count += 1

          if "diagnostic_steps" in fault:
            conn.execute("DELETE FROM diagnostic_steps WHERE fault_id = ?", (fid,))
            for diag in fault.get("diagnostic_steps") or []:
              conn.execute(
                """
                INSERT INTO diagnostic_steps (
                  id, fault_id, step_order, title_en, title_ar, instruction_en, instruction_ar,
                  test_point, expected_reading, faulty_reading, required_tool,
                  evidence_classification, source_id
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                  diag["id"].strip(),
                  fid,
                  int(diag["step_order"]),
                  diag["title_en"].strip(),
                  diag["title_ar"].strip(),
                  diag["instruction_en"].strip(),
                  diag["instruction_ar"].strip(),
                  str(diag.get("test_point", "")).strip(),
                  str(diag.get("expected_reading", "")).strip(),
                  str(diag.get("faulty_reading", "")).strip(),
                  str(diag.get("required_tool", "MULTIMETER")),
                  str(diag.get("evidence_classification") or "MEASUREMENT_CHECK"),
                  diag["source_id"].strip(),
                ),
              )
              diag_count += 1

          if "repair_procedures" in fault:
            conn.execute("DELETE FROM repair_procedures WHERE fault_id = ?", (fid,))
            for rep in fault.get("repair_procedures") or []:
              conn.execute(
                """
                INSERT INTO repair_procedures (
                  id, fault_id, step_order, action_en, action_ar, replacement_part_spec,
                  torque_or_temp_spec, post_repair_verification_en, post_repair_verification_ar, source_id
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                  rep["id"].strip(),
                  fid,
                  int(rep["step_order"]),
                  rep["action_en"].strip(),
                  rep["action_ar"].strip(),
                  str(rep.get("replacement_part_spec", "")).strip(),
                  str(rep.get("torque_or_temp_spec", "")).strip(),
                  str(rep.get("post_repair_verification_en", "")).strip(),
                  str(rep.get("post_repair_verification_ar", "")).strip(),
                  rep["source_id"].strip(),
                ),
              )
              rep_count += 1

        for doc in bundle.get("technical_documents") or []:
          cat_id = category_map[doc["category_code"]]
          conn.execute(
            """
            INSERT INTO technical_documents (
              id, doc_type, title_en, title_ar, category_id, brand_id, model_id,
              file_format, file_path_or_ref, file_sha256, language_code, page_count,
              revision, published_date, source_id
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET
              doc_type = excluded.doc_type,
              title_en = excluded.title_en,
              title_ar = excluded.title_ar,
              category_id = excluded.category_id,
              brand_id = excluded.brand_id,
              model_id = excluded.model_id,
              file_format = excluded.file_format,
              file_path_or_ref = excluded.file_path_or_ref,
              file_sha256 = excluded.file_sha256,
              language_code = excluded.language_code,
              page_count = excluded.page_count,
              revision = excluded.revision,
              published_date = excluded.published_date,
              source_id = excluded.source_id
            """,
            (
              doc["id"].strip(),
              doc["doc_type"],
              doc["title_en"].strip(),
              doc["title_ar"].strip(),
              cat_id,
              doc.get("brand_id"),
              doc.get("model_id"),
              doc["file_format"],
              doc["file_path_or_ref"].strip(),
              str(doc.get("file_sha256", "")).strip(),
              str(doc.get("language_code", "en")),
              int(doc.get("page_count", 0)),
              str(doc.get("revision", "")).strip(),
              str(doc.get("published_date", "")).strip(),
              doc["source_id"].strip(),
            ),
          )
          doc_count += 1

      return IngestionReport(
        sources_upserted=s_count,
        brands_upserted=b_count,
        models_upserted=m_count,
        fault_cases_upserted=f_count,
        fault_cases_revised=f_revised,
        symptoms_upserted=sym_count,
        root_causes_upserted=cause_count,
        diagnostic_steps_upserted=diag_count,
        repair_procedures_upserted=rep_count,
        technical_documents_upserted=doc_count,
      )

  def ingest_file(self, json_path: str | Path) -> IngestionReport:
    bundle = self.load_json_file(json_path)
    return self.ingest_bundle(bundle)
