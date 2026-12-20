"""Read-only Search, Analytics, and Grounded AI Evidence interface for Open Repair Alliance KB."""

from __future__ import annotations

import re
import sqlite3
from pathlib import Path
from typing import Any


def _sanitize_ora_fts_query(raw: str) -> str:
  cleaned = re.sub(r"[^\w\u0600-\u06FF\-\s]+", " ", raw, flags=re.UNICODE)
  tokens = [t.strip() for t in cleaned.split() if t.strip()]
  if not tokens:
    return ""
  return " AND ".join(f'"{tok}"*' for tok in tokens)


class ORAKnowledgeStore:
  """Isolated query & analytics gateway for open_repair_kb.sqlite (CC BY-SA 4.0).

  Strictly separates EEE electronics records from Non-EEE unpowered records.
  """

  def __init__(self, db_path: str | Path) -> None:
    self.db_path = Path(db_path)

  def _connect(self) -> sqlite3.Connection:
    if not self.db_path.exists():
      raise FileNotFoundError(f"ORA Knowledge Base not found at {self.db_path}")
    conn = sqlite3.connect(f"file:{self.db_path}?mode=ro", uri=True)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA busy_timeout = 5000;")
    return conn

  def get_attribution_metadata(self) -> dict[str, Any]:
    with self._connect() as conn:
      row = conn.execute("SELECT * FROM ora_dataset_releases ORDER BY imported_at DESC LIMIT 1").fetchone()
      if not row:
        return {}
      return dict(row)

  def search(
    self,
    *,
    query: str = "",
    scope: str = "EEE",
    product_category: str | None = None,
    fixflow_category_code: str | None = None,
    brand: str | None = None,
    country: str | None = None,
    repair_status: str | None = None,
    repair_barrier: str | None = None,
    year_from: int | None = None,
    year_to: int | None = None,
    limit: int = 25,
    offset: int = 0,
  ) -> dict[str, Any]:
    """Search strictly inside selected scope ('EEE' or 'NON_EEE'). Never mixes scopes."""
    norm_scope = scope.strip().upper()
    if norm_scope not in ("EEE", "NON_EEE"):
      raise ValueError("scope must be 'EEE' or 'NON_EEE'")

    table = "ora_eee_repairs" if norm_scope == "EEE" else "ora_non_eee_repairs"
    fts_table = "ora_eee_repairs_fts" if norm_scope == "EEE" else "ora_non_eee_repairs_fts"

    fts_expr = _sanitize_ora_fts_query(query)
    where_clauses: list[str] = []
    params: list[Any] = []

    if fts_expr:
      from_clause = f"FROM {fts_table} JOIN {table} r ON r.rowid = {fts_table}.rowid"
      where_clauses.append(f"{fts_table} MATCH ?")
      params.append(fts_expr)
    else:
      from_clause = f"FROM {table} r"

    if product_category:
      where_clauses.append("r.product_category = ?")
      params.append(product_category)
    if norm_scope == "EEE" and fixflow_category_code:
      where_clauses.append("r.fixflow_category_code = ?")
      params.append(fixflow_category_code)
    if brand:
      where_clauses.append("LOWER(r.brand) = LOWER(?)")
      params.append(brand.strip())
    if country:
      where_clauses.append("UPPER(r.country) = UPPER(?)")
      params.append(country.strip())
    if repair_status:
      where_clauses.append("r.repair_status = ?")
      params.append(repair_status)
    if repair_barrier:
      where_clauses.append("r.repair_barrier_if_end_of_life = ?")
      params.append(repair_barrier)
    if year_from is not None:
      where_clauses.append("r.event_year >= ?")
      params.append(year_from)
    if year_to is not None:
      where_clauses.append("r.event_year <= ?")
      params.append(year_to)

    where_sql = ("WHERE " + " AND ".join(where_clauses)) if where_clauses else ""
    safe_limit = max(1, min(limit, 100))
    safe_offset = max(0, offset)

    fixflow_col = "r.fixflow_category_code," if norm_scope == "EEE" else "'' AS fixflow_category_code,"
    order_sql = f"ORDER BY bm25({fts_table}) ASC, r.event_date DESC" if fts_expr else "ORDER BY r.event_date DESC"

    rows_sql = f"""
      SELECT
        r.id, r.data_provider, r.country, r.partner_product_category,
        r.product_category, r.product_category_id, {fixflow_col}
        r.brand, r.brand_is_unknown, r.year_of_manufacture, r.year_anomaly_flag,
        r.product_age, r.age_anomaly_flag, r.repair_status,
        r.repair_barrier_if_end_of_life, r.event_date, r.problem
      {from_clause}
      {where_sql}
      {order_sql}
      LIMIT ? OFFSET ?
    """
    summary_sql = f"""
      SELECT
        COUNT(*) AS total_matching,
        SUM(CASE WHEN r.repair_status = 'Fixed' THEN 1 ELSE 0 END) AS fixed_count,
        SUM(CASE WHEN r.repair_status = 'Repairable' THEN 1 ELSE 0 END) AS repairable_count,
        SUM(CASE WHEN r.repair_status = 'End of life' THEN 1 ELSE 0 END) AS end_of_life_count,
        SUM(CASE WHEN r.repair_status = 'Unknown' THEN 1 ELSE 0 END) AS unknown_count,
        SUM(CASE WHEN r.brand_is_unknown = 1 THEN 1 ELSE 0 END) AS unknown_brand_count,
        SUM(CASE WHEN r.problem_is_missing = 1 THEN 1 ELSE 0 END) AS missing_problem_count
      {from_clause}
      {where_sql}
    """

    with self._connect() as conn:
      items = [dict(r) for r in conn.execute(rows_sql, [*params, safe_limit, safe_offset]).fetchall()]
      agg = dict(conn.execute(summary_sql, params).fetchone())
      meta = conn.execute(
        "SELECT dataset_name, dataset_version, license_code, license_url, source_url, attribution_text FROM ora_dataset_releases LIMIT 1"
      ).fetchone()

    total = int(agg.get("total_matching") or 0)
    fixed = int(agg.get("fixed_count") or 0)
    repairable = int(agg.get("repairable_count") or 0)
    return {
      "scope": norm_scope,
      "query": query,
      "total_matching": total,
      "fixed_count": fixed,
      "repairable_count": repairable,
      "end_of_life_count": int(agg.get("end_of_life_count") or 0),
      "unknown_count": int(agg.get("unknown_count") or 0),
      "fixed_rate_pct": round((fixed * 100.0 / total), 2) if total else 0.0,
      "recoverable_rate_pct": round(((fixed + repairable) * 100.0 / total), 2) if total else 0.0,
      "data_quality": {
        "unknown_brand_count": int(agg.get("unknown_brand_count") or 0),
        "missing_problem_count": int(agg.get("missing_problem_count") or 0),
        "evidence_note": (
          "Historical community repair outcomes (Open Repair Alliance). "
          "Aggregate statistics and problem reports are observational evidence, not guaranteed repair procedures."
        ),
      },
      "attribution": dict(meta) if meta else {},
      "results": items,
    }

  def get_analytics(self, scope: str = "EEE", top_n: int = 15) -> dict[str, Any]:
    norm_scope = scope.strip().upper()
    if norm_scope not in ("EEE", "NON_EEE"):
      raise ValueError("scope must be 'EEE' or 'NON_EEE'")

    with self._connect() as conn:
      overall = conn.execute(
        "SELECT * FROM ora_aggregated_stats WHERE scope = ? AND dimension = 'overall'",
        (norm_scope,),
      ).fetchone()
      categories = [
        dict(r)
        for r in conn.execute(
          "SELECT * FROM ora_aggregated_stats WHERE scope = ? AND dimension = 'category' ORDER BY total_count DESC LIMIT ?",
          (norm_scope, top_n),
        ).fetchall()
      ]
      brands = [
        dict(r)
        for r in conn.execute(
          "SELECT * FROM ora_aggregated_stats WHERE scope = ? AND dimension = 'brand' AND dim_key != 'Unknown' ORDER BY total_count DESC LIMIT ?",
          (norm_scope, top_n),
        ).fetchall()
      ]
      countries = [
        dict(r)
        for r in conn.execute(
          "SELECT * FROM ora_aggregated_stats WHERE scope = ? AND dimension = 'country' ORDER BY total_count DESC LIMIT ?",
          (norm_scope, top_n),
        ).fetchall()
      ]
      barriers = [
        dict(r)
        for r in conn.execute(
          "SELECT * FROM ora_aggregated_stats WHERE scope = ? AND dimension = 'barrier' ORDER BY total_count DESC",
          (norm_scope,),
        ).fetchall()
      ]
      years = [
        dict(r)
        for r in conn.execute(
          "SELECT * FROM ora_aggregated_stats WHERE scope = ? AND dimension = 'year' ORDER BY CAST(dim_key AS INTEGER) ASC",
          (norm_scope,),
        ).fetchall()
      ]
      providers = [
        dict(r)
        for r in conn.execute(
          "SELECT * FROM ora_aggregated_stats WHERE scope = ? AND dimension = 'provider' ORDER BY total_count DESC",
          (norm_scope,),
        ).fetchall()
      ]
      release = conn.execute("SELECT * FROM ora_dataset_releases LIMIT 1").fetchone()

    ov = dict(overall) if overall else {}
    total = int(ov.get("total_count") or 0)
    with_brand = int(ov.get("with_brand_count") or 0)
    with_prob = int(ov.get("with_problem_count") or 0)
    with_age = int(ov.get("with_age_count") or 0)

    return {
      "scope": norm_scope,
      "overall": ov,
      "data_quality_limits": {
        "brand_completeness_pct": round(with_brand * 100.0 / total, 2) if total else 0.0,
        "problem_text_completeness_pct": round(with_prob * 100.0 / total, 2) if total else 0.0,
        "product_age_completeness_pct": round(with_age * 100.0 / total, 2) if total else 0.0,
        "flagged_year_or_age_anomalies": int(ov.get("anomaly_count") or 0),
        "interpretation_warning": (
          "Self-reported community repair outcomes (CC BY-SA 4.0). Percentages reflect historical attempts, "
          "not manufacturer failure rates or guaranteed outcomes."
        ),
      },
      "top_categories": categories,
      "top_brands": brands,
      "top_countries": countries,
      "repair_barriers": barriers,
      "yearly_trend": years,
      "data_providers": providers,
      "attribution": dict(release) if release else {},
    }

  def build_ai_evidence_context(
    self,
    *,
    device_category: str | None = None,
    brand: str | None = None,
    symptom_query: str = "",
    limit: int = 8,
  ) -> dict[str, Any]:
    """Retrieve strictly grounded historical EEE evidence & statistics for AI diagnostic grounding."""
    search_res = self.search(
      query=symptom_query,
      scope="EEE",
      product_category=device_category,
      brand=brand,
      limit=limit,
    )
    # Fallback broader query if brand+symptom returns 0 records
    broadened = False
    if search_res["total_matching"] == 0 and brand and symptom_query:
      search_res = self.search(
        query=symptom_query,
        scope="EEE",
        product_category=device_category,
        brand=None,
        limit=limit,
      )
      broadened = True

    # Aggregate top barriers among matching subset
    table = "ora_eee_repairs"
    fts_expr = _sanitize_ora_fts_query(symptom_query)
    where_clauses: list[str] = ["r.repair_barrier_if_end_of_life != ''"]
    params: list[Any] = []
    if fts_expr:
      from_sql = f"FROM ora_eee_repairs_fts JOIN {table} r ON r.rowid = ora_eee_repairs_fts.rowid"
      where_clauses.append("ora_eee_repairs_fts MATCH ?")
      params.append(fts_expr)
    else:
      from_sql = f"FROM {table} r"
    if device_category:
      where_clauses.append("r.product_category = ?")
      params.append(device_category)
    if brand and not broadened:
      where_clauses.append("LOWER(r.brand) = LOWER(?)")
      params.append(brand.strip())

    barrier_sql = f"""
      SELECT r.repair_barrier_if_end_of_life AS barrier, COUNT(*) AS count
      {from_sql}
      WHERE {' AND '.join(where_clauses)}
      GROUP BY r.repair_barrier_if_end_of_life
      ORDER BY count DESC
      LIMIT 5
    """
    with self._connect() as conn:
      top_barriers = [dict(r) for r in conn.execute(barrier_sql, params).fetchall()]

    return {
      "evidence_nature": "HISTORICAL_COMMUNITY_REPAIR_RECORDS_ONLY",
      "strict_ai_guardrail": (
        "Use ONLY the retrieved historical ORA statistics and sample records below. "
        "Do NOT invent repair steps, board schematics, IC names, or guaranteed fixes not present in FixFlow KB or ORA evidence."
      ),
      "broadened_without_brand_filter": broadened,
      "matched_records_count": search_res["total_matching"],
      "fixed_count": search_res["fixed_count"],
      "repairable_count": search_res["repairable_count"],
      "end_of_life_count": search_res["end_of_life_count"],
      "fixed_rate_pct": search_res["fixed_rate_pct"],
      "recoverable_rate_pct": search_res["recoverable_rate_pct"],
      "top_end_of_life_barriers": top_barriers,
      "data_quality": search_res["data_quality"],
      "sample_cases": [
        {
          "ora_id": r["id"],
          "product_category": r["product_category"],
          "brand": r["brand"],
          "repair_status": r["repair_status"],
          "repair_barrier": r["repair_barrier_if_end_of_life"],
          "event_date": r["event_date"],
          "country": r["country"],
          "problem": r["problem"],
        }
        for r in search_res["results"]
      ],
      "attribution": search_res["attribution"],
    }
