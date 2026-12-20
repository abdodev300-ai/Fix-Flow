package com.example.assistant

import com.example.data.repository.FixFlowRepository
import com.example.data.repository.StockActionResult
import com.example.domain.CurrencyFormatter
import com.example.domain.DeviceCategory
import com.example.knowledge.HardwareFaultCodesCatalog
import com.example.ui.FixFlowUiState

data class AtlasExecutionOutcome(
  val replyText: String,
  val searchHits: List<AtlasSearchHit>,
  val executedLabels: List<String>,
  val bannerMessage: String? = null,
)

/**
 * UseCase handling verified workshop & enterprise mutations planned by FixFlow Axiom
 * without coupling persistence details into UI state holders.
 */
class AtlasActionExecutor(
  private val repository: FixFlowRepository,
  private val faultCodesCatalog: HardwareFaultCodesCatalog,
) {

  suspend operator fun invoke(
    plan: AtlasCommandPlan,
    snapshot: FixFlowUiState,
    isArabic: Boolean,
    onExecuteNavigation: (AtlasAction) -> Unit,
  ): AtlasExecutionOutcome {
    val executed = mutableListOf<String>()
    var finalReply = plan.replyText
    var finalHits = plan.searchHits
    var banner: String? = null

    when (val action = plan.action) {
      is AtlasAction.AddCustomer -> {
        repository.saveCustomer(
          existingId = null,
          fullName = action.fullName,
          phoneNumber = action.phone,
          email = action.email,
          address = action.address,
          notes = action.notes,
        ).onSuccess { saved ->
          val label = if (isArabic) {
            "تمت إضافة العميل: ${saved.fullName}"
          } else {
            "Customer added: ${saved.fullName}"
          }
          executed += label
          banner = label
          finalReply = if (isArabic) {
            "تم حفظ العميل \"${saved.fullName}\" بنجاح في قاعدة البيانات."
          } else {
            "Saved customer \"${saved.fullName}\" to your workshop records."
          }
          finalHits = listOf(
            AtlasSearchHit(
              type = AtlasSearchHitType.CUSTOMER,
              title = saved.fullName,
              subtitle = saved.phoneNumber.ifBlank { if (isArabic) "عميل جديد" else "New customer" },
              badge = if (isArabic) "فتح" else "Open",
              action = AtlasAction.OpenCustomer(saved.id, saved.fullName),
            ),
          )
        }.onFailure { err ->
          finalReply = err.message ?: if (isArabic) "تعذر إضافة العميل." else "Could not add customer."
        }
      }

      is AtlasAction.AddExpense -> {
        repository.addExpense(
          title = action.title,
          category = action.category,
          amountCents = action.amountCents,
          note = action.note,
        ).onSuccess { saved ->
          val amt = CurrencyFormatter.format(saved.amountCents, snapshot.settings.currencyCode, isArabic)
          val label = if (isArabic) {
            "تم تسجيل المصروف: ${saved.title} ($amt)"
          } else {
            "Expense logged: ${saved.title} ($amt)"
          }
          executed += label
          banner = label
          finalReply = label
        }.onFailure { err ->
          finalReply = err.message ?: if (isArabic) "تعذر تسجيل المصروف." else "Could not record expense."
        }
      }

      is AtlasAction.UpdateOrderStatus -> {
        val order = snapshot.orders.firstOrNull {
          it.orderNumber.equals(action.orderRef, ignoreCase = true) ||
            it.id == action.orderRef
        }
        if (order == null) {
          finalReply = if (isArabic) "لم أجد طلباً برقم ${action.orderRef}." else "Order ${action.orderRef} was not found."
        } else {
          runCatching {
            repository.updateOrderStatus(order.id, action.targetStatus, action.note)
          }.onSuccess {
            val label = if (isArabic) {
              "تم تحديث ${order.orderNumber} إلى ${action.targetStatus.atlasLabel(true)}"
            } else {
              "Updated ${order.orderNumber} to ${action.targetStatus.atlasLabel(false)}"
            }
            executed += label
            banner = label
            finalReply = label
            finalHits = listOf(
              AtlasSearchHit(
                type = AtlasSearchHitType.ORDER,
                title = "${order.orderNumber} — ${order.deviceManufacturer} ${order.deviceModel}".trim(),
                subtitle = order.customerNameSnapshot,
                badge = action.targetStatus.atlasLabel(isArabic),
                action = AtlasAction.OpenOrder(order.id, order.orderNumber),
              ),
            )
          }.onFailure { err ->
            finalReply = err.message ?: if (isArabic) "تعذر تحديث حالة الطلب." else "Could not update order status."
          }
        }
      }

      is AtlasAction.AdjustStock -> {
        val refLower = action.partRef.lowercase()
        val part = snapshot.inventoryItems.firstOrNull {
          it.sku.equals(action.partRef, ignoreCase = true) ||
            it.partName.lowercase().contains(refLower) ||
            it.sku.lowercase().contains(refLower)
        }
        if (part == null) {
          finalReply = if (isArabic) "لم أجد قطعة غيار مطابقة لـ \"${action.partRef}\"." else "No part matched \"${action.partRef}\"."
        } else {
          when (val res = repository.adjustInventoryStock(part.id, action.delta, action.note, false)) {
            is StockActionResult.Success -> {
              val sign = if (action.delta > 0) "+${action.delta}" else "${action.delta}"
              val label = if (isArabic) {
                "تم تعديل مخزون ${part.partName} بمقدار $sign"
              } else {
                "Adjusted ${part.partName} stock by $sign"
              }
              executed += label
              banner = label
              finalReply = label
            }
            is StockActionResult.InsufficientStock -> {
              finalReply = if (isArabic) {
                "الكمية المتاحة من ${part.partName} غير كافية (${res.available})."
              } else {
                "Insufficient stock for ${part.partName} (${res.available} available)."
              }
            }
            is StockActionResult.Error -> {
              finalReply = res.message
            }
          }
        }
      }

      is AtlasAction.CreateQuickOrder -> {
        val existingCustomer = snapshot.customers.firstOrNull {
          it.fullName.equals(action.customerName, ignoreCase = true) ||
            (action.customerPhone.isNotBlank() && it.phoneNumber == action.customerPhone)
        }
        val customerRes = if (existingCustomer != null) {
          Result.success(existingCustomer)
        } else {
          repository.saveCustomer(null, action.customerName, action.customerPhone, "", "", "")
        }
        customerRes.onSuccess { customer ->
          repository.createRepairOrder(
            customerId = customer.id,
            deviceCategory = DeviceCategory.PHONE.name,
            deviceManufacturer = "",
            deviceModel = action.deviceModel,
            serialOrImei = "",
            reportedProblem = action.problem,
            diagnosticNotes = "",
            conditionAtIntake = "",
            intakeChecklistJson = "{}",
            photoUrisJson = "[]",
            technicianName = "",
            warrantyDays = snapshot.settings.defaultWarrantyDays,
            estimatedCostCents = 0L,
            laborCostCents = 0L,
            discountCents = 0L,
            taxRatePercent = snapshot.settings.defaultTaxRatePercent,
            expectedCompletionDate = null,
          ).onSuccess { order ->
            val label = if (isArabic) "تم إنشاء الطلب ${order.orderNumber}" else "Created order ${order.orderNumber}"
            executed += label
            banner = label
            finalReply = if (isArabic) {
              "تم فتح طلب صيانة جديد رقم ${order.orderNumber} للعميل ${customer.fullName}."
            } else {
              "Created repair order ${order.orderNumber} for ${customer.fullName}."
            }
            finalHits = listOf(
              AtlasSearchHit(
                type = AtlasSearchHitType.ORDER,
                title = "${order.orderNumber} — ${order.deviceModel}",
                subtitle = "${customer.fullName} • ${order.reportedProblem}",
                badge = order.status.atlasLabel(isArabic),
                action = AtlasAction.OpenOrder(order.id, order.orderNumber),
              ),
            )
          }.onFailure { err ->
            finalReply = err.message ?: if (isArabic) "تعذر إنشاء الطلب." else "Could not create order."
          }
        }.onFailure { err ->
          finalReply = err.message ?: if (isArabic) "تعذر تسجيل العميل." else "Could not save customer."
        }
      }

      is AtlasAction.Navigate -> {
        executed += if (isArabic) "انتقال إلى ${action.labelAr}" else "Opened ${action.labelEn}"
        onExecuteNavigation(action)
      }

      is AtlasAction.SearchApp -> {
        if (finalHits.isEmpty()) {
          val codes = runCatching { faultCodesCatalog.ensureLoaded() }.getOrDefault(emptyList())
          finalHits = AtlasCommandEngine.searchAll(snapshot, action.query, isArabic, faultCodes = codes)
        }
      }

      is AtlasAction.OpenOrder, is AtlasAction.OpenCustomer -> {
        onExecuteNavigation(action)
      }

      AtlasAction.WorkshopSummary, null -> Unit
    }

    return AtlasExecutionOutcome(
      replyText = finalReply,
      searchHits = finalHits,
      executedLabels = executed,
      bannerMessage = banner,
    )
  }
}
