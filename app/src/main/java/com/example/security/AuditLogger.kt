package com.example.security

import org.json.JSONObject
import java.io.File
import java.util.UUID

enum class AuditSeverity {
  INFO,
  WARNING,
  CRITICAL,
}

enum class AuditAction {
  ORDER_CREATED,
  ORDER_UPDATED,
  ORDER_DELETED,
  ORDER_STATUS_CHANGED,
  CUSTOMER_SAVED,
  CUSTOMER_DELETED,
  STOCK_ADJUSTED,
  NEGATIVE_STOCK_OVERRIDDEN,
  INVOICE_GENERATED,
  PAYMENT_RECORDED,
  REFUND_ISSUED,
  EXPENSE_ADDED,
  EXPENSE_DELETED,
  SETTINGS_UPDATED,
  BACKUP_EXPORTED,
  BACKUP_RESTORED,
  STAFF_SAVED,
  STAFF_DELETED,
  SUPPLIER_SAVED,
  SUPPLIER_DELETED,
  RBAC_ACCESS_DENIED,
  TENANT_BOUNDARY_VIOLATION,
  SESSION_CHANGED,
  AI_DIAGNOSTIC_RUN,
  CLOUD_SYNC_COMPLETED,
  PASSPORT_GENERATED,
}

data class AuditLogEntry(
  val id: String = UUID.randomUUID().toString(),
  val tenantId: String,
  val branchId: String,
  val actorUserId: String,
  val actorRole: StaffRole,
  val action: AuditAction,
  val targetType: String,
  val targetId: String,
  val severity: AuditSeverity = AuditSeverity.INFO,
  val summary: String,
  val metadataJson: String = "{}",
  val timestampMillis: Long = System.currentTimeMillis(),
)

interface AuditSink {
  fun append(entry: AuditLogEntry)
  fun readRecent(limit: Int = 100): List<AuditLogEntry>
}

class InMemoryAuditSink(private val maxEntries: Int = 500) : AuditSink {
  private val lock = Any()
  private val entries = ArrayDeque<AuditLogEntry>()

  override fun append(entry: AuditLogEntry) {
    synchronized(lock) {
      if (entries.size >= maxEntries) {
        entries.removeFirst()
      }
      entries.addLast(entry)
    }
  }

  override fun readRecent(limit: Int): List<AuditLogEntry> {
    synchronized(lock) {
      return entries.toList().asReversed().take(limit.coerceAtLeast(1))
    }
  }
}

class FileAuditSink(
  private val file: File,
  private val fallbackMemory: InMemoryAuditSink = InMemoryAuditSink(),
) : AuditSink {
  private val lock = Any()

  override fun append(entry: AuditLogEntry) {
    fallbackMemory.append(entry)
    synchronized(lock) {
      runCatching {
        file.parentFile?.mkdirs()
        val line = JSONObject().apply {
          put("id", entry.id)
          put("tenantId", entry.tenantId)
          put("branchId", entry.branchId)
          put("actorUserId", entry.actorUserId)
          put("actorRole", entry.actorRole.name)
          put("action", entry.action.name)
          put("targetType", entry.targetType)
          put("targetId", entry.targetId)
          put("severity", entry.severity.name)
          put("summary", entry.summary)
          put("metadataJson", entry.metadataJson)
          put("timestampMillis", entry.timestampMillis)
        }.toString()
        file.appendText("$line\n", Charsets.UTF_8)
      }
    }
  }

  override fun readRecent(limit: Int): List<AuditLogEntry> {
    synchronized(lock) {
      if (!file.exists()) return fallbackMemory.readRecent(limit)
      return runCatching {
        file.readLines(Charsets.UTF_8)
          .asReversed()
          .asSequence()
          .filter { it.isNotBlank() }
          .take(limit.coerceAtLeast(1))
          .mapNotNull { raw ->
            runCatching {
              val o = JSONObject(raw)
              AuditLogEntry(
                id = o.getString("id"),
                tenantId = o.getString("tenantId"),
                branchId = o.getString("branchId"),
                actorUserId = o.getString("actorUserId"),
                actorRole = StaffRole.entries.firstOrNull { it.name == o.optString("actorRole") } ?: StaffRole.OWNER,
                action = AuditAction.valueOf(o.getString("action")),
                targetType = o.optString("targetType"),
                targetId = o.optString("targetId"),
                severity = AuditSeverity.entries.firstOrNull { it.name == o.optString("severity") } ?: AuditSeverity.INFO,
                summary = o.optString("summary"),
                metadataJson = o.optString("metadataJson", "{}"),
                timestampMillis = o.optLong("timestampMillis"),
              )
            }.getOrNull()
          }
          .toList()
      }.getOrElse { fallbackMemory.readRecent(limit) }
    }
  }
}

/**
 * Append-only security & operational audit logger.
 * Strips sensitive credential patterns before persisting entries.
 */
class AuditLogger(
  private val sink: AuditSink = InMemoryAuditSink(),
) {
  fun log(
    session: TenantSession,
    action: AuditAction,
    targetType: String,
    targetId: String,
    summary: String,
    severity: AuditSeverity = AuditSeverity.INFO,
    metadata: Map<String, String> = emptyMap(),
  ): AuditLogEntry {
    val sanitizedSummary = sanitizeText(summary)
    val metaObj = JSONObject()
    metadata.forEach { (k, v) ->
      if (!isSensitiveKey(k)) {
        metaObj.put(k, sanitizeText(v))
      }
    }
    val entry = AuditLogEntry(
      tenantId = session.tenantId,
      branchId = session.branchId,
      actorUserId = session.actorUserId,
      actorRole = session.role,
      action = action,
      targetType = targetType.trim().ifBlank { "Entity" },
      targetId = targetId.trim(),
      severity = severity,
      summary = sanitizedSummary,
      metadataJson = metaObj.toString(),
    )
    sink.append(entry)
    return entry
  }

  fun recentEntries(limit: Int = 100): List<AuditLogEntry> = sink.readRecent(limit)

  private fun isSensitiveKey(key: String): Boolean {
    val lower = key.lowercase()
    return "password" in lower || "token" in lower || "secret" in lower || "api_key" in lower || "apikey" in lower
  }

  private fun sanitizeText(raw: String): String =
    raw.replace(Regex("(?i)(AIza[0-9A-Za-z_-]{20,}|Bearer\\s+[A-Za-z0-9._-]+)"), "[REDACTED]")
      .take(400)
}
