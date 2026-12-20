package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ai.OrderAiState
import com.example.data.repository.StockActionResult
import com.example.domain.CurrencyFormatter
import com.example.domain.DamagePin
import com.example.domain.DamagePinCodec
import com.example.domain.DocumentType
import com.example.domain.FinancialCalculator
import com.example.domain.IntakeCheckItem
import com.example.domain.LiabilityShieldCodec
import com.example.domain.LiabilityShieldRecord
import com.example.domain.PaymentMethod
import com.example.domain.RepairStatus
import com.example.i18n.KnowledgeHubI18n
import com.example.i18n.LocalAppStrings
import com.example.knowledge.KnowledgePricingFormatter
import com.example.knowledge.MultiDbGroundedMatch
import com.example.knowledge.WorkshopIntelligenceRepository
import com.example.passport.RepairPassport
import com.example.passport.RepairPassportDialog
import com.example.passport.RepairPassportGenerator
import com.example.pdf.PdfDocumentGenerator
import com.example.security.FixFlowPermission
import com.example.security.RbacPolicy
import com.example.ui.FixFlowUiState
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.DamagePinMapCard
import com.example.ui.components.DateFormats
import com.example.ui.components.DemoBadge
import com.example.ui.components.EnterpriseLedgerRow
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.components.StatusBadge
import com.example.ui.components.repairStatusToken
import com.example.ui.theme.fixFlowSemanticColors
import com.example.ui.theme.tabular
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OrderDetailScreen(
  orderId: String,
  state: FixFlowUiState,
  onBack: () -> Unit,
  onEditOrder: (String) -> Unit,
  onDeleteOrder: (String) -> Unit,
  onUpdateStatus: (orderId: String, status: RepairStatus, note: String) -> Unit,
  onAddPartToOrder: (
    orderId: String,
    partId: String,
    quantity: Int,
    allowNegativeOverride: Boolean,
    onResult: (StockActionResult) -> Unit,
  ) -> Unit,
  onRemovePartFromOrder: (String) -> Unit,
  onRecordPayment: (
    orderId: String,
    amountCents: Long,
    method: PaymentMethod,
    referenceNote: String,
    onDone: () -> Unit,
  ) -> Unit,
  onIssueRefund: (
    orderId: String,
    amountCents: Long,
    method: PaymentMethod,
    reason: String,
    onDone: () -> Unit,
  ) -> Unit = { _, _, _, _, _ -> },
  onOpenDocumentPreview: (orderId: String, docType: DocumentType) -> Unit,
  onShowMessage: (String) -> Unit,
  onOpenOraInsights: (category: String, brand: String, problem: String) -> Unit = { _, _, _ -> },
  orderAiState: OrderAiState = OrderAiState.Idle,
  isSignedIn: Boolean = false,
  isSavingPassportCloud: Boolean = false,
  onRunAiDiagnostics: (orderId: String) -> Unit = {},
  onClearAiDiagnostics: () -> Unit = {},
  onSavePassportToCloud: (RepairPassport) -> Unit = {},
  onPassportOpened: (orderId: String, passportCode: String) -> Unit = { _, _ -> },
  onUpdateLiabilityShield: (orderId: String, shield: LiabilityShieldRecord) -> Unit = { _, _ -> },
  onUpdateDamagePins: (orderId: String, pins: List<DamagePin>) -> Unit = { _, _ -> },
  intelligenceRepository: WorkshopIntelligenceRepository? = null,
) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  val context = LocalContext.current
  val isArabic = state.settings.languageCode == "ar"
  val currency = state.settings.currencyCode

  val order = remember(state.orders, orderId) { state.orders.firstOrNull { it.id == orderId } }
  val customer = remember(state.customers, order?.customerId) {
    order?.let { o -> state.customers.firstOrNull { it.id == o.customerId } }
  }
  val partUsages = remember(state.partUsages, orderId) { state.partUsages.filter { it.orderId == orderId } }
  val history = remember(state.statusHistory, orderId) { state.statusHistory.filter { it.orderId == orderId } }
  val payments = remember(state.payments, orderId) { state.payments.filter { it.orderId == orderId } }
  val refunds = remember(state.refunds, orderId) { state.refunds.filter { it.orderId == orderId } }
  val linkedInvoice = remember(state.invoices, orderId) { state.invoices.firstOrNull { it.orderId == orderId } }

  var showStatusDialog by remember { mutableStateOf(false) }
  var showAddPartDialog by remember { mutableStateOf(false) }
  var showPaymentDialog by remember { mutableStateOf(false) }
  var showRefundDialog by remember { mutableStateOf(false) }
  var showDeleteDialog by remember { mutableStateOf(false) }
  var showNotifyDialog by remember { mutableStateOf(false) }
  var showPassportDialog by remember { mutableStateOf(false) }
  var showHandoverShieldDialog by remember { mutableStateOf(false) }
  var pendingNegativeStockRequest by remember { mutableStateOf<Triple<String, Int, StockActionResult.InsufficientStock>?>(null) }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        title = {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = order?.orderNumber ?: strings.ordersTitle,
              style = MaterialTheme.typography.titleLarge.tabular(),
            )
            if (order?.isDemo == true) DemoBadge()
          }
        },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close)
          }
        },
        actions = {
          if (order != null) {
            IconButton(onClick = { onEditOrder(order.id) }, modifier = Modifier.testTag("edit_order_button")) {
              Icon(Icons.Default.Edit, contentDescription = strings.editOrder)
            }
            IconButton(
              onClick = {
                if (RbacPolicy.hasPermission(state.activeSession, FixFlowPermission.DELETE_REPAIR_ORDER)) {
                  showDeleteDialog = true
                } else {
                  onShowMessage(strings.rbacDeniedNotice)
                }
              },
              modifier = Modifier.testTag("delete_order_button"),
            ) {
              Icon(Icons.Default.Delete, contentDescription = strings.deleteOrder, tint = sem.danger.content)
            }
          }
        },
      )
    },
  ) { innerPadding ->
    if (order == null) {
      Column(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp)) {
        Text(strings.noSearchResults)
      }
      return@Scaffold
    }

    val photos = remember(order.photoUrisJson) {
      val list = mutableListOf<String>()
      runCatching {
        val arr = JSONArray(order.photoUrisJson)
        for (i in 0 until arr.length()) list.add(arr.getString(i))
      }
      list
    }
    val checklistMap = remember(order.intakeChecklistJson) {
      val map = mutableMapOf<String, Boolean>()
      runCatching {
        val obj = JSONObject(order.intakeChecklistJson)
        IntakeCheckItem.entries.forEach { map[it.key] = obj.optBoolean(it.key, false) }
      }
      map
    }
    val shield = remember(order.intakeChecklistJson) {
      LiabilityShieldCodec.decodeFromIntakeChecklistJson(order.intakeChecklistJson)
    }

    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .testTag("order_detail_screen"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = MaterialTheme.shapes.medium,
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              StatusBadge(order.status)
              Button(
                onClick = { showStatusDialog = true },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("update_status_button"),
              ) {
                Text(strings.changeStatus)
              }
            }

            Text("${order.deviceManufacturer} ${order.deviceModel}", style = MaterialTheme.typography.headlineSmall)

            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                Text(
                  text = "${customer?.fullName ?: order.customerNameSnapshot} • ${customer?.phoneNumber ?: order.customerPhoneSnapshot}",
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Medium,
                )
              }
            }

            if (order.serialOrImei.isNotBlank()) {
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
              ) {
                Text(
                  text = "IMEI / SN: ${order.serialOrImei}",
                  style = MaterialTheme.typography.labelMedium.tabular(),
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }

            Text(
              text = "${strings.reportedProblem.removeSuffix(" *")}: ${order.reportedProblem}",
              style = MaterialTheme.typography.bodyMedium,
            )
            if (order.diagnosticNotes.isNotBlank()) {
              Text(
                text = "${strings.diagnosticNotes}: ${order.diagnosticNotes}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (order.conditionAtIntake.isNotBlank()) {
              Text(
                text = "${strings.conditionAtIntake}: ${order.conditionAtIntake}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = "${strings.dateReceived}: ${DateFormats.formatShort(order.dateReceived)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (order.technicianName.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  Icon(Icons.Default.Engineering, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.secondary)
                  Text("${strings.technician}: ${order.technicianName}", style = MaterialTheme.typography.labelMedium)
                }
              }
            }
            order.expectedCompletionDate?.let {
              Text(
                text = "${strings.expectedCompletion}: ${DateFormats.formatShort(it)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            order.actualDeliveryDate?.let { deliveredAt ->
              Text("${strings.actualDelivery}: ${DateFormats.formatShort(deliveredAt)}", style = MaterialTheme.typography.labelMedium)
              if (order.warrantyDays > 0) {
                val expiresAt = deliveredAt + order.warrantyDays * 86_400_000L
                val isActive = expiresAt >= System.currentTimeMillis()
                Surface(
                  color = if (isActive) sem.success.container else MaterialTheme.colorScheme.surfaceVariant,
                  shape = RoundedCornerShape(8.dp),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      Icons.Default.VerifiedUser,
                      contentDescription = null,
                      tint = if (isActive) sem.success.content else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                      text = if (isArabic) {
                        "الضمان (${order.warrantyDays} يوم) ينتهي في ${DateFormats.formatShort(expiresAt)}"
                      } else {
                        "Warranty (${order.warrantyDays}d) valid until ${DateFormats.formatShort(expiresAt)}"
                      },
                      style = MaterialTheme.typography.labelMedium,
                      color = if (isActive) sem.success.content else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }
      }

      item {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = {
              runCatching {
                val file = PdfDocumentGenerator.generateIntakeReceiptPdf(
                  context = context,
                  settings = state.settings,
                  order = order,
                  customer = customer,
                  strings = strings,
                  isArabic = isArabic,
                )
                PdfDocumentGenerator.printPdfFile(context, file, "Intake_${order.orderNumber}")
              }.onFailure { onShowMessage(it.message ?: strings.errorGeneric) }
            },
            shape = RoundedCornerShape(10.dp),
          ) {
            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.printIntakeReceipt)
          }
          OutlinedButton(
            onClick = {
              runCatching {
                val file = PdfDocumentGenerator.generateIntakeReceiptPdf(
                  context = context,
                  settings = state.settings,
                  order = order,
                  customer = customer,
                  strings = strings,
                  isArabic = isArabic,
                )
                PdfDocumentGenerator.shareFile(context, file, "application/pdf", strings.shareIntakeReceipt)
              }.onFailure { onShowMessage(it.message ?: strings.errorGeneric) }
            },
            shape = RoundedCornerShape(10.dp),
          ) {
            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.shareIntakeReceipt)
          }
          OutlinedButton(onClick = { showNotifyDialog = true }, shape = RoundedCornerShape(10.dp)) {
            Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.notifyCustomerTemplate)
          }
          OutlinedButton(
            onClick = {
              onOpenOraInsights(
                order.deviceCategory,
                order.deviceManufacturer,
                order.reportedProblem,
              )
            },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("order_ora_insights_button"),
          ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (isArabic) "رؤى ORA والذكاء" else "ORA Insights & AI")
          }
          Button(
            onClick = { onRunAiDiagnostics(order.id) },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("order_ai_diagnostics_button"),
          ) {
            Icon(Icons.Default.Psychology, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.aiDiagnosticsButton)
          }
          OutlinedButton(
            onClick = {
              onPassportOpened(order.id, RepairPassportGenerator.buildCode(order))
              showPassportDialog = true
            },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("open_repair_passport_button"),
          ) {
            Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.digitalPassportButton)
          }
        }
      }

      val showAiCard = when (orderAiState) {
        is OrderAiState.Loading -> orderAiState.orderId == order.id
        is OrderAiState.Success -> orderAiState.orderId == order.id
        is OrderAiState.Error -> orderAiState.orderId == order.id
        OrderAiState.Idle -> false
      }
      if (showAiCard) {
        item {
          OrderAiDiagnosticsCard(
            aiState = orderAiState,
            isArabic = isArabic,
            onShareDraft = { draft ->
              runCatching {
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_TEXT, draft)
                }
                context.startActivity(Intent.createChooser(sendIntent, strings.aiCopyDraftButton))
              }.onFailure { onShowMessage(it.message ?: strings.errorGeneric) }
            },
            onRetry = { onRunAiDiagnostics(order.id) },
            onDismiss = onClearAiDiagnostics,
          )
        }
      }

      if (intelligenceRepository != null) {
        item {
          var kbMatch by remember(order.id, order.deviceManufacturer, order.deviceModel, order.reportedProblem) {
            mutableStateOf<MultiDbGroundedMatch?>(null)
          }
          androidx.compose.runtime.LaunchedEffect(order.id, order.deviceManufacturer, order.deviceModel, order.reportedProblem) {
            kbMatch = runCatching {
              intelligenceRepository.findGroundedContext(
                categoryHint = order.deviceCategory,
                brandHint = order.deviceManufacturer,
                modelHint = order.deviceModel,
                symptomHint = order.reportedProblem,
              )
            }.getOrNull()
          }
          val match = kbMatch
          if (match != null && (match.repairabilityMatches.isNotEmpty() || match.partMatches.isNotEmpty())) {
            val kStrings = remember(state.settings.languageCode) { KnowledgeHubI18n.forLanguage(state.settings.languageCode) }
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, sem.teal.accent.copy(alpha = 0.4f)),
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier.testTag("order_knowledge_benchmark_card"),
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                  text = kStrings.repairabilityMatchTitle,
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.secondary,
                )
                match.repairabilityMatches.firstOrNull()?.let { rec ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text("${rec.normalizedBrand} ${rec.model}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    Surface(color = sem.teal.container, shape = RoundedCornerShape(6.dp)) {
                      Text(
                        text = "${rec.scoreFormatted()} • ${rec.localizedDifficulty(isArabic)}",
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = sem.teal.content,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                      )
                    }
                  }
                }
                match.partMatches.take(2).forEach { part ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = part.name(isArabic),
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                      text = KnowledgePricingFormatter.formatUsdRange(part.totalMinUsd, part.totalMaxUsd, currency, match.fxRatesFromUsd),
                      style = MaterialTheme.typography.labelMedium.tabular(),
                      fontWeight = FontWeight.SemiBold,
                    )
                  }
                }
              }
            }
          }
        }
      }

      if (checklistMap.values.any { it } || photos.isNotEmpty()) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = MaterialTheme.shapes.medium,
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              if (checklistMap.values.any { it }) {
                Text(strings.intakeChecklist, style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                  IntakeCheckItem.entries.filter { checklistMap[it.key] == true }.forEach { item ->
                    Surface(color = sem.success.container, shape = RoundedCornerShape(8.dp)) {
                      Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = sem.success.content, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(item.label(isArabic), style = MaterialTheme.typography.labelSmall, color = sem.success.content)
                      }
                    }
                  }
                }
              }
              if (photos.isNotEmpty()) {
                Text(strings.devicePhotos, style = MaterialTheme.typography.titleSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  items(photos) { path ->
                    AsyncImage(
                      model = File(path),
                      contentDescription = strings.devicePhotos,
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.size(84.dp).clip(RoundedCornerShape(10.dp)),
                    )
                  }
                }
              }
            }
          }
        }
      }

      item {
        OrderLiabilityShieldCard(
          shield = shield,
          intakeChecklistMap = checklistMap,
          isArabic = isArabic,
          onOpenHandoverDialog = {
            if (RbacPolicy.hasPermission(state.activeSession, FixFlowPermission.EDIT_REPAIR_ORDER)) {
              showHandoverShieldDialog = true
            } else {
              onShowMessage(strings.rbacDeniedNotice)
            }
          },
          onShareTechnicalSummary = {
            val summaryText = LiabilityShieldCodec.buildTechnicalShareSummary(
              orderCode = order.orderNumber,
              deviceLabel = "${order.deviceManufacturer} ${order.deviceModel}",
              shield = shield,
              isArabic = isArabic,
            )
            runCatching {
              val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, summaryText)
              }
              context.startActivity(
                Intent.createChooser(
                  sendIntent,
                  if (isArabic) "ملخص درع المسؤولية" else "Liability Summary",
                ),
              )
            }.onFailure { onShowMessage(it.message ?: strings.errorGeneric) }
          },
        )
      }

      item {
        val damagePins = remember(order.intakeChecklistJson) {
          DamagePinCodec.decodeFromIntakeChecklistJson(order.intakeChecklistJson)
        }
        DamagePinMapCard(
          pins = damagePins,
          isArabic = isArabic,
          onPinsChanged = { updatedPins ->
            if (RbacPolicy.hasPermission(state.activeSession, FixFlowPermission.EDIT_REPAIR_ORDER)) {
              onUpdateDamagePins(order.id, updatedPins)
            } else {
              onShowMessage(strings.rbacDeniedNotice)
            }
          },
        )
      }

      item {
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = MaterialTheme.shapes.medium,
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(strings.partsUsed, style = MaterialTheme.typography.titleMedium)
              OutlinedButton(
                onClick = { showAddPartDialog = true },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.testTag("add_part_to_order_button"),
              ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(strings.addSparePart)
              }
            }
            if (partUsages.isEmpty()) {
              Text(
                text = if (isArabic) "لا توجد قطع غيار مضافة لهذا الطلب." else "No spare parts assigned yet.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            } else {
              partUsages.forEach { usage ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text("${usage.partNameSnapshot} (x${usage.quantity})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text(usage.skuSnapshot, style = MaterialTheme.typography.labelSmall.tabular(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  Text(
                    CurrencyFormatter.format(usage.unitSellingPriceCents * usage.quantity, currency, isArabic),
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    fontWeight = FontWeight.SemiBold,
                  )
                  IconButton(onClick = { onRemovePartFromOrder(usage.id) }) {
                    Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = sem.danger.content, modifier = Modifier.size(18.dp))
                  }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
              }
            }
          }
        }
      }

      item {
        val paymentStatus = FinancialCalculator.calculatePaymentStatus(order.totalAmountCents, order.amountPaidCents)
        Card(
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          shape = MaterialTheme.shapes.medium,
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(strings.quotationAndInvoice, style = MaterialTheme.typography.titleMedium)
              PaymentStatusBadge(paymentStatus)
            }

            EnterpriseLedgerRow(strings.laborCost, CurrencyFormatter.format(order.laborCostCents, currency, isArabic))
            EnterpriseLedgerRow(strings.partsCost, CurrencyFormatter.format(order.partsCostCents, currency, isArabic))
            if (order.discountCents > 0L) {
              EnterpriseLedgerRow(strings.discount, "-${CurrencyFormatter.format(order.discountCents, currency, isArabic)}")
            }
            if (order.taxAmountCents > 0L) {
              EnterpriseLedgerRow("${strings.tax} (${order.taxRatePercent}%)", CurrencyFormatter.format(order.taxAmountCents, currency, isArabic))
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            EnterpriseLedgerRow(strings.totalAmount, CurrencyFormatter.format(order.totalAmountCents, currency, isArabic), bold = true)
            EnterpriseLedgerRow(strings.amountPaid, CurrencyFormatter.format(order.amountPaidCents, currency, isArabic), valueColor = sem.success.content)
            EnterpriseLedgerRow(
              strings.remainingBalance,
              CurrencyFormatter.format(order.remainingBalanceCents, currency, isArabic),
              bold = true,
              valueColor = if (order.remainingBalanceCents > 0L) sem.danger.content else sem.success.content,
            )

            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Button(
                onClick = { showPaymentDialog = true },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).testTag("record_payment_button"),
              ) {
                Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.recordPayment)
              }
              OutlinedButton(
                onClick = {
                  val targetType = linkedInvoice?.documentType ?: DocumentType.INVOICE
                  onOpenDocumentPreview(order.id, targetType)
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).testTag("open_invoice_button"),
              ) {
                Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (linkedInvoice != null) linkedInvoice.invoiceNumber else strings.createInvoice)
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (order.amountPaidCents > 0L && RbacPolicy.hasPermission(state.activeSession, FixFlowPermission.ISSUE_REFUND)) {
                TextButton(
                  onClick = { showRefundDialog = true },
                  modifier = Modifier.testTag("issue_refund_button"),
                ) {
                  Text(strings.issueRefund, color = sem.danger.content)
                }
              } else {
                Spacer(Modifier.width(1.dp))
              }
              if (linkedInvoice == null) {
                TextButton(
                  onClick = { onOpenDocumentPreview(order.id, DocumentType.QUOTATION) },
                  modifier = Modifier.testTag("create_quotation_button"),
                ) {
                  Text(strings.createQuotation)
                }
              }
            }
          }
        }
      }

      if (payments.isNotEmpty() || refunds.isNotEmpty()) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = MaterialTheme.shapes.medium,
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              if (payments.isNotEmpty()) {
                Text(strings.paymentHistory, style = MaterialTheme.typography.titleMedium)
                payments.forEach { p ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(p.method.label(strings), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                      Text(
                        text = "${DateFormats.formatDateTime(p.paidAt)}${if (p.referenceNote.isNotBlank()) " • ${p.referenceNote}" else ""}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Text(
                      CurrencyFormatter.format(p.amountCents, currency, isArabic),
                      style = MaterialTheme.typography.titleSmall.tabular(),
                      color = sem.success.content,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
              }
              if (refunds.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(strings.refundHistory, style = MaterialTheme.typography.titleMedium, color = sem.danger.content)
                refunds.forEach { r ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text("${r.method.label(strings)} • ${r.reason}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                      Text(
                        text = DateFormats.formatDateTime(r.refundedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Text(
                      "-${CurrencyFormatter.format(r.amountCents, currency, isArabic)}",
                      style = MaterialTheme.typography.titleSmall.tabular(),
                      color = sem.danger.content,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                  HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
              }
            }
          }
        }
      }

      if (history.isNotEmpty()) {
        item {
          Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = MaterialTheme.shapes.medium,
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text(strings.statusHistory, style = MaterialTheme.typography.titleMedium)
              history.forEachIndexed { idx, entry ->
                val token = repairStatusToken(entry.toStatus)
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.Top,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                      modifier = Modifier
                        .padding(top = 6.dp)
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(token.accent),
                    )
                    if (idx < history.lastIndex) {
                      Box(
                        modifier = Modifier
                          .width(2.dp)
                          .height(26.dp)
                          .background(MaterialTheme.colorScheme.outlineVariant),
                      )
                    }
                  }
                  Column(modifier = Modifier.weight(1f)) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      StatusBadge(entry.toStatus)
                      Text(
                        DateFormats.formatDateTime(entry.changedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    if (entry.note.isNotBlank()) {
                      Spacer(Modifier.height(4.dp))
                      Text(entry.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showStatusDialog && order != null) {
    var selectedStatus by remember(order.status) { mutableStateOf(order.status) }
    var note by remember { mutableStateOf("") }
    AlertDialog(
      onDismissRequest = { showStatusDialog = false },
      title = { Text(strings.changeStatus) },
      text = {
        Column(
          modifier = Modifier.verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            RepairStatus.entries.forEach { st ->
              FilterChip(
                selected = selectedStatus == st,
                onClick = { selectedStatus = st },
                label = { Text(st.label(strings)) },
              )
            }
          }
          OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text(strings.statusChangeNote) },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdateStatus(order.id, selectedStatus, note)
            showStatusDialog = false
          },
          modifier = Modifier.testTag("confirm_status_button"),
        ) {
          Text(strings.save)
        }
      },
      dismissButton = {
        TextButton(onClick = { showStatusDialog = false }) { Text(strings.cancel) }
      },
    )
  }

  if (showAddPartDialog && order != null) {
    AddPartToOrderDialog(
      parts = state.inventoryItems,
      currencyCode = currency,
      isArabic = isArabic,
      onDismiss = { showAddPartDialog = false },
      onAdd = { partId, qty ->
        onAddPartToOrder(order.id, partId, qty, false) { res ->
          when (res) {
            is StockActionResult.Success -> showAddPartDialog = false
            is StockActionResult.InsufficientStock -> {
              showAddPartDialog = false
              pendingNegativeStockRequest = Triple(partId, qty, res)
            }
            is StockActionResult.Error -> {
              showAddPartDialog = false
              onShowMessage(res.message)
            }
          }
        }
      },
    )
  }

  pendingNegativeStockRequest?.let { (partId, qty, info) ->
    AlertDialog(
      onDismissRequest = { pendingNegativeStockRequest = null },
      title = { Text(strings.insufficientStockTitle) },
      text = {
        val detail = if (isArabic) {
          "(المتوفر: ${info.available}، المطلوب: $qty)"
        } else {
          "(${info.available} available, $qty requested)"
        }
        Text("${strings.insufficientStockBody}\n$detail")
      },
      confirmButton = {
        Button(
          onClick = {
            onAddPartToOrder(orderId, partId, qty, true) {
              pendingNegativeStockRequest = null
            }
          },
        ) {
          Text(strings.authorizeNegativeStock)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingNegativeStockRequest = null }) { Text(strings.cancel) }
      },
    )
  }

  if (showPaymentDialog && order != null) {
    RecordPaymentDialog(
      remainingCents = order.remainingBalanceCents,
      onDismiss = { showPaymentDialog = false },
      onConfirm = { amountCents, method, ref ->
        onRecordPayment(order.id, amountCents, method, ref) {
          showPaymentDialog = false
        }
      },
    )
  }

  if (showRefundDialog && order != null) {
    IssueRefundDialog(
      maxRefundCents = order.amountPaidCents,
      onDismiss = { showRefundDialog = false },
      onConfirm = { amountCents, method, reason ->
        onIssueRefund(order.id, amountCents, method, reason) {
          showRefundDialog = false
        }
      },
    )
  }

  if (showNotifyDialog && order != null) {
    val messageText = if (isArabic) {
      "مرحباً ${customer?.fullName ?: order.customerNameSnapshot}، تحديث حول طلب الصيانة ${order.orderNumber} (${order.deviceManufacturer} ${order.deviceModel}): الحالة الحالية هي '${order.status.label(strings)}'. المتبقي: ${CurrencyFormatter.format(order.remainingBalanceCents, currency, true)}. شكراً لاختياركم ${state.settings.shopName}."
    } else {
      "Hello ${customer?.fullName ?: order.customerNameSnapshot}, update on repair order ${order.orderNumber} (${order.deviceManufacturer} ${order.deviceModel}): current status is '${order.status.label(strings)}'. Remaining balance: ${CurrencyFormatter.format(order.remainingBalanceCents, currency, false)}. - ${state.settings.shopName}"
    }
    AlertDialog(
      onDismissRequest = { showNotifyDialog = false },
      title = { Text(strings.notifyCustomerTemplate) },
      text = { Text(messageText, style = MaterialTheme.typography.bodyMedium) },
      confirmButton = {
        Button(
          onClick = {
            runCatching {
              val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, messageText)
              }
              context.startActivity(Intent.createChooser(sendIntent, strings.notifyCustomerTemplate))
            }.onFailure { onShowMessage(it.message ?: strings.errorGeneric) }
            showNotifyDialog = false
          },
        ) {
          Text(strings.sharePdf.substringBefore(" "))
        }
      },
      dismissButton = {
        TextButton(onClick = { showNotifyDialog = false }) { Text(strings.close) }
      },
    )
  }

  if (showDeleteDialog && order != null) {
    ConfirmDestructiveDialog(
      title = strings.deleteOrder,
      message = strings.deleteOrderConfirm,
      confirmLabel = strings.delete,
      onConfirm = {
        showDeleteDialog = false
        onDeleteOrder(order.id)
        onBack()
      },
      onDismiss = { showDeleteDialog = false },
    )
  }

  if (showPassportDialog && order != null) {
    val passportShield = remember(order.intakeChecklistJson) {
      LiabilityShieldCodec.decodeFromIntakeChecklistJson(order.intakeChecklistJson)
    }
    val passport = remember(order, customer, state.settings, partUsages) {
      RepairPassportGenerator.generate(
        order = order,
        customer = customer,
        settings = state.settings,
        partUsages = partUsages,
      )
    }
    RepairPassportDialog(
      passport = passport,
      settings = state.settings,
      isArabic = isArabic,
      isSignedIn = isSignedIn,
      isSavingCloud = isSavingPassportCloud,
      onSaveToCloud = onSavePassportToCloud,
      onShowMessage = onShowMessage,
      onDismiss = { showPassportDialog = false },
      shield = passportShield.takeIf { it.hasConfiguredData() },
    )
  }

  if (showHandoverShieldDialog && order != null) {
    val activeShield = remember(order.intakeChecklistJson) {
      LiabilityShieldCodec.decodeFromIntakeChecklistJson(order.intakeChecklistJson)
    }
    val activeChecklist = remember(order.intakeChecklistJson) {
      LiabilityShieldCodec.extractChecklistBooleans(order.intakeChecklistJson)
    }
    HandoverShieldDialog(
      initialShield = activeShield,
      intakeChecklistMap = activeChecklist,
      isArabic = isArabic,
      onDismiss = { showHandoverShieldDialog = false },
      onSave = { updated ->
        onUpdateLiabilityShield(order.id, updated)
        showHandoverShieldDialog = false
      },
    )
  }
}
