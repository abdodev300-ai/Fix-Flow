#!/usr/bin/env python3
"""Downloads and normalizes real, commercially-compatible open datasets from the web."""

from __future__ import annotations

import csv
import hashlib
import io
import json
import re
import urllib.request
import zipfile
from collections import Counter, defaultdict
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
KNOWLEDGE_DIR = ROOT / "app" / "src" / "main" / "assets" / "knowledge"
ORA_DIR = ROOT / "app" / "src" / "main" / "assets" / "ora"
RAW_CACHE_DIR = ROOT / "fixflow-repair-kb" / "data" / "downloaded_raw"
USER_AGENT = "FixFlow-Dataset-Ingestor/2.0 (+https://fixflow.app)"

SOURCES = {
  "etalab_refurb_prices": {
    "url": "https://static.data.gouv.fr/resources/indice-des-prix-du-reconditionne-en-france/501a6f1b-a799-402f-adfc-e86633be7757/20261203-220004/indice-prix-reconditionne-2026-11.json",
    "license": "Licence Ouverte v2.0 (Etalab / French Government Open Data)",
    "file": "etalab_refurb_prices_2026_11.json",
  },
  "ingram_laptop_repairability": {
    "url": "https://static.data.gouv.fr/resources/indice-reparabilite-ingram-micro/20260707-141821/indice-reparabilite-ingram-micro-s1-2026.csv",
    "license": "French Ministry Indice de Reparabilite Open Data (data.gouv.fr)",
    "file": "ingram_micro_s1_2026.csv",
  },
  "etalab_tv_durability": {
    "url": "https://static.data.gouv.fr/resources/fichiers-consolides-des-donnees-respectant-le-schema-indice-de-durabilite-televiseur/3df7e799-cba8-4f74-b33c-6d9db9b6361e/20261219-092503/consolidation-etalab-indice-durabilite-televiseur-v-0.1.1-20261219.csv",
    "license": "Licence Ouverte v2.0 (Etalab Consolidated Open Data)",
    "file": "etalab_tv_durability_20261219.csv",
  },
  "systemd_usb_ids": {
    "url": "https://raw.githubusercontent.com/systemd/systemd/main/hwdb.d/usb.ids",
    "license": "Public Domain / Linux USB ID Repository (linux-usb.org)",
    "file": "usb.ids",
  },
  "pciutils_pci_ids": {
    "url": "https://raw.githubusercontent.com/pciutils/pciids/master/pci.ids",
    "license": "Public Domain / BSD-style (pci-ids.ucw.cz)",
    "file": "pci.ids",
  },
  "ocp_fault_schema": {
    "url": "https://raw.githubusercontent.com/OpenComputeProject/OCP-HM-HFM-Hardware_Fault_Management/main/specs/System-Debug/src/status_dump_schema/schema.json",
    "license": "Open Compute Project Specification",
    "file": "ocp_status_dump_schema.json",
  },
}


def download_source(key: str, meta: dict[str, str]) -> tuple[bytes, str]:
  RAW_CACHE_DIR.mkdir(parents=True, exist_ok=True)
  cache_path = RAW_CACHE_DIR / meta["file"]
  if cache_path.is_file() and cache_path.stat().st_size > 0:
    data = cache_path.read_bytes()
    return data, hashlib.sha256(data).hexdigest()
  req = urllib.request.Request(meta["url"], headers={"User-Agent": USER_AGENT})
  with urllib.request.urlopen(req, timeout=30) as resp:
    data = resp.read()
  sha256 = hashlib.sha256(data).hexdigest()
  cache_path.write_bytes(data)
  return data, sha256


def build_refurbished_valuation_db(raw_bytes: bytes, source_url: str, sha256: str) -> dict:
  payload = json.loads(raw_bytes.decode("utf-8"))
  rows = payload.get("lignes", [])
  grouped: dict[tuple[str, str, str], dict] = {}
  for row in rows:
    brand = (row.get("marque") or "").strip()
    model = (row.get("modele") or "").strip()
    category = (row.get("categorie") or row.get("sous_rayon") or "").strip()
    if not brand or not model:
      continue
    median_eur = row.get("prix_median_eur")
    min_eur = row.get("prix_min_eur")
    new_eur = row.get("prix_neuf_eur")
    price_eur = median_eur if isinstance(median_eur, (int, float)) else min_eur
    if not isinstance(price_eur, (int, float)) or price_eur <= 0:
      continue
    key = (brand.upper(), model, category)
    entry = grouped.setdefault(
      key,
      {
        "brand": brand,
        "model": model,
        "category": category,
        "year": row.get("annee"),
        "prices_eur": [],
        "new_prices_eur": [],
      },
    )
    entry["prices_eur"].append(float(price_eur))
    if isinstance(new_eur, (int, float)) and new_eur > 0:
      entry["new_prices_eur"].append(float(new_eur))

  records = []
  for (_, _, _), entry in sorted(grouped.items()):
    prices = sorted(entry["prices_eur"])
    mid = prices[len(prices) // 2]
    new_vals = entry["new_prices_eur"]
    new_med = round(sorted(new_vals)[len(new_vals) // 2], 2) if new_vals else None
    records.append({
      "brand": entry["brand"],
      "model": entry["model"],
      "category": entry["category"],
      "year": entry["year"],
      "min_eur": round(min(prices), 2),
      "median_eur": round(mid, 2),
      "max_eur": round(max(prices), 2),
      "new_eur": new_med,
      "sample_tiers": len(prices),
    })

  return {
    "schema_version": 1,
    "source_title": payload.get("titre", "Indice des prix du reconditionne (France / Etalab)"),
    "source_url": source_url,
    "source_sha256": sha256,
    "license": "Licence Ouverte v2.0 (Etalab)",
    "period": payload.get("mois", "2026-11"),
    "records": records,
  }


def merge_downloaded_repairability(
  ingram_bytes: bytes,
  tv_bytes: bytes,
) -> tuple[int, int]:
  existing_path = KNOWLEDGE_DIR / "fixflow_repairability_db.json"
  existing_records = json.loads(existing_path.read_text(encoding="utf-8"))
  if not isinstance(existing_records, list):
    existing_records = existing_records.get("records", [])
  seen = {
    (str(r.get("brand", "")).strip().upper(), str(r.get("model", "")).strip().upper())
    for r in existing_records
  }

  def difficulty_pair(score: float) -> tuple[str, str]:
    if score >= 7.5:
      return "easy", "سهلة"
    if score >= 5.5:
      return "moderate", "متوسطة"
    return "hard", "صعبة / حساسة"

  added_ingram = 0
  ingram_text = ingram_bytes.decode("utf-8-sig", errors="replace")
  reader = csv.DictReader(io.StringIO(ingram_text), delimiter=";")
  for row in reader:
    brand = re.sub(r"\s+", " ", (row.get("nom_metteur_sur_le_marche") or "").strip())
    model = re.sub(r"\s+", " ", (row.get("nom_modele") or "").strip())
    raw_score = (row.get("note_ir") or "").replace(",", ".").strip()
    if not brand or not model or not raw_score:
      continue
    try:
      score = round(float(raw_score), 1)
    except ValueError:
      continue
    key = (brand.upper(), model.upper())
    if key in seen:
      continue
    seen.add(key)
    diff_en, diff_ar = difficulty_pair(score)
    existing_records.append({
      "brand": brand,
      "model": model,
      "category": "Laptop",
      "repairability_score": score,
      "max_score": 10.0,
      "difficulty": diff_en,
      "difficulty_ar": diff_ar,
      "source_page": 0,
      "image_url": "",
    })
    added_ingram += 1

  added_tv = 0
  tv_text = tv_bytes.decode("utf-8-sig", errors="replace")
  tv_reader = csv.DictReader(io.StringIO(tv_text), delimiter=",")
  for row in tv_reader:
    if added_tv >= 500:
      break
    brand = re.sub(r"\s+", " ", (row.get("nom_metteur_sur_le_marche") or row.get("marque") or "").strip())
    model = re.sub(r"\s+", " ", (row.get("nom_modele") or row.get("reference_commerciale") or "").strip())
    raw_score = (row.get("note_reparabilite") or row.get("note_id") or "").replace(",", ".").strip()
    if not brand or not model or not raw_score:
      continue
    try:
      score = round(float(raw_score), 1)
    except ValueError:
      continue
    key = (brand.upper(), model.upper())
    if key in seen:
      continue
    seen.add(key)
    diff_en, diff_ar = difficulty_pair(score)
    existing_records.append({
      "brand": brand,
      "model": model,
      "category": "TV",
      "repairability_score": score,
      "max_score": 10.0,
      "difficulty": diff_en,
      "difficulty_ar": diff_ar,
      "source_page": 0,
      "image_url": "",
    })
    added_tv += 1

  existing_path.write_text(json.dumps(existing_records, ensure_ascii=False, indent=2), encoding="utf-8")
  return added_ingram, added_tv


REPAIR_VENDOR_ALLOWLIST = {
  "05ac", "04e8", "18d1", "05c6", "0e8d", "2717", "17ef", "413c", "03f0",
  "0b05", "045e", "054c", "057e", "1050", "0483", "1a86", "10c4", "0403",
  "067b", "2109", "0bda", "8087", "8086", "10de", "1002", "1022", "144d",
  "1179", "1987", "2646", "15b7", "1c5c", "14e4", "168c", "1912", "1b21",
  "04a9", "04b8", "04f9", "0424", "046d", "04b4", "051d", "0764",
}

DIAGNOSTIC_USB_KEYWORDS = (
  "dfu", "fastboot", "adb", "edl", "qdloader", "recovery", "bootloader",
  "flash", "mtp", "uart", "jtag", "st-link", "ch340", "cp210", "ft232",
  "serial", "ups", "printer", "scanner", "pd controller", "thunderbolt",
  "hub", "ethernet", "dock", "ethernet", "diagnostics", "debug", "audio",
  "iphone", "ipad", "galaxy", "pixel", "thinkpad", "switch", "playstation",
)

DIAGNOSTIC_PCI_KEYWORDS = (
  "nvme", "ssd", "ahci", "raid", "xchi", "xhci", "thunderbolt", "usb-c",
  "ethernet", "wi-fi", "wifi", "geforce", "radeon", "uhd graphics", "xeon",
  "epyc", "ipmi", "bmc", "smbus", "lpc", "power management", "thermal",
  "audio", "host bridge", "root port", "network", "storage",
)


def parse_ids_file(raw_bytes: bytes, bus: str, max_devices: int) -> dict:
  text = raw_bytes.decode("utf-8", errors="replace")
  vendors: dict[str, str] = {}
  candidates: list[tuple[int, dict]] = []
  current_vid = ""
  current_vname = ""
  kw_tuple = DIAGNOSTIC_USB_KEYWORDS if bus == "USB" else DIAGNOSTIC_PCI_KEYWORDS
  high_priority_vids = {
    "05ac", "05c6", "04e8", "0e8d", "18d1", "0483", "0403", "1a86", "10c4",
    "051d", "0764", "17ef", "413c", "03f0", "10de", "1002", "8086", "14e4", "144d", "15b7",
  }

  vendor_re = re.compile(r"^([0-9a-fA-F]{4})\s{2}(.+)$")
  device_re = re.compile(r"^\t([0-9a-fA-F]{4})\s{2}(.+)$")

  for line in text.splitlines():
    if not line or line.startswith("#"):
      continue
    if line.startswith("C ") or line.startswith("H ") or line.startswith("AT "):
      break
    vm = vendor_re.match(line)
    if vm:
      current_vid = vm.group(1).lower()
      current_vname = vm.group(2).strip()
      if current_vid in REPAIR_VENDOR_ALLOWLIST or any(
        tok in current_vname.lower()
        for tok in (
          "apple", "samsung", "google", "qualcomm", "mediatek", "xiaomi", "lenovo",
          "dell", "hewlett", "hp", "asus", "acer", "microsoft", "sony", "nintendo",
          "intel", "amd", "nvidia", "realtek", "broadcom", "ftdi", "silicon labs",
          "qinheng", "stmicroelectronics", "microchip", "texas instruments", "phison",
          "micron", "crucial", "sandisk", "western digital", "seagate", "toshiba",
          "sk hynix", "kingston", "canon", "epson", "brother", "apc", "cyberpower",
          "logitech", "cypress", "renesas", "asmedia",
        )
      ):
        vendors[current_vid] = current_vname
      continue

    dm = device_re.match(line)
    if dm and current_vid in vendors:
      did = dm.group(1).lower()
      dname = dm.group(2).strip()
      lower_name = dname.lower()
      kw_hits = sum(1 for k in kw_tuple if k in lower_name)
      if current_vid in REPAIR_VENDOR_ALLOWLIST or kw_hits > 0:
        score = kw_hits * 25
        if current_vid in high_priority_vids:
          score += 40
        if any(k in lower_name for k in ("dfu", "qdl", "edl", "recovery", "fastboot", "adb", "st-link", "nvme", "ipmi", "bmc", "geforce", "radeon", "ups")):
          score += 60
        candidates.append((
          score,
          {
            "bus": bus,
            "vid": current_vid,
            "did": did,
            "vendor": current_vname,
            "device": dname,
          },
        ))

  candidates.sort(key=lambda pair: (-pair[0], pair[1]["vid"], pair[1]["did"]))
  devices: list[dict] = []
  seen_ids: set[tuple[str, str]] = set()
  per_vendor: Counter[str] = Counter()
  for _, rec in candidates:
    if len(devices) >= max_devices:
      break
    key = (rec["vid"], rec["did"])
    if key in seen_ids or per_vendor[rec["vid"]] >= 45:
      continue
    seen_ids.add(key)
    per_vendor[rec["vid"]] += 1
    devices.append(rec)

  return {
    "vendors": [{"vid": k, "name": v} for k, v in sorted(vendors.items())],
    "devices": sorted(devices, key=lambda d: (d["vid"], d["did"])),
  }


def expand_ora_summary(ora_zip_path: Path) -> int:
  if not ora_zip_path.is_file():
    return 0
  summary_path = ORA_DIR / "ora_v03_verified_summary.json"
  summary = json.loads(summary_path.read_text(encoding="utf-8"))

  with zipfile.ZipFile(ora_zip_path) as zf:
    eee_cases = []
    seen_eee = set()
    with zf.open("OpenRepairData_v0.3_aggregate_202607_eee.csv") as fh:
      reader = csv.DictReader(io.TextIOWrapper(fh, encoding="utf-8", errors="replace"))
      per_cat_count = Counter()
      for row in reader:
        prob = (row.get("problem") or "").strip()
        brand = (row.get("brand") or "").strip()
        cat = (row.get("product_category") or "").strip()
        if len(prob) < 18 or brand.lower() in ("", "unknown"):
          continue
        sig = (cat, brand.lower(), prob[:60].lower())
        if sig in seen_eee or per_cat_count[cat] >= 120:
          continue
        seen_eee.add(sig)
        per_cat_count[cat] += 1
        eee_cases.append({
          "id": row.get("id", ""),
          "data_provider": row.get("data_provider", ""),
          "country": row.get("country", ""),
          "product_category": cat,
          "brand": brand,
          "year_of_manufacture": row.get("year_of_manufacture", ""),
          "repair_status": row.get("repair_status", ""),
          "repair_barrier_if_end_of_life": row.get("repair_barrier_if_end_of_life", ""),
          "problem": prob[:260],
        })
        if len(eee_cases) >= 2500:
          break

    non_eee_cases = []
    seen_non = set()
    with zf.open("OpenRepairData_v0.3_aggregate_202607_non-eee.csv") as fh:
      reader = csv.DictReader(io.TextIOWrapper(fh, encoding="utf-8", errors="replace"))
      per_cat_non = Counter()
      for row in reader:
        prob = (row.get("problem") or "").strip()
        brand = (row.get("brand") or "").strip()
        cat = (row.get("product_category") or "").strip()
        if len(prob) < 18:
          continue
        sig = (cat, brand.lower(), prob[:60].lower())
        if sig in seen_non or per_cat_non[cat] >= 80:
          continue
        seen_non.add(sig)
        per_cat_non[cat] += 1
        non_eee_cases.append({
          "id": row.get("id", ""),
          "data_provider": row.get("data_provider", ""),
          "country": row.get("country", ""),
          "product_category": cat,
          "brand": brand or "Unknown",
          "year_of_manufacture": row.get("year_of_manufacture", ""),
          "repair_status": row.get("repair_status", ""),
          "repair_barrier_if_end_of_life": row.get("repair_barrier_if_end_of_life", ""),
          "problem": prob[:260],
        })
        if len(non_eee_cases) >= 350:
          break

  summary["eee_representative_cases"] = eee_cases
  summary["non_eee_representative_cases"] = non_eee_cases
  summary_path.write_text(json.dumps(summary, ensure_ascii=False), encoding="utf-8")
  return len(eee_cases) + len(non_eee_cases)


def main() -> int:
  KNOWLEDGE_DIR.mkdir(parents=True, exist_ok=True)
  downloaded: dict[str, tuple[bytes, str]] = {}
  provenance_records = []

  for key, meta in SOURCES.items():
    data, sha256 = download_source(key, meta)
    downloaded[key] = (data, sha256)
    provenance_records.append({
      "id": key,
      "url": meta["url"],
      "license": meta["license"],
      "bytes": len(data),
      "sha256": sha256,
      "fetched_at_utc": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
    })
    print(f"Downloaded {key}: {len(data):,} bytes | sha256={sha256[:16]}...")

  refurb_db = build_refurbished_valuation_db(
    downloaded["etalab_refurb_prices"][0],
    SOURCES["etalab_refurb_prices"]["url"],
    downloaded["etalab_refurb_prices"][1],
  )
  (KNOWLEDGE_DIR / "fixflow_refurbished_market_db.json").write_text(
    json.dumps(refurb_db, ensure_ascii=False, indent=2),
    encoding="utf-8",
  )

  added_ingram, added_tv = merge_downloaded_repairability(
    downloaded["ingram_laptop_repairability"][0],
    downloaded["etalab_tv_durability"][0],
  )

  usb_parsed = parse_ids_file(downloaded["systemd_usb_ids"][0], "USB", max_devices=900)
  pci_parsed = parse_ids_file(downloaded["pciutils_pci_ids"][0], "PCI", max_devices=900)
  hw_registry = {
    "schema_version": 1,
    "usb_source": SOURCES["systemd_usb_ids"]["url"],
    "usb_sha256": downloaded["systemd_usb_ids"][1],
    "pci_source": SOURCES["pciutils_pci_ids"]["url"],
    "pci_sha256": downloaded["pciutils_pci_ids"][1],
    "vendors": usb_parsed["vendors"] + pci_parsed["vendors"],
    "devices": usb_parsed["devices"] + pci_parsed["devices"],
  }
  (KNOWLEDGE_DIR / "fixflow_hardware_ids_db.json").write_text(
    json.dumps(hw_registry, ensure_ascii=False),
    encoding="utf-8",
  )

  ora_count = expand_ora_summary(ROOT / "fixflow-repair-kb" / "data" / "ora_raw" / "OpenRepairData_v0.3_aggregate_202607.zip")

  (KNOWLEDGE_DIR / "dataset_provenance.json").write_text(
    json.dumps(
      {
        "generated_at_utc": datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ"),
        "datasets": provenance_records,
        "summary": {
          "refurbished_market_models": len(refurb_db["records"]),
          "repairability_added_ingram": added_ingram,
          "repairability_added_etalab_tv": added_tv,
          "hardware_id_vendors": len(hw_registry["vendors"]),
          "hardware_id_devices": len(hw_registry["devices"]),
          "ora_indexed_cases": ora_count,
        },
      },
      ensure_ascii=False,
      indent=2,
    ),
    encoding="utf-8",
  )
  print("SUMMARY:", json.dumps({
    "refurb_models": len(refurb_db["records"]),
    "added_ingram": added_ingram,
    "added_tv": added_tv,
    "hw_vendors": len(hw_registry["vendors"]),
    "hw_devices": len(hw_registry["devices"]),
    "ora_indexed_cases": ora_count,
  }))
  return 0


if __name__ == "__main__":
  raise SystemExit(main())
