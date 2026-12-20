package com.example.data.local

import com.example.security.AuditAction
import com.example.security.AuditLogEntry
import com.example.security.AuditSeverity
import com.example.security.AuditSink
import com.example.security.InMemoryAuditSink
import com.example.security.StaffRole
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

fun AuditLogEntry.toEntity(): AuditLogEntity = AuditLogEntity(
  id = id,
  tenantId = tenantId,
  branchId = branchId,
  actorUserId = actorUserId,
  actorRole = actorRole.name,
  action = action.name,
  targetType = targetType,
  targetId = targetId,
  severity = severity.name,
  summary = summary,
  metadataJson = metadataJson,
  timestampMillis = timestampMillis,
)

fun AuditLogEntity.toDomain(): AuditLogEntry = AuditLogEntry(
  id = id,
  tenantId = tenantId,
  branchId = branchId,
  actorUserId = actorUserId,
  actorRole = StaffRole.entries.firstOrNull { it.name == actorRole } ?: StaffRole.OWNER,
  action = AuditAction.entries.firstOrNull { it.name == action } ?: AuditAction.SETTINGS_UPDATED,
  targetType = targetType,
  targetId = targetId,
  severity = AuditSeverity.entries.firstOrNull { it.name == severity } ?: AuditSeverity.INFO,
  summary = summary,
  metadataJson = metadataJson,
  timestampMillis = timestampMillis,
)

/**
 * Persists AuditLogEntry events into Room `audit_logs` while maintaining a fast in-memory ring cache
 * so synchronous RBAC / tenant-boundary calls never block caller threads.
 */
class RoomAuditSink(
  private val dao: FixFlowDao,
  private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
  private val memoryFallback: InMemoryAuditSink = InMemoryAuditSink(),
) : AuditSink {

  override fun append(entry: AuditLogEntry) {
    memoryFallback.append(entry)
    scope.launch {
      runCatching { dao.insertAuditLog(entry.toEntity()) }
    }
  }

  override fun readRecent(limit: Int): List<AuditLogEntry> = memoryFallback.readRecent(limit)

  suspend fun persistNow(entry: AuditLogEntry) {
    memoryFallback.append(entry)
    dao.insertAuditLog(entry.toEntity())
  }
}
