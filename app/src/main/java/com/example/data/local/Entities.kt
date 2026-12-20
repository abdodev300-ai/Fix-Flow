package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import com.example.domain.DocumentType
import com.example.domain.MovementType
import com.example.domain.PaymentMethod
import com.example.domain.PaymentStatus
import com.example.domain.RepairStatus

class FixFlowTypeConverters {
  @TypeConverter fun fromRepairStatus(value: RepairStatus): String = value.name
  @TypeConverter fun toRepairStatus(value: String): RepairStatus =
    RepairStatus.entries.firstOrNull { it.name == value } ?: RepairStatus.RECEIVED

  @TypeConverter fun fromDocumentType(value: DocumentType): String = value.name
  @TypeConverter fun toDocumentType(value: String): DocumentType =
    DocumentType.entries.firstOrNull { it.name == value } ?: DocumentType.INVOICE

  @TypeConverter fun fromPaymentStatus(value: PaymentStatus): String = value.name
  @TypeConverter fun toPaymentStatus(value: String): PaymentStatus =
    PaymentStatus.entries.firstOrNull { it.name == value } ?: PaymentStatus.UNPAID

  @TypeConverter fun fromPaymentMethod(value: PaymentMethod): String = value.name
  @TypeConverter fun toPaymentMethod(value: String): PaymentMethod =
    PaymentMethod.entries.firstOrNull { it.name == value } ?: PaymentMethod.CASH

  @TypeConverter fun fromMovementType(value: MovementType): String = value.name
  @TypeConverter fun toMovementType(value: String): MovementType =
    MovementType.entries.firstOrNull { it.name == value } ?: MovementType.MANUAL_ADJUSTMENT
}

@Entity(tableName = "customers")
data class CustomerEntity(
  @PrimaryKey val id: String,
  val fullName: String,
  val phoneNumber: String,
  val email: String = "",
  val address: String = "",
  val notes: String = "",
  val isDemo: Boolean = false,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "repair_orders",
  indices = [
    Index(value = ["orderNumber"], unique = true),
    Index(value = ["customerId"]),
    Index(value = ["status"]),
  ],
)
data class RepairOrderEntity(
  @PrimaryKey val id: String,
  val orderNumber: String,
  val customerId: String,
  val customerNameSnapshot: String,
  val customerPhoneSnapshot: String = "",
  val deviceCategory: String,
  val deviceManufacturer: String,
  val deviceModel: String,
  val serialOrImei: String = "",
  val reportedProblem: String,
  val diagnosticNotes: String = "",
  val conditionAtIntake: String = "",
  val intakeChecklistJson: String = "{}",
  val photoUrisJson: String = "[]",
  val technicianName: String = "",
  val warrantyDays: Int = 30,
  val estimatedCostCents: Long = 0L,
  val laborCostCents: Long = 0L,
  val partsCostCents: Long = 0L,
  val discountCents: Long = 0L,
  val taxRatePercent: Double = 0.0,
  val taxAmountCents: Long = 0L,
  val totalAmountCents: Long = 0L,
  val amountPaidCents: Long = 0L,
  val remainingBalanceCents: Long = 0L,
  val dateReceived: Long = System.currentTimeMillis(),
  val expectedCompletionDate: Long? = null,
  val actualDeliveryDate: Long? = null,
  val status: RepairStatus = RepairStatus.RECEIVED,
  val isDemo: Boolean = false,
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "repair_status_history",
  indices = [Index(value = ["orderId"])],
)
data class RepairStatusHistoryEntity(
  @PrimaryKey val id: String,
  val orderId: String,
  val fromStatus: RepairStatus?,
  val toStatus: RepairStatus,
  val note: String = "",
  val changedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "repair_part_usages",
  indices = [Index(value = ["orderId"]), Index(value = ["partId"])],
)
data class RepairPartUsageEntity(
  @PrimaryKey val id: String,
  val orderId: String,
  val partId: String,
  val partNameSnapshot: String,
  val skuSnapshot: String,
  val quantity: Int,
  val unitPurchaseCostCents: Long,
  val unitSellingPriceCents: Long,
  val addedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "invoices",
  indices = [
    Index(value = ["invoiceNumber"], unique = true),
    Index(value = ["orderId"]),
  ],
)
data class InvoiceEntity(
  @PrimaryKey val id: String,
  val invoiceNumber: String,
  val orderId: String,
  val customerId: String,
  val documentType: DocumentType,
  val laborCostCents: Long,
  val partsCostCents: Long,
  val discountCents: Long,
  val taxRatePercent: Double,
  val taxAmountCents: Long,
  val totalAmountCents: Long,
  val amountPaidCents: Long,
  val remainingBalanceCents: Long,
  val paymentStatus: PaymentStatus,
  val notes: String = "",
  val isDemo: Boolean = false,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "payments",
  indices = [Index(value = ["orderId"]), Index(value = ["invoiceId"])],
)
data class PaymentEntity(
  @PrimaryKey val id: String,
  val orderId: String,
  val invoiceId: String? = null,
  val amountCents: Long,
  val method: PaymentMethod,
  val referenceNote: String = "",
  val paidAt: Long = System.currentTimeMillis(),
  val isDemo: Boolean = false,
)

@Entity(
  tableName = "inventory_items",
  indices = [Index(value = ["sku"], unique = true)],
)
data class InventoryItemEntity(
  @PrimaryKey val id: String,
  val partName: String,
  val category: String,
  val sku: String,
  val quantityAvailable: Int,
  val minStockThreshold: Int,
  val purchaseCostCents: Long,
  val sellingPriceCents: Long,
  val supplierName: String = "",
  val isDemo: Boolean = false,
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "inventory_movements",
  indices = [Index(value = ["partId"])],
)
data class InventoryMovementEntity(
  @PrimaryKey val id: String,
  val partId: String,
  val partNameSnapshot: String,
  val movementType: MovementType,
  val quantityDelta: Int,
  val resultingQuantity: Int,
  val orderId: String? = null,
  val note: String = "",
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "expenses")
data class ExpenseEntity(
  @PrimaryKey val id: String,
  val title: String,
  val category: String,
  val amountCents: Long,
  val date: Long = System.currentTimeMillis(),
  val note: String = "",
  val isDemo: Boolean = false,
)

@Entity(tableName = "shop_settings")
data class ShopSettingsEntity(
  @PrimaryKey val id: Int = 1,
  val shopName: String = "FixFlow Repair Workshop",
  val shopAddress: String = "",
  val shopPhone: String = "",
  val shopEmail: String = "",
  val logoUri: String = "",
  val currencyCode: String = "USD",
  val languageCode: String = "en",
  val defaultTaxRatePercent: Double = 0.0,
  val taxEnabledByDefault: Boolean = false,
  val invoicePrefix: String = "INV",
  val orderPrefix: String = "FF",
  val invoiceFooterNote: String = "Thank you for choosing our workshop. Warranty covers replaced parts and labor.",
  val defaultWarrantyDays: Int = 30,
  val onboardingCompleted: Boolean = false,
  val darkModeEnabled: Boolean = true,
  val techniciansCsv: String = "Lead Tech",
  val lastBackupAt: Long? = null,
)

@Entity(
  tableName = "audit_logs",
  indices = [
    Index(value = ["timestampMillis"]),
    Index(value = ["tenantId"]),
    Index(value = ["action"]),
  ],
)
data class AuditLogEntity(
  @PrimaryKey val id: String,
  val tenantId: String,
  val branchId: String,
  val actorUserId: String,
  val actorRole: String,
  val action: String,
  val targetType: String,
  val targetId: String,
  val severity: String,
  val summary: String,
  val metadataJson: String = "{}",
  val timestampMillis: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "staff_members",
  indices = [
    Index(value = ["tenantId"]),
    Index(value = ["branchId"]),
  ],
)
data class StaffMemberEntity(
  @PrimaryKey val id: String,
  val tenantId: String = "local-workshop",
  val branchId: String = "main-branch",
  val fullName: String,
  val role: String,
  val phoneNumber: String = "",
  val specialties: String = "",
  val isActive: Boolean = true,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "suppliers",
  indices = [
    Index(value = ["tenantId"]),
    Index(value = ["name"]),
  ],
)
data class SupplierEntity(
  @PrimaryKey val id: String,
  val tenantId: String = "local-workshop",
  val name: String,
  val contactPerson: String = "",
  val phoneNumber: String = "",
  val email: String = "",
  val address: String = "",
  val leadTimeDays: Int = 2,
  val notes: String = "",
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "refunds",
  indices = [
    Index(value = ["orderId"]),
    Index(value = ["invoiceId"]),
  ],
)
data class RefundEntity(
  @PrimaryKey val id: String,
  val orderId: String,
  val invoiceId: String? = null,
  val amountCents: Long,
  val method: PaymentMethod,
  val reason: String = "",
  val processedByUserId: String = "local-owner",
  val refundedAt: Long = System.currentTimeMillis(),
  val isDemo: Boolean = false,
)

