"""FixFlow Repair Knowledge Base Engine (Standalone)."""

from .db import KnowledgeBaseDB
from .ingestor import BundleIngestor, IngestionReport
from .ora_ingestor import ORAImportReport, ORAIngestor
from .ora_store import ORAKnowledgeStore
from .scope_guard import LicensePolicyError, ScopeViolationError, validate_commercial_source, validate_scope_text

__all__ = [
  "KnowledgeBaseDB",
  "BundleIngestor",
  "IngestionReport",
  "ORAIngestor",
  "ORAImportReport",
  "ORAKnowledgeStore",
  "ScopeViolationError",
  "LicensePolicyError",
  "validate_scope_text",
  "validate_commercial_source",
]
