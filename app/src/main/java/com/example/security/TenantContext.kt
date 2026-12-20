package com.example.security

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class StaffRole(val enLabel: String, val arLabel: String) {
  OWNER("Owner", "المالك"),
  MANAGER("Branch Manager", "مدير الفرع"),
  TECHNICIAN("Technician", "فني صيانة"),
  CASHIER("Cashier / Reception", "أمين صندوق / استقبال"),
  INVENTORY_CLERK("Inventory Clerk", "أمين مخزون"),
  VIEWER("Read-Only Viewer", "مشاهد فقط");

  fun label(isArabic: Boolean): String = if (isArabic) arLabel else enLabel
}

enum class WorkshopPlan(val code: String, val maxBranches: Int, val maxStaff: Int) {
  FREE_OFFLINE("FREE_OFFLINE", maxBranches = 1, maxStaff = 3),
  PRO_WORKSHOP("PRO_WORKSHOP", maxBranches = 3, maxStaff = 15),
  ENTERPRISE_MULTI_BRANCH("ENTERPRISE_MULTI_BRANCH", maxBranches = 50, maxStaff = 500);
}

data class TenantSession(
  val tenantId: String = DEFAULT_LOCAL_TENANT_ID,
  val branchId: String = DEFAULT_LOCAL_BRANCH_ID,
  val actorUserId: String = DEFAULT_LOCAL_ACTOR_ID,
  val actorDisplayName: String = "Workshop Owner",
  val role: StaffRole = StaffRole.OWNER,
  val plan: WorkshopPlan = WorkshopPlan.FREE_OFFLINE,
  val isAuthenticatedCloudUser: Boolean = false,
  val isOfflineOnlyMode: Boolean = true,
) {
  init {
    require(tenantId.isNotBlank()) { "tenantId must not be blank" }
    require(branchId.isNotBlank()) { "branchId must not be blank" }
    require(actorUserId.isNotBlank()) { "actorUserId must not be blank" }
  }

  companion object {
    const val DEFAULT_LOCAL_TENANT_ID = "local-workshop"
    const val DEFAULT_LOCAL_BRANCH_ID = "main-branch"
    const val DEFAULT_LOCAL_ACTOR_ID = "local-owner"
  }
}

class TenantBoundaryException(message: String) : SecurityException(message)

/**
 * Holds the active tenant, branch, actor, and role context across the application.
 * Defaults to a single-tenant offline owner session so existing local workshops work seamlessly
 * while enforcing strict tenant/branch boundaries whenever multi-tenant or staff sessions are active.
 */
class TenantContext(
  initialSession: TenantSession = TenantSession(),
  private val auditLogger: AuditLogger? = null,
) {
  private val _session = MutableStateFlow(initialSession)
  val sessionFlow: StateFlow<TenantSession> = _session.asStateFlow()

  fun current(): TenantSession = _session.value

  fun updateSession(next: TenantSession) {
    val previous = _session.value
    _session.value = next
    if (previous.tenantId != next.tenantId ||
      previous.branchId != next.branchId ||
      previous.actorUserId != next.actorUserId ||
      previous.role != next.role
    ) {
      auditLogger?.log(
        session = next,
        action = AuditAction.SESSION_CHANGED,
        targetType = "TenantSession",
        targetId = "${next.tenantId}:${next.branchId}",
        summary = "Active session switched to ${next.actorUserId} (${next.role.name})",
      )
    }
  }

  fun resetToLocalOwner() {
    updateSession(TenantSession())
  }

  fun validateTenantBoundary(recordTenantId: String, targetType: String = "Record", targetId: String = "") {
    val active = _session.value
    if (recordTenantId.isBlank() || recordTenantId != active.tenantId) {
      auditLogger?.log(
        session = active,
        action = AuditAction.TENANT_BOUNDARY_VIOLATION,
        targetType = targetType,
        targetId = targetId,
        severity = AuditSeverity.CRITICAL,
        summary = "Blocked cross-tenant access to tenant='$recordTenantId' from active tenant='${active.tenantId}'",
      )
      throw TenantBoundaryException(
        "Cross-tenant access denied: active=${active.tenantId}, target=$recordTenantId",
      )
    }
  }

  fun validateBranchBoundary(recordBranchId: String, targetType: String = "Record", targetId: String = "") {
    val active = _session.value
    if (active.role == StaffRole.OWNER && recordBranchId.isNotBlank()) {
      return
    }
    if (recordBranchId.isBlank() || recordBranchId != active.branchId) {
      auditLogger?.log(
        session = active,
        action = AuditAction.TENANT_BOUNDARY_VIOLATION,
        targetType = targetType,
        targetId = targetId,
        severity = AuditSeverity.CRITICAL,
        summary = "Blocked cross-branch access to branch='$recordBranchId' from active branch='${active.branchId}'",
      )
      throw TenantBoundaryException(
        "Cross-branch access denied: active=${active.branchId}, target=$recordBranchId",
      )
    }
  }
}
