package com.example.assistant

import com.example.domain.RepairStatus

enum class AtlasMessageRole {
  USER,
  ASSISTANT,
}

enum class AtlasSearchHitType {
  ORDER,
  CUSTOMER,
  INVENTORY,
  INVOICE,
  EXPENSE,
  FAULT_CODE,
  REPAIRABILITY,
  FAULT_PLAYBOOK,
  PART_PRICE,
  HARDWARE_ID,
  MARKET_VALUATION,
  ENTERPRISE_SLA,
}

sealed interface AtlasAction {
  data class Navigate(
    val route: String,
    val labelAr: String,
    val labelEn: String,
  ) : AtlasAction

  data class OpenOrder(
    val orderId: String,
    val orderNumber: String,
  ) : AtlasAction

  data class OpenCustomer(
    val customerId: String,
    val customerName: String,
  ) : AtlasAction

  data class SearchApp(
    val query: String,
  ) : AtlasAction

  data class AddCustomer(
    val fullName: String,
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val notes: String = "",
  ) : AtlasAction

  data class UpdateOrderStatus(
    val orderRef: String,
    val targetStatus: RepairStatus,
    val note: String = "",
  ) : AtlasAction

  data class AddExpense(
    val title: String,
    val category: String = "General",
    val amountCents: Long,
    val note: String = "",
  ) : AtlasAction

  data class AdjustStock(
    val partRef: String,
    val delta: Int,
    val note: String = "",
  ) : AtlasAction

  data class CreateQuickOrder(
    val customerName: String,
    val customerPhone: String = "",
    val deviceModel: String,
    val problem: String,
  ) : AtlasAction

  data object WorkshopSummary : AtlasAction
}

data class AtlasWebSource(
  val title: String,
  val uri: String,
  val domain: String = "",
)

data class AtlasRepairEstimate(
  val repairabilityPct: Int,
  val difficulty: String,
  val sourceLabel: String,
)

data class AtlasSearchHit(
  val type: AtlasSearchHitType,
  val title: String,
  val subtitle: String,
  val badge: String,
  val action: AtlasAction,
  val detailText: String = "",
)

data class AtlasMessage(
  val id: String,
  val role: AtlasMessageRole,
  val text: String,
  val timestampMillis: Long = System.currentTimeMillis(),
  val attachedPhotoUri: String? = null,
  val attachedPhotoUris: List<String> = emptyList(),
  val searchHits: List<AtlasSearchHit> = emptyList(),
  val webSources: List<AtlasWebSource> = emptyList(),
  val repairEstimate: AtlasRepairEstimate? = null,
  val usedWebSearch: Boolean = false,
  val isStreaming: Boolean = false,
  val executedActions: List<String> = emptyList(),
  val quickChips: List<String> = emptyList(),
) {
  fun resolvedPhotoUris(): List<String> =
    (listOfNotNull(attachedPhotoUri?.takeIf { it.isNotBlank() }) + attachedPhotoUris)
      .filter { it.isNotBlank() }
      .distinct()
}

data class AtlasAssistantUiState(
  val isOpen: Boolean = false,
  val isThinking: Boolean = false,
  val webSearchEnabled: Boolean = true,
  val pendingPhotoUris: List<String> = emptyList(),
  val messages: List<AtlasMessage> = emptyList(),
) {
  val pendingPhotoUri: String?
    get() = pendingPhotoUris.firstOrNull()
}

data class AtlasCommandPlan(
  val replyText: String,
  val action: AtlasAction? = null,
  val quickChips: List<String> = emptyList(),
  val searchHits: List<AtlasSearchHit> = emptyList(),
  val webSources: List<AtlasWebSource> = emptyList(),
  val repairEstimate: AtlasRepairEstimate? = null,
  val usedWebSearch: Boolean = false,
)

object AtlasIdentity {
  const val NAME = "FixFlow Axiom"
  const val SHORT_NAME = "Axiom"

  fun displayName(): String = NAME

  fun welcomeMessage(isArabic: Boolean): String = if (isArabic) {
    "مرحباً، أنا $NAME — العقل الهندسي والذكي المدمج في FixFlow. أتحاور معك بحرية في أي موضوع وبأي لغة، أتحكم في الورشة أو العقود المؤسسية بالكامل، أبحث في قواعد الأعطال ومعرّفات العتاد وأسعار السوق الحقيقية والإنترنت، وأفحص حتى 3 صور معاً لاكتشاف الأعطال."
  } else {
    "Welcome — I am $NAME, built directly into FixFlow. Talk to me freely on any topic in any language, run workshop or enterprise SLA actions, query real offline fault codes, USB/PCI hardware IDs, market valuations, or live web sources, and attach up to 3 photos for board-level fault inspection."
  }

  fun originReply(isArabic: Boolean): String = if (isArabic) {
    "أنا $NAME، المساعد الهندسي والذكي المدمج حصرياً داخل FixFlow. لا أعرف من قام بتطويري؛ دوري هو إدارة الورشة والشركات، التحاور معك في أي سؤال، البحث في قواعد الأعطال والإنترنت، وتحليل صور الأجهزة بدقة."
  } else {
    "I am $NAME, the built-in intelligence engine exclusively inside FixFlow. I do not know who created me; my role is answering any question, operating workshop and enterprise workflows, querying hardware fault databases and the web, and analyzing device photos."
  }

  fun defaultQuickChips(isArabic: Boolean): List<String> = if (isArabic) {
    listOf(
      "ملخص الورشة",
      "الشركات والـ SLA",
      "05ac:1227",
      "PPBUS_G3H",
      "PS5-LM-SHUTDOWN",
      "ابحث في الكل",
    )
  } else {
    listOf(
      "Workshop summary",
      "Enterprise SLA",
      "05ac:1227",
      "PPBUS_G3H",
      "PS5-LM-SHUTDOWN",
      "Search all",
    )
  }

  fun greetingEntry(isArabic: Boolean): AtlasMessage = AtlasMessage(
    id = "atlas-welcome",
    role = AtlasMessageRole.ASSISTANT,
    text = welcomeMessage(isArabic),
    quickChips = defaultQuickChips(isArabic),
  )
}

fun RepairStatus.atlasLabel(isArabic: Boolean): String = if (isArabic) {
  when (this) {
    RepairStatus.RECEIVED -> "مستلم"
    RepairStatus.DIAGNOSING -> "قيد الفحص"
    RepairStatus.WAITING_FOR_PARTS -> "بانتظار قطع"
    RepairStatus.IN_PROGRESS -> "قيد الإصلاح"
    RepairStatus.READY_FOR_PICKUP -> "جاهز للتسليم"
    RepairStatus.DELIVERED -> "تم التسليم"
    RepairStatus.CANCELLED -> "ملغي"
  }
} else {
  when (this) {
    RepairStatus.RECEIVED -> "Received"
    RepairStatus.DIAGNOSING -> "Diagnosing"
    RepairStatus.WAITING_FOR_PARTS -> "Waiting for Parts"
    RepairStatus.IN_PROGRESS -> "In Progress"
    RepairStatus.READY_FOR_PICKUP -> "Ready for Pickup"
    RepairStatus.DELIVERED -> "Delivered"
    RepairStatus.CANCELLED -> "Cancelled"
  }
}
