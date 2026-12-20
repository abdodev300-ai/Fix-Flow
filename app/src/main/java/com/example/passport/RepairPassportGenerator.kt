package com.example.passport

import com.example.data.local.CustomerEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.RepairPartUsageEntity
import com.example.data.local.ShopSettingsEntity
import com.example.domain.CurrencyFormatter
import com.example.domain.PartsPairingCodec
import com.example.domain.RepairStatus
import com.example.i18n.AppStrings
import com.example.security.PassportSignature
import com.example.security.PassportSigner
import com.example.ui.components.DateFormats
import java.security.MessageDigest

data class RepairPassport(
  val orderId: String,
  val orderNumber: String,
  val passportCode: String,
  val verificationDigest: String,
  val verificationMatrix: List<List<Boolean>>,
  val workshopName: String,
  val workshopPhone: String,
  val customerName: String,
  val deviceSummary: String,
  val serialOrImei: String,
  val reportedProblem: String,
  val status: RepairStatus,
  val technicianName: String,
  val receivedAtMillis: Long,
  val deliveredAtMillis: Long?,
  val warrantyDays: Int,
  val warrantyActive: Boolean,
  val warrantyExpiresAtMillis: Long?,
  val warrantySummaryEn: String,
  val warrantySummaryAr: String,
  val partsCount: Int,
  val totalAmountCents: Long,
  val amountPaidCents: Long,
  val remainingBalanceCents: Long,
  val currencyCode: String,
  val gs1DigitalLink: String = "",
  val signature: PassportSignature? = null,
  val pairingWarningExpected: Boolean = false,
  val batteryHealthDelta: String = "",
) {
  fun shareText(strings: AppStrings, isArabic: Boolean): String = if (isArabic) {
    buildString {
      appendLine("═══ جواز الصيانة الرقمي - FixFlow ═══")
      appendLine("رمز التحقق: $passportCode")
      appendLine("رقم الطلب: $orderNumber")
      appendLine("الورشة: $workshopName${if (workshopPhone.isNotBlank()) " ($workshopPhone)" else ""}")
      appendLine("العميل: $customerName")
      appendLine("الجهاز: $deviceSummary${if (serialOrImei.isNotBlank()) " | SN/IMEI: $serialOrImei" else ""}")
      appendLine("الحالة: ${status.label(strings)}")
      appendLine("الضمان: $warrantySummaryAr")
      if (batteryHealthDelta.isNotBlank()) {
        appendLine("صحة البطارية: $batteryHealthDelta")
      }
      if (pairingWarningExpected) {
        appendLine("تنبيه اقتران القطع: قد يظهر إشعار معايرة للقطعة المستبدلة")
      }
      appendLine("الإجمالي: ${CurrencyFormatter.format(totalAmountCents, currencyCode, true)} | المدفوع: ${CurrencyFormatter.format(amountPaidCents, currencyCode, true)}")
      if (gs1DigitalLink.isNotBlank()) {
        appendLine("GS1 Digital Link: $gs1DigitalLink")
      }
      appendLine("البصمة الرقمية: $verificationDigest")
      signature?.let {
        appendLine("توقيع ${it.algorithm}: ${it.keyFingerprint}")
      }
    }.trim()
  } else {
    buildString {
      appendLine("=== FixFlow Digital Repair Passport ===")
      appendLine("Passport Code: $passportCode")
      appendLine("Order #: $orderNumber")
      appendLine("Workshop: $workshopName${if (workshopPhone.isNotBlank()) " ($workshopPhone)" else ""}")
      appendLine("Customer: $customerName")
      appendLine("Device: $deviceSummary${if (serialOrImei.isNotBlank()) " | SN/IMEI: $serialOrImei" else ""}")
      appendLine("Status: ${status.label(strings)}")
      appendLine("Warranty: $warrantySummaryEn")
      if (batteryHealthDelta.isNotBlank()) {
        appendLine("Battery SoH: $batteryHealthDelta")
      }
      if (pairingWarningExpected) {
        appendLine("Parts Pairing Notice: Replacement part calibration/warning disclosed")
      }
      appendLine("Total: ${CurrencyFormatter.format(totalAmountCents, currencyCode, false)} | Paid: ${CurrencyFormatter.format(amountPaidCents, currencyCode, false)}")
      if (gs1DigitalLink.isNotBlank()) {
        appendLine("GS1 Digital Link: $gs1DigitalLink")
      }
      appendLine("Verification Digest: $verificationDigest")
      signature?.let {
        appendLine("Signature (${it.algorithm}): ${it.keyFingerprint}")
      }
    }.trim()
  }
}

object RepairPassportGenerator {

  private const val MATRIX_SIZE = 11

  fun buildCode(order: RepairOrderEntity): String {
    val cleanNum = order.orderNumber.uppercase().replace(Regex("[^A-Z0-9]"), "").take(16).ifBlank { "ORDER" }
    val digest = computeDigestBytes(
      "${order.id}|${order.orderNumber}|${order.dateReceived}|${order.deviceManufacturer}|${order.deviceModel}",
    )
    val shortHex = digest.take(4).joinToString("") { "%02X".format(it) }
    return "FFP-$cleanNum-$shortHex"
  }

  fun canonicalSigningPayload(
    code: String,
    order: RepairOrderEntity,
    workshopName: String,
    gs1Link: String,
  ): String =
    "$code|${order.id}|${order.orderNumber}|${order.serialOrImei}|${order.status.name}|${order.totalAmountCents}|${order.warrantyDays}|$workshopName|$gs1Link"

  fun generate(
    order: RepairOrderEntity,
    customer: CustomerEntity?,
    settings: ShopSettingsEntity,
    partUsages: List<RepairPartUsageEntity>,
    nowMillis: Long = System.currentTimeMillis(),
  ): RepairPassport {
    val code = buildCode(order)
    val workshopName = settings.shopName.ifBlank { "FixFlow Workshop" }
    val pairing = PartsPairingCodec.decodeFromIntakeChecklistJson(order.intakeChecklistJson)
    val gs1Link = PartsPairingCodec.buildGs1DigitalLink(
      gtin14 = pairing.gtin14,
      serialNumber = order.serialOrImei.ifBlank { order.orderNumber },
    )
    val payload = canonicalSigningPayload(code, order, workshopName, gs1Link)
    val digestBytes = computeDigestBytes(payload)
    val verificationDigest = digestBytes.take(8).joinToString("") { "%02X".format(it) }
    val matrix = buildVerificationMatrix(digestBytes)
    val signature = runCatching { PassportSigner.sign(payload) }.getOrNull()

    val dayMs = 86_400_000L
    val deliveredAt = order.actualDeliveryDate
    val warrantyExpires = if (deliveredAt != null && order.warrantyDays > 0) {
      deliveredAt + order.warrantyDays * dayMs
    } else {
      null
    }
    val warrantyActive = warrantyExpires != null && warrantyExpires >= nowMillis

    val warrantySummaryEn = when {
      order.warrantyDays <= 0 -> "No warranty period included"
      warrantyExpires != null && warrantyActive ->
        "${order.warrantyDays}d Active warranty until ${DateFormats.formatShort(warrantyExpires)}"
      warrantyExpires != null ->
        "${order.warrantyDays}d Warranty expired on ${DateFormats.formatShort(warrantyExpires)}"
      else -> "${order.warrantyDays} days warranty starts upon delivery"
    }

    val warrantySummaryAr = when {
      order.warrantyDays <= 0 -> "بدون ضمان مسجل"
      warrantyExpires != null && warrantyActive ->
        "ضمان نشط لمدة ${order.warrantyDays} يوم حتى ${DateFormats.formatShort(warrantyExpires)}"
      warrantyExpires != null ->
        "انتهى الضمان (${order.warrantyDays} يوم) في ${DateFormats.formatShort(warrantyExpires)}"
      else -> "ضمان ${order.warrantyDays} يوم يبدأ عند التسليم"
    }

    val deviceSummary = listOf(order.deviceManufacturer, order.deviceModel)
      .map { it.trim() }
      .filter { it.isNotBlank() }
      .joinToString(" ")
      .ifBlank { order.deviceCategory.ifBlank { "Device" } }

    val sohDelta = when {
      pairing.batteryHealthBeforePercent != null && pairing.batteryHealthAfterPercent != null ->
        "${pairing.batteryHealthBeforePercent}% -> ${pairing.batteryHealthAfterPercent}%"
      pairing.batteryHealthAfterPercent != null -> "${pairing.batteryHealthAfterPercent}%"
      pairing.batteryHealthBeforePercent != null -> "${pairing.batteryHealthBeforePercent}%"
      else -> ""
    }

    return RepairPassport(
      orderId = order.id,
      orderNumber = order.orderNumber,
      passportCode = code,
      verificationDigest = verificationDigest,
      verificationMatrix = matrix,
      workshopName = workshopName,
      workshopPhone = settings.shopPhone,
      customerName = customer?.fullName ?: order.customerNameSnapshot,
      deviceSummary = deviceSummary,
      serialOrImei = order.serialOrImei,
      reportedProblem = order.reportedProblem,
      status = order.status,
      technicianName = order.technicianName,
      receivedAtMillis = order.dateReceived,
      deliveredAtMillis = deliveredAt,
      warrantyDays = order.warrantyDays,
      warrantyActive = warrantyActive,
      warrantyExpiresAtMillis = warrantyExpires,
      warrantySummaryEn = warrantySummaryEn,
      warrantySummaryAr = warrantySummaryAr,
      partsCount = partUsages.sumOf { it.quantity },
      totalAmountCents = order.totalAmountCents,
      amountPaidCents = order.amountPaidCents,
      remainingBalanceCents = order.remainingBalanceCents,
      currencyCode = settings.currencyCode,
      gs1DigitalLink = gs1Link,
      signature = signature,
      pairingWarningExpected = pairing.pairingWarningExpected,
      batteryHealthDelta = sohDelta,
    )
  }

  private fun computeDigestBytes(input: String): ByteArray =
    MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))

  /**
   * Builds a deterministic 11x11 scannable-style verification seal matrix
   * with 3 corner finder markers and SHA-256 bit payload in the interior.
   */
  fun buildVerificationMatrix(digestBytes: ByteArray): List<List<Boolean>> {
    val grid = Array(MATRIX_SIZE) { BooleanArray(MATRIX_SIZE) }

    fun drawFinder(top: Int, left: Int) {
      for (r in 0..2) {
        for (c in 0..2) {
          grid[top + r][left + c] = !(r == 1 && c == 1)
        }
      }
    }

    drawFinder(0, 0)
    drawFinder(0, MATRIX_SIZE - 3)
    drawFinder(MATRIX_SIZE - 3, 0)

    var bitIdx = 0
    for (r in 0 until MATRIX_SIZE) {
      for (c in 0 until MATRIX_SIZE) {
        val inTopLeft = r < 4 && c < 4
        val inTopRight = r < 4 && c >= MATRIX_SIZE - 4
        val inBottomLeft = r >= MATRIX_SIZE - 4 && c < 4
        if (!inTopLeft && !inTopRight && !inBottomLeft) {
          val byteVal = digestBytes[(bitIdx / 8) % digestBytes.size].toInt() and 0xFF
          val bit = (byteVal shr (bitIdx % 8)) and 1
          grid[r][c] = bit == 1
          bitIdx++
        }
      }
    }
    return grid.map { row -> row.toList() }
  }
}
