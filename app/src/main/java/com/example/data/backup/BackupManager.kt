package com.example.data.backup

import com.example.data.local.CustomerEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.InventoryItemEntity
import com.example.data.local.InventoryMovementEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.RefundEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.RepairPartUsageEntity
import com.example.data.local.RepairStatusHistoryEntity
import com.example.data.local.ShopSettingsEntity
import com.example.data.local.StaffMemberEntity
import com.example.data.local.SupplierEntity
import com.example.domain.DocumentType
import com.example.domain.MovementType
import com.example.domain.PaymentMethod
import com.example.domain.PaymentStatus
import com.example.domain.RepairStatus
import com.example.security.StaffRole
import org.json.JSONArray
import org.json.JSONObject

data class FixFlowBackupPayload(
  val exportedAt: Long,
  val settings: ShopSettingsEntity?,
  val customers: List<CustomerEntity>,
  val orders: List<RepairOrderEntity>,
  val statusHistory: List<RepairStatusHistoryEntity>,
  val partUsages: List<RepairPartUsageEntity>,
  val invoices: List<InvoiceEntity>,
  val payments: List<PaymentEntity>,
  val inventoryItems: List<InventoryItemEntity>,
  val inventoryMovements: List<InventoryMovementEntity>,
  val expenses: List<ExpenseEntity>,
  val refunds: List<RefundEntity> = emptyList(),
  val suppliers: List<SupplierEntity> = emptyList(),
  val staffMembers: List<StaffMemberEntity> = emptyList(),
)

object BackupManager {
  private const val APP_TAG = "FixFlow"
  private const val SCHEMA_VERSION = 2

  fun encodeBackupJson(payload: FixFlowBackupPayload): String {
    val root = JSONObject()
    root.put("app", APP_TAG)
    root.put("schemaVersion", SCHEMA_VERSION)
    root.put("exportedAt", payload.exportedAt)

    payload.settings?.let { s ->
      root.put(
        "settings",
        JSONObject().apply {
          put("shopName", s.shopName)
          put("shopAddress", s.shopAddress)
          put("shopPhone", s.shopPhone)
          put("shopEmail", s.shopEmail)
          put("currencyCode", s.currencyCode)
          put("languageCode", s.languageCode)
          put("defaultTaxRatePercent", s.defaultTaxRatePercent)
          put("taxEnabledByDefault", s.taxEnabledByDefault)
          put("invoicePrefix", s.invoicePrefix)
          put("orderPrefix", s.orderPrefix)
          put("invoiceFooterNote", s.invoiceFooterNote)
          put("defaultWarrantyDays", s.defaultWarrantyDays)
          put("darkModeEnabled", s.darkModeEnabled)
          put("techniciansCsv", s.techniciansCsv)
        },
      )
    }

    root.put(
      "customers",
      JSONArray().apply {
        payload.customers.forEach { c ->
          put(
            JSONObject().apply {
              put("id", c.id)
              put("fullName", c.fullName)
              put("phoneNumber", c.phoneNumber)
              put("email", c.email)
              put("address", c.address)
              put("notes", c.notes)
              put("isDemo", c.isDemo)
              put("createdAt", c.createdAt)
            },
          )
        }
      },
    )

    root.put(
      "orders",
      JSONArray().apply {
        payload.orders.forEach { o ->
          put(
            JSONObject().apply {
              put("id", o.id)
              put("orderNumber", o.orderNumber)
              put("customerId", o.customerId)
              put("customerNameSnapshot", o.customerNameSnapshot)
              put("customerPhoneSnapshot", o.customerPhoneSnapshot)
              put("deviceCategory", o.deviceCategory)
              put("deviceManufacturer", o.deviceManufacturer)
              put("deviceModel", o.deviceModel)
              put("serialOrImei", o.serialOrImei)
              put("reportedProblem", o.reportedProblem)
              put("diagnosticNotes", o.diagnosticNotes)
              put("conditionAtIntake", o.conditionAtIntake)
              put("intakeChecklistJson", o.intakeChecklistJson)
              put("photoUrisJson", o.photoUrisJson)
              put("technicianName", o.technicianName)
              put("warrantyDays", o.warrantyDays)
              put("estimatedCostCents", o.estimatedCostCents)
              put("laborCostCents", o.laborCostCents)
              put("partsCostCents", o.partsCostCents)
              put("discountCents", o.discountCents)
              put("taxRatePercent", o.taxRatePercent)
              put("taxAmountCents", o.taxAmountCents)
              put("totalAmountCents", o.totalAmountCents)
              put("amountPaidCents", o.amountPaidCents)
              put("remainingBalanceCents", o.remainingBalanceCents)
              put("dateReceived", o.dateReceived)
              if (o.expectedCompletionDate != null) put("expectedCompletionDate", o.expectedCompletionDate)
              if (o.actualDeliveryDate != null) put("actualDeliveryDate", o.actualDeliveryDate)
              put("status", o.status.name)
              put("isDemo", o.isDemo)
              put("updatedAt", o.updatedAt)
            },
          )
        }
      },
    )

    root.put(
      "statusHistory",
      JSONArray().apply {
        payload.statusHistory.forEach { h ->
          put(
            JSONObject().apply {
              put("id", h.id)
              if (h.fromStatus != null) put("fromStatus", h.fromStatus.name)
              put("orderId", h.orderId)
              put("toStatus", h.toStatus.name)
              put("note", h.note)
              put("changedAt", h.changedAt)
            },
          )
        }
      },
    )

    root.put(
      "partUsages",
      JSONArray().apply {
        payload.partUsages.forEach { u ->
          put(
            JSONObject().apply {
              put("id", u.id)
              put("orderId", u.orderId)
              put("partId", u.partId)
              put("partNameSnapshot", u.partNameSnapshot)
              put("skuSnapshot", u.skuSnapshot)
              put("quantity", u.quantity)
              put("unitPurchaseCostCents", u.unitPurchaseCostCents)
              put("unitSellingPriceCents", u.unitSellingPriceCents)
              put("addedAt", u.addedAt)
            },
          )
        }
      },
    )

    root.put(
      "invoices",
      JSONArray().apply {
        payload.invoices.forEach { inv ->
          put(
            JSONObject().apply {
              put("id", inv.id)
              put("invoiceNumber", inv.invoiceNumber)
              put("orderId", inv.orderId)
              put("customerId", inv.customerId)
              put("documentType", inv.documentType.name)
              put("laborCostCents", inv.laborCostCents)
              put("partsCostCents", inv.partsCostCents)
              put("discountCents", inv.discountCents)
              put("taxRatePercent", inv.taxRatePercent)
              put("taxAmountCents", inv.taxAmountCents)
              put("totalAmountCents", inv.totalAmountCents)
              put("amountPaidCents", inv.amountPaidCents)
              put("remainingBalanceCents", inv.remainingBalanceCents)
              put("paymentStatus", inv.paymentStatus.name)
              put("notes", inv.notes)
              put("isDemo", inv.isDemo)
              put("createdAt", inv.createdAt)
              put("updatedAt", inv.updatedAt)
            },
          )
        }
      },
    )

    root.put(
      "payments",
      JSONArray().apply {
        payload.payments.forEach { p ->
          put(
            JSONObject().apply {
              put("id", p.id)
              put("orderId", p.orderId)
              if (p.invoiceId != null) put("invoiceId", p.invoiceId)
              put("amountCents", p.amountCents)
              put("method", p.method.name)
              put("referenceNote", p.referenceNote)
              put("paidAt", p.paidAt)
              put("isDemo", p.isDemo)
            },
          )
        }
      },
    )

    root.put(
      "inventoryItems",
      JSONArray().apply {
        payload.inventoryItems.forEach { item ->
          put(
            JSONObject().apply {
              put("id", item.id)
              put("partName", item.partName)
              put("category", item.category)
              put("sku", item.sku)
              put("quantityAvailable", item.quantityAvailable)
              put("minStockThreshold", item.minStockThreshold)
              put("purchaseCostCents", item.purchaseCostCents)
              put("sellingPriceCents", item.sellingPriceCents)
              put("supplierName", item.supplierName)
              put("isDemo", item.isDemo)
              put("updatedAt", item.updatedAt)
            },
          )
        }
      },
    )

    root.put(
      "inventoryMovements",
      JSONArray().apply {
        payload.inventoryMovements.forEach { m ->
          put(
            JSONObject().apply {
              put("id", m.id)
              put("partId", m.partId)
              put("partNameSnapshot", m.partNameSnapshot)
              put("movementType", m.movementType.name)
              put("quantityDelta", m.quantityDelta)
              put("resultingQuantity", m.resultingQuantity)
              if (m.orderId != null) put("orderId", m.orderId)
              put("note", m.note)
              put("createdAt", m.createdAt)
            },
          )
        }
      },
    )

    root.put(
      "expenses",
      JSONArray().apply {
        payload.expenses.forEach { e ->
          put(
            JSONObject().apply {
              put("id", e.id)
              put("title", e.title)
              put("category", e.category)
              put("amountCents", e.amountCents)
              put("date", e.date)
              put("note", e.note)
              put("isDemo", e.isDemo)
            },
          )
        }
      },
    )

    root.put(
      "refunds",
      JSONArray().apply {
        payload.refunds.forEach { r ->
          put(
            JSONObject().apply {
              put("id", r.id)
              put("orderId", r.orderId)
              if (r.invoiceId != null) put("invoiceId", r.invoiceId)
              put("amountCents", r.amountCents)
              put("method", r.method.name)
              put("reason", r.reason)
              put("processedByUserId", r.processedByUserId)
              put("refundedAt", r.refundedAt)
              put("isDemo", r.isDemo)
            },
          )
        }
      },
    )

    root.put(
      "suppliers",
      JSONArray().apply {
        payload.suppliers.forEach { sup ->
          put(
            JSONObject().apply {
              put("id", sup.id)
              put("tenantId", sup.tenantId)
              put("name", sup.name)
              put("contactPerson", sup.contactPerson)
              put("phoneNumber", sup.phoneNumber)
              put("email", sup.email)
              put("address", sup.address)
              put("leadTimeDays", sup.leadTimeDays)
              put("notes", sup.notes)
              put("createdAt", sup.createdAt)
              put("updatedAt", sup.updatedAt)
            },
          )
        }
      },
    )

    root.put(
      "staffMembers",
      JSONArray().apply {
        payload.staffMembers.forEach { st ->
          put(
            JSONObject().apply {
              put("id", st.id)
              put("tenantId", st.tenantId)
              put("branchId", st.branchId)
              put("fullName", st.fullName)
              put("role", st.role)
              put("phoneNumber", st.phoneNumber)
              put("specialties", st.specialties)
              put("isActive", st.isActive)
              put("createdAt", st.createdAt)
              put("updatedAt", st.updatedAt)
            },
          )
        }
      },
    )

    return root.toString(2)
  }

  private const val MAX_BACKUP_JSON_CHARS = 10_000_000
  private val SAFE_PREFIX_REGEX = Regex("[^A-Za-z0-9-]")

  private fun sanitizePrefix(raw: String, fallback: String): String {
    val clean = raw.trim().uppercase().replace(SAFE_PREFIX_REGEX, "").take(10)
    return clean.ifBlank { fallback }
  }

  private fun sanitizePhotoUrisJson(rawJson: String): String {
    if (rawJson.isBlank()) return "[]"
    val arr = JSONArray(rawJson)
    val clean = JSONArray()
    for (i in 0 until arr.length()) {
      val path = arr.getString(i).trim()
      require(!path.contains("..") && !path.contains('\u0000')) { "Unsafe photo path in backup." }
      require(!path.endsWith(".db", ignoreCase = true) && !path.contains("/databases/", ignoreCase = true)) {
        "Invalid internal path reference in backup."
      }
      if (path.isNotEmpty()) {
        clean.put(path)
      }
    }
    return clean.toString()
  }

  fun decodeAndValidateBackupJson(rawJson: String): Result<FixFlowBackupPayload> = runCatching {
    require(rawJson.isNotBlank()) { "Backup file is empty." }
    require(rawJson.length <= MAX_BACKUP_JSON_CHARS) { "Backup file exceeds maximum supported size." }
    val root = JSONObject(rawJson)
    require(root.optString("app") == APP_TAG) { "Invalid backup signature: not a FixFlow backup." }
    val version = root.optInt("schemaVersion", -1)
    require(version in 1..SCHEMA_VERSION) { "Unsupported backup schema version: $version" }

    val settingsObj = root.optJSONObject("settings")
    val settings = settingsObj?.let { s ->
      val rawLang = s.optString("languageCode", "en")
      val safeLang = com.example.i18n.SupportedLanguage.fromCode(rawLang).code
      val safeCurrency = com.example.domain.SupportedCurrency.fromCode(s.optString("currencyCode", "USD")).code
      ShopSettingsEntity(
        id = 1,
        shopName = s.optString("shopName", "FixFlow Repair Workshop").trim().ifBlank { "FixFlow Repair Workshop" },
        shopAddress = s.optString("shopAddress", "").trim(),
        shopPhone = s.optString("shopPhone", "").trim(),
        shopEmail = s.optString("shopEmail", "").trim(),
        currencyCode = safeCurrency,
        languageCode = safeLang,
        defaultTaxRatePercent = s.optDouble("defaultTaxRatePercent", 0.0).let {
          if (it.isNaN() || it.isInfinite()) 0.0 else it.coerceIn(0.0, 100.0)
        },
        taxEnabledByDefault = s.optBoolean("taxEnabledByDefault", false),
        invoicePrefix = sanitizePrefix(s.optString("invoicePrefix", "INV"), "INV"),
        orderPrefix = sanitizePrefix(s.optString("orderPrefix", "FF"), "FF"),
        invoiceFooterNote = s.optString("invoiceFooterNote", "").trim(),
        defaultWarrantyDays = s.optInt("defaultWarrantyDays", 30).coerceAtLeast(0),
        onboardingCompleted = true,
        darkModeEnabled = s.optBoolean("darkModeEnabled", false),
        techniciansCsv = s.optString("techniciansCsv", "Lead Tech").trim().ifBlank { "Lead Tech" },
      )
    }

    val seenCustomerIds = HashSet<String>()
    val customers = parseArray(root.optJSONArray("customers")) { o ->
      val id = o.getString("id").trim().also { require(it.isNotBlank() && seenCustomerIds.add(it)) }
      val name = o.getString("fullName").trim().also { require(it.isNotBlank()) }
      val phone = o.getString("phoneNumber").trim().also { require(it.isNotBlank()) }
      CustomerEntity(
        id = id,
        fullName = name,
        phoneNumber = phone,
        email = o.optString("email", "").trim(),
        address = o.optString("address", "").trim(),
        notes = o.optString("notes", "").trim(),
        isDemo = o.optBoolean("isDemo", false),
        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
      )
    }

    val seenOrderIds = HashSet<String>()
    val seenOrderNumbers = HashSet<String>()
    val orders = parseArray(root.optJSONArray("orders")) { o ->
      val id = o.getString("id").trim().also { require(it.isNotBlank() && seenOrderIds.add(it)) }
      val orderNumber = o.getString("orderNumber").trim().also {
        require(it.isNotBlank() && seenOrderNumbers.add(it.uppercase()))
      }
      val safePhotoJson = sanitizePhotoUrisJson(o.optString("photoUrisJson", "[]"))
      RepairOrderEntity(
        id = id,
        orderNumber = orderNumber,
        customerId = o.getString("customerId").trim().also { require(it.isNotBlank()) },
        customerNameSnapshot = o.getString("customerNameSnapshot").trim().also { require(it.isNotBlank()) },
        customerPhoneSnapshot = o.optString("customerPhoneSnapshot", "").trim(),
        deviceCategory = o.optString("deviceCategory", "OTHER").trim().ifBlank { "OTHER" },
        deviceManufacturer = o.optString("deviceManufacturer", "").trim(),
        deviceModel = o.optString("deviceModel", "").trim(),
        serialOrImei = o.optString("serialOrImei", "").trim(),
        reportedProblem = o.optString("reportedProblem", "").trim(),
        diagnosticNotes = o.optString("diagnosticNotes", "").trim(),
        conditionAtIntake = o.optString("conditionAtIntake", "").trim(),
        intakeChecklistJson = o.optString("intakeChecklistJson", "{}").ifBlank { "{}" },
        photoUrisJson = safePhotoJson,
        technicianName = o.optString("technicianName", "").trim(),
        warrantyDays = o.optInt("warrantyDays", 30).coerceAtLeast(0),
        estimatedCostCents = o.optLong("estimatedCostCents", 0L).coerceAtLeast(0L),
        laborCostCents = o.optLong("laborCostCents", 0L).coerceAtLeast(0L),
        partsCostCents = o.optLong("partsCostCents", 0L).coerceAtLeast(0L),
        discountCents = o.optLong("discountCents", 0L).coerceAtLeast(0L),
        taxRatePercent = o.optDouble("taxRatePercent", 0.0).let {
          if (it.isNaN() || it.isInfinite()) 0.0 else it.coerceIn(0.0, 100.0)
        },
        taxAmountCents = o.optLong("taxAmountCents", 0L).coerceAtLeast(0L),
        totalAmountCents = o.optLong("totalAmountCents", 0L).coerceAtLeast(0L),
        amountPaidCents = o.optLong("amountPaidCents", 0L).coerceAtLeast(0L),
        remainingBalanceCents = o.optLong("remainingBalanceCents", 0L).coerceAtLeast(0L),
        dateReceived = o.optLong("dateReceived", System.currentTimeMillis()),
        expectedCompletionDate = if (o.has("expectedCompletionDate") && !o.isNull("expectedCompletionDate")) o.getLong("expectedCompletionDate") else null,
        actualDeliveryDate = if (o.has("actualDeliveryDate") && !o.isNull("actualDeliveryDate")) o.getLong("actualDeliveryDate") else null,
        status = RepairStatus.valueOf(o.getString("status")),
        isDemo = o.optBoolean("isDemo", false),
        updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
      )
    }

    val seenHistoryIds = HashSet<String>()
    val statusHistory = parseArray(root.optJSONArray("statusHistory")) { o ->
      val id = o.getString("id").trim().also { require(it.isNotBlank() && seenHistoryIds.add(it)) }
      RepairStatusHistoryEntity(
        id = id,
        orderId = o.getString("orderId").trim().also { require(it.isNotBlank()) },
        fromStatus = if (o.has("fromStatus") && !o.isNull("fromStatus")) RepairStatus.valueOf(o.getString("fromStatus")) else null,
        toStatus = RepairStatus.valueOf(o.getString("toStatus")),
        note = o.optString("note", "").trim(),
        changedAt = o.optLong("changedAt", System.currentTimeMillis()),
      )
    }

    val seenUsageIds = HashSet<String>()
    val partUsages = parseArray(root.optJSONArray("partUsages")) { o ->
      val id = o.getString("id").trim().also { require(it.isNotBlank() && seenUsageIds.add(it)) }
      val qty = o.getInt("quantity").also { require(it > 0) }
      RepairPartUsageEntity(
        id = id,
        orderId = o.getString("orderId").trim().also { require(it.isNotBlank()) },
        partId = o.getString("partId").trim().also { require(it.isNotBlank()) },
        partNameSnapshot = o.getString("partNameSnapshot").trim().also { require(it.isNotBlank()) },
        skuSnapshot = o.optString("skuSnapshot", "").trim(),
        quantity = qty,
        unitPurchaseCostCents = o.optLong("unitPurchaseCostCents", 0L).coerceAtLeast(0L),
        unitSellingPriceCents = o.optLong("unitSellingPriceCents", 0L).coerceAtLeast(0L),
        addedAt = o.optLong("addedAt", System.currentTimeMillis()),
      )
    }

    val seenInvoiceIds = HashSet<String>()
    val seenInvoiceNumbers = HashSet<String>()
    val invoices = parseArray(root.optJSONArray("invoices")) { o ->
      val id = o.getString("id").trim().also { require(it.isNotBlank() && seenInvoiceIds.add(it)) }
      val invNum = o.getString("invoiceNumber").trim().also {
        require(it.isNotBlank() && seenInvoiceNumbers.add(it.uppercase()))
      }
      InvoiceEntity(
        id = id,
        invoiceNumber = invNum,
        orderId = o.getString("orderId").trim().also { require(it.isNotBlank()) },
        customerId = o.getString("customerId").trim().also { require(it.isNotBlank()) },
        documentType = DocumentType.valueOf(o.getString("documentType")),
        laborCostCents = o.optLong("laborCostCents", 0L).coerceAtLeast(0L),
        partsCostCents = o.optLong("partsCostCents", 0L).coerceAtLeast(0L),
        discountCents = o.optLong("discountCents", 0L).coerceAtLeast(0L),
        taxRatePercent = o.optDouble("taxRatePercent", 0.0).let {
          if (it.isNaN() || it.isInfinite()) 0.0 else it.coerceIn(0.0, 100.0)
        },
        taxAmountCents = o.optLong("taxAmountCents", 0L).coerceAtLeast(0L),
        totalAmountCents = o.optLong("totalAmountCents", 0L).coerceAtLeast(0L),
        amountPaidCents = o.optLong("amountPaidCents", 0L).coerceAtLeast(0L),
        remainingBalanceCents = o.optLong("remainingBalanceCents", 0L).coerceAtLeast(0L),
        paymentStatus = PaymentStatus.valueOf(o.getString("paymentStatus")),
        notes = o.optString("notes", "").trim(),
        isDemo = o.optBoolean("isDemo", false),
        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
        updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
      )
    }

    val seenPaymentIds = HashSet<String>()
    val payments = parseArray(root.optJSONArray("payments")) { o ->
      val id = o.getString("id").trim().also { require(it.isNotBlank() && seenPaymentIds.add(it)) }
      val amount = o.getLong("amountCents").also { require(it > 0L) }
      PaymentEntity(
        id = id,
        orderId = o.getString("orderId").trim().also { require(it.isNotBlank()) },
        invoiceId = if (o.has("invoiceId") && !o.isNull("invoiceId")) o.getString("invoiceId").trim().ifBlank { null } else null,
        amountCents = amount,
        method = PaymentMethod.valueOf(o.getString("method")),
        referenceNote = o.optString("referenceNote", "").trim(),
        paidAt = o.optLong("paidAt", System.currentTimeMillis()),
        isDemo = o.optBoolean("isDemo", false),
      )
    }

    val seenPartIds = HashSet<String>()
    val seenSkus = HashSet<String>()
    val inventoryItems = parseArray(root.optJSONArray("inventoryItems")) { o ->
      val id = o.getString("id").trim().also { require(it.isNotBlank() && seenPartIds.add(it)) }
      val partName = o.getString("partName").trim().also { require(it.isNotBlank()) }
      val sku = o.getString("sku").trim().also {
        require(it.isNotBlank() && seenSkus.add(it.uppercase()))
      }
      InventoryItemEntity(
        id = id,
        partName = partName,
        category = o.optString("category", "General").trim().ifBlank { "General" },
        sku = sku,
        quantityAvailable = o.getInt("quantityAvailable"),
        minStockThreshold = o.optInt("minStockThreshold", 2).coerceAtLeast(0),
        purchaseCostCents = o.optLong("purchaseCostCents", 0L).coerceAtLeast(0L),
        sellingPriceCents = o.optLong("sellingPriceCents", 0L).coerceAtLeast(0L),
        supplierName = o.optString("supplierName", "").trim(),
        isDemo = o.optBoolean("isDemo", false),
        updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
      )
    }

    val seenMovementIds = HashSet<String>()
    val inventoryMovements = parseArray(root.optJSONArray("inventoryMovements")) { o ->
      val id = o.getString("id").trim().also { require(it.isNotBlank() && seenMovementIds.add(it)) }
      InventoryMovementEntity(
        id = id,
        partId = o.getString("partId").trim().also { require(it.isNotBlank()) },
        partNameSnapshot = o.getString("partNameSnapshot").trim().also { require(it.isNotBlank()) },
        movementType = MovementType.valueOf(o.getString("movementType")),
        quantityDelta = o.getInt("quantityDelta"),
        resultingQuantity = o.getInt("resultingQuantity"),
        orderId = if (o.has("orderId") && !o.isNull("orderId")) o.getString("orderId").trim().ifBlank { null } else null,
        note = o.optString("note", "").trim(),
        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
      )
    }

    val seenExpenseIds = HashSet<String>()
    val expenses = parseArray(root.optJSONArray("expenses")) { o ->
      val id = o.getString("id").trim().also { require(it.isNotBlank() && seenExpenseIds.add(it)) }
      val title = o.getString("title").trim().also { require(it.isNotBlank()) }
      val amount = o.getLong("amountCents").also { require(it > 0L) }
      ExpenseEntity(
        id = id,
        title = title,
        category = o.optString("category", "General").trim().ifBlank { "General" },
        amountCents = amount,
        date = o.optLong("date", System.currentTimeMillis()),
        note = o.optString("note", "").trim(),
        isDemo = o.optBoolean("isDemo", false),
      )
    }

    val seenRefundIds = HashSet<String>()
    val refunds = parseArray(root.optJSONArray("refunds")) { o ->
      val id = o.getString("id").trim().also { require(it.isNotBlank() && seenRefundIds.add(it)) }
      val amount = o.getLong("amountCents").also { require(it > 0L) }
      RefundEntity(
        id = id,
        orderId = o.getString("orderId").trim().also { require(it.isNotBlank()) },
        invoiceId = if (o.has("invoiceId") && !o.isNull("invoiceId")) o.getString("invoiceId").trim().ifBlank { null } else null,
        amountCents = amount,
        method = PaymentMethod.valueOf(o.getString("method")),
        reason = o.optString("reason", "").trim(),
        processedByUserId = o.optString("processedByUserId", "local-owner").trim().ifBlank { "local-owner" },
        refundedAt = o.optLong("refundedAt", System.currentTimeMillis()),
        isDemo = o.optBoolean("isDemo", false),
      )
    }

    val seenSupplierIds = HashSet<String>()
    val suppliers = parseArray(root.optJSONArray("suppliers")) { o ->
      val id = o.getString("id").trim().also { require(it.isNotBlank() && seenSupplierIds.add(it)) }
      val name = o.getString("name").trim().also { require(it.isNotBlank()) }
      SupplierEntity(
        id = id,
        tenantId = o.optString("tenantId", "local-workshop").trim().ifBlank { "local-workshop" },
        name = name,
        contactPerson = o.optString("contactPerson", "").trim(),
        phoneNumber = o.optString("phoneNumber", "").trim(),
        email = o.optString("email", "").trim(),
        address = o.optString("address", "").trim(),
        leadTimeDays = o.optInt("leadTimeDays", 2).coerceAtLeast(0),
        notes = o.optString("notes", "").trim(),
        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
        updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
      )
    }

    val seenStaffIds = HashSet<String>()
    val staffMembers = parseArray(root.optJSONArray("staffMembers")) { o ->
      val id = o.getString("id").trim().also { require(it.isNotBlank() && seenStaffIds.add(it)) }
      val name = o.getString("fullName").trim().also { require(it.isNotBlank()) }
      val roleRaw = o.getString("role").trim()
      val role = StaffRole.valueOf(roleRaw).name
      StaffMemberEntity(
        id = id,
        tenantId = o.optString("tenantId", "local-workshop").trim().ifBlank { "local-workshop" },
        branchId = o.optString("branchId", "main-branch").trim().ifBlank { "main-branch" },
        fullName = name,
        role = role,
        phoneNumber = o.optString("phoneNumber", "").trim(),
        specialties = o.optString("specialties", "").trim(),
        isActive = o.optBoolean("isActive", true),
        createdAt = o.optLong("createdAt", System.currentTimeMillis()),
        updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
      )
    }

    FixFlowBackupPayload(
      exportedAt = root.optLong("exportedAt", System.currentTimeMillis()),
      settings = settings,
      customers = customers,
      orders = orders,
      statusHistory = statusHistory,
      partUsages = partUsages,
      invoices = invoices,
      payments = payments,
      inventoryItems = inventoryItems,
      inventoryMovements = inventoryMovements,
      expenses = expenses,
      refunds = refunds,
      suppliers = suppliers,
      staffMembers = staffMembers,
    )
  }

  private inline fun <T> parseArray(array: JSONArray?, mapper: (JSONObject) -> T): List<T> {
    if (array == null) return emptyList()
    return List(array.length()) { index -> mapper(array.getJSONObject(index)) }
  }

  fun escapeCsv(value: String): String {
    val trimmed = value.trimStart()
    val neutralized = if (
      value.startsWith("=") || value.startsWith("+") || value.startsWith("-") ||
      value.startsWith("@") || value.startsWith("\t") || value.startsWith("\r") ||
      trimmed.startsWith("=") || trimmed.startsWith("+") || trimmed.startsWith("-") || trimmed.startsWith("@")
    ) {
      "'$value"
    } else {
      value
    }
    val clean = neutralized.replace("\"", "\"\"")
    return "\"$clean\""
  }

  fun ordersToCsv(orders: List<RepairOrderEntity>): String {
    val sb = StringBuilder()
    sb.appendLine("OrderNumber,Customer,Phone,Category,Manufacturer,Model,SerialOrIMEI,Status,TotalCents,PaidCents,RemainingCents,ReceivedTimestamp")
    orders.forEach { o ->
      sb.appendLine(
        listOf(
          escapeCsv(o.orderNumber),
          escapeCsv(o.customerNameSnapshot),
          escapeCsv(o.customerPhoneSnapshot),
          escapeCsv(o.deviceCategory),
          escapeCsv(o.deviceManufacturer),
          escapeCsv(o.deviceModel),
          escapeCsv(o.serialOrImei),
          escapeCsv(o.status.name),
          o.totalAmountCents.toString(),
          o.amountPaidCents.toString(),
          o.remainingBalanceCents.toString(),
          o.dateReceived.toString(),
        ).joinToString(","),
      )
    }
    return sb.toString()
  }

  fun customersToCsv(customers: List<CustomerEntity>): String {
    val sb = StringBuilder()
    sb.appendLine("ID,FullName,Phone,Email,Address,Notes,CreatedTimestamp")
    customers.forEach { c ->
      sb.appendLine(
        listOf(
          escapeCsv(c.id),
          escapeCsv(c.fullName),
          escapeCsv(c.phoneNumber),
          escapeCsv(c.email),
          escapeCsv(c.address),
          escapeCsv(c.notes),
          c.createdAt.toString(),
        ).joinToString(","),
      )
    }
    return sb.toString()
  }

  fun inventoryToCsv(items: List<InventoryItemEntity>): String {
    val sb = StringBuilder()
    sb.appendLine("SKU,PartName,Category,QuantityAvailable,MinThreshold,PurchaseCostCents,SellingPriceCents,Supplier")
    items.forEach { item ->
      sb.appendLine(
        listOf(
          escapeCsv(item.sku),
          escapeCsv(item.partName),
          escapeCsv(item.category),
          item.quantityAvailable.toString(),
          item.minStockThreshold.toString(),
          item.purchaseCostCents.toString(),
          item.sellingPriceCents.toString(),
          escapeCsv(item.supplierName),
        ).joinToString(","),
      )
    }
    return sb.toString()
  }
}
