package com.example.domain

import com.example.data.local.RepairOrderEntity
import com.example.security.StaffRole
import org.json.JSONObject

sealed interface TransitionDecision {
  data object Allowed : TransitionDecision
  data class Rejected(val reasonEn: String, val reasonAr: String) : TransitionDecision
}

object OrderStateMachine {

  private val allowedGraph: Map<RepairStatus, Set<RepairStatus>> = mapOf(
    RepairStatus.RECEIVED to setOf(
      RepairStatus.DIAGNOSING,
      RepairStatus.WAITING_FOR_PARTS,
      RepairStatus.IN_PROGRESS,
      RepairStatus.CANCELLED,
    ),
    RepairStatus.DIAGNOSING to setOf(
      RepairStatus.WAITING_FOR_PARTS,
      RepairStatus.IN_PROGRESS,
      RepairStatus.READY_FOR_PICKUP,
      RepairStatus.CANCELLED,
    ),
    RepairStatus.WAITING_FOR_PARTS to setOf(
      RepairStatus.DIAGNOSING,
      RepairStatus.IN_PROGRESS,
      RepairStatus.READY_FOR_PICKUP,
      RepairStatus.CANCELLED,
    ),
    RepairStatus.IN_PROGRESS to setOf(
      RepairStatus.DIAGNOSING,
      RepairStatus.WAITING_FOR_PARTS,
      RepairStatus.READY_FOR_PICKUP,
      RepairStatus.CANCELLED,
    ),
    RepairStatus.READY_FOR_PICKUP to setOf(
      RepairStatus.IN_PROGRESS,
      RepairStatus.DELIVERED,
      RepairStatus.CANCELLED,
    ),
    RepairStatus.DELIVERED to setOf(
      RepairStatus.DIAGNOSING,
    ),
    RepairStatus.CANCELLED to setOf(
      RepairStatus.RECEIVED,
    ),
  )

  fun allowedTargets(from: RepairStatus): Set<RepairStatus> =
    allowedGraph[from].orEmpty()

  fun validateTransition(
    from: RepairStatus,
    to: RepairStatus,
    actorRole: StaffRole,
    reason: String = "",
  ): TransitionDecision {
    if (from == to) {
      return TransitionDecision.Rejected(
        reasonEn = "Order is already in ${to.name}",
        reasonAr = "الطلب بالفعل في نفس الحالة",
      )
    }
    if (to !in allowedTargets(from)) {
      return TransitionDecision.Rejected(
        reasonEn = "Invalid transition from ${from.name} to ${to.name}",
        reasonAr = "انتقال حالة غير مسموح من ${from.name} إلى ${to.name}",
      )
    }
    if (from.isTerminal && actorRole != StaffRole.OWNER && actorRole != StaffRole.MANAGER) {
      return TransitionDecision.Rejected(
        reasonEn = "Reopening a ${from.name} order requires Owner or Manager role",
        reasonAr = "إعادة فتح طلب مغلق تتطلب صلاحية المالك أو المدير",
      )
    }
    if (from.isTerminal && reason.isBlank()) {
      return TransitionDecision.Rejected(
        reasonEn = "A written reason is required to reopen a ${from.name} order",
        reasonAr = "يجب إدخال سبب واضح لإعادة فتح طلب مغلق",
      )
    }
    return TransitionDecision.Allowed
  }

  fun computeJsonDiff(before: RepairOrderEntity, after: RepairOrderEntity): String {
    val diff = JSONObject()
    fun compare(field: String, oldVal: Any?, newVal: Any?) {
      if (oldVal != newVal) {
        diff.put(
          field,
          JSONObject()
            .put("from", oldVal?.toString() ?: "")
            .put("to", newVal?.toString() ?: ""),
        )
      }
    }
    compare("status", before.status.name, after.status.name)
    compare("laborCostCents", before.laborCostCents, after.laborCostCents)
    compare("partsCostCents", before.partsCostCents, after.partsCostCents)
    compare("discountCents", before.discountCents, after.discountCents)
    compare("taxRatePercent", before.taxRatePercent, after.taxRatePercent)
    compare("totalAmountCents", before.totalAmountCents, after.totalAmountCents)
    compare("amountPaidCents", before.amountPaidCents, after.amountPaidCents)
    compare("warrantyDays", before.warrantyDays, after.warrantyDays)
    compare("technicianName", before.technicianName, after.technicianName)
    compare("diagnosticNotes", before.diagnosticNotes, after.diagnosticNotes)
    return diff.toString()
  }

  fun transitionEdges(): List<Pair<RepairStatus, Set<RepairStatus>>> =
    RepairStatus.entries.map { status -> status to allowedTargets(status) }
}
