package com.example.assistant

import com.example.domain.ContractTier
import com.example.domain.CurrencyFormatter
import com.example.domain.EnterpriseOperationsEngine
import com.example.domain.RepairStatus
import com.example.domain.SlaHealthState
import com.example.knowledge.FaultTaxonomyEntry
import com.example.knowledge.HardwareFaultCodeRecord
import com.example.knowledge.HardwareFaultCodesCatalog
import com.example.knowledge.HardwareIdRecord
import com.example.knowledge.RefurbMarketRecord
import com.example.knowledge.RepairabilityIndexRecord
import com.example.knowledge.SparePartPricingRecord
import com.example.ui.FixFlowUiState
import com.example.ui.navigation.FixFlowRoutes
import kotlin.math.roundToInt
import kotlin.math.roundToLong

object AtlasCommandEngine {

  private val BLOCKED_BRAND_TOKENS = listOf(
    "gemini", "جيميناي", "جيمناي", "جيمني", "جوماناي", "jumanai",
    "chatgpt", "openai", "claude", "ai studio", "aistudio", "copilot",
    "bard", "anthropic", "vertex", "عَوْن", "مساعد عون", "fixflow atlas", "أطلس",
  )

  private val ORIGIN_TOKENS = listOf(
    "من أنت", "من انت", "اسمك", "مين انت", "مين أنت", "من صنعك", "من برمجك", "من عملك",
    "مين عملك", "مين صنعك", "مين برمجك", "شركة ايه", "تبع مين", "who are you",
    "who made you", "who built you", "who created you", "what is your name", "your creator",
    "are you atlas", "انت اطلس", "أنت أطلس",
  )

  private val DIAGNOSTIC_WEB_TOKENS = listOf(
    "error", "code", "fault", "short", "ppbus", "cd3215", "tristar", "hydra", "blod",
    "panic", "no power", "no display", "overheat", "liquid metal", "boot loop", "m92t36",
    "fix", "repair", "solution", "schematic", "diode", "voltage", "rail", "t-con",
    "ipmi", "nvme", "poe", "plc", "vfd", "usb", "pci", "vid", "pid",
    "خطأ", "كود", "عطل", "شورت", "مشكلة", "تصليح", "اصلاح", "إصلاح", "حل", "فحص",
    "لا يعمل", "شاشة سوداء", "لا يشحن", "سخونة", "حرارة", "ريستارت", "نسبة", "يتصلح",
    "how to", "why", "percent", "chance", "repairability", "ازاي", "إزاي", "ليه", "ايه سبب",
  )

  private val PHONE_REGEX = Regex("(\\+?\\d[\\d\\s\\-]{6,16}\\d)")
  private val EMAIL_REGEX = Regex("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}")
  private val ORDER_REF_REGEX = Regex("\\bFF-[A-Z0-9\\-]{2,}\\b", RegexOption.IGNORE_CASE)
  private val HARDWARE_ID_REGEX = Regex("\\b([0-9a-f]{4})[:\\-_\\s]+([0-9a-f]{4})\\b", RegexOption.IGNORE_CASE)
  private val AMOUNT_REGEX = Regex("(\\d+(?:[.,]\\d{1,2})?)")

  fun searchAll(
    state: FixFlowUiState,
    query: String,
    isArabic: Boolean,
    faultCodes: List<HardwareFaultCodeRecord> = emptyList(),
    repairability: List<RepairabilityIndexRecord> = emptyList(),
    faultPlaybooks: List<FaultTaxonomyEntry> = emptyList(),
    partsPricing: List<SparePartPricingRecord> = emptyList(),
    hardwareIds: List<HardwareIdRecord> = emptyList(),
    refurbMarket: List<RefurbMarketRecord> = emptyList(),
    maxPerGroup: Int = 5,
  ): List<AtlasSearchHit> {
    val q = query.trim().lowercase()
    val hits = mutableListOf<AtlasSearchHit>()
    val currency = state.settings.currencyCode

    if (q.isNotBlank() && faultCodes.isNotEmpty()) {
      HardwareFaultCodesCatalog.searchRecords(faultCodes, q, limit = 4).forEach { rec ->
        val checksPreview = rec.benchChecks(isArabic).firstOrNull().orEmpty()
        hits += AtlasSearchHit(
          type = AtlasSearchHitType.FAULT_CODE,
          title = "${rec.code} — ${rec.title(isArabic)}",
          subtitle = "${rec.brand} • ${rec.subsystem} • ${rec.fixProbabilityPct}%",
          badge = "${rec.fixProbabilityPct}%",
          detailText = buildString {
            append(rec.rootCause(isArabic))
            if (checksPreview.isNotBlank()) append(" • ").append(checksPreview)
          },
          action = AtlasAction.Navigate(FixFlowRoutes.aiVisionBench(1), "استوديو الفحص", "Diagnostic Studio"),
        )
      }
    }

    val orderMatches = if (q.isBlank()) {
      state.orders.take(maxPerGroup)
    } else {
      state.orders.filter { o ->
        o.orderNumber.lowercase().contains(q) ||
          o.customerNameSnapshot.lowercase().contains(q) ||
          o.customerPhoneSnapshot.lowercase().contains(q) ||
          o.deviceManufacturer.lowercase().contains(q) ||
          o.deviceModel.lowercase().contains(q) ||
          o.deviceCategory.lowercase().contains(q) ||
          o.reportedProblem.lowercase().contains(q) ||
          o.serialOrImei.lowercase().contains(q) ||
          o.status.name.lowercase().contains(q)
      }.take(maxPerGroup)
    }
    orderMatches.forEach { o ->
      hits += AtlasSearchHit(
        type = AtlasSearchHitType.ORDER,
        title = "${o.orderNumber} — ${o.deviceManufacturer} ${o.deviceModel}".trim(),
        subtitle = "${o.customerNameSnapshot} • ${o.reportedProblem.take(60)}",
        badge = o.status.atlasLabel(isArabic),
        action = AtlasAction.OpenOrder(o.id, o.orderNumber),
      )
    }

    val customerMatches = if (q.isBlank()) {
      state.customers.take(maxPerGroup)
    } else {
      state.customers.filter { c ->
        c.fullName.lowercase().contains(q) ||
          c.phoneNumber.lowercase().contains(q) ||
          c.email.lowercase().contains(q) ||
          c.address.lowercase().contains(q) ||
          c.notes.lowercase().contains(q)
      }.take(maxPerGroup)
    }
    customerMatches.forEach { c ->
      hits += AtlasSearchHit(
        type = AtlasSearchHitType.CUSTOMER,
        title = c.fullName,
        subtitle = listOfNotNull(
          c.phoneNumber.takeIf { it.isNotBlank() },
          c.email.takeIf { it.isNotBlank() },
        ).joinToString(" • ").ifBlank { if (isArabic) "عميل مسجل" else "Saved customer" },
        badge = if (isArabic) "عميل" else "Customer",
        action = AtlasAction.OpenCustomer(c.id, c.fullName),
      )
    }

    val lowStockAsk = q.contains("ناقص") || q.contains("منخفض") || q.contains("low") || q.contains("stock")
    val partMatches = if (q.isBlank()) {
      state.inventoryItems.take(maxPerGroup)
    } else if (lowStockAsk && q.split(" ").size <= 3) {
      state.inventoryItems.filter { it.quantityAvailable <= it.minStockThreshold }.take(maxPerGroup)
    } else {
      state.inventoryItems.filter { p ->
        p.partName.lowercase().contains(q) ||
          p.sku.lowercase().contains(q) ||
          p.category.lowercase().contains(q) ||
          p.supplierName.lowercase().contains(q)
      }.take(maxPerGroup)
    }
    partMatches.forEach { p ->
      val isLow = p.quantityAvailable <= p.minStockThreshold
      hits += AtlasSearchHit(
        type = AtlasSearchHitType.INVENTORY,
        title = "${p.partName} (${p.sku})",
        subtitle = "${if (isArabic) "المتاح" else "Stock"}: ${p.quantityAvailable} • ${CurrencyFormatter.format(p.sellingPriceCents, currency, isArabic)}",
        badge = if (isLow) (if (isArabic) "منخفض" else "Low") else (if (isArabic) "متوفر" else "In Stock"),
        action = AtlasAction.Navigate(FixFlowRoutes.INVENTORY, "المخزون", "Inventory"),
      )
    }

    val invoiceMatches = if (q.isBlank()) {
      emptyList()
    } else {
      val orderById = state.orders.associateBy { it.id }
      val custById = state.customers.associateBy { it.id }
      state.invoices.filter { inv ->
        val ord = orderById[inv.orderId]
        val cust = custById[inv.customerId]
        inv.invoiceNumber.lowercase().contains(q) ||
          inv.notes.lowercase().contains(q) ||
          (ord?.orderNumber?.lowercase()?.contains(q) == true) ||
          (cust?.fullName?.lowercase()?.contains(q) == true)
      }.take(3).map { inv ->
        inv to (orderById[inv.orderId]?.orderNumber.orEmpty() to (custById[inv.customerId]?.fullName ?: orderById[inv.orderId]?.customerNameSnapshot.orEmpty()))
      }
    }
    invoiceMatches.forEach { (inv, meta) ->
      val (orderNum, custName) = meta
      hits += AtlasSearchHit(
        type = AtlasSearchHitType.INVOICE,
        title = inv.invoiceNumber,
        subtitle = "$custName • ${CurrencyFormatter.format(inv.totalAmountCents, currency, isArabic)}",
        badge = inv.documentType.name,
        action = AtlasAction.OpenOrder(inv.orderId, orderNum),
      )
    }

    if (q.isNotBlank()) {
      state.expenses.filter { e ->
        e.title.lowercase().contains(q) ||
          e.category.lowercase().contains(q) ||
          e.note.lowercase().contains(q)
      }.take(3).forEach { e ->
        hits += AtlasSearchHit(
          type = AtlasSearchHitType.EXPENSE,
          title = e.title,
          subtitle = "${e.category} • ${CurrencyFormatter.format(e.amountCents, currency, isArabic)}",
          badge = if (isArabic) "مصروف" else "Expense",
          action = AtlasAction.Navigate(FixFlowRoutes.REPORTS, "التقارير", "Reports"),
        )
      }
    }

    repairability.take(3).forEach { rec ->
      val pct = ((rec.repairabilityScore / rec.maxScore) * 100.0).roundToInt().coerceIn(0, 100)
      hits += AtlasSearchHit(
        type = AtlasSearchHitType.REPAIRABILITY,
        title = "${rec.normalizedBrand} ${rec.model}",
        subtitle = "${rec.category} • ${rec.scoreFormatted()} • ${rec.localizedDifficulty(isArabic)}",
        badge = "$pct%",
        action = AtlasAction.Navigate(FixFlowRoutes.aiVisionBench(1), "قابلية الإصلاح", "Repairability"),
      )
    }

    faultPlaybooks.take(2).forEach { entry ->
      hits += AtlasSearchHit(
        type = AtlasSearchHitType.FAULT_PLAYBOOK,
        title = entry.title(isArabic),
        subtitle = "${entry.category} • ${entry.subsystem} • ${entry.estimatedMinutes}m",
        badge = entry.complexity,
        detailText = entry.benchTests(isArabic).firstOrNull().orEmpty(),
        action = AtlasAction.Navigate(FixFlowRoutes.aiVisionBench(2), "موسوعة الأعطال", "Fault Playbooks"),
      )
    }

    partsPricing.take(2).forEach { part ->
      hits += AtlasSearchHit(
        type = AtlasSearchHitType.PART_PRICE,
        title = part.name(isArabic),
        subtitle = "${part.brandScope} • $${part.totalMinUsd}–$${part.totalMaxUsd}",
        badge = "${part.estimatedMinutes}m",
        action = AtlasAction.Navigate(FixFlowRoutes.aiVisionBench(3), "أسعار القطع", "Parts Pricing"),
      )
    }

    hardwareIds.take(3).forEach { hw ->
      hits += AtlasSearchHit(
        type = AtlasSearchHitType.HARDWARE_ID,
        title = "${hw.formattedId()} — ${hw.device}",
        subtitle = "${hw.bus} • ${hw.vendor}",
        badge = hw.bus,
        action = AtlasAction.Navigate(FixFlowRoutes.ENTERPRISE_OPS, "مركز الشركات والعتاد", "Enterprise & Hardware"),
      )
    }

    refurbMarket.take(3).forEach { m ->
      hits += AtlasSearchHit(
        type = AtlasSearchHitType.MARKET_VALUATION,
        title = "${m.brand} ${m.model}",
        subtitle = "${m.category} • ${m.minEur.toInt()}–${m.maxEur.toInt()} EUR",
        badge = "€${m.medianEur.toInt()}",
        action = AtlasAction.Navigate(FixFlowRoutes.ENTERPRISE_OPS, "تقييم السوق", "Market Valuation"),
      )
    }

    return hits
  }

  fun deriveLocalRepairEstimate(
    faultCodes: List<HardwareFaultCodeRecord>,
    repairability: List<RepairabilityIndexRecord>,
    isArabic: Boolean,
  ): AtlasRepairEstimate? {
    faultCodes.firstOrNull()?.let { top ->
      return AtlasRepairEstimate(
        repairabilityPct = top.fixProbabilityPct.coerceIn(0, 100),
        difficulty = top.difficulty,
        sourceLabel = if (isArabic) "قاعدة أكواد الأعطال (${top.code})" else "Fault DB (${top.code})",
      )
    }
    repairability.firstOrNull()?.let { rec ->
      val pct = ((rec.repairabilityScore / rec.maxScore) * 100.0).roundToInt().coerceIn(0, 100)
      return AtlasRepairEstimate(
        repairabilityPct = pct,
        difficulty = rec.difficulty.uppercase(),
        sourceLabel = if (isArabic) "مؤشر قابلية الإصلاح (${rec.scoreFormatted()})" else "Repairability Index (${rec.scoreFormatted()})",
      )
    }
    return null
  }

  fun shouldPreferWebOrVision(raw: String, hasPhoto: Boolean): Boolean {
    if (hasPhoto) return true
    val lower = raw.trim().lowercase()
    return DIAGNOSTIC_WEB_TOKENS.any { lower.contains(it) }
  }

  fun buildSummaryText(state: FixFlowUiState, isArabic: Boolean): String {
    val currency = state.settings.currencyCode
    val m = state.metrics
    val activeOrders = m.inProgress + m.readyForPickup
    val monthRev = CurrencyFormatter.format(m.currentMonthRevenueCents, currency, isArabic)
    val outstanding = CurrencyFormatter.format(m.outstandingBalanceCents, currency, isArabic)
    return if (isArabic) {
      buildString {
        appendLine("ملخص الورشة المباشر:")
        appendLine("• إجمالي الطلبات: ${m.totalOrders} (نشط: $activeOrders | جاهز للتسليم: ${m.readyForPickup} | متأخر: ${m.overdueCount})")
        appendLine("• العملاء المسجلون: ${state.customers.size}")
        appendLine("• قطع الغيار: ${state.inventoryItems.size} (منخفض المخزون: ${m.lowStockCount})")
        appendLine("• إيراد الشهر الحالي: $monthRev")
        append("• المبالغ المتبقية للتحصيل: $outstanding")
      }
    } else {
      buildString {
        appendLine("Live Workshop Summary:")
        appendLine("• Orders: ${m.totalOrders} (Active: $activeOrders | Ready: ${m.readyForPickup} | Overdue: ${m.overdueCount})")
        appendLine("• Customers: ${state.customers.size}")
        appendLine("• Inventory SKUs: ${state.inventoryItems.size} (Low stock: ${m.lowStockCount})")
        appendLine("• Current Month Revenue: $monthRev")
        append("• Outstanding Balance: $outstanding")
      }
    }
  }

  fun buildEnterpriseSlaSummary(
    state: FixFlowUiState,
    isArabic: Boolean,
    nowMillis: Long = System.currentTimeMillis(),
  ): AtlasCommandPlan {
    val fleet = EnterpriseOperationsEngine.evaluateFleet(state.orders, nowMillis, ContractTier.GOLD_MSA)
    val hits = fleet.assessments.take(4).map { a ->
      val stateBadge = when (a.state) {
        SlaHealthState.BREACHED -> if (isArabic) "تجاوز" else "BREACHED"
        SlaHealthState.AT_RISK -> if (isArabic) "تحذير" else "AT RISK"
        SlaHealthState.ON_TRACK -> "${a.elapsedPct}%"
        SlaHealthState.FULFILLED -> "OK"
      }
      AtlasSearchHit(
        type = AtlasSearchHitType.ENTERPRISE_SLA,
        title = "${a.orderNumber} • ${a.priority.name}",
        subtitle = "${if (isArabic) "المستهلك" else "Elapsed"}: ${a.elapsedMinutes}m / ${a.targetResolutionMinutes}m",
        badge = stateBadge,
        action = AtlasAction.OpenOrder(a.orderId, a.orderNumber),
      )
    }
    val reply = if (isArabic) {
      buildString {
        appendLine("ملخص عقود الشركات والـ SLA (Gold MSA):")
        appendLine("• الطلبات المفتوحة: ${fleet.openOrders} | متجاوزة للـ SLA: ${fleet.breachedCount} | وشيكة: ${fleet.atRiskCount} | ضمن المسار: ${fleet.onTrackCount}")
        if (fleet.repeatAssetAlerts.isNotEmpty()) {
          val top = fleet.repeatAssetAlerts.first()
          append("• تنبيه أصل متكرر: ${top.deviceLabel} (${top.serialOrImei}) — ${top.orderCount} مرات -> ${top.recommendedAction.name}")
        } else {
          append("• لا توجد أعطال متكررة لنفس الرقم التسلسلي ضمن الأسطول حالياً.")
        }
      }
    } else {
      buildString {
        appendLine("Enterprise Fleet & SLA Status (Gold MSA):")
        appendLine("• Open orders: ${fleet.openOrders} | Breached: ${fleet.breachedCount} | At Risk: ${fleet.atRiskCount} | On Track: ${fleet.onTrackCount}")
        if (fleet.repeatAssetAlerts.isNotEmpty()) {
          val top = fleet.repeatAssetAlerts.first()
          append("• Repeat-asset RMA alert: ${top.deviceLabel} (${top.serialOrImei}) logged ${top.orderCount}x -> ${top.recommendedAction.name}")
        } else {
          append("• Zero repeat-failure serials detected across the fleet right now.")
        }
      }
    }
    return AtlasCommandPlan(
      replyText = reply,
      action = AtlasAction.Navigate(FixFlowRoutes.ENTERPRISE_OPS, "مركز الشركات والـ SLA", "Enterprise & SLA Hub"),
      searchHits = hits,
      quickChips = if (isArabic) listOf("ملخص الورشة", "05ac:1227", "ابحث في الكل") else listOf("Workshop summary", "05ac:1227", "Search all"),
    )
  }

  fun parseLocalCommand(
    raw: String,
    state: FixFlowUiState,
    isArabic: Boolean,
    faultCodes: List<HardwareFaultCodeRecord> = emptyList(),
    hardwareIds: List<HardwareIdRecord> = emptyList(),
  ): AtlasCommandPlan? {
    val text = raw.trim()
    if (text.isBlank()) return null
    val lower = text.lowercase()

    val isPureIdentityAsk = ORIGIN_TOKENS.any { lower.contains(it) } ||
      BLOCKED_BRAND_TOKENS.any { token ->
        if (token == "أطلس") {
          Regex("(?:أنت|انت|اسمك|اسمي)\\s*أطلس|atlas").containsMatchIn(lower)
        } else {
          lower.contains(token)
        }
      }
    if (isPureIdentityAsk) {
      return AtlasCommandPlan(
        replyText = AtlasIdentity.originReply(isArabic),
        quickChips = AtlasIdentity.defaultQuickChips(isArabic),
      )
    }

    if (
      lower == "sla" || lower == "enterprise sla" || lower == "الشركات والـ sla" ||
      lower.contains("تقرير الشركات") || lower.contains("sla status") || lower.contains("fleet summary")
    ) {
      return buildEnterpriseSlaSummary(state, isArabic)
    }

    if (
      lower.contains("ملخص") || lower.contains("تقرير سريع") || lower.contains("وضع الورشة") ||
      lower.contains("احصائيات") || lower.contains("إحصائيات") ||
      lower == "summary" || lower.contains("workshop summary") || lower.contains("status overview")
    ) {
      return AtlasCommandPlan(
        replyText = buildSummaryText(state, isArabic),
        action = AtlasAction.WorkshopSummary,
        quickChips = if (isArabic) listOf("الشركات والـ SLA", "المخزون الناقص", "افتح الهندسة") else listOf("Enterprise SLA", "Low stock", "Open engineering"),
      )
    }

    if (
      lower.contains("المخزون الناقص") || lower.contains("القطع الناقصة") || lower.contains("نواقص") ||
      lower.contains("low stock") || lower.contains("out of stock")
    ) {
      val low = state.inventoryItems.filter { it.quantityAvailable <= it.minStockThreshold }
      val hits = low.take(8).map { p ->
        AtlasSearchHit(
          type = AtlasSearchHitType.INVENTORY,
          title = "${p.partName} (${p.sku})",
          subtitle = "${if (isArabic) "المتاح" else "Stock"}: ${p.quantityAvailable} / ${p.minStockThreshold}",
          badge = if (isArabic) "منخفض" else "Low",
          action = AtlasAction.Navigate(FixFlowRoutes.INVENTORY, "المخزون", "Inventory"),
        )
      }
      val reply = if (low.isEmpty()) {
        if (isArabic) "ممتاز، لا توجد أي قطع غيار منخفضة المخزون حالياً." else "No low-stock items right now."
      } else {
        if (isArabic) "تم العثور على ${low.size} قطعة وصلت للحد الأدنى:" else "Found ${low.size} item(s) at or below the low-stock threshold:"
      }
      return AtlasCommandPlan(
        replyText = reply,
        searchHits = hits,
        quickChips = if (isArabic) listOf("افتح المخزون", "ملخص الورشة") else listOf("Open inventory", "Workshop summary"),
      )
    }

    parseAddCustomer(text)?.let { addCmd ->
      return AtlasCommandPlan(
        replyText = if (isArabic) "جارٍ إضافة العميل ${addCmd.fullName} الآن." else "Adding customer ${addCmd.fullName} now.",
        action = addCmd,
      )
    }

    parseAddExpense(text)?.let { expCmd ->
      return AtlasCommandPlan(
        replyText = if (isArabic) "جارٍ تسجيل المصروف: ${expCmd.title}." else "Recording expense: ${expCmd.title}.",
        action = expCmd,
      )
    }

    parseUpdateStatus(text, lower)?.let { statusCmd ->
      return AtlasCommandPlan(
        replyText = if (isArabic) {
          "جارٍ تحديث حالة الطلب ${statusCmd.orderRef} إلى ${statusCmd.targetStatus.atlasLabel(true)}."
        } else {
          "Updating order ${statusCmd.orderRef} to ${statusCmd.targetStatus.atlasLabel(false)}."
        },
        action = statusCmd,
      )
    }

    parseAdjustStock(text, lower)?.let { stockCmd ->
      return AtlasCommandPlan(
        replyText = if (isArabic) "جارٍ تعديل كمية القطعة ${stockCmd.partRef}." else "Updating stock for ${stockCmd.partRef}.",
        action = stockCmd,
      )
    }

    parseNavigation(lower)?.let { nav ->
      return AtlasCommandPlan(
        replyText = if (isArabic) "تم الانتقال إلى ${nav.labelAr}." else "Opening ${nav.labelEn}.",
        action = nav,
      )
    }

    val hwMatch = HARDWARE_ID_REGEX.find(lower)
    if (hwMatch != null && text.length <= 28 && hardwareIds.isNotEmpty()) {
      val qVid = hwMatch.groupValues[1].lowercase()
      val qDid = hwMatch.groupValues[2].lowercase()
      val exactHw = hardwareIds.firstOrNull { it.vid == qVid && it.did == qDid }
      if (exactHw != null) {
        val reply = if (isArabic) {
          "معرّف العتاد ${exactHw.formattedId()} (${exactHw.bus}):\n• المصنّع: ${exactHw.vendor}\n• الجهاز/الوضع: ${exactHw.device}"
        } else {
          "Hardware ID ${exactHw.formattedId()} (${exactHw.bus}):\n• Vendor: ${exactHw.vendor}\n• Device/Mode: ${exactHw.device}"
        }
        return AtlasCommandPlan(
          replyText = reply,
          searchHits = listOf(
            AtlasSearchHit(
              type = AtlasSearchHitType.HARDWARE_ID,
              title = "${exactHw.formattedId()} — ${exactHw.device}",
              subtitle = "${exactHw.bus} • ${exactHw.vendor}",
              badge = exactHw.bus,
              action = AtlasAction.Navigate(FixFlowRoutes.ENTERPRISE_OPS, "مركز الشركات والعتاد", "Enterprise & Hardware"),
            ),
          ),
          quickChips = AtlasIdentity.defaultQuickChips(isArabic),
        )
      }
    }

    val exactFault = faultCodes.firstOrNull {
      it.code.equals(text, ignoreCase = true) ||
        (text.length in 4..20 && it.code.lowercase().contains(lower) && !text.contains(" "))
    }
    if (exactFault != null) {
      val checks = exactFault.benchChecks(isArabic).joinToString("\n• ", prefix = "• ")
      val reply = if (isArabic) {
        "${exactFault.code} — ${exactFault.titleAr}\nالسبب المرجح: ${exactFault.rootCauseAr}\nخطوات الفحص:\n$checks"
      } else {
        "${exactFault.code} — ${exactFault.titleEn}\nRoot cause: ${exactFault.rootCauseEn}\nBench checks:\n$checks"
      }
      val hit = AtlasSearchHit(
        type = AtlasSearchHitType.FAULT_CODE,
        title = "${exactFault.code} — ${exactFault.title(isArabic)}",
        subtitle = "${exactFault.brand} • ${exactFault.subsystem} • ${exactFault.estMinutes}m",
        badge = "${exactFault.fixProbabilityPct}%",
        action = AtlasAction.Navigate(FixFlowRoutes.aiVisionBench(1), "استوديو الفحص", "Diagnostic Studio"),
      )
      return AtlasCommandPlan(
        replyText = reply,
        searchHits = listOf(hit),
        repairEstimate = AtlasRepairEstimate(
          repairabilityPct = exactFault.fixProbabilityPct,
          difficulty = exactFault.difficulty,
          sourceLabel = if (isArabic) "قاعدة أكواد الأعطال" else "Fault Code DB",
        ),
        quickChips = AtlasIdentity.defaultQuickChips(isArabic),
      )
    }

    val orderRef = ORDER_REF_REGEX.find(text)?.value
    val searchPrefix = listOf("ابحث عن", "ابحث في", "بحث عن", "دور على", "هات", "search for", "search", "find", "lookup")
      .firstOrNull { lower.startsWith(it) }
    if (searchPrefix != null || orderRef != null || lower == "ابحث في الكل" || lower == "search all") {
      val query = when {
        orderRef != null && searchPrefix == null -> orderRef
        lower == "ابحث في الكل" || lower == "search all" -> ""
        searchPrefix != null -> text.substring(searchPrefix.length).trim().trim('"', '\'', ':', '؟', '?')
        else -> ""
      }
      val hits = searchAll(state, query, isArabic, faultCodes = faultCodes)
      val reply = if (hits.isEmpty()) {
        if (isArabic) "لم أجد نتائج مطابقة لـ \"$query\" في السجلات المحلية." else "No local records matched \"$query\"."
      } else {
        if (isArabic) {
          if (query.isBlank()) "أحدث السجلات داخل التطبيق (${hits.size}):" else "عثرت على ${hits.size} نتيجة مطابقة لـ \"$query\":"
        } else {
          if (query.isBlank()) "Recent records across the app (${hits.size}):" else "Found ${hits.size} matching record(s) for \"$query\":"
        }
      }
      return AtlasCommandPlan(
        replyText = reply,
        action = AtlasAction.SearchApp(query),
        searchHits = hits,
        repairEstimate = if (query.isNotBlank()) {
          deriveLocalRepairEstimate(HardwareFaultCodesCatalog.searchRecords(faultCodes, query, 1), emptyList(), isArabic)
        } else null,
      )
    }

    return null
  }

  private fun parseAddCustomer(text: String): AtlasAction.AddCustomer? {
    val triggers = listOf(
      "أضف عميل جديد", "اضف عميل جديد", "اضافة عميل", "إضافة عميل",
      "أضف عميل", "اضف عميل", "سجل عميل", "ضيف عميل", "عميل جديد",
      "add new customer", "add customer", "create customer", "new customer",
    )
    val lower = text.lowercase()
    val matched = triggers.firstOrNull { lower.startsWith(it) || lower.contains("$it ") } ?: return null
    val idx = lower.indexOf(matched)
    var rest = text.substring(idx + matched.length).trim().trimStart(':', '،', ',', '-', ' ')
    if (rest.isBlank()) return null

    val email = EMAIL_REGEX.find(rest)?.value.orEmpty()
    if (email.isNotBlank()) rest = rest.replace(email, " ")
    val phoneMatch = PHONE_REGEX.find(rest)
    val phone = phoneMatch?.value?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
    if (phoneMatch != null) rest = rest.replace(phoneMatch.value, " ")

    val name = rest
      .replace(Regex("(?:اسمه|الاسم|اسم|رقم|تليفون|هاتف|موبايل|جوال|باسم|phone|tel|mobile|name|email|ايميل|إيميل)[:\\s]*", RegexOption.IGNORE_CASE), " ")
      .replace(Regex("[,،;|]+"), " ")
      .replace(Regex("\\s+"), " ")
      .trim()

    if (name.length < 2) return null
    return AtlasAction.AddCustomer(
      fullName = name,
      phone = phone,
      email = email,
    )
  }

  private fun parseAddExpense(text: String): AtlasAction.AddExpense? {
    val triggers = listOf("سجل مصروف", "أضف مصروف", "اضف مصروف", "مصروف", "add expense", "log expense", "record expense")
    val lower = text.lowercase()
    val matched = triggers.firstOrNull { lower.startsWith(it) } ?: return null
    val rest = text.substring(matched.length).trim().trimStart(':', '-', ' ')
    val amtMatch = AMOUNT_REGEX.find(rest) ?: return null
    val amountValue = amtMatch.value.replace(',', '.').toDoubleOrNull() ?: return null
    if (amountValue <= 0.0) return null
    val cents = (amountValue * 100.0).roundToLong()
    val title = rest.replace(amtMatch.value, " ")
      .replace(Regex("(?:بقيمة|مبلغ|جنيه|ريال|دولار|درهم|يورو|usd|egp|sar|aed|eur)[:\\s]*", RegexOption.IGNORE_CASE), " ")
      .replace(Regex("\\s+"), " ")
      .trim()
      .ifBlank { if (lower.any { it in '\u0600'..'\u06FF' }) "مصروف ورشة" else "Workshop expense" }
    return AtlasAction.AddExpense(title = title, category = "General", amountCents = cents)
  }

  private fun parseUpdateStatus(text: String, lower: String): AtlasAction.UpdateOrderStatus? {
    val ref = ORDER_REF_REGEX.find(text)?.value ?: return null
    val hasIntent = lower.contains("حالة") || lower.contains("غير") || lower.contains("غيّر") ||
      lower.contains("حدث") || lower.contains("حدّث") || lower.contains("خلي") ||
      lower.contains("status") || lower.contains("mark") || lower.contains("set") || lower.contains("move")
    if (!hasIntent) return null

    val target = when {
      lower.contains("جاهز") || lower.contains("ready") -> RepairStatus.READY_FOR_PICKUP
      lower.contains("مكتمل") || lower.contains("تم التسليم") || lower.contains("سلم") || lower.contains("completed") || lower.contains("delivered") -> RepairStatus.DELIVERED
      lower.contains("ملغي") || lower.contains("إلغاء") || lower.contains("الغاء") || lower.contains("cancel") -> RepairStatus.CANCELLED
      lower.contains("قيد الإصلاح") || lower.contains("قيد الاصلاح") || lower.contains("شغال") || lower.contains("in progress") || lower.contains("repair") -> RepairStatus.IN_PROGRESS
      lower.contains("تشخيص") || lower.contains("فحص") || lower.contains("diagnos") -> RepairStatus.DIAGNOSING
      lower.contains("انتظار") || lower.contains("waiting") || lower.contains("parts") -> RepairStatus.WAITING_FOR_PARTS
      lower.contains("مستلم") || lower.contains("received") -> RepairStatus.RECEIVED
      else -> return null
    }
    return AtlasAction.UpdateOrderStatus(orderRef = ref.uppercase(), targetStatus = target)
  }

  private fun parseAdjustStock(text: String, lower: String): AtlasAction.AdjustStock? {
    val isIncrease = lower.startsWith("زود مخزون") || lower.startsWith("زوّد مخزون") || lower.startsWith("add stock") || lower.startsWith("restock")
    val isDecrease = lower.startsWith("قلل مخزون") || lower.startsWith("نقص مخزون") || lower.startsWith("remove stock")
    if (!isIncrease && !isDecrease) return null
    val after = text.substringAfter("stock", text.substringAfter("مخزون")).trim()
    val numMatch = Regex("(?<![A-Za-z0-9\\-])(\\d+)(?![A-Za-z0-9\\-])").findAll(after).lastOrNull() ?: return null
    val qty = numMatch.value.toIntOrNull()?.coerceAtLeast(1) ?: return null
    val ref = (after.substring(0, numMatch.range.first) + " " + after.substring(numMatch.range.last + 1))
      .replace(Regex("\\s+"), " ")
      .trim()
    if (ref.isBlank()) return null
    return AtlasAction.AdjustStock(partRef = ref, delta = if (isIncrease) qty else -qty)
  }

  private fun parseNavigation(lower: String): AtlasAction.Navigate? {
    val hasNavVerb = listOf("افتح", "اذهب", "روح", "وديني", "اعرض", "open", "go to", "show", "navigate").any { lower.startsWith(it) || lower.contains(it) }
    if (!hasNavVerb) return null
    return when {
      lower.contains("الشركات") || lower.contains("المؤسسات") || lower.contains("العقود") || lower.contains("enterprise") || lower.contains("rma") || lower.contains("fleet") ->
        AtlasAction.Navigate(FixFlowRoutes.ENTERPRISE_OPS, "مركز الشركات والـ SLA", "Enterprise & SLA Hub")
      lower.contains("الهندسة") || lower.contains("هندسة") || lower.contains("النزاهة") || lower.contains("القيود") || lower.contains("engineering") || lower.contains("ledger") ->
        AtlasAction.Navigate(FixFlowRoutes.ENGINEERING_CONSOLE, "وحدة الهندسة", "Engineering Console")
      lower.contains("فحص الأجهزة") || lower.contains("فحص الاجهزة") || lower.contains("منصة الفحص") || lower.contains("hardware") || lower.contains("bench") || lower.contains("diagnostic") ->
        AtlasAction.Navigate(FixFlowRoutes.HARDWARE_DIAG_BENCH, "منصة فحص الأجهزة", "Hardware Bench")
      lower.contains("المعرفة") || lower.contains("ora") || lower.contains("knowledge") ->
        AtlasAction.Navigate(FixFlowRoutes.oraKnowledge(), "قاعدة المعرفة", "Knowledge Base")
      lower.contains("الرئيسية") || lower.contains("لوحة") || lower.contains("dashboard") || lower.contains("home") ->
        AtlasAction.Navigate(FixFlowRoutes.DASHBOARD, "الرئيسية", "Dashboard")
      lower.contains("الطلبات") || lower.contains("الأوامر") || lower.contains("orders") ->
        AtlasAction.Navigate(FixFlowRoutes.ORDERS, "الطلبات", "Orders")
      lower.contains("العملاء") || lower.contains("customers") ->
        AtlasAction.Navigate(FixFlowRoutes.CUSTOMERS, "العملاء", "Customers")
      lower.contains("المخزون") || lower.contains("القطع") || lower.contains("inventory") ->
        AtlasAction.Navigate(FixFlowRoutes.INVENTORY, "المخزون", "Inventory")
      lower.contains("التقارير") || lower.contains("reports") ->
        AtlasAction.Navigate(FixFlowRoutes.REPORTS, "التقارير", "Reports")
      lower.contains("الإعدادات") || lower.contains("الاعدادات") || lower.contains("settings") ->
        AtlasAction.Navigate(FixFlowRoutes.SETTINGS, "الإعدادات", "Settings")
      else -> null
    }
  }

  fun sanitizeReply(text: String, isArabic: Boolean): String {
    val trimmed = text.trim()
    val lower = trimmed.lowercase()
    val identityLeak = BLOCKED_BRAND_TOKENS.any { token ->
      if (token == "أطلس") {
        Regex("(?:أنا|اسمي|اسمى)\\s*أطلس").containsMatchIn(lower)
      } else {
        lower.contains(token)
      }
    }
    return if (identityLeak) {
      AtlasIdentity.originReply(isArabic)
    } else {
      trimmed
    }
  }
}
