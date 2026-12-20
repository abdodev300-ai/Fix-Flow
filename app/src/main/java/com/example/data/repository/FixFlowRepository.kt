package com.example.data.repository

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.data.backup.BackupManager
import com.example.data.backup.FixFlowBackupPayload
import com.example.data.demo.DemoDataSeeder
import com.example.data.local.AuditLogEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.FixFlowDatabase
import com.example.data.local.InventoryItemEntity
import com.example.data.local.InventoryMovementEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.RefundEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.RepairPartUsageEntity
import com.example.data.local.RepairStatusHistoryEntity
import com.example.data.local.RoomAuditSink
import com.example.data.local.ShopSettingsEntity
import com.example.data.local.StaffMemberEntity
import com.example.data.local.SupplierEntity
import com.example.data.local.toEntity
import com.example.domain.DamagePin
import com.example.domain.DamagePinCodec
import com.example.domain.DocumentType
import com.example.domain.FinancialCalculator
import com.example.domain.LiabilityShieldCodec
import com.example.domain.LiabilityShieldRecord
import com.example.domain.MovementType
import com.example.domain.PaymentMethod
import com.example.domain.RepairStatus
import com.example.security.AuditAction
import com.example.security.AuditLogEntry
import com.example.security.AuditLogger
import com.example.security.AuditSeverity
import com.example.security.FixFlowPermission
import com.example.security.RbacDeniedException
import com.example.security.RbacPolicy
import com.example.security.StaffRole
import com.example.security.TenantContext
import com.example.security.TenantSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import java.util.UUID

sealed class StockActionResult {
  data object Success : StockActionResult()
  data class InsufficientStock(val available: Int, val requested: Int) : StockActionResult()
  data class Error(val message: String) : StockActionResult()
}

class FixFlowRepository(
  private val db: FixFlowDatabase,
  private val appContext: Context? = null,
  externalTenantContext: TenantContext? = null,
  externalAuditLogger: AuditLogger? = null,
) {
  private val dao = db.dao()
  private val roomAuditSink = RoomAuditSink(dao)
  val auditLogger: AuditLogger = externalAuditLogger ?: AuditLogger(roomAuditSink)
  val tenantContext: TenantContext = externalTenantContext ?: TenantContext(auditLogger = auditLogger)

  val customersFlow: Flow<List<CustomerEntity>> = dao.observeCustomers()
  val ordersFlow: Flow<List<RepairOrderEntity>> = dao.observeOrders()
  val statusHistoryFlow: Flow<List<RepairStatusHistoryEntity>> = dao.observeAllStatusHistory()
  val partUsagesFlow: Flow<List<RepairPartUsageEntity>> = dao.observeAllPartUsages()
  val invoicesFlow: Flow<List<InvoiceEntity>> = dao.observeInvoices()
  val paymentsFlow: Flow<List<PaymentEntity>> = dao.observePayments()
  val refundsFlow: Flow<List<RefundEntity>> = dao.observeRefunds()
  val inventoryFlow: Flow<List<InventoryItemEntity>> = dao.observeInventoryItems()
  val inventoryMovementsFlow: Flow<List<InventoryMovementEntity>> = dao.observeInventoryMovements()
  val expensesFlow: Flow<List<ExpenseEntity>> = dao.observeExpenses()
  val settingsFlow: Flow<ShopSettingsEntity> = dao.observeShopSettings().map { it ?: ShopSettingsEntity() }
  val auditLogsFlow: Flow<List<AuditLogEntity>> = dao.observeAuditLogs()
  val staffMembersFlow: Flow<List<StaffMemberEntity>> = dao.observeStaffMembers()
  val suppliersFlow: Flow<List<SupplierEntity>> = dao.observeSuppliers()

  private suspend fun requirePermissionAndAudit(
    permission: FixFlowPermission,
    targetType: String,
    targetId: String = "",
  ): TenantSession {
    val session = tenantContext.current()
    if (!RbacPolicy.hasPermission(session, permission)) {
      val entry = auditLogger.log(
        session = session,
        action = AuditAction.RBAC_ACCESS_DENIED,
        targetType = targetType,
        targetId = targetId,
        severity = AuditSeverity.WARNING,
        summary = "Denied ${permission.name} for role ${session.role.name}",
      )
      dao.insertAuditLog(entry.toEntity())
      throw RbacDeniedException(session.role, permission)
    }
    return session
  }

  private suspend fun recordAudit(
    session: TenantSession,
    action: AuditAction,
    targetType: String,
    targetId: String,
    summary: String,
    severity: AuditSeverity = AuditSeverity.INFO,
    metadata: Map<String, String> = emptyMap(),
  ) {
    val entry: AuditLogEntry = auditLogger.log(
      session = session,
      action = action,
      targetType = targetType,
      targetId = targetId,
      summary = summary,
      severity = severity,
      metadata = metadata,
    )
    dao.insertAuditLog(entry.toEntity())
  }

  suspend fun authorizeAction(
    permission: FixFlowPermission,
    targetType: String,
    targetId: String = "",
  ): Result<TenantSession> = try {
    Result.success(requirePermissionAndAudit(permission, targetType, targetId))
  } catch (e: RbacDeniedException) {
    Result.failure(e)
  }

  suspend fun recordExternalAudit(
    session: TenantSession,
    action: AuditAction,
    targetType: String,
    targetId: String,
    summary: String,
    severity: AuditSeverity = AuditSeverity.INFO,
    metadata: Map<String, String> = emptyMap(),
  ) {
    recordAudit(session, action, targetType, targetId, summary, severity, metadata)
  }

  suspend fun ensureDefaultSettings(): ShopSettingsEntity {
    return dao.getShopSettingsOnce() ?: ShopSettingsEntity().also { dao.upsertShopSettings(it) }
  }

  suspend fun saveSettings(settings: ShopSettingsEntity) {
    val session = requirePermissionAndAudit(FixFlowPermission.MANAGE_SETTINGS, "ShopSettings", "1")
    val sanitized = settings.copy(
      shopName = settings.shopName.trim().ifBlank { "FixFlow Repair Workshop" },
      shopAddress = settings.shopAddress.trim(),
      shopPhone = settings.shopPhone.trim(),
      shopEmail = settings.shopEmail.trim(),
      currencyCode = com.example.domain.SupportedCurrency.fromCode(settings.currencyCode).code,
      languageCode = com.example.i18n.SupportedLanguage.fromCode(settings.languageCode).code,
      defaultTaxRatePercent = settings.defaultTaxRatePercent.coerceIn(0.0, 100.0),
      orderPrefix = settings.orderPrefix.trim().uppercase().replace(Regex("[^A-Za-z0-9-]"), "").take(10).ifBlank { "FF" },
      invoicePrefix = settings.invoicePrefix.trim().uppercase().replace(Regex("[^A-Za-z0-9-]"), "").take(10).ifBlank { "INV" },
      invoiceFooterNote = settings.invoiceFooterNote.trim(),
      defaultWarrantyDays = settings.defaultWarrantyDays.coerceAtLeast(0),
      techniciansCsv = settings.techniciansCsv.trim().ifBlank { "Lead Tech" },
    )
    dao.upsertShopSettings(sanitized)
    recordAudit(
      session = session,
      action = AuditAction.SETTINGS_UPDATED,
      targetType = "ShopSettings",
      targetId = "1",
      summary = "Updated workshop settings (${sanitized.shopName}, ${sanitized.currencyCode}, ${sanitized.languageCode})",
    )
  }

  suspend fun copyUriToInternalFile(uri: Uri, subdirectory: String, fileNamePrefix: String): String? =
    withContext(Dispatchers.IO) {
      val ctx = appContext ?: return@withContext null
      val safeSubdir = subdirectory.replace(Regex("[^A-Za-z0-9_-]"), "").ifBlank { "files" }
      val safePrefix = fileNamePrefix.replace(Regex("[^A-Za-z0-9_-]"), "").ifBlank { "asset" }
      var target: File? = null
      runCatching {
        val dir = File(ctx.filesDir, safeSubdir).apply { mkdirs() }
        val candidate = File(dir, "${safePrefix}_${System.currentTimeMillis()}.jpg")
        require(candidate.canonicalPath.startsWith(dir.canonicalPath + File.separator)) { "Unsafe destination path" }
        val inputStream = ctx.contentResolver.openInputStream(uri) ?: return@runCatching null
        target = candidate
        val copiedBytes = inputStream.use { input ->
          candidate.outputStream().use { output -> input.copyTo(output) }
        }
        if (copiedBytes <= 0L) {
          candidate.delete()
          null
        } else {
          candidate.absolutePath
        }
      }.onFailure {
        target?.delete()
      }.getOrNull()
    }

  suspend fun saveCustomer(
    existingId: String?,
    fullName: String,
    phoneNumber: String,
    email: String,
    address: String,
    notes: String,
  ): Result<CustomerEntity> = runCatching {
    val session = requirePermissionAndAudit(FixFlowPermission.MANAGE_CUSTOMERS, "Customer", existingId.orEmpty())
    val cleanName = fullName.trim()
    val cleanPhone = phoneNumber.trim()
    val cleanEmail = email.trim()
    require(cleanName.isNotEmpty()) { "Customer name is required" }
    require(cleanPhone.isNotEmpty()) { "Phone number is required" }
    if (cleanEmail.isNotEmpty()) {
      require(cleanEmail.contains("@") && cleanEmail.contains(".")) { "Invalid email address" }
    }

    lateinit var entity: CustomerEntity
    db.withTransaction {
      val existing = existingId?.let { dao.getCustomerById(it) }
      entity = CustomerEntity(
        id = existing?.id ?: UUID.randomUUID().toString(),
        fullName = cleanName,
        phoneNumber = cleanPhone,
        email = cleanEmail,
        address = address.trim(),
        notes = notes.trim(),
        isDemo = existing?.isDemo ?: false,
        createdAt = existing?.createdAt ?: System.currentTimeMillis(),
      )
      if (existing == null) {
        dao.insertCustomer(entity)
      } else {
        dao.updateCustomer(entity)
        dao.updateOrderCustomerSnapshots(entity.id, entity.fullName, entity.phoneNumber)
      }
    }
    recordAudit(
      session = session,
      action = AuditAction.CUSTOMER_SAVED,
      targetType = "Customer",
      targetId = entity.id,
      summary = "${if (existingId == null) "Created" else "Updated"} customer ${entity.fullName}",
    )
    entity
  }

  suspend fun deleteCustomer(customerId: String) {
    val session = requirePermissionAndAudit(FixFlowPermission.DELETE_CUSTOMER, "Customer", customerId)
    val existing = dao.getCustomerById(customerId)
    dao.deleteCustomerById(customerId)
    recordAudit(
      session = session,
      action = AuditAction.CUSTOMER_DELETED,
      targetType = "Customer",
      targetId = customerId,
      summary = "Deleted customer ${existing?.fullName ?: customerId}",
      severity = AuditSeverity.WARNING,
    )
  }

  private fun nextSequenceForPrefix(existingNumbers: Collection<String>, prefixWithYear: String): Int {
    val maxExisting = existingNumbers
      .asSequence()
      .filter { it.startsWith(prefixWithYear, ignoreCase = true) }
      .mapNotNull { it.removePrefix(prefixWithYear).toIntOrNull() }
      .maxOrNull() ?: 0
    return maxExisting + 1
  }

  private suspend fun generateUniqueOrderNumber(prefix: String): String {
    val cleanPrefix = prefix.trim().uppercase().replace(Regex("[^A-Za-z0-9-]"), "").take(10).ifBlank { "FF" }
    val year = Calendar.getInstance().get(Calendar.YEAR)
    val prefixWithYear = "$cleanPrefix-$year-"
    val existing = dao.getAllOrderNumbers().toSet()
    var seq = nextSequenceForPrefix(existing, prefixWithYear)
    while (true) {
      val candidate = "$prefixWithYear${seq.toString().padStart(4, '0')}"
      if (candidate !in existing) return candidate
      seq++
    }
  }

  private suspend fun generateUniqueInvoiceNumber(prefix: String, docType: DocumentType): String {
    val basePrefix = if (docType == DocumentType.QUOTATION) {
      "QT"
    } else {
      prefix.trim().uppercase().replace(Regex("[^A-Za-z0-9-]"), "").take(10).ifBlank { "INV" }
    }
    val year = Calendar.getInstance().get(Calendar.YEAR)
    val prefixWithYear = "$basePrefix-$year-"
    val existing = dao.getAllInvoiceNumbers().toSet()
    var seq = nextSequenceForPrefix(existing, prefixWithYear)
    while (true) {
      val candidate = "$prefixWithYear${seq.toString().padStart(4, '0')}"
      if (candidate !in existing) return candidate
      seq++
    }
  }

  suspend fun createRepairOrder(
    customerId: String,
    deviceCategory: String,
    deviceManufacturer: String,
    deviceModel: String,
    serialOrImei: String,
    reportedProblem: String,
    diagnosticNotes: String,
    conditionAtIntake: String,
    intakeChecklistJson: String,
    photoUrisJson: String,
    technicianName: String,
    warrantyDays: Int,
    estimatedCostCents: Long,
    laborCostCents: Long,
    discountCents: Long,
    taxRatePercent: Double,
    expectedCompletionDate: Long?,
  ): Result<RepairOrderEntity> = runCatching {
    val session = requirePermissionAndAudit(FixFlowPermission.CREATE_REPAIR_ORDER, "RepairOrder")
    val customer = dao.getCustomerById(customerId) ?: error("Selected customer not found")
    require(deviceManufacturer.trim().isNotEmpty()) { "Manufacturer is required" }
    require(deviceModel.trim().isNotEmpty()) { "Device model is required" }
    require(reportedProblem.trim().isNotEmpty()) { "Reported problem is required" }
    require(warrantyDays >= 0) { "Warranty days cannot be negative" }
    require(estimatedCostCents >= 0L && laborCostCents >= 0L && discountCents >= 0L) { "Costs cannot be negative" }
    require(!taxRatePercent.isNaN() && taxRatePercent in 0.0..100.0) { "Tax rate must be between 0 and 100" }

    val settings = ensureDefaultSettings()
    val now = System.currentTimeMillis()
    val breakdown = FinancialCalculator.calculateBreakdown(
      laborCents = laborCostCents,
      partsCents = 0L,
      discountCents = discountCents,
      taxRatePercent = taxRatePercent,
    )

    lateinit var created: RepairOrderEntity
    db.withTransaction {
      val orderNumber = generateUniqueOrderNumber(settings.orderPrefix)
      created = RepairOrderEntity(
        id = UUID.randomUUID().toString(),
        orderNumber = orderNumber,
        customerId = customer.id,
        customerNameSnapshot = customer.fullName,
        customerPhoneSnapshot = customer.phoneNumber,
        deviceCategory = deviceCategory,
        deviceManufacturer = deviceManufacturer.trim(),
        deviceModel = deviceModel.trim(),
        serialOrImei = serialOrImei.trim(),
        reportedProblem = reportedProblem.trim(),
        diagnosticNotes = diagnosticNotes.trim(),
        conditionAtIntake = conditionAtIntake.trim(),
        intakeChecklistJson = intakeChecklistJson,
        photoUrisJson = photoUrisJson,
        technicianName = technicianName.trim(),
        warrantyDays = warrantyDays.coerceAtLeast(0),
        estimatedCostCents = estimatedCostCents.coerceAtLeast(0L),
        laborCostCents = breakdown.laborCents,
        partsCostCents = 0L,
        discountCents = breakdown.discountCents,
        taxRatePercent = breakdown.taxRatePercent,
        taxAmountCents = breakdown.taxAmountCents,
        totalAmountCents = breakdown.totalAmountCents,
        amountPaidCents = 0L,
        remainingBalanceCents = breakdown.totalAmountCents,
        dateReceived = now,
        expectedCompletionDate = expectedCompletionDate,
        actualDeliveryDate = null,
        status = RepairStatus.RECEIVED,
        isDemo = false,
        updatedAt = now,
      )
      dao.insertOrder(created)
      dao.insertStatusHistory(
        RepairStatusHistoryEntity(
          id = UUID.randomUUID().toString(),
          orderId = created.id,
          fromStatus = null,
          toStatus = RepairStatus.RECEIVED,
          note = "Device checked in",
          changedAt = now,
        ),
      )
    }
    recordAudit(
      session = session,
      action = AuditAction.ORDER_CREATED,
      targetType = "RepairOrder",
      targetId = created.id,
      summary = "Created ${created.orderNumber} (${created.deviceManufacturer} ${created.deviceModel})",
    )
    created
  }

  private suspend fun netPaidForOrderInTx(orderId: String): Long {
    val grossPaid = dao.getPaymentsForOrder(orderId).sumOf { it.amountCents }
    val refunded = dao.getRefundsForOrder(orderId).sumOf { it.amountCents }
    return (grossPaid - refunded).coerceAtLeast(0L)
  }

  suspend fun updateRepairOrder(
    orderId: String,
    deviceCategory: String,
    deviceManufacturer: String,
    deviceModel: String,
    serialOrImei: String,
    reportedProblem: String,
    diagnosticNotes: String,
    conditionAtIntake: String,
    intakeChecklistJson: String,
    photoUrisJson: String,
    technicianName: String,
    warrantyDays: Int,
    estimatedCostCents: Long,
    laborCostCents: Long,
    discountCents: Long,
    taxRatePercent: Double,
    expectedCompletionDate: Long?,
  ): Result<RepairOrderEntity> = runCatching {
    val session = requirePermissionAndAudit(FixFlowPermission.EDIT_REPAIR_ORDER, "RepairOrder", orderId)
    require(deviceManufacturer.trim().isNotEmpty()) { "Manufacturer is required" }
    require(deviceModel.trim().isNotEmpty()) { "Device model is required" }
    require(reportedProblem.trim().isNotEmpty()) { "Reported problem is required" }
    require(warrantyDays >= 0) { "Warranty days cannot be negative" }
    require(estimatedCostCents >= 0L && laborCostCents >= 0L && discountCents >= 0L) { "Costs cannot be negative" }
    require(!taxRatePercent.isNaN() && taxRatePercent in 0.0..100.0) { "Tax rate must be between 0 and 100" }

    lateinit var updated: RepairOrderEntity
    db.withTransaction {
      val existing = dao.getOrderById(orderId) ?: error("Order not found")
      val partsCost = dao.getPartUsagesForOrder(orderId).sumOf { it.unitSellingPriceCents * it.quantity }
      val paidSum = netPaidForOrderInTx(orderId)
      val breakdown = FinancialCalculator.calculateBreakdown(
        laborCents = laborCostCents,
        partsCents = partsCost,
        discountCents = discountCents,
        taxRatePercent = taxRatePercent,
      )
      val remaining = FinancialCalculator.calculateRemainingBalance(breakdown.totalAmountCents, paidSum)
      val now = System.currentTimeMillis()
      updated = existing.copy(
        deviceCategory = deviceCategory,
        deviceManufacturer = deviceManufacturer.trim(),
        deviceModel = deviceModel.trim(),
        serialOrImei = serialOrImei.trim(),
        reportedProblem = reportedProblem.trim(),
        diagnosticNotes = diagnosticNotes.trim(),
        conditionAtIntake = conditionAtIntake.trim(),
        intakeChecklistJson = intakeChecklistJson,
        photoUrisJson = photoUrisJson,
        technicianName = technicianName.trim(),
        warrantyDays = warrantyDays.coerceAtLeast(0),
        estimatedCostCents = estimatedCostCents.coerceAtLeast(0L),
        laborCostCents = breakdown.laborCents,
        partsCostCents = breakdown.partsCents,
        discountCents = breakdown.discountCents,
        taxRatePercent = breakdown.taxRatePercent,
        taxAmountCents = breakdown.taxAmountCents,
        totalAmountCents = breakdown.totalAmountCents,
        amountPaidCents = paidSum,
        remainingBalanceCents = remaining,
        expectedCompletionDate = expectedCompletionDate,
        updatedAt = now,
      )
      dao.updateOrder(updated)
      syncLinkedInvoiceInTx(updated, now)
    }
    recordAudit(
      session = session,
      action = AuditAction.ORDER_UPDATED,
      targetType = "RepairOrder",
      targetId = updated.id,
      summary = "Updated ${updated.orderNumber}",
    )
    updated
  }

  suspend fun updateOrderStatus(
    orderId: String,
    newStatus: RepairStatus,
    note: String,
  ): Result<Unit> = runCatching {
    val session = requirePermissionAndAudit(FixFlowPermission.CHANGE_ORDER_STATUS, "RepairOrder", orderId)
    var orderNumber = orderId
    var changed = false
    db.withTransaction {
      val order = dao.getOrderById(orderId) ?: error("Order not found")
      orderNumber = order.orderNumber
      if (order.status == newStatus && note.isBlank()) return@withTransaction
      changed = true
      val now = System.currentTimeMillis()
      val deliveryDate = if (newStatus == RepairStatus.DELIVERED) {
        order.actualDeliveryDate ?: now
      } else {
        order.actualDeliveryDate
      }
      dao.updateOrder(
        order.copy(
          status = newStatus,
          actualDeliveryDate = deliveryDate,
          updatedAt = now,
        ),
      )
      dao.insertStatusHistory(
        RepairStatusHistoryEntity(
          id = UUID.randomUUID().toString(),
          orderId = order.id,
          fromStatus = order.status,
          toStatus = newStatus,
          note = note.trim(),
          changedAt = now,
        ),
      )
    }
    if (changed) {
      recordAudit(
        session = session,
        action = AuditAction.ORDER_STATUS_CHANGED,
        targetType = "RepairOrder",
        targetId = orderId,
        summary = "$orderNumber -> ${newStatus.name}",
      )
    }
  }

  suspend fun updateOrderLiabilityShield(
    orderId: String,
    shield: LiabilityShieldRecord,
  ): Result<RepairOrderEntity> = runCatching {
    val session = requirePermissionAndAudit(FixFlowPermission.EDIT_REPAIR_ORDER, "RepairOrder", orderId)
    lateinit var updatedOrder: RepairOrderEntity
    db.withTransaction {
      val order = dao.getOrderById(orderId) ?: error("Order not found")
      val now = System.currentTimeMillis()
      val mergedChecklistJson = LiabilityShieldCodec.mergeIntoIntakeChecklistJson(
        existingJson = order.intakeChecklistJson,
        shield = shield,
      )
      updatedOrder = order.copy(
        intakeChecklistJson = mergedChecklistJson,
        updatedAt = now,
      )
      dao.updateOrder(updatedOrder)
    }
    recordAudit(
      session = session,
      action = AuditAction.ORDER_UPDATED,
      targetType = "RepairOrder",
      targetId = updatedOrder.id,
      summary = "Updated liability shield ${updatedOrder.orderNumber}: ${shield.riskLevel.name}/${shield.handoverStatus.name}",
    )
    updatedOrder
  }

  suspend fun updateOrderDamagePins(
    orderId: String,
    pins: List<DamagePin>,
  ): Result<RepairOrderEntity> = runCatching {
    val session = requirePermissionAndAudit(FixFlowPermission.EDIT_REPAIR_ORDER, "RepairOrder", orderId)
    lateinit var updatedOrder: RepairOrderEntity
    db.withTransaction {
      val order = dao.getOrderById(orderId) ?: error("Order not found")
      val merged = DamagePinCodec.mergeIntoIntakeChecklistJson(order.intakeChecklistJson, pins)
      updatedOrder = order.copy(intakeChecklistJson = merged, updatedAt = System.currentTimeMillis())
      dao.updateOrder(updatedOrder)
    }
    recordAudit(
      session = session,
      action = AuditAction.ORDER_UPDATED,
      targetType = "RepairOrder",
      targetId = updatedOrder.id,
      summary = "Updated damage pin-map ${updatedOrder.orderNumber}: ${pins.size} pin(s)",
    )
    updatedOrder
  }

  suspend fun deleteOrder(orderId: String) {
    val session = requirePermissionAndAudit(FixFlowPermission.DELETE_REPAIR_ORDER, "RepairOrder", orderId)
    var deletedNumber = orderId
    db.withTransaction {
      deletedNumber = dao.getOrderById(orderId)?.orderNumber ?: orderId
      val usages = dao.getPartUsagesForOrder(orderId)
      val now = System.currentTimeMillis()
      usages.forEach { usage ->
        val item = dao.getInventoryItemById(usage.partId)
        if (item != null) {
          val newQty = item.quantityAvailable + usage.quantity
          dao.updateInventoryItem(item.copy(quantityAvailable = newQty, updatedAt = now))
          dao.insertInventoryMovement(
            InventoryMovementEntity(
              id = UUID.randomUUID().toString(),
              partId = item.id,
              partNameSnapshot = item.partName,
              movementType = MovementType.RETURNED_FROM_REPAIR,
              quantityDelta = usage.quantity,
              resultingQuantity = newQty,
              orderId = null,
              note = "Restored after deleting order",
              createdAt = now,
            ),
          )
        }
      }
      dao.deletePartUsagesForOrder(orderId)
      dao.deleteStatusHistoryForOrder(orderId)
      dao.deleteRefundsForOrder(orderId)
      dao.deletePaymentsForOrder(orderId)
      dao.deleteInvoicesForOrder(orderId)
      dao.deleteOrderById(orderId)
    }
    recordAudit(
      session = session,
      action = AuditAction.ORDER_DELETED,
      targetType = "RepairOrder",
      targetId = orderId,
      summary = "Deleted order $deletedNumber",
      severity = AuditSeverity.WARNING,
    )
  }

  suspend fun addPartToOrder(
    orderId: String,
    partId: String,
    quantity: Int,
    allowNegativeOverride: Boolean = false,
  ): StockActionResult {
    if (quantity <= 0) return StockActionResult.Error("Quantity must be greater than zero")
    val session = try {
      requirePermissionAndAudit(FixFlowPermission.MODIFY_INVENTORY_STOCK, "RepairOrder", orderId)
    } catch (e: RbacDeniedException) {
      return StockActionResult.Error(e.message ?: "Permission denied")
    }
    if (allowNegativeOverride) {
      val prePart = dao.getInventoryItemById(partId)
      if (prePart != null && prePart.quantityAvailable < quantity) {
        try {
          requirePermissionAndAudit(FixFlowPermission.AUTHORIZE_NEGATIVE_STOCK, "InventoryItem", partId)
        } catch (e: RbacDeniedException) {
          return StockActionResult.Error(e.message ?: "Permission denied")
        }
      }
    }

    var usedNegativeOverride = false
    var partLabel = partId
    var orderNumber = orderId
    val result = db.withTransaction {
      val order = dao.getOrderById(orderId) ?: return@withTransaction StockActionResult.Error("Order not found")
      val part = dao.getInventoryItemById(partId) ?: return@withTransaction StockActionResult.Error("Part not found")
      orderNumber = order.orderNumber
      partLabel = "${part.partName} (${part.sku})"
      if (part.quantityAvailable < quantity) {
        if (!allowNegativeOverride) {
          return@withTransaction StockActionResult.InsufficientStock(
            available = part.quantityAvailable,
            requested = quantity,
          )
        }
        usedNegativeOverride = true
      }
      val now = System.currentTimeMillis()
      val newQty = part.quantityAvailable - quantity
      dao.updateInventoryItem(part.copy(quantityAvailable = newQty, updatedAt = now))
      dao.insertInventoryMovement(
        InventoryMovementEntity(
          id = UUID.randomUUID().toString(),
          partId = part.id,
          partNameSnapshot = part.partName,
          movementType = MovementType.USED_IN_REPAIR,
          quantityDelta = -quantity,
          resultingQuantity = newQty,
          orderId = order.id,
          note = "Used on ${order.orderNumber}",
          createdAt = now,
        ),
      )
      dao.insertPartUsage(
        RepairPartUsageEntity(
          id = UUID.randomUUID().toString(),
          orderId = order.id,
          partId = part.id,
          partNameSnapshot = part.partName,
          skuSnapshot = part.sku,
          quantity = quantity,
          unitPurchaseCostCents = part.purchaseCostCents,
          unitSellingPriceCents = part.sellingPriceCents,
          addedAt = now,
        ),
      )
      recalculateOrderFinancialsInTx(order.id, now)
      StockActionResult.Success
    }

    if (result == StockActionResult.Success) {
      recordAudit(
        session = session,
        action = if (usedNegativeOverride) AuditAction.NEGATIVE_STOCK_OVERRIDDEN else AuditAction.STOCK_ADJUSTED,
        targetType = "RepairOrder",
        targetId = orderId,
        severity = if (usedNegativeOverride) AuditSeverity.WARNING else AuditSeverity.INFO,
        summary = "Assigned $quantity x $partLabel to $orderNumber",
      )
    }
    return result
  }

  suspend fun removePartFromOrder(usageId: String) {
    val session = requirePermissionAndAudit(FixFlowPermission.MODIFY_INVENTORY_STOCK, "RepairPartUsage", usageId)
    var summary = "Removed part usage $usageId"
    db.withTransaction {
      val usage = dao.getPartUsageById(usageId) ?: return@withTransaction
      summary = "Returned ${usage.quantity} x ${usage.partNameSnapshot} from order ${usage.orderId}"
      val now = System.currentTimeMillis()
      val part = dao.getInventoryItemById(usage.partId)
      if (part != null) {
        val newQty = part.quantityAvailable + usage.quantity
        dao.updateInventoryItem(part.copy(quantityAvailable = newQty, updatedAt = now))
        dao.insertInventoryMovement(
          InventoryMovementEntity(
            id = UUID.randomUUID().toString(),
            partId = part.id,
            partNameSnapshot = part.partName,
            movementType = MovementType.RETURNED_FROM_REPAIR,
            quantityDelta = usage.quantity,
            resultingQuantity = newQty,
            orderId = usage.orderId,
            note = "Removed from order",
            createdAt = now,
          ),
        )
      }
      dao.deletePartUsageById(usageId)
      recalculateOrderFinancialsInTx(usage.orderId, now)
    }
    recordAudit(
      session = session,
      action = AuditAction.STOCK_ADJUSTED,
      targetType = "RepairPartUsage",
      targetId = usageId,
      summary = summary,
    )
  }

  private suspend fun recalculateOrderFinancialsInTx(orderId: String, now: Long) {
    val order = dao.getOrderById(orderId) ?: return
    val partsCost = dao.getPartUsagesForOrder(orderId).sumOf { it.unitSellingPriceCents * it.quantity }
    val paidSum = netPaidForOrderInTx(orderId)
    val breakdown = FinancialCalculator.calculateBreakdown(
      laborCents = order.laborCostCents,
      partsCents = partsCost,
      discountCents = order.discountCents,
      taxRatePercent = order.taxRatePercent,
    )
    val remaining = FinancialCalculator.calculateRemainingBalance(breakdown.totalAmountCents, paidSum)
    val updated = order.copy(
      partsCostCents = breakdown.partsCents,
      discountCents = breakdown.discountCents,
      taxAmountCents = breakdown.taxAmountCents,
      totalAmountCents = breakdown.totalAmountCents,
      amountPaidCents = paidSum,
      remainingBalanceCents = remaining,
      updatedAt = now,
    )
    dao.updateOrder(updated)
    syncLinkedInvoiceInTx(updated, now)
  }

  private suspend fun syncLinkedInvoiceInTx(order: RepairOrderEntity, now: Long) {
    val existing = dao.getInvoiceByOrderId(order.id) ?: return
    val paymentStatus = FinancialCalculator.calculatePaymentStatus(
      totalAmountCents = order.totalAmountCents,
      recordedPaymentsCents = order.amountPaidCents,
    )
    dao.updateInvoice(
      existing.copy(
        laborCostCents = order.laborCostCents,
        partsCostCents = order.partsCostCents,
        discountCents = order.discountCents,
        taxRatePercent = order.taxRatePercent,
        taxAmountCents = order.taxAmountCents,
        totalAmountCents = order.totalAmountCents,
        amountPaidCents = order.amountPaidCents,
        remainingBalanceCents = order.remainingBalanceCents,
        paymentStatus = paymentStatus,
        updatedAt = now,
      ),
    )
  }

  suspend fun generateOrUpgradeDocument(
    orderId: String,
    documentType: DocumentType,
    notes: String = "",
  ): Result<InvoiceEntity> = runCatching {
    val session = requirePermissionAndAudit(FixFlowPermission.CREATE_QUOTATION_OR_INVOICE, "Invoice", orderId)
    val settings = ensureDefaultSettings()
    lateinit var resultDoc: InvoiceEntity
    db.withTransaction {
      val order = dao.getOrderById(orderId) ?: error("Order not found")
      val paidSum = netPaidForOrderInTx(orderId)
      val remaining = FinancialCalculator.calculateRemainingBalance(order.totalAmountCents, paidSum)
      val paymentStatus = FinancialCalculator.calculatePaymentStatus(order.totalAmountCents, paidSum)
      val now = System.currentTimeMillis()
      val existing = dao.getInvoiceByOrderId(orderId)

      if (existing == null) {
        val number = generateUniqueInvoiceNumber(settings.invoicePrefix, documentType)
        resultDoc = InvoiceEntity(
          id = UUID.randomUUID().toString(),
          invoiceNumber = number,
          orderId = order.id,
          customerId = order.customerId,
          documentType = documentType,
          laborCostCents = order.laborCostCents,
          partsCostCents = order.partsCostCents,
          discountCents = order.discountCents,
          taxRatePercent = order.taxRatePercent,
          taxAmountCents = order.taxAmountCents,
          totalAmountCents = order.totalAmountCents,
          amountPaidCents = paidSum,
          remainingBalanceCents = remaining,
          paymentStatus = paymentStatus,
          notes = notes.ifBlank { settings.invoiceFooterNote },
          isDemo = order.isDemo,
          createdAt = now,
          updatedAt = now,
        )
        dao.insertInvoice(resultDoc)
      } else {
        val updatedNumber = if (existing.documentType == DocumentType.QUOTATION && documentType == DocumentType.INVOICE) {
          generateUniqueInvoiceNumber(settings.invoicePrefix, DocumentType.INVOICE)
        } else {
          existing.invoiceNumber
        }
        resultDoc = existing.copy(
          invoiceNumber = updatedNumber,
          documentType = documentType,
          laborCostCents = order.laborCostCents,
          partsCostCents = order.partsCostCents,
          discountCents = order.discountCents,
          taxRatePercent = order.taxRatePercent,
          taxAmountCents = order.taxAmountCents,
          totalAmountCents = order.totalAmountCents,
          amountPaidCents = paidSum,
          remainingBalanceCents = remaining,
          paymentStatus = paymentStatus,
          notes = if (notes.isNotBlank()) notes else existing.notes,
          updatedAt = now,
        )
        dao.updateInvoice(resultDoc)
      }
    }
    recordAudit(
      session = session,
      action = AuditAction.INVOICE_GENERATED,
      targetType = "Invoice",
      targetId = resultDoc.id,
      summary = "${resultDoc.documentType.name} ${resultDoc.invoiceNumber}",
    )
    resultDoc
  }

  suspend fun recordPayment(
    orderId: String,
    amountCents: Long,
    method: PaymentMethod,
    referenceNote: String,
  ): Result<PaymentEntity> = runCatching {
    val session = requirePermissionAndAudit(FixFlowPermission.RECORD_PAYMENT, "RepairOrder", orderId)
    require(amountCents > 0L) { "Payment amount must be greater than zero" }
    lateinit var payment: PaymentEntity
    var orderNumber = orderId
    db.withTransaction {
      val order = dao.getOrderById(orderId) ?: error("Order not found")
      orderNumber = order.orderNumber
      val linkedInvoice = dao.getInvoiceByOrderId(orderId)
      val now = System.currentTimeMillis()
      payment = PaymentEntity(
        id = UUID.randomUUID().toString(),
        orderId = order.id,
        invoiceId = linkedInvoice?.id,
        amountCents = amountCents,
        method = method,
        referenceNote = referenceNote.trim(),
        paidAt = now,
        isDemo = order.isDemo,
      )
      dao.insertPayment(payment)
      val paidSum = netPaidForOrderInTx(orderId)
      val remaining = FinancialCalculator.calculateRemainingBalance(order.totalAmountCents, paidSum)
      val updatedOrder = order.copy(
        amountPaidCents = paidSum,
        remainingBalanceCents = remaining,
        updatedAt = now,
      )
      dao.updateOrder(updatedOrder)
      syncLinkedInvoiceInTx(updatedOrder, now)
    }
    recordAudit(
      session = session,
      action = AuditAction.PAYMENT_RECORDED,
      targetType = "Payment",
      targetId = payment.id,
      summary = "Recorded ${amountCents}c (${method.name}) on $orderNumber",
    )
    payment
  }

  suspend fun issueRefund(
    orderId: String,
    amountCents: Long,
    method: PaymentMethod,
    reason: String,
  ): Result<RefundEntity> = runCatching {
    val session = requirePermissionAndAudit(FixFlowPermission.ISSUE_REFUND, "RepairOrder", orderId)
    require(amountCents > 0L) { "Refund amount must be greater than zero" }
    require(reason.trim().isNotEmpty()) { "Refund reason is required" }
    lateinit var refund: RefundEntity
    var orderNumber = orderId
    db.withTransaction {
      val order = dao.getOrderById(orderId) ?: error("Order not found")
      orderNumber = order.orderNumber
      val currentNetPaid = netPaidForOrderInTx(orderId)
      require(amountCents <= currentNetPaid) { "Refund exceeds net paid amount" }
      val linkedInvoice = dao.getInvoiceByOrderId(orderId)
      val now = System.currentTimeMillis()
      refund = RefundEntity(
        id = UUID.randomUUID().toString(),
        orderId = order.id,
        invoiceId = linkedInvoice?.id,
        amountCents = amountCents,
        method = method,
        reason = reason.trim(),
        processedByUserId = session.actorUserId,
        refundedAt = now,
        isDemo = order.isDemo,
      )
      dao.insertRefund(refund)
      val updatedNetPaid = netPaidForOrderInTx(orderId)
      val remaining = FinancialCalculator.calculateRemainingBalance(order.totalAmountCents, updatedNetPaid)
      val updatedOrder = order.copy(
        amountPaidCents = updatedNetPaid,
        remainingBalanceCents = remaining,
        updatedAt = now,
      )
      dao.updateOrder(updatedOrder)
      syncLinkedInvoiceInTx(updatedOrder, now)
    }
    recordAudit(
      session = session,
      action = AuditAction.REFUND_ISSUED,
      targetType = "Refund",
      targetId = refund.id,
      severity = AuditSeverity.WARNING,
      summary = "Issued refund ${amountCents}c (${method.name}) on $orderNumber: ${refund.reason}",
    )
    refund
  }

  suspend fun saveInventoryItem(
    existingId: String?,
    partName: String,
    category: String,
    sku: String,
    quantityAvailable: Int,
    minStockThreshold: Int,
    purchaseCostCents: Long,
    sellingPriceCents: Long,
    supplierName: String,
  ): Result<InventoryItemEntity> = runCatching {
    val session = requirePermissionAndAudit(FixFlowPermission.MODIFY_INVENTORY_STOCK, "InventoryItem", existingId.orEmpty())
    val cleanName = partName.trim()
    val cleanSku = sku.trim().uppercase()
    require(cleanName.isNotEmpty()) { "Part name is required" }
    require(cleanSku.isNotEmpty()) { "SKU is required" }
    require(minStockThreshold >= 0) { "Minimum threshold cannot be negative" }
    require(purchaseCostCents >= 0L && sellingPriceCents >= 0L) { "Prices cannot be negative" }

    val dupCount = dao.countItemsBySku(cleanSku, existingId ?: "")
    require(dupCount == 0) { "DUPLICATE_SKU" }

    val now = System.currentTimeMillis()
    lateinit var saved: InventoryItemEntity
    db.withTransaction {
      val existing = existingId?.let { dao.getInventoryItemById(it) }
      if (existing == null) {
        require(quantityAvailable >= 0) { "Initial quantity cannot be negative" }
        saved = InventoryItemEntity(
          id = UUID.randomUUID().toString(),
          partName = cleanName,
          category = category.trim().ifBlank { "General" },
          sku = cleanSku,
          quantityAvailable = quantityAvailable,
          minStockThreshold = minStockThreshold,
          purchaseCostCents = purchaseCostCents,
          sellingPriceCents = sellingPriceCents,
          supplierName = supplierName.trim(),
          isDemo = false,
          updatedAt = now,
        )
        dao.insertInventoryItem(saved)
        if (quantityAvailable != 0) {
          dao.insertInventoryMovement(
            InventoryMovementEntity(
              id = UUID.randomUUID().toString(),
              partId = saved.id,
              partNameSnapshot = saved.partName,
              movementType = MovementType.INITIAL_STOCK,
              quantityDelta = quantityAvailable,
              resultingQuantity = quantityAvailable,
              orderId = null,
              note = "Initial stock entry",
              createdAt = now,
            ),
          )
        }
      } else {
        saved = existing.copy(
          partName = cleanName,
          category = category.trim().ifBlank { "General" },
          sku = cleanSku,
          minStockThreshold = minStockThreshold,
          purchaseCostCents = purchaseCostCents,
          sellingPriceCents = sellingPriceCents,
          supplierName = supplierName.trim(),
          updatedAt = now,
        )
        dao.updateInventoryItem(saved)
      }
    }
    recordAudit(
      session = session,
      action = AuditAction.STOCK_ADJUSTED,
      targetType = "InventoryItem",
      targetId = saved.id,
      summary = "${if (existingId == null) "Created" else "Updated"} part ${saved.partName} (${saved.sku})",
    )
    saved
  }

  suspend fun adjustInventoryStock(
    partId: String,
    delta: Int,
    note: String,
    allowNegativeOverride: Boolean = false,
  ): StockActionResult {
    if (delta == 0) return StockActionResult.Error("Quantity change cannot be zero")
    val session = try {
      requirePermissionAndAudit(FixFlowPermission.MODIFY_INVENTORY_STOCK, "InventoryItem", partId)
    } catch (e: RbacDeniedException) {
      return StockActionResult.Error(e.message ?: "Permission denied")
    }
    if (allowNegativeOverride) {
      val preItem = dao.getInventoryItemById(partId)
      if (preItem != null && preItem.quantityAvailable + delta < 0) {
        try {
          requirePermissionAndAudit(FixFlowPermission.AUTHORIZE_NEGATIVE_STOCK, "InventoryItem", partId)
        } catch (e: RbacDeniedException) {
          return StockActionResult.Error(e.message ?: "Permission denied")
        }
      }
    }
    var usedNegativeOverride = false
    var partName = partId
    val result = db.withTransaction {
      val item = dao.getInventoryItemById(partId) ?: return@withTransaction StockActionResult.Error("Part not found")
      partName = "${item.partName} (${item.sku})"
      val nextQty = item.quantityAvailable + delta
      if (nextQty < 0) {
        if (!allowNegativeOverride) {
          return@withTransaction StockActionResult.InsufficientStock(
            available = item.quantityAvailable,
            requested = kotlin.math.abs(delta),
          )
        }
        usedNegativeOverride = true
      }
      val now = System.currentTimeMillis()
      dao.updateInventoryItem(item.copy(quantityAvailable = nextQty, updatedAt = now))
      dao.insertInventoryMovement(
        InventoryMovementEntity(
          id = UUID.randomUUID().toString(),
          partId = item.id,
          partNameSnapshot = item.partName,
          movementType = if (delta > 0) MovementType.RESTOCK else MovementType.MANUAL_ADJUSTMENT,
          quantityDelta = delta,
          resultingQuantity = nextQty,
          orderId = null,
          note = note.trim().ifBlank { if (delta > 0) "Manual restock" else "Manual reduction" },
          createdAt = now,
        ),
      )
      StockActionResult.Success
    }
    if (result == StockActionResult.Success) {
      recordAudit(
        session = session,
        action = if (usedNegativeOverride) AuditAction.NEGATIVE_STOCK_OVERRIDDEN else AuditAction.STOCK_ADJUSTED,
        targetType = "InventoryItem",
        targetId = partId,
        severity = if (usedNegativeOverride) AuditSeverity.WARNING else AuditSeverity.INFO,
        summary = "Stock delta $delta on $partName",
      )
    }
    return result
  }

  suspend fun deleteInventoryItem(partId: String) {
    val session = requirePermissionAndAudit(FixFlowPermission.MODIFY_INVENTORY_STOCK, "InventoryItem", partId)
    val item = dao.getInventoryItemById(partId)
    dao.deleteInventoryItemById(partId)
    recordAudit(
      session = session,
      action = AuditAction.STOCK_ADJUSTED,
      targetType = "InventoryItem",
      targetId = partId,
      severity = AuditSeverity.WARNING,
      summary = "Deleted part ${item?.partName ?: partId}",
    )
  }

  suspend fun saveSupplier(
    existingId: String?,
    name: String,
    contactPerson: String,
    phoneNumber: String,
    email: String,
    address: String,
    leadTimeDays: Int,
    notes: String,
  ): Result<SupplierEntity> = runCatching {
    val session = requirePermissionAndAudit(FixFlowPermission.MANAGE_SUPPLIERS_AND_PO, "Supplier", existingId.orEmpty())
    val cleanName = name.trim()
    val cleanEmail = email.trim()
    require(cleanName.isNotEmpty()) { "Supplier name is required" }
    require(leadTimeDays >= 0) { "Lead time days cannot be negative" }
    if (cleanEmail.isNotEmpty()) {
      require(cleanEmail.contains("@") && cleanEmail.contains(".")) { "Invalid email address" }
    }
    val now = System.currentTimeMillis()
    val existing = existingId?.let { dao.getSupplierById(it) }
    val entity = SupplierEntity(
      id = existing?.id ?: UUID.randomUUID().toString(),
      tenantId = session.tenantId,
      name = cleanName,
      contactPerson = contactPerson.trim(),
      phoneNumber = phoneNumber.trim(),
      email = cleanEmail,
      address = address.trim(),
      leadTimeDays = leadTimeDays,
      notes = notes.trim(),
      createdAt = existing?.createdAt ?: now,
      updatedAt = now,
    )
    if (existing == null) dao.insertSupplier(entity) else dao.updateSupplier(entity)
    recordAudit(
      session = session,
      action = AuditAction.SUPPLIER_SAVED,
      targetType = "Supplier",
      targetId = entity.id,
      summary = "${if (existing == null) "Added" else "Updated"} supplier ${entity.name}",
    )
    entity
  }

  suspend fun deleteSupplier(supplierId: String) {
    val session = requirePermissionAndAudit(FixFlowPermission.MANAGE_SUPPLIERS_AND_PO, "Supplier", supplierId)
    val existing = dao.getSupplierById(supplierId)
    dao.deleteSupplierById(supplierId)
    recordAudit(
      session = session,
      action = AuditAction.SUPPLIER_DELETED,
      targetType = "Supplier",
      targetId = supplierId,
      severity = AuditSeverity.WARNING,
      summary = "Deleted supplier ${existing?.name ?: supplierId}",
    )
  }

  suspend fun saveStaffMember(
    existingId: String?,
    fullName: String,
    role: StaffRole,
    phoneNumber: String,
    specialties: String,
    isActive: Boolean = true,
  ): Result<StaffMemberEntity> = runCatching {
    val session = requirePermissionAndAudit(FixFlowPermission.MANAGE_STAFF_AND_ROLES, "StaffMember", existingId.orEmpty())
    val cleanName = fullName.trim()
    require(cleanName.isNotEmpty()) { "Staff name is required" }
    val now = System.currentTimeMillis()
    val existing = existingId?.let { dao.getStaffMemberById(it) }
    val entity = StaffMemberEntity(
      id = existing?.id ?: UUID.randomUUID().toString(),
      tenantId = session.tenantId,
      branchId = session.branchId,
      fullName = cleanName,
      role = role.name,
      phoneNumber = phoneNumber.trim(),
      specialties = specialties.trim(),
      isActive = isActive,
      createdAt = existing?.createdAt ?: now,
      updatedAt = now,
    )
    if (existing == null) dao.insertStaffMember(entity) else dao.updateStaffMember(entity)
    recordAudit(
      session = session,
      action = AuditAction.STAFF_SAVED,
      targetType = "StaffMember",
      targetId = entity.id,
      summary = "${if (existing == null) "Added" else "Updated"} staff ${entity.fullName} (${role.name})",
    )
    entity
  }

  suspend fun deleteStaffMember(staffId: String) {
    val session = requirePermissionAndAudit(FixFlowPermission.MANAGE_STAFF_AND_ROLES, "StaffMember", staffId)
    val existing = dao.getStaffMemberById(staffId)
    dao.deleteStaffMemberById(staffId)
    if (tenantContext.current().actorUserId == staffId) {
      tenantContext.resetToLocalOwner()
    }
    recordAudit(
      session = session,
      action = AuditAction.STAFF_DELETED,
      targetType = "StaffMember",
      targetId = staffId,
      severity = AuditSeverity.WARNING,
      summary = "Deleted staff ${existing?.fullName ?: staffId}",
    )
  }

  suspend fun switchActiveOperator(staffId: String?): Result<TenantSession> = runCatching {
    val current = tenantContext.current()
    val next = if (staffId == null) {
      TenantSession(
        tenantId = current.tenantId,
        branchId = current.branchId,
        actorUserId = TenantSession.DEFAULT_LOCAL_ACTOR_ID,
        actorDisplayName = "Workshop Owner",
        role = StaffRole.OWNER,
        plan = current.plan,
        isAuthenticatedCloudUser = current.isAuthenticatedCloudUser,
        isOfflineOnlyMode = current.isOfflineOnlyMode,
      )
    } else {
      val staff = dao.getStaffMemberById(staffId) ?: error("Staff member not found")
      require(staff.isActive) { "Staff member is inactive" }
      val staffRole = StaffRole.entries.firstOrNull { it.name == staff.role } ?: StaffRole.VIEWER
      TenantSession(
        tenantId = staff.tenantId,
        branchId = staff.branchId,
        actorUserId = staff.id,
        actorDisplayName = staff.fullName,
        role = staffRole,
        plan = current.plan,
        isAuthenticatedCloudUser = current.isAuthenticatedCloudUser,
        isOfflineOnlyMode = current.isOfflineOnlyMode,
      )
    }
    tenantContext.updateSession(next)
    recordAudit(
      session = next,
      action = AuditAction.SESSION_CHANGED,
      targetType = "TenantSession",
      targetId = "${next.tenantId}:${next.branchId}",
      summary = "Active operator switched to ${next.actorDisplayName} (${next.role.name})",
    )
    next
  }

  suspend fun addExpense(
    title: String,
    category: String,
    amountCents: Long,
    note: String,
  ): Result<ExpenseEntity> = runCatching {
    val session = requirePermissionAndAudit(FixFlowPermission.MANAGE_EXPENSES, "Expense")
    require(title.trim().isNotEmpty()) { "Expense description is required" }
    require(amountCents > 0L) { "Expense amount must be positive" }
    val expense = ExpenseEntity(
      id = UUID.randomUUID().toString(),
      title = title.trim(),
      category = category.trim().ifBlank { "Operations" },
      amountCents = amountCents,
      date = System.currentTimeMillis(),
      note = note.trim(),
      isDemo = false,
    )
    dao.insertExpense(expense)
    recordAudit(
      session = session,
      action = AuditAction.EXPENSE_ADDED,
      targetType = "Expense",
      targetId = expense.id,
      summary = "Logged expense ${expense.title} (${amountCents}c)",
    )
    expense
  }

  suspend fun deleteExpense(id: String) {
    val session = requirePermissionAndAudit(FixFlowPermission.MANAGE_EXPENSES, "Expense", id)
    dao.deleteExpenseById(id)
    recordAudit(
      session = session,
      action = AuditAction.EXPENSE_DELETED,
      targetType = "Expense",
      targetId = id,
      severity = AuditSeverity.WARNING,
      summary = "Deleted expense $id",
    )
  }

  suspend fun loadSampleDemoData() {
    requirePermissionAndAudit(FixFlowPermission.MANAGE_SETTINGS, "DemoData")
    val settings = ensureDefaultSettings()
    val bundle = DemoDataSeeder.build(taxRate = settings.defaultTaxRatePercent)
    db.withTransaction {
      dao.insertCustomers(bundle.customers)
      dao.insertInventoryItemsReplace(bundle.inventoryItems)
      dao.insertInventoryMovements(bundle.inventoryMovements)
      dao.insertOrdersReplace(bundle.orders)
      dao.insertStatusHistoryList(bundle.statusHistory)
      dao.insertPartUsages(bundle.partUsages)
      dao.insertInvoices(bundle.invoices)
      dao.insertPayments(bundle.payments)
      dao.insertExpenses(bundle.expenses)
    }
  }

  suspend fun clearDemoDataOnly() {
    requirePermissionAndAudit(FixFlowPermission.MANAGE_SETTINGS, "DemoData")
    db.withTransaction {
      dao.deleteDemoPartUsages()
      dao.deleteDemoStatusHistory()
      dao.deleteDemoRefunds()
      dao.deleteDemoPayments()
      dao.deleteDemoInvoices()
      dao.deleteDemoOrders()
      dao.deleteDemoCustomers()
      dao.deleteDemoInventoryMovements()
      dao.deleteDemoInventoryItems()
      dao.deleteDemoExpenses()
    }
  }

  suspend fun exportBackupJson(): String {
    val session = requirePermissionAndAudit(FixFlowPermission.EXPORT_OR_RESTORE_BACKUP, "Backup")
    val payload = FixFlowBackupPayload(
      exportedAt = System.currentTimeMillis(),
      settings = dao.getShopSettingsOnce(),
      customers = dao.getAllCustomersOnce(),
      orders = dao.getAllOrdersOnce(),
      statusHistory = dao.getAllStatusHistoryOnce(),
      partUsages = dao.getAllPartUsagesOnce(),
      invoices = dao.getAllInvoicesOnce(),
      payments = dao.getAllPaymentsOnce(),
      inventoryItems = dao.getAllInventoryItemsOnce(),
      inventoryMovements = dao.getAllInventoryMovementsOnce(),
      expenses = dao.getAllExpensesOnce(),
      refunds = dao.getAllRefundsOnce(),
      suppliers = dao.getAllSuppliersOnce(),
      staffMembers = dao.getAllStaffMembersOnce(),
    )
    val currentSettings = ensureDefaultSettings()
    dao.upsertShopSettings(currentSettings.copy(lastBackupAt = payload.exportedAt))
    recordAudit(
      session = session,
      action = AuditAction.BACKUP_EXPORTED,
      targetType = "Backup",
      targetId = payload.exportedAt.toString(),
      summary = "Exported JSON backup (${payload.orders.size} orders, ${payload.customers.size} customers)",
    )
    return BackupManager.encodeBackupJson(payload)
  }

  suspend fun restoreBackupJson(rawJson: String): Result<Unit> {
    val session = try {
      requirePermissionAndAudit(FixFlowPermission.EXPORT_OR_RESTORE_BACKUP, "Backup")
    } catch (e: RbacDeniedException) {
      return Result.failure(e)
    }
    val parsed = BackupManager.decodeAndValidateBackupJson(rawJson)
    val payload = parsed.getOrElse { return Result.failure(it) }
    return runCatching {
      db.withTransaction {
        dao.clearAllPartUsages()
        dao.clearAllStatusHistory()
        dao.clearAllRefunds()
        dao.clearAllPayments()
        dao.clearAllInvoices()
        dao.clearAllOrders()
        dao.clearAllCustomers()
        dao.clearAllInventoryMovements()
        dao.clearAllInventoryItems()
        dao.clearAllExpenses()
        dao.clearAllSuppliers()
        dao.clearAllStaffMembers()

        payload.settings?.let { dao.upsertShopSettings(it) }
        dao.insertCustomers(payload.customers)
        dao.insertInventoryItemsReplace(payload.inventoryItems)
        dao.insertInventoryMovements(payload.inventoryMovements)
        dao.insertOrdersReplace(payload.orders)
        dao.insertStatusHistoryList(payload.statusHistory)
        dao.insertPartUsages(payload.partUsages)
        dao.insertInvoices(payload.invoices)
        dao.insertPayments(payload.payments)
        dao.insertRefunds(payload.refunds)
        dao.insertExpenses(payload.expenses)
        dao.insertSuppliers(payload.suppliers)
        dao.insertStaffMembers(payload.staffMembers)
      }
      recordAudit(
        session = session,
        action = AuditAction.BACKUP_RESTORED,
        targetType = "Backup",
        targetId = payload.exportedAt.toString(),
        severity = AuditSeverity.WARNING,
        summary = "Restored JSON backup (${payload.orders.size} orders, ${payload.customers.size} customers)",
      )
    }
  }

  suspend fun exportOrdersCsv(): String = BackupManager.ordersToCsv(dao.getAllOrdersOnce())
  suspend fun exportCustomersCsv(): String = BackupManager.customersToCsv(dao.getAllCustomersOnce())
  suspend fun exportInventoryCsv(): String = BackupManager.inventoryToCsv(dao.getAllInventoryItemsOnce())
}
