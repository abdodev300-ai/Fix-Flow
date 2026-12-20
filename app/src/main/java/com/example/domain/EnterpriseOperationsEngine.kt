package com.example.domain

import com.example.data.backup.BackupManager
import com.example.data.local.RepairOrderEntity
import kotlin.math.roundToInt

enum class ServicePriority(
  val responseMinutes: Long,
  val resolutionMinutes: Long,
) {
  P1_CRITICAL(responseMinutes = 120L, resolutionMinutes = 240L),
  P2_HIGH(responseMinutes = 240L, resolutionMinutes = 1440L),
  P3_STANDARD(responseMinutes = 720L, resolutionMinutes = 4320L),
  P4_LOW(responseMinutes = 1440L, resolutionMinutes = 10080L),
}

enum class ContractTier(val slaMultiplierPercent: Int, val autoApproveCapCents: Long) {
  STANDARD(slaMultiplierPercent = 100, autoApproveCapCents = 15_000L),
  GOLD_MSA(slaMultiplierPercent = 75, autoApproveCapCents = 50_000L),
  PLATINUM_MSA(slaMultiplierPercent = 50, autoApproveCapCents = 150_000L),
}

enum class BillingTerms {
  PREPAID,
  NET_15,
  NET_30,
  NET_60,
}

enum class SlaHealthState {
  ON_TRACK,
  AT_RISK,
  BREACHED,
  FULFILLED,
}

enum class RmaDisposition {
  LOCAL_BENCH_REPAIR,
  VENDOR_WARRANTY_RMA,
  DEPOT_SWAP_POOL,
  CORE_CREDIT_RETURN,
}

enum class ApprovalTier {
  AUTO_APPROVED,
  WORKSHOP_MANAGER_REQUIRED,
  FINANCE_VP_REQUIRED,
}

data class EnterpriseAccountPolicy(
  val accountName: String,
  val taxVatId: String,
  val contractTier: ContractTier,
  val billingTerms: BillingTerms,
  val maxResponsePriority: ServicePriority,
)

data class SlaAssessment(
  val orderId: String,
  val orderNumber: String,
  val priority: ServicePriority,
  val elapsedMinutes: Long,
  val targetResolutionMinutes: Long,
  val elapsedPct: Int,
  val remainingMinutes: Long,
  val state: SlaHealthState,
)

data class FleetRepeatAssetAlert(
  val serialOrImei: String,
  val deviceLabel: String,
  val orderCount: Int,
  val recommendedAction: RmaDisposition,
)

data class BomApprovalDecision(
  val quoteTotalCents: Long,
  val tier: ContractTier,
  val approvalTier: ApprovalTier,
  val thresholdCents: Long,
)

data class EnterpriseFleetSummary(
  val openOrders: Int,
  val breachedCount: Int,
  val atRiskCount: Int,
  val onTrackCount: Int,
  val repeatAssetAlerts: List<FleetRepeatAssetAlert>,
  val assessments: List<SlaAssessment>,
)

object EnterpriseOperationsEngine {

  private fun isWarrantyOrder(order: RepairOrderEntity): Boolean {
    val text = "${order.reportedProblem} ${order.diagnosticNotes} ${order.conditionAtIntake}".lowercase()
    return text.contains("warranty") ||
      text.contains("rma") ||
      text.contains("return") ||
      text.contains("ضمان") ||
      text.contains("مرتجع")
  }

  fun inferPriority(order: RepairOrderEntity): ServicePriority {
    val cat = order.deviceCategory.uppercase()
    val prob = order.reportedProblem.lowercase()
    return when {
      cat.contains("SERVER") || cat.contains("STORAGE") || prob.contains("p1") || prob.contains("outage") || prob.contains("production") ->
        ServicePriority.P1_CRITICAL
      isWarrantyOrder(order) || cat.contains("NETWORK") || cat.contains("POWER") || prob.contains("urgent") || prob.contains("مستعجل") ->
        ServicePriority.P2_HIGH
      order.expectedCompletionDate != null -> ServicePriority.P3_STANDARD
      else -> ServicePriority.P4_LOW
    }
  }

  fun evaluateOrderSla(
    order: RepairOrderEntity,
    nowMillis: Long,
    tier: ContractTier = ContractTier.STANDARD,
  ): SlaAssessment {
    val priority = inferPriority(order)
    val scaledTargetMins = ((priority.resolutionMinutes * tier.slaMultiplierPercent) / 100L).coerceAtLeast(60L)
    if (order.status == RepairStatus.DELIVERED || order.status == RepairStatus.CANCELLED || order.status == RepairStatus.READY_FOR_PICKUP) {
      val closedAt = (order.actualDeliveryDate ?: order.updatedAt).coerceAtLeast(order.dateReceived)
      val tookMins = ((closedAt - order.dateReceived) / 60_000L).coerceAtLeast(0L)
      return SlaAssessment(
        orderId = order.id,
        orderNumber = order.orderNumber,
        priority = priority,
        elapsedMinutes = tookMins,
        targetResolutionMinutes = scaledTargetMins,
        elapsedPct = ((tookMins.toDouble() / scaledTargetMins) * 100.0).roundToInt().coerceIn(0, 999),
        remainingMinutes = (scaledTargetMins - tookMins).coerceAtLeast(0L),
        state = SlaHealthState.FULFILLED,
      )
    }

    val safeStart = order.dateReceived.coerceAtMost(nowMillis)
    val elapsedMins = ((nowMillis - safeStart) / 60_000L).coerceAtLeast(0L)
    val explicitDeadlineMins = order.expectedCompletionDate?.let { due ->
      ((due - safeStart) / 60_000L).coerceAtLeast(60L)
    }
    val effectiveTarget = explicitDeadlineMins ?: scaledTargetMins
    val pct = ((elapsedMins.toDouble() / effectiveTarget.toDouble()) * 100.0).roundToInt().coerceIn(0, 999)
    val remaining = effectiveTarget - elapsedMins
    val state = when {
      remaining < 0L -> SlaHealthState.BREACHED
      pct >= 80 -> SlaHealthState.AT_RISK
      else -> SlaHealthState.ON_TRACK
    }
    return SlaAssessment(
      orderId = order.id,
      orderNumber = order.orderNumber,
      priority = priority,
      elapsedMinutes = elapsedMins,
      targetResolutionMinutes = effectiveTarget,
      elapsedPct = pct,
      remainingMinutes = remaining,
      state = state,
    )
  }

  fun evaluateFleet(
    orders: List<RepairOrderEntity>,
    nowMillis: Long,
    tier: ContractTier = ContractTier.STANDARD,
  ): EnterpriseFleetSummary {
    val open = orders.filter { it.status != RepairStatus.DELIVERED && it.status != RepairStatus.CANCELLED }
    val assessments = open
      .map { evaluateOrderSla(it, nowMillis, tier) }
      .sortedWith(compareByDescending<SlaAssessment> { it.state == SlaHealthState.BREACHED }
        .thenByDescending { it.state == SlaHealthState.AT_RISK }
        .thenByDescending { it.elapsedPct })

    val repeatAlerts = orders
      .filter { it.serialOrImei.trim().length >= 4 }
      .groupBy { it.serialOrImei.trim().uppercase() }
      .filterValues { it.size >= 2 }
      .entries
      .map { (serial, group) ->
        val latest = group.maxByOrNull { it.dateReceived } ?: group.first()
        val disposition = when {
          group.size >= 3 -> RmaDisposition.DEPOT_SWAP_POOL
          isWarrantyOrder(latest) -> RmaDisposition.VENDOR_WARRANTY_RMA
          else -> RmaDisposition.CORE_CREDIT_RETURN
        }
        FleetRepeatAssetAlert(
          serialOrImei = serial,
          deviceLabel = "${latest.deviceManufacturer} ${latest.deviceModel}".trim().ifBlank { latest.deviceCategory },
          orderCount = group.size,
          recommendedAction = disposition,
        )
      }
      .sortedByDescending { it.orderCount }

    return EnterpriseFleetSummary(
      openOrders = open.size,
      breachedCount = assessments.count { it.state == SlaHealthState.BREACHED },
      atRiskCount = assessments.count { it.state == SlaHealthState.AT_RISK },
      onTrackCount = assessments.count { it.state == SlaHealthState.ON_TRACK },
      repeatAssetAlerts = repeatAlerts,
      assessments = assessments,
    )
  }

  fun evaluateBomApproval(
    quoteTotalCents: Long,
    tier: ContractTier,
  ): BomApprovalDecision {
    val safeCents = quoteTotalCents.coerceAtLeast(0L)
    val autoCap = tier.autoApproveCapCents
    val vpCap = autoCap * 4L
    val decision = when {
      safeCents <= autoCap -> ApprovalTier.AUTO_APPROVED
      safeCents <= vpCap -> ApprovalTier.WORKSHOP_MANAGER_REQUIRED
      else -> ApprovalTier.FINANCE_VP_REQUIRED
    }
    val threshold = when (decision) {
      ApprovalTier.AUTO_APPROVED -> autoCap
      ApprovalTier.WORKSHOP_MANAGER_REQUIRED -> vpCap
      ApprovalTier.FINANCE_VP_REQUIRED -> vpCap
    }
    return BomApprovalDecision(
      quoteTotalCents = safeCents,
      tier = tier,
      approvalTier = decision,
      thresholdCents = threshold,
    )
  }

  fun recommendRmaDisposition(
    isWithinWarranty: Boolean,
    repeatFailures: Int,
    repairToMarketPct: Int?,
  ): RmaDisposition = when {
    isWithinWarranty -> RmaDisposition.VENDOR_WARRANTY_RMA
    repeatFailures >= 3 -> RmaDisposition.DEPOT_SWAP_POOL
    repairToMarketPct != null && repairToMarketPct > 70 -> RmaDisposition.CORE_CREDIT_RETURN
    else -> RmaDisposition.LOCAL_BENCH_REPAIR
  }

  fun exportEnterpriseTelemetryCsv(
    fleet: EnterpriseFleetSummary,
    tier: ContractTier,
  ): String = buildString {
    appendLine("order_number,priority,contract_tier,sla_state,elapsed_pct,elapsed_minutes,target_minutes,remaining_minutes")
    fleet.assessments.forEach { a ->
      appendLine(
        listOf(
          BackupManager.escapeCsv(a.orderNumber),
          a.priority.name,
          tier.name,
          a.state.name,
          a.elapsedPct.toString(),
          a.elapsedMinutes.toString(),
          a.targetResolutionMinutes.toString(),
          a.remainingMinutes.toString(),
        ).joinToString(","),
      )
    }
  }
}
