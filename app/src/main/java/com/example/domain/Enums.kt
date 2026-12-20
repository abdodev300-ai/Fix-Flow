package com.example.domain

import com.example.i18n.AppStrings

enum class RepairStatus {
  RECEIVED,
  DIAGNOSING,
  WAITING_FOR_PARTS,
  IN_PROGRESS,
  READY_FOR_PICKUP,
  DELIVERED,
  CANCELLED;

  fun label(strings: AppStrings): String = when (this) {
    RECEIVED -> strings.statusReceived
    DIAGNOSING -> strings.statusDiagnosing
    WAITING_FOR_PARTS -> strings.statusWaitingForParts
    IN_PROGRESS -> strings.statusInProgress
    READY_FOR_PICKUP -> strings.statusReadyForPickup
    DELIVERED -> strings.statusDelivered
    CANCELLED -> strings.statusCancelled
  }

  val isActiveWorkshopJob: Boolean
    get() = this == RECEIVED || this == DIAGNOSING || this == WAITING_FOR_PARTS || this == IN_PROGRESS

  val isTerminal: Boolean
    get() = this == DELIVERED || this == CANCELLED
}

enum class DeviceCategory(val enLabel: String, val arLabel: String) {
  PHONE("Smartphone", "هاتف ذكي"),
  LAPTOP("Laptop", "لابتوب"),
  TABLET("Tablet", "جهاز لوحي"),
  DESKTOP("Desktop PC", "كمبيوتر مكتبي"),
  CONSOLE("Gaming Console", "منصة ألعاب"),
  ELECTRONICS("Electronics", "إلكترونيات"),
  APPLIANCE("Small Appliance", "جهاز منزلي صغير"),
  OTHER("Other", "أخرى");

  fun label(isArabic: Boolean): String = if (isArabic) arLabel else enLabel
}

enum class DocumentType {
  QUOTATION,
  INVOICE;

  fun label(strings: AppStrings): String = when (this) {
    QUOTATION -> strings.quotationTitle
    INVOICE -> strings.invoiceTitle
  }
}

enum class PaymentStatus {
  UNPAID,
  PARTIALLY_PAID,
  PAID;

  fun label(strings: AppStrings): String = when (this) {
    UNPAID -> strings.paymentStatusUnpaid
    PARTIALLY_PAID -> strings.paymentStatusPartial
    PAID -> strings.paymentStatusPaid
  }
}

enum class PaymentMethod {
  CASH,
  BANK_TRANSFER,
  MOBILE_WALLET,
  CARD_TERMINAL_REF,
  OTHER;

  fun label(strings: AppStrings): String = when (this) {
    CASH -> strings.methodCash
    BANK_TRANSFER -> strings.methodBankTransfer
    MOBILE_WALLET -> strings.methodMobileWallet
    CARD_TERMINAL_REF -> strings.methodCardRef
    OTHER -> strings.methodOther
  }
}

enum class MovementType(val enLabel: String, val arLabel: String) {
  INITIAL_STOCK("Initial Stock", "رصيد افتتاحي"),
  RESTOCK("Restock", "إضافة مخزون"),
  USED_IN_REPAIR("Used in Repair", "صرف لصيانة"),
  RETURNED_FROM_REPAIR("Returned from Repair", "مرتجع من صيانة"),
  MANUAL_ADJUSTMENT("Manual Adjustment", "تعديل يدوي");

  fun label(isArabic: Boolean): String = if (isArabic) arLabel else enLabel
}

enum class SupportedCurrency(
  val code: String,
  val enSymbol: String,
  val arSymbol: String,
  val enName: String,
  val arName: String,
) {
  USD("USD", "$", "$", "US Dollar", "دولار أمريكي"),
  CHF("CHF", "CHF ", "CHF ", "Swiss Franc", "فرنك سويسري"),
  EUR("EUR", "€", "€", "Euro", "يورو"),
  GBP("GBP", "£", "£", "British Pound", "جنيه إسترليني"),
  CAD("CAD", "CA$", "CA$", "Canadian Dollar", "دولار كندي"),
  AUD("AUD", "A$", "A$", "Australian Dollar", "دولار أسترالي"),
  SAR("SAR", "SAR ", "ر.س ", "Saudi Riyal", "ريال سعودي"),
  AED("AED", "AED ", "د.إ ", "UAE Dirham", "درهم إماراتي"),
  JPY("JPY", "¥", "¥", "Japanese Yen", "ين ياباني"),
  EGP("EGP", "EGP ", "ج.م ", "Egyptian Pound", "جنيه مصري");

  companion object {
    fun fromCode(code: String): SupportedCurrency =
      entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: USD
  }
}

enum class TaxCompliancePreset(
  val shortTag: String,
  val ratePercent: Double,
  val defaultCurrencyCode: String,
) {
  ZERO("0%", 0.0, "USD"),
  CH_VAT("CH 8.1%", 8.1, "CHF"),
  US_TAX("US 8.25%", 8.25, "USD"),
  EU_VAT("EU 19%", 19.0, "EUR"),
  UK_VAT("UK 20%", 20.0, "GBP"),
  GCC_VAT("GCC 15%", 15.0, "SAR"),
}

enum class ReportDateRange {
  LAST_7_DAYS,
  LAST_30_DAYS,
  THIS_MONTH,
  ALL_TIME,
}

enum class IntakeCheckItem(val key: String, val enLabel: String, val arLabel: String) {
  POWER_ON("power_on", "Powers On", "يعمل بالكهرباء"),
  SCREEN_INTACT("screen_intact", "Screen Intact", "الشاشة سليمة"),
  TOUCH_RESPONSIVE("touch_ok", "Touch Responsive", "اللمس يعمل"),
  CHARGING_PORT("charging_ok", "Charging Port OK", "منفذ الشحن سليم"),
  AUDIO_MIC("audio_ok", "Speaker & Mic OK", "السماعة والمايك"),
  LIQUID_SIGNS("no_liquid", "No Liquid Indicator", "لا توجد آثار سوائل"),
  SIM_TRAY_SCREWS("sim_screws", "SIM Tray / Screws Complete", "درج الشريحة والمسامير");

  fun label(isArabic: Boolean): String = if (isArabic) arLabel else enLabel
}
