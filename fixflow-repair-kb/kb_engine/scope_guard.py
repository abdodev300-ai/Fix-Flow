"""Strict hardware domain scope & commercial licensing guard for FixFlow Repair KB."""

from __future__ import annotations

import re
from typing import Any, Mapping


class ScopeViolationError(ValueError):
  """Raised when content references excluded hobbyist boards or general electronics tutorials."""


class LicensePolicyError(ValueError):
  """Raised when a source lacks verified commercial-use clearance."""


DISALLOWED_SCOPE_PATTERNS: tuple[tuple[str, re.Pattern[str]], ...] = (
  ("Arduino", re.compile(r"\barduino\b", re.IGNORECASE)),
  ("ESP32", re.compile(r"\besp[\s_-]?32\b", re.IGNORECASE)),
  ("ESP8266", re.compile(r"\besp[\s_-]?8266\b", re.IGNORECASE)),
  ("Raspberry Pi", re.compile(r"\braspberry\s*pi\b", re.IGNORECASE)),
  ("NodeMCU", re.compile(r"\bnodemcu\b", re.IGNORECASE)),
  ("Wemos D1", re.compile(r"\bwemos\b", re.IGNORECASE)),
  ("Breadboard DIY", re.compile(r"\bbreadboard\b", re.IGNORECASE)),
  ("Hobbyist Electronics Tutorial", re.compile(r"\b(hobbyist|diy)\s+(electronics|circuit)\s+(kit|tutorial)\b", re.IGNORECASE)),
  ("Microcontroller Blink Sketch", re.compile(r"\b(led\s+blink\s+sketch|arduino\s+uno|arduino\s+nano|arduino\s+mega)\b", re.IGNORECASE)),
)

ALLOWED_CATEGORY_CODES = frozenset({
  "SMARTPHONES_TABLETS",
  "LAPTOPS_COMPUTERS",
  "MONITORS_TVS",
  "GAMING_CONSOLES",
  "HOME_ELECTRONICS",
  "BOARD_POWER_IC_SUBSYSTEMS",
})

ALLOWED_URL_PREFIXES = ("https://", "http://", "internal://", "manual://")


def validate_scope_text(text: str, field_name: str = "record") -> None:
  """Ensure text stays strictly inside finished electronic devices repair."""
  if not text:
    return
  for label, pattern in DISALLOWED_SCOPE_PATTERNS:
    if pattern.search(text):
      raise ScopeViolationError(
        f"Excluded hobbyist/educational topic '{label}' detected in {field_name}. "
        "FixFlow Repair KB covers finished commercial/consumer electronics only."
      )


def validate_category_code(category_code: str) -> None:
  if category_code not in ALLOWED_CATEGORY_CODES:
    raise ScopeViolationError(
      f"Unsupported category_code '{category_code}'. Must be one of: {sorted(ALLOWED_CATEGORY_CODES)}"
    )


def validate_optional_url(url: str, field_name: str) -> None:
  clean = url.strip()
  if not clean:
    return
  if not clean.startswith(("https://", "http://")):
    raise ValueError(f"Unsafe URL scheme in '{field_name}': must start with http:// or https://")
  if ".." in clean or "\x00" in clean:
    raise ValueError(f"Unsafe characters in '{field_name}'.")


def validate_commercial_source(source: Mapping[str, Any], commercial_license_codes: set[str]) -> None:
  """Verify source provenance, URL format, retrieval timestamp, and commercial clearance."""
  source_id = str(source.get("id", "")).strip()
  if not source_id:
    raise LicensePolicyError("Source record missing non-empty 'id'.")

  source_url = str(source.get("source_url", "")).strip()
  if not source_url.startswith(ALLOWED_URL_PREFIXES):
    raise LicensePolicyError(f"Source '{source_id}' has invalid source_url '{source_url}'.")

  if ".." in source_url or "\x00" in source_url:
    raise LicensePolicyError(f"Source '{source_id}' contains unsafe path characters.")

  retrieved_at = str(source.get("retrieved_at", "")).strip()
  if not retrieved_at:
    raise LicensePolicyError(f"Source '{source_id}' must record 'retrieved_at' timestamp.")

  license_code = str(source.get("license_code", "")).strip()
  if license_code not in commercial_license_codes:
    raise LicensePolicyError(
      f"Source '{source_id}' license '{license_code}' is not cleared for commercial use."
    )

  clearance = str(source.get("commercial_clearance_status", "")).strip()
  if clearance != "VERIFIED":
    raise LicensePolicyError(
      f"Source '{source_id}' commercial_clearance_status must be 'VERIFIED', got '{clearance}'."
    )
