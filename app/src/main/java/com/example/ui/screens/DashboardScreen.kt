package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Today
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.cloud.GoogleAccountSheetDialog
import com.example.cloud.GoogleAuthUiState
import com.example.cloud.GoogleBrandMark
import com.example.domain.CurrencyFormatter
import com.example.domain.RepairStatus
import com.example.domain.ReportCalculator
import com.example.domain.ReportDateRange
import com.example.i18n.KnowledgeHubI18n
import com.example.i18n.LocalAppStrings
import com.example.i18n.SupportedLanguage
import com.example.knowledge.KnowledgeBaseStats
import com.example.ui.FixFlowUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EnterpriseAlertStrip
import com.example.ui.components.FixFlowLogo
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.components.SectionHeader
import com.example.ui.theme.Emerald400
import com.example.ui.theme.Navy900
import com.example.ui.theme.Navy950
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Teal300
import com.example.ui.theme.Teal400
import com.example.ui.theme.fixFlowSemanticColors
import com.example.ui.theme.tabular
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
  state: FixFlowUiState,
  isWideLayout: Boolean,
  onNewOrder: () -> Unit,
  onOpenOrder: (String) -> Unit,
  onOpenCustomer: (String) -> Unit,
  onNavigateOrders: (RepairStatus?, OrderQuickFilter) -> Unit,
  onNavigateCustomers: () -> Unit,
  onNavigateInventory: (Boolean) -> Unit,
  onNavigateReports: () -> Unit,
  onLoadDemo: () -> Unit,
  onClearDemo: () -> Unit,
  onOpenOraKnowledge: () -> Unit = {},
  knowledgeStats: KnowledgeBaseStats = KnowledgeBaseStats(),
  onOpenAiVisionBench: (Int) -> Unit = {},
  isSignedIn: Boolean = false,
  signedInDisplayName: String = "",
  signedInEmail: String = "",
  googleAuthUiState: GoogleAuthUiState = GoogleAuthUiState.Idle,
  onSignInGoogle: () -> Unit = {},
  onSwitchGoogleAccount: () -> Unit = {},
  onSignOutGoogle: () -> Unit = {},
  onSyncCloudNow: () -> Unit = {},
  onToggleLanguage: (String) -> Unit = {},
  onOpenAtlasAssistant: () -> Unit = {},
  onOpenEnterpriseOps: () -> Unit = {},
) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  val activeLang = SupportedLanguage.fromCode(state.settings.languageCode)
  val kStrings = remember(activeLang.code) { KnowledgeHubI18n.forLanguage(activeLang.code) }
  val isArabic = activeLang == SupportedLanguage.AR
  val currency = state.settings.currencyCode
  var showGlobalSearch by remember { mutableStateOf(false) }
  var showAccountDialog by remember { mutableStateOf(false) }
  var showLanguagePicker by remember { mutableStateOf(false) }

  val monthRangeStart = remember { ReportCalculator.rangeStartMillis(ReportDateRange.THIS_MONTH) }
  val monthlyFinancials = remember(
    state.orders,
    state.partUsages,
    state.payments,
    state.expenses,
    state.inventoryItems,
    monthRangeStart,
  ) {
    ReportCalculator.calculateSummary(
      orders = state.orders,
      partUsages = state.partUsages,
      payments = state.payments,
      expenses = state.expenses,
      inventoryItems = state.inventoryItems,
      rangeStartMillis = monthRangeStart,
    )
  }
  val monthlyBuckets = remember(state.orders, state.payments) {
    ReportCalculator.calculateMonthlyBuckets(state.orders, state.payments, monthCount = 6)
  }
  val slaMetrics = remember(state.orders, monthlyFinancials) {
    ReportCalculator.calculateOperationsMetrics(state.orders, monthlyFinancials)
  }
  val activeAlertCount = state.metrics.overdueCount + state.metrics.lowStockCount
  val operatorInitials = remember(state.activeSession.actorDisplayName) {
    state.activeSession.actorDisplayName
      .trim()
      .split(" ")
      .filter { it.isNotBlank() }
      .take(2)
      .joinToString("") { it.first().uppercaseChar().toString() }
      .ifBlank { "FF" }
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag("dashboard_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item {
      Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = Navy900),
        border = BorderStroke(1.2.dp, Teal400.copy(alpha = 0.36f)),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .background(
              Brush.linearGradient(
                listOf(sem.heroGradientTop, sem.heroGradientBottom),
              ),
            )
            .padding(18.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              if (state.settings.logoUri.isNotBlank() && File(state.settings.logoUri).exists()) {
                AsyncImage(
                  model = File(state.settings.logoUri),
                  contentDescription = strings.shopLogo,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp)),
                )
              } else {
                FixFlowLogo(size = 44.dp, backgroundColor = Navy950)
              }
              Spacer(Modifier.width(12.dp))
              Column {
                Text(
                  text = state.settings.shopName.ifBlank { strings.appName },
                  style = MaterialTheme.typography.titleLarge,
                  color = PureWhite,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${strings.dashboardSubtitle} • ${state.activeSession.actorDisplayName}",
                  style = MaterialTheme.typography.bodySmall,
                  color = PureWhite.copy(alpha = 0.76f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              if (activeAlertCount > 0) {
                Surface(
                  onClick = {
                    if (state.metrics.overdueCount > 0) onNavigateOrders(null, OrderQuickFilter.OVERDUE)
                    else onNavigateInventory(true)
                  },
                  color = sem.warning.accent.copy(alpha = 0.16f),
                  border = BorderStroke(1.dp, sem.warning.accent.copy(alpha = 0.45f)),
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.heightIn(min = 48.dp),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Icon(Icons.Default.Notifications, contentDescription = strings.overdueAlerts, tint = sem.warning.accent, modifier = Modifier.size(18.dp))
                    Text(
                      text = "$activeAlertCount",
                      style = MaterialTheme.typography.labelLarge.tabular(),
                      color = PureWhite,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }
              }

              Surface(
                color = Teal400.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, Teal400.copy(alpha = 0.5f)),
                shape = CircleShape,
                modifier = Modifier.size(40.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Text(
                    text = operatorInitials,
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = Teal400,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }

              Button(
                onClick = onNewOrder,
                colors = ButtonDefaults.buttonColors(
                  containerColor = Teal400,
                  contentColor = Navy950,
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("dashboard_new_order_button"),
              ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.newRepairOrder, fontWeight = FontWeight.Bold)
              }
            }
          }

          Surface(
            onClick = { showGlobalSearch = true },
            shape = RoundedCornerShape(12.dp),
            color = PureWhite.copy(alpha = 0.1f),
            border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.14f)),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("global_search_trigger"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                Icons.Default.Search,
                contentDescription = strings.globalSearchHint,
                tint = Teal400,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(10.dp))
              Text(
                text = strings.globalSearchHint,
                style = MaterialTheme.typography.bodyMedium,
                color = PureWhite.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Surface(
              onClick = { showAccountDialog = true },
              shape = RoundedCornerShape(999.dp),
              color = if (isSignedIn) Emerald400.copy(alpha = 0.16f) else PureWhite.copy(alpha = 0.12f),
              border = BorderStroke(
                width = 1.dp,
                color = if (isSignedIn) Emerald400.copy(alpha = 0.45f) else Teal400.copy(alpha = 0.35f),
              ),
              modifier = Modifier.heightIn(min = 48.dp).testTag("dashboard_google_account_chip"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
              ) {
                if (isSignedIn) {
                  Box(
                    modifier = Modifier
                      .size(8.dp)
                      .clip(CircleShape)
                      .background(Emerald400),
                  )
                } else {
                  GoogleBrandMark(size = 15.dp)
                }
                Text(
                  text = if (isSignedIn) {
                    signedInEmail.ifBlank { signedInDisplayName.ifBlank { "Google" } }
                  } else {
                    strings.signInWithGoogle
                  },
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = PureWhite,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            Surface(
              onClick = { showLanguagePicker = true },
              shape = RoundedCornerShape(999.dp),
              color = PureWhite.copy(alpha = 0.11f),
              border = BorderStroke(1.dp, Teal400.copy(alpha = 0.32f)),
              modifier = Modifier.heightIn(min = 48.dp).testTag("dashboard_language_picker_chip"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.Language,
                  contentDescription = strings.chooseLanguage25,
                  tint = Teal300,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = activeLang.nativeName,
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = PureWhite,
                  maxLines = 1,
                  softWrap = false,
                )
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = Teal400.copy(alpha = 0.22f),
                ) {
                  Text(
                    text = activeLang.code.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Teal300,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                  )
                }
              }
            }
            Surface(
              onClick = onNavigateReports,
              shape = RoundedCornerShape(10.dp),
              color = PureWhite.copy(alpha = 0.12f),
              border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.18f)),
              modifier = Modifier.heightIn(min = 48.dp).testTag("dashboard_currency_telemetry_chip"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Default.AttachMoney,
                  contentDescription = strings.currencyLabel,
                  tint = Teal400,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = if (state.settings.taxEnabledByDefault && state.settings.defaultTaxRatePercent > 0.0) {
                    "$currency • ${state.settings.defaultTaxRatePercent}% ${strings.tax}"
                  } else {
                    currency
                  },
                  style = MaterialTheme.typography.labelMedium.tabular(),
                  color = PureWhite,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }
          }
        }
      }

      if (showAccountDialog) {
        GoogleAccountSheetDialog(
          isSignedIn = isSignedIn,
          signedInDisplayName = signedInDisplayName,
          signedInEmail = signedInEmail,
          authUiState = googleAuthUiState,
          onDismiss = { showAccountDialog = false },
          onSignInGoogle = onSignInGoogle,
          onSwitchAccount = onSwitchGoogleAccount,
          onSignOutGoogle = onSignOutGoogle,
          onSyncCloudNow = onSyncCloudNow,
        )
      }

      if (showLanguagePicker) {
        LanguagePickerDialog(
          selectedLanguageCode = activeLang.code,
          onSelectLanguage = { chosen -> onToggleLanguage(chosen.code) },
          onDismiss = { showLanguagePicker = false },
        )
      }
    }

    item(key = "dashboard_atlas_banner") {
      DashboardAtlasBannerCard(
        isArabic = isArabic,
        onOpenAtlasAssistant = onOpenAtlasAssistant,
      )
    }

    if (state.hasDemoData) {
      item {
        EnterpriseAlertStrip(
          icon = Icons.Default.Storefront,
          text = strings.demoBannerTitle,
          token = sem.warning,
          actionLabel = strings.demoBannerActionClear,
          onClick = onClearDemo,
        )
      }
    }

    if (state.orders.isEmpty() && state.customers.isEmpty() && state.inventoryItems.isEmpty()) {
      item {
        EmptyStateCard(
          icon = Icons.Default.Storefront,
          title = strings.emptyDashboardTitle,
          body = strings.emptyDashboardBody,
          primaryActionLabel = strings.newRepairOrder,
          onPrimaryAction = onNewOrder,
          secondaryActionLabel = strings.loadDemoData,
          onSecondaryAction = onLoadDemo,
        )
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Card(
          onClick = { onOpenAiVisionBench(0) },
          colors = CardDefaults.cardColors(containerColor = sem.teal.container),
          border = BorderStroke(1.1.dp, sem.teal.accent.copy(alpha = 0.52f)),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.weight(1f).testTag("dashboard_open_ai_vision"),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Surface(
                color = sem.teal.accent.copy(alpha = 0.18f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.size(30.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(Icons.Default.CameraAlt, contentDescription = kStrings.dashboardAiCardTitle, tint = sem.teal.content, modifier = Modifier.size(17.dp))
                }
              }
              Text(
                text = kStrings.dashboardAiCardTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = sem.teal.content,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Text(
              text = kStrings.dashboardAiCardSubtitle,
              style = MaterialTheme.typography.bodySmall,
              color = sem.teal.content.copy(alpha = 0.88f),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        Card(
          onClick = { onOpenAiVisionBench(1) },
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          border = BorderStroke(1.1.dp, if (sem.isDark) sem.info.accent.copy(alpha = 0.36f) else sem.cardBorder),
          shape = MaterialTheme.shapes.medium,
          modifier = Modifier.weight(1f).testTag("dashboard_open_knowledge_hub"),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Surface(
                color = sem.info.accent.copy(alpha = 0.15f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.size(30.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(Icons.Default.Psychology, contentDescription = kStrings.dashboardKnowledgeCardTitle, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(17.dp))
                }
              }
              Text(
                text = if (knowledgeStats.repairabilityTotal > 0) {
                  if (isArabic) "${knowledgeStats.repairabilityTotal} جهاز والأسعار" else "${knowledgeStats.repairabilityTotal} Devices & DB"
                } else kStrings.dashboardKnowledgeCardTitle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Text(
              text = kStrings.dashboardKnowledgeCardSubtitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }

    item {
      val m = state.metrics
      val avgHoursText = slaMetrics.averageTurnaroundHours?.let { String.format(Locale.US, "%.1fh", it) } ?: "—"
      val slaBadge = slaMetrics.slaOnTimePercent?.let { "${it.toInt()}% SLA" }
      val gmBadge = "${slaMetrics.grossMarginPercent.toInt()}% GM"

      data class KpiSpec(
        val title: String,
        val value: String,
        val icon: androidx.compose.ui.graphics.vector.ImageVector,
        val accent: androidx.compose.ui.graphics.Color,
        val delta: String? = null,
        val subtitle: String? = null,
        val onClick: () -> Unit,
      )

      val cards = listOf(
        KpiSpec(strings.monthRevenue, CurrencyFormatter.format(m.currentMonthRevenueCents, currency, isArabic), Icons.Default.AttachMoney, sem.teal.accent, delta = gmBadge, onClick = onNavigateReports),
        KpiSpec(strings.totalOrders, "${m.totalOrders}", Icons.AutoMirrored.Filled.ReceiptLong, sem.info.accent, delta = if (m.inProgress > 0) "${m.inProgress} active" else null) { onNavigateOrders(null, OrderQuickFilter.NONE) },
        KpiSpec(if (isArabic) "متوسط وقت الإصلاح" else "Avg. Repair Time", avgHoursText, Icons.Default.Speed, sem.cyan.accent, delta = slaBadge, onClick = onNavigateReports),
        KpiSpec(strings.readyForPickup, "${m.readyForPickup}", Icons.Default.CheckCircle, sem.teal.accent) { onNavigateOrders(RepairStatus.READY_FOR_PICKUP, OrderQuickFilter.NONE) },
        KpiSpec(strings.receivedToday, "${m.receivedToday}", Icons.Default.Today, sem.info.accent) { onNavigateOrders(RepairStatus.RECEIVED, OrderQuickFilter.NONE) },
        KpiSpec(strings.inProgress, "${m.inProgress}", Icons.Default.Build, sem.cyan.accent) { onNavigateOrders(null, OrderQuickFilter.ACTIVE_WORKSHOP) },
        KpiSpec(strings.outstandingBalances, CurrencyFormatter.format(m.outstandingBalanceCents, currency, isArabic), Icons.Default.Schedule, sem.warning.accent, onClick = onNavigateReports),
        KpiSpec(strings.completedOrders, "${m.completed}", Icons.Default.DoneAll, sem.success.accent, subtitle = "${strings.warrantyExpiringSoon}: ${m.activeWarrantiesCount}") { onNavigateOrders(RepairStatus.DELIVERED, OrderQuickFilter.NONE) },
      )

      val columns = if (isWideLayout) 4 else 2
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        cards.chunked(columns).forEach { rowItems ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            rowItems.forEach { spec ->
              KpiMetricCard(
                title = spec.title,
                value = spec.value,
                icon = spec.icon,
                accentColor = spec.accent,
                subtitle = spec.subtitle,
                deltaBadge = spec.delta,
                onClick = spec.onClick,
                modifier = Modifier.weight(1f),
              )
            }
            repeat(columns - rowItems.size) {
              Spacer(Modifier.weight(1f))
            }
          }
        }
      }
    }

    if (state.metrics.overdueCount > 0 || state.metrics.lowStockCount > 0) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (state.metrics.overdueCount > 0) {
            EnterpriseAlertStrip(
              icon = Icons.Default.WarningAmber,
              text = "${strings.overdueAlerts}: ${state.metrics.overdueCount}",
              token = sem.danger,
              onClick = { onNavigateOrders(null, OrderQuickFilter.OVERDUE) },
            )
          }
          if (state.metrics.lowStockCount > 0) {
            EnterpriseAlertStrip(
              icon = Icons.Default.Inventory2,
              text = "${strings.lowStockAlerts}: ${state.metrics.lowStockCount}",
              token = sem.warning,
              onClick = { onNavigateInventory(true) },
            )
          }
        }
      }
    }

    item {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(title = strings.quickActions)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          item {
            FilledTonalButton(onClick = onNewOrder, shape = RoundedCornerShape(12.dp)) {
              Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.newRepairOrder)
            }
          }
          item {
            OutlinedButton(onClick = onNavigateCustomers, shape = RoundedCornerShape(12.dp)) {
              Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.addCustomer)
            }
          }
          item {
            OutlinedButton(onClick = { onNavigateInventory(false) }, shape = RoundedCornerShape(12.dp)) {
              Icon(Icons.Default.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.addPart)
            }
          }
          item {
            OutlinedButton(onClick = onNavigateReports, shape = RoundedCornerShape(12.dp)) {
              Icon(Icons.Outlined.Assessment, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.viewReports)
            }
          }
          item {
            OutlinedButton(
              onClick = onOpenEnterpriseOps,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.testTag("open_enterprise_ops_button"),
            ) {
              Icon(Icons.Default.Apartment, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(if (isArabic) "الشركات والـ SLA" else "Enterprise & SLA")
            }
          }
          item {
            OutlinedButton(
              onClick = onOpenOraKnowledge,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.testTag("open_ora_kb_button"),
            ) {
              Icon(Icons.AutoMirrored.Outlined.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text(if (isArabic) "قاعدة معرفة ORA" else "ORA Knowledge Base")
            }
          }
        }
      }
    }

    if (state.orders.isNotEmpty() || state.expenses.isNotEmpty() || state.customers.isNotEmpty()) {
      item {
        DashboardAnalyticsBento(
          state = state,
          monthlyFinancials = monthlyFinancials,
          monthlyBuckets = monthlyBuckets,
          isWideLayout = isWideLayout,
          isArabic = isArabic,
          onNavigateReports = onNavigateReports,
          onNavigateCustomers = onNavigateCustomers,
          onNavigateOrders = onNavigateOrders,
        )
      }
    }

    val lowStockList = state.inventoryItems.filter { it.quantityAvailable <= it.minStockThreshold }
    if (lowStockList.isNotEmpty()) {
      item {
        SectionHeader(
          title = strings.lowStockAlerts,
          actionLabel = strings.navInventory,
          onAction = { onNavigateInventory(true) },
        )
      }
      items(lowStockList.take(4), key = { "low-${it.id}" }) { part ->
        DashboardLowStockCard(part = part, onClick = { onNavigateInventory(true) })
      }
    }

    if (state.orders.isNotEmpty()) {
      item {
        SectionHeader(
          title = strings.recentOrders,
          actionLabel = strings.navOrders,
          onAction = { onNavigateOrders(null, OrderQuickFilter.NONE) },
        )
      }
      items(state.orders.take(5), key = { "recent-${it.id}" }) { order ->
        DashboardRecentOrderCard(
          order = order,
          currency = currency,
          isArabic = isArabic,
          onOpenOrder = onOpenOrder,
        )
      }
    }
  }

  if (showGlobalSearch) {
    GlobalSearchBottomSheet(
      state = state,
      onDismiss = { showGlobalSearch = false },
      onOpenOrder = {
        showGlobalSearch = false
        onOpenOrder(it)
      },
      onOpenCustomer = {
        showGlobalSearch = false
        onOpenCustomer(it)
      },
      onOpenInventory = {
        showGlobalSearch = false
        onNavigateInventory(false)
      },
    )
  }
}
