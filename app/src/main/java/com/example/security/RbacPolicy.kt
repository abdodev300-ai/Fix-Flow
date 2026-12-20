package com.example.security

enum class FixFlowPermission {
  VIEW_DASHBOARD,
  CREATE_REPAIR_ORDER,
  EDIT_REPAIR_ORDER,
  DELETE_REPAIR_ORDER,
  CHANGE_ORDER_STATUS,
  MANAGE_CUSTOMERS,
  DELETE_CUSTOMER,
  VIEW_INVENTORY,
  MODIFY_INVENTORY_STOCK,
  AUTHORIZE_NEGATIVE_STOCK,
  MANAGE_SUPPLIERS_AND_PO,
  CREATE_QUOTATION_OR_INVOICE,
  RECORD_PAYMENT,
  ISSUE_REFUND,
  CLOSE_CASH_DRAWER,
  MANAGE_EXPENSES,
  VIEW_FINANCIAL_REPORTS,
  VIEW_PROFIT_MARGINS,
  EXPORT_OR_RESTORE_BACKUP,
  MANAGE_SETTINGS,
  MANAGE_STAFF_AND_ROLES,
  VIEW_AUDIT_LOGS,
  USE_AI_DIAGNOSTICS,
  MANAGE_CLOUD_SYNC,
}

class RbacDeniedException(
  val role: StaffRole,
  val permission: FixFlowPermission,
) : SecurityException("Role ${role.name} lacks required permission ${permission.name}")

/**
 * Zero-Trust Role-Based Access Control (RBAC) policy engine.
 * Every permission is explicitly mapped per role; unknown/unlisted grants are denied by default.
 */
object RbacPolicy {

  private val roleMatrix: Map<StaffRole, Set<FixFlowPermission>> = mapOf(
    StaffRole.OWNER to FixFlowPermission.entries.toSet(),
    StaffRole.MANAGER to setOf(
      FixFlowPermission.VIEW_DASHBOARD,
      FixFlowPermission.CREATE_REPAIR_ORDER,
      FixFlowPermission.EDIT_REPAIR_ORDER,
      FixFlowPermission.DELETE_REPAIR_ORDER,
      FixFlowPermission.CHANGE_ORDER_STATUS,
      FixFlowPermission.MANAGE_CUSTOMERS,
      FixFlowPermission.DELETE_CUSTOMER,
      FixFlowPermission.VIEW_INVENTORY,
      FixFlowPermission.MODIFY_INVENTORY_STOCK,
      FixFlowPermission.AUTHORIZE_NEGATIVE_STOCK,
      FixFlowPermission.MANAGE_SUPPLIERS_AND_PO,
      FixFlowPermission.CREATE_QUOTATION_OR_INVOICE,
      FixFlowPermission.RECORD_PAYMENT,
      FixFlowPermission.ISSUE_REFUND,
      FixFlowPermission.CLOSE_CASH_DRAWER,
      FixFlowPermission.MANAGE_EXPENSES,
      FixFlowPermission.VIEW_FINANCIAL_REPORTS,
      FixFlowPermission.VIEW_PROFIT_MARGINS,
      FixFlowPermission.EXPORT_OR_RESTORE_BACKUP,
      FixFlowPermission.MANAGE_SETTINGS,
      FixFlowPermission.VIEW_AUDIT_LOGS,
      FixFlowPermission.USE_AI_DIAGNOSTICS,
      FixFlowPermission.MANAGE_CLOUD_SYNC,
    ),
    StaffRole.TECHNICIAN to setOf(
      FixFlowPermission.VIEW_DASHBOARD,
      FixFlowPermission.CREATE_REPAIR_ORDER,
      FixFlowPermission.EDIT_REPAIR_ORDER,
      FixFlowPermission.CHANGE_ORDER_STATUS,
      FixFlowPermission.VIEW_INVENTORY,
      FixFlowPermission.MODIFY_INVENTORY_STOCK,
      FixFlowPermission.USE_AI_DIAGNOSTICS,
    ),
    StaffRole.CASHIER to setOf(
      FixFlowPermission.VIEW_DASHBOARD,
      FixFlowPermission.CREATE_REPAIR_ORDER,
      FixFlowPermission.MANAGE_CUSTOMERS,
      FixFlowPermission.VIEW_INVENTORY,
      FixFlowPermission.CREATE_QUOTATION_OR_INVOICE,
      FixFlowPermission.RECORD_PAYMENT,
      FixFlowPermission.CLOSE_CASH_DRAWER,
    ),
    StaffRole.INVENTORY_CLERK to setOf(
      FixFlowPermission.VIEW_DASHBOARD,
      FixFlowPermission.VIEW_INVENTORY,
      FixFlowPermission.MODIFY_INVENTORY_STOCK,
      FixFlowPermission.MANAGE_SUPPLIERS_AND_PO,
    ),
    StaffRole.VIEWER to setOf(
      FixFlowPermission.VIEW_DASHBOARD,
      FixFlowPermission.VIEW_INVENTORY,
    ),
  )

  fun permissionsFor(role: StaffRole): Set<FixFlowPermission> = roleMatrix[role].orEmpty()

  fun hasPermission(role: StaffRole, permission: FixFlowPermission): Boolean =
    permission in permissionsFor(role)

  fun hasPermission(session: TenantSession, permission: FixFlowPermission): Boolean =
    hasPermission(session.role, permission)

  fun requirePermission(
    session: TenantSession,
    permission: FixFlowPermission,
    targetType: String = "Action",
    targetId: String = "",
    auditLogger: AuditLogger? = null,
  ) {
    if (!hasPermission(session, permission)) {
      auditLogger?.log(
        session = session,
        action = AuditAction.RBAC_ACCESS_DENIED,
        targetType = targetType,
        targetId = targetId,
        severity = AuditSeverity.WARNING,
        summary = "Denied ${permission.name} for role ${session.role.name}",
      )
      throw RbacDeniedException(session.role, permission)
    }
  }
}
