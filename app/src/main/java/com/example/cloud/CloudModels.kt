package com.example.cloud

import androidx.annotation.Keep
import com.example.data.local.CustomerEntity
import com.example.data.local.InventoryItemEntity
import com.example.data.local.RepairOrderEntity
import com.example.domain.RepairStatus
import com.example.passport.RepairPassport
import com.example.passport.RepairPassportGenerator
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

fun sanitizeFirestoreDocId(raw: String): String =
  raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128).ifBlank { "doc" }

@Keep
@IgnoreExtraProperties
data class WorkshopAccountDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val email: String? = null,
  val workshopName: String = "",
  val ordersSyncedCount: Int = 0,
  val customersSyncedCount: Int = 0,
  val partsSyncedCount: Int = 0,
  val passportsSyncedCount: Int = 0,
  val lastSyncAt: Timestamp? = null,
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> = buildMap {
    put("userId", userId.take(128))
    put("displayName", displayName.trim().ifBlank { "Workshop Owner" }.take(120))
    email?.trim()?.takeIf { it.isNotEmpty() }?.let { put("email", it.take(200)) }
    put("workshopName", workshopName.trim().ifBlank { "FixFlow Workshop" }.take(160))
    put("ordersSyncedCount", ordersSyncedCount.coerceAtLeast(0))
    put("customersSyncedCount", customersSyncedCount.coerceAtLeast(0))
    put("partsSyncedCount", partsSyncedCount.coerceAtLeast(0))
    put("passportsSyncedCount", passportsSyncedCount.coerceAtLeast(0))
    put("lastSyncAt", FieldValue.serverTimestamp())
    put("createdAt", FieldValue.serverTimestamp())
    put("updatedAt", FieldValue.serverTimestamp())
  }

  fun toUpdateMap(): Map<String, Any> = buildMap {
    put("displayName", displayName.trim().ifBlank { "Workshop Owner" }.take(120))
    email?.trim()?.takeIf { it.isNotEmpty() }?.let { put("email", it.take(200)) }
    put("workshopName", workshopName.trim().ifBlank { "FixFlow Workshop" }.take(160))
    put("ordersSyncedCount", ordersSyncedCount.coerceAtLeast(0))
    put("customersSyncedCount", customersSyncedCount.coerceAtLeast(0))
    put("partsSyncedCount", partsSyncedCount.coerceAtLeast(0))
    put("passportsSyncedCount", passportsSyncedCount.coerceAtLeast(0))
    put("lastSyncAt", FieldValue.serverTimestamp())
    put("updatedAt", FieldValue.serverTimestamp())
  }
}

@Keep
@IgnoreExtraProperties
data class CloudCustomerDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val fullName: String = "",
  val phoneNumber: String = "",
  val email: String? = null,
  val notes: String? = null,
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> = buildMap {
    put("userId", userId.take(128))
    put("fullName", fullName.trim().ifBlank { "Customer" }.take(160))
    put("phoneNumber", phoneNumber.trim().ifBlank { "N/A" }.take(60))
    email?.trim()?.takeIf { it.isNotEmpty() }?.let { put("email", it.take(200)) }
    notes?.trim()?.takeIf { it.isNotEmpty() }?.let { put("notes", it.take(1000)) }
    put("createdAt", FieldValue.serverTimestamp())
    put("updatedAt", FieldValue.serverTimestamp())
  }

  fun toUpdateMap(): Map<String, Any> = buildMap {
    put("fullName", fullName.trim().ifBlank { "Customer" }.take(160))
    put("phoneNumber", phoneNumber.trim().ifBlank { "N/A" }.take(60))
    email?.trim()?.takeIf { it.isNotEmpty() }?.let { put("email", it.take(200)) }
    notes?.trim()?.takeIf { it.isNotEmpty() }?.let { put("notes", it.take(1000)) }
    put("updatedAt", FieldValue.serverTimestamp())
  }

  companion object {
    fun fromEntity(userId: String, entity: CustomerEntity): CloudCustomerDoc =
      CloudCustomerDoc(
        id = sanitizeFirestoreDocId(entity.id),
        userId = userId,
        fullName = entity.fullName.trim().ifBlank { "Customer" }.take(160),
        phoneNumber = entity.phoneNumber.trim().ifBlank { "N/A" }.take(60),
        email = entity.email.trim().takeIf { it.isNotEmpty() }?.take(200),
        notes = entity.notes.trim().takeIf { it.isNotEmpty() }?.take(1000),
      )
  }
}

@Keep
@IgnoreExtraProperties
data class CloudRepairOrderDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val orderNumber: String = "",
  val customerName: String = "",
  val deviceCategory: String = "",
  val deviceManufacturer: String = "",
  val deviceModel: String = "",
  val serialOrImei: String? = null,
  val reportedProblem: String = "",
  val status: String = RepairStatus.RECEIVED.name,
  val warrantyDays: Int = 30,
  val totalAmountCents: Long = 0L,
  val amountPaidCents: Long = 0L,
  val remainingBalanceCents: Long = 0L,
  val currencyCode: String = "USD",
  val passportCode: String = "",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
) {
  fun statusEnum(): RepairStatus =
    RepairStatus.entries.firstOrNull { it.name == status } ?: RepairStatus.RECEIVED

  fun toCreateMap(): Map<String, Any> = buildMap {
    put("userId", userId.take(128))
    put("orderNumber", orderNumber.trim().ifBlank { "ORDER" }.take(64))
    put("customerName", customerName.trim().ifBlank { "Customer" }.take(160))
    put("deviceCategory", deviceCategory.trim().ifBlank { "OTHER" }.take(80))
    put("deviceManufacturer", deviceManufacturer.trim().take(120))
    put("deviceModel", deviceModel.trim().take(160))
    serialOrImei?.trim()?.takeIf { it.isNotEmpty() }?.let { put("serialOrImei", it.take(120)) }
    put("reportedProblem", reportedProblem.trim().take(1000))
    put("status", statusEnum().name)
    put("warrantyDays", warrantyDays.coerceIn(0, 3650))
    put("totalAmountCents", totalAmountCents.coerceAtLeast(0L))
    put("amountPaidCents", amountPaidCents.coerceAtLeast(0L))
    put("remainingBalanceCents", remainingBalanceCents.coerceAtLeast(0L))
    put("currencyCode", currencyCode.trim().uppercase().take(10).padEnd(3, 'D'))
    put("passportCode", passportCode.trim().ifBlank { "FFP-0000" }.take(64))
    put("createdAt", FieldValue.serverTimestamp())
    put("updatedAt", FieldValue.serverTimestamp())
  }

  fun toUpdateMap(): Map<String, Any> = buildMap {
    put("orderNumber", orderNumber.trim().ifBlank { "ORDER" }.take(64))
    put("customerName", customerName.trim().ifBlank { "Customer" }.take(160))
    put("deviceCategory", deviceCategory.trim().ifBlank { "OTHER" }.take(80))
    put("deviceManufacturer", deviceManufacturer.trim().take(120))
    put("deviceModel", deviceModel.trim().take(160))
    serialOrImei?.trim()?.takeIf { it.isNotEmpty() }?.let { put("serialOrImei", it.take(120)) }
    put("reportedProblem", reportedProblem.trim().take(1000))
    put("status", statusEnum().name)
    put("warrantyDays", warrantyDays.coerceIn(0, 3650))
    put("totalAmountCents", totalAmountCents.coerceAtLeast(0L))
    put("amountPaidCents", amountPaidCents.coerceAtLeast(0L))
    put("remainingBalanceCents", remainingBalanceCents.coerceAtLeast(0L))
    put("currencyCode", currencyCode.trim().uppercase().take(10).padEnd(3, 'D'))
    put("passportCode", passportCode.trim().ifBlank { "FFP-0000" }.take(64))
    put("updatedAt", FieldValue.serverTimestamp())
  }

  companion object {
    fun fromEntity(
      userId: String,
      entity: RepairOrderEntity,
      currencyCode: String,
    ): CloudRepairOrderDoc =
      CloudRepairOrderDoc(
        id = sanitizeFirestoreDocId(entity.id),
        userId = userId,
        orderNumber = entity.orderNumber.trim().ifBlank { "ORDER" }.take(64),
        customerName = entity.customerNameSnapshot.trim().ifBlank { "Customer" }.take(160),
        deviceCategory = entity.deviceCategory.trim().ifBlank { "OTHER" }.take(80),
        deviceManufacturer = entity.deviceManufacturer.trim().take(120),
        deviceModel = entity.deviceModel.trim().take(160),
        serialOrImei = entity.serialOrImei.trim().takeIf { it.isNotEmpty() }?.take(120),
        reportedProblem = entity.reportedProblem.trim().take(1000),
        status = entity.status.name,
        warrantyDays = entity.warrantyDays.coerceIn(0, 3650),
        totalAmountCents = entity.totalAmountCents.coerceAtLeast(0L),
        amountPaidCents = entity.amountPaidCents.coerceAtLeast(0L),
        remainingBalanceCents = entity.remainingBalanceCents.coerceAtLeast(0L),
        currencyCode = currencyCode.trim().uppercase().ifBlank { "USD" }.take(10),
        passportCode = RepairPassportGenerator.buildCode(entity).take(64),
      )
  }
}

@Keep
@IgnoreExtraProperties
data class CloudInventoryPartDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val partName: String = "",
  val category: String = "",
  val sku: String = "",
  val quantityAvailable: Int = 0,
  val minStockThreshold: Int = 0,
  val sellingPriceCents: Long = 0L,
  val supplierName: String? = null,
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> = buildMap {
    put("userId", userId.take(128))
    put("partName", partName.trim().ifBlank { "Spare Part" }.take(160))
    put("category", category.trim().ifBlank { "General" }.take(100))
    put("sku", sku.trim().ifBlank { "SKU-0" }.take(80))
    put("quantityAvailable", quantityAvailable)
    put("minStockThreshold", minStockThreshold.coerceAtLeast(0))
    put("sellingPriceCents", sellingPriceCents.coerceAtLeast(0L))
    supplierName?.trim()?.takeIf { it.isNotEmpty() }?.let { put("supplierName", it.take(160)) }
    put("createdAt", FieldValue.serverTimestamp())
    put("updatedAt", FieldValue.serverTimestamp())
  }

  fun toUpdateMap(): Map<String, Any> = buildMap {
    put("partName", partName.trim().ifBlank { "Spare Part" }.take(160))
    put("category", category.trim().ifBlank { "General" }.take(100))
    put("sku", sku.trim().ifBlank { "SKU-0" }.take(80))
    put("quantityAvailable", quantityAvailable)
    put("minStockThreshold", minStockThreshold.coerceAtLeast(0))
    put("sellingPriceCents", sellingPriceCents.coerceAtLeast(0L))
    supplierName?.trim()?.takeIf { it.isNotEmpty() }?.let { put("supplierName", it.take(160)) }
    put("updatedAt", FieldValue.serverTimestamp())
  }

  companion object {
    fun fromEntity(userId: String, entity: InventoryItemEntity): CloudInventoryPartDoc =
      CloudInventoryPartDoc(
        id = sanitizeFirestoreDocId(entity.id),
        userId = userId,
        partName = entity.partName.trim().ifBlank { "Spare Part" }.take(160),
        category = entity.category.trim().ifBlank { "General" }.take(100),
        sku = entity.sku.trim().ifBlank { "SKU-0" }.take(80),
        quantityAvailable = entity.quantityAvailable,
        minStockThreshold = entity.minStockThreshold.coerceAtLeast(0),
        sellingPriceCents = entity.sellingPriceCents.coerceAtLeast(0L),
        supplierName = entity.supplierName.trim().takeIf { it.isNotEmpty() }?.take(160),
      )
  }
}

@Keep
@IgnoreExtraProperties
data class CloudRepairPassportDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val orderId: String = "",
  val orderNumber: String = "",
  val passportCode: String = "",
  val workshopName: String = "",
  val deviceSummary: String = "",
  val status: String = RepairStatus.RECEIVED.name,
  val warrantyDays: Int = 0,
  val warrantySummary: String = "",
  val totalAmountCents: Long = 0L,
  val amountPaidCents: Long = 0L,
  val currencyCode: String = "USD",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
) {
  fun statusEnum(): RepairStatus =
    RepairStatus.entries.firstOrNull { it.name == status } ?: RepairStatus.RECEIVED

  fun toCreateMap(): Map<String, Any> = buildMap {
    put("userId", userId.take(128))
    put("orderId", sanitizeFirestoreDocId(orderId))
    put("orderNumber", orderNumber.trim().ifBlank { "ORDER" }.take(64))
    put("passportCode", passportCode.trim().ifBlank { "FFP-0000" }.take(64))
    put("workshopName", workshopName.trim().ifBlank { "FixFlow Workshop" }.take(160))
    put("deviceSummary", deviceSummary.trim().ifBlank { "Device" }.take(240))
    put("status", statusEnum().name)
    put("warrantyDays", warrantyDays.coerceIn(0, 3650))
    put("warrantySummary", warrantySummary.trim().ifBlank { "Standard warranty terms" }.take(240))
    put("totalAmountCents", totalAmountCents.coerceAtLeast(0L))
    put("amountPaidCents", amountPaidCents.coerceAtLeast(0L))
    put("currencyCode", currencyCode.trim().uppercase().take(10).padEnd(3, 'D'))
    put("createdAt", FieldValue.serverTimestamp())
    put("updatedAt", FieldValue.serverTimestamp())
  }

  fun toUpdateMap(): Map<String, Any> = buildMap {
    put("orderNumber", orderNumber.trim().ifBlank { "ORDER" }.take(64))
    put("passportCode", passportCode.trim().ifBlank { "FFP-0000" }.take(64))
    put("workshopName", workshopName.trim().ifBlank { "FixFlow Workshop" }.take(160))
    put("deviceSummary", deviceSummary.trim().ifBlank { "Device" }.take(240))
    put("status", statusEnum().name)
    put("warrantyDays", warrantyDays.coerceIn(0, 3650))
    put("warrantySummary", warrantySummary.trim().ifBlank { "Standard warranty terms" }.take(240))
    put("totalAmountCents", totalAmountCents.coerceAtLeast(0L))
    put("amountPaidCents", amountPaidCents.coerceAtLeast(0L))
    put("currencyCode", currencyCode.trim().uppercase().take(10).padEnd(3, 'D'))
    put("updatedAt", FieldValue.serverTimestamp())
  }

  companion object {
    fun fromPassport(userId: String, passport: RepairPassport): CloudRepairPassportDoc {
      val docId = sanitizeFirestoreDocId(passport.orderId)
      return CloudRepairPassportDoc(
        id = docId,
        userId = userId,
        orderId = docId,
        orderNumber = passport.orderNumber.trim().ifBlank { "ORDER" }.take(64),
        passportCode = passport.passportCode.trim().ifBlank { "FFP-0000" }.take(64),
        workshopName = passport.workshopName.trim().ifBlank { "FixFlow Workshop" }.take(160),
        deviceSummary = passport.deviceSummary.trim().ifBlank { "Device" }.take(240),
        status = passport.status.name,
        warrantyDays = passport.warrantyDays.coerceIn(0, 3650),
        warrantySummary = passport.warrantySummaryEn.trim().ifBlank { "Standard warranty terms" }.take(240),
        totalAmountCents = passport.totalAmountCents.coerceAtLeast(0L),
        amountPaidCents = passport.amountPaidCents.coerceAtLeast(0L),
        currencyCode = passport.currencyCode.trim().uppercase().ifBlank { "USD" }.take(10),
      )
    }
  }
}

data class CloudSyncReport(
  val syncedCustomers: Int = 0,
  val syncedOrders: Int = 0,
  val syncedParts: Int = 0,
  val syncedPassports: Int = 0,
  val skippedLockedOrders: Int = 0,
)
