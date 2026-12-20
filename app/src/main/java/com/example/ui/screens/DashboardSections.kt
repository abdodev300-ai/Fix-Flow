package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.assistant.AtlasIdentity
import com.example.data.local.InventoryItemEntity
import com.example.data.local.RepairOrderEntity
import com.example.domain.CurrencyFormatter
import com.example.domain.MonthlyBucket
import com.example.domain.RepairStatus
import com.example.domain.ReportSummary
import com.example.i18n.LocalAppStrings
import com.example.ui.FixFlowUiState
import com.example.ui.components.AtlasEmblem
import com.example.ui.components.DateFormats
import com.example.ui.components.DemoBadge
import com.example.ui.components.EnterpriseLedgerRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.SmoothRevenueAreaChart
import com.example.ui.components.StatusBadge
import com.example.ui.components.repairStatusToken
import com.example.ui.theme.Navy950
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Teal400
import com.example.ui.theme.fixFlowSemanticColors
import com.example.ui.theme.tabular

@Composable
internal fun DashboardAtlasBannerCard(
  isArabic: Boolean,
  onOpenAtlasAssistant: () -> Unit,
) {
  Surface(
    onClick = onOpenAtlasAssistant,
    shape = MaterialTheme.shapes.large,
    color = Navy950,
    border = BorderStroke(1.dp, Teal400.copy(alpha = 0.45f)),
    modifier = Modifier
      .fillMaxWidth()
      .height(116.dp)
      .testTag("dashboard_open_atlas_button"),
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      Image(
        painter = painterResource(id = R.drawable.img_workshop_banner_1797636688758),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
      )
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.horizontalGradient(
              listOf(
                Navy950.copy(alpha = 0.94f),
                Navy950.copy(alpha = 0.72f),
                Navy950.copy(alpha = 0.25f),
              ),
            ),
          ),
      )
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            AtlasEmblem(size = 18.dp)
            Text(
              text = AtlasIdentity.NAME,
              style = MaterialTheme.typography.titleMedium,
              color = PureWhite,
              fontWeight = FontWeight.Bold,
            )
          }
          Text(
            text = if (isArabic) {
              "ذكاء شامل • فحص 3 صور • بحث ويب حي • معرّفات USB/PCI"
            } else {
              "Full conversational AI • 3-photo scan • Live web • Hardware & SLA DBs"
            },
            style = MaterialTheme.typography.bodySmall,
            color = PureWhite.copy(alpha = 0.86f),
            maxLines = 2,
          )
          Text(
            text = if (isArabic) "اضغط لفتح المحرك الذكي الآن" else "Tap to launch command & diagnostic hub",
            style = MaterialTheme.typography.labelSmall,
            color = Teal400,
            fontWeight = FontWeight.SemiBold,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GlobalSearchBottomSheet(
  state: FixFlowUiState,
  onDismiss: () -> Unit,
  onOpenOrder: (String) -> Unit,
  onOpenCustomer: (String) -> Unit,
  onOpenInventory: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val isArabic = state.settings.languageCode == "ar"
  var query by remember { mutableStateOf("") }
  val q = query.trim().lowercase()

  val matchedOrders = remember(q, state.orders) {
    if (q.isEmpty()) state.orders.take(4)
    else state.orders.filter {
      it.orderNumber.lowercase().contains(q) ||
        it.customerNameSnapshot.lowercase().contains(q) ||
        it.deviceModel.lowercase().contains(q) ||
        it.deviceManufacturer.lowercase().contains(q) ||
        it.serialOrImei.lowercase().contains(q)
    }.take(6)
  }
  val matchedCustomers = remember(q, state.customers) {
    if (q.isEmpty()) emptyList()
    else state.customers.filter {
      it.fullName.lowercase().contains(q) ||
        it.phoneNumber.lowercase().contains(q)
    }.take(5)
  }
  val matchedParts = remember(q, state.inventoryItems) {
    if (q.isEmpty()) emptyList()
    else state.inventoryItems.filter {
      it.partName.lowercase().contains(q) ||
        it.sku.lowercase().contains(q)
    }.take(5)
  }
  val matchedInvoices = remember(q, state.invoices) {
    if (q.isEmpty()) emptyList()
    else state.invoices.filter {
      it.invoiceNumber.lowercase().contains(q)
    }.take(5)
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text(strings.globalSearchHint) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
          if (query.isNotEmpty()) {
            IconButton(onClick = { query = "" }) {
              Icon(Icons.Default.Close, contentDescription = strings.cancel)
            }
          }
        },
        shape = RoundedCornerShape(12.dp),
        singleLine = true,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("global_search_input"),
      )

      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .height(360.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (matchedOrders.isEmpty() && matchedCustomers.isEmpty() && matchedParts.isEmpty() && matchedInvoices.isEmpty()) {
          item {
            Text(
              text = strings.noSearchResults,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
        if (matchedOrders.isNotEmpty()) {
          item { Text(strings.ordersTitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary) }
          items(matchedOrders, key = { "gs-o-${it.id}" }) { o ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { onOpenOrder(o.id) }
                .padding(vertical = 8.dp, horizontal = 4.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text("${o.orderNumber} • ${o.deviceManufacturer} ${o.deviceModel}", style = MaterialTheme.typography.titleSmall)
                Text(o.customerNameSnapshot, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              StatusBadge(o.status)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          }
        }
        if (matchedCustomers.isNotEmpty()) {
          item { Text(strings.customersTitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary) }
          items(matchedCustomers, key = { "gs-c-${it.id}" }) { c ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { onOpenCustomer(c.id) }
                .padding(vertical = 8.dp, horizontal = 4.dp),
            ) {
              Column {
                Text(c.fullName, style = MaterialTheme.typography.titleSmall)
                Text(c.phoneNumber, style = MaterialTheme.typography.bodySmall.tabular(), color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          }
        }
        if (matchedParts.isNotEmpty()) {
          item { Text(strings.inventoryTitle, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary) }
          items(matchedParts, key = { "gs-p-${it.id}" }) { p ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { onOpenInventory() }
                .padding(vertical = 8.dp, horizontal = 4.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text("${p.partName} (${p.sku})", style = MaterialTheme.typography.titleSmall)
              Text(
                if (isArabic) "الكمية: ${p.quantityAvailable}" else "Qty: ${p.quantityAvailable}",
                style = MaterialTheme.typography.bodySmall.tabular(),
              )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          }
        }
        if (matchedInvoices.isNotEmpty()) {
          item { Text(strings.quotationAndInvoice, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary) }
          items(matchedInvoices, key = { "gs-i-${it.id}" }) { inv ->
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { onOpenOrder(inv.orderId) }
                .padding(vertical = 8.dp, horizontal = 4.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(inv.invoiceNumber, style = MaterialTheme.typography.titleSmall.tabular())
              AssistChip(onClick = { onOpenOrder(inv.orderId) }, label = { Text(inv.documentType.label(strings)) })
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          }
        }
      }
      Spacer(Modifier.height(12.dp))
    }
  }
}

@Composable
internal fun DashboardAnalyticsBento(
  state: FixFlowUiState,
  monthlyFinancials: ReportSummary,
  monthlyBuckets: List<MonthlyBucket>,
  isWideLayout: Boolean,
  isArabic: Boolean,
  onNavigateReports: () -> Unit,
  onNavigateCustomers: () -> Unit,
  onNavigateOrders: (RepairStatus?, OrderQuickFilter) -> Unit,
) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  val currency = state.settings.currencyCode

  val financialPulseCard: @Composable (Modifier) -> Unit = { mod ->
    Card(
      modifier = mod,
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, if (sem.isDark) sem.cardGlowBorder else sem.cardBorder),
      shape = MaterialTheme.shapes.medium,
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(
          title = strings.revenueByMonth,
          subtitle = strings.dateRangeMonth,
          actionLabel = strings.viewReports,
          onAction = onNavigateReports,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(sem.info.accent))
            Text(strings.billedRevenue, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(sem.teal.accent))
            Text(strings.paymentsReceived, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
        }
        SmoothRevenueAreaChart(
          buckets = monthlyBuckets,
          currencyCode = currency,
          isArabic = isArabic,
          chartHeight = 144.dp,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        EnterpriseLedgerRow(
          label = strings.paymentsReceived,
          value = CurrencyFormatter.format(monthlyFinancials.paymentsReceivedCents, currency, isArabic),
          valueColor = sem.success.content,
        )
        EnterpriseLedgerRow(
          label = strings.shopExpenses,
          value = CurrencyFormatter.format(monthlyFinancials.totalExpensesCents, currency, isArabic),
          valueColor = sem.danger.content,
        )
        EnterpriseLedgerRow(
          label = strings.netOperatingEstimate,
          value = CurrencyFormatter.format(monthlyFinancials.netOperatingEstimateCents, currency, isArabic),
          bold = true,
          valueColor = if (monthlyFinancials.netOperatingEstimateCents >= 0L) sem.teal.content else sem.danger.content,
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onNavigateCustomers)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 10.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Default.People, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
            Text(strings.customersTitle, style = MaterialTheme.typography.labelLarge)
          }
          Text(
            text = "${state.customers.size}",
            style = MaterialTheme.typography.titleSmall.tabular(),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.secondary,
          )
        }
      }
    }
  }

  val statusSummaryCard: @Composable (Modifier) -> Unit = { mod ->
    Card(
      modifier = mod,
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      shape = MaterialTheme.shapes.medium,
    ) {
      Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(
          title = strings.statusSummary,
          actionLabel = strings.navOrders,
          onAction = { onNavigateOrders(null, OrderQuickFilter.NONE) },
        )
        if (state.orders.isEmpty()) {
          Text(
            text = strings.emptyOrdersTitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          val total = state.orders.size.coerceAtLeast(1)
          RepairStatus.entries.forEach { status ->
            val count = state.orders.count { it.status == status }
            if (count > 0) {
              val token = repairStatusToken(status)
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(8.dp))
                  .clickable { onNavigateOrders(status, OrderQuickFilter.NONE) }
                  .padding(vertical = 3.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                StatusBadge(status = status, modifier = Modifier.width(138.dp))
                Spacer(Modifier.width(10.dp))
                LinearProgressIndicator(
                  progress = { count.toFloat() / total.toFloat() },
                  modifier = Modifier
                    .weight(1f)
                    .height(7.dp)
                    .clip(RoundedCornerShape(4.dp)),
                  color = token.accent,
                  trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                  text = "$count",
                  style = MaterialTheme.typography.labelLarge.tabular(),
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }
      }
    }
  }

  if (isWideLayout) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
      financialPulseCard(Modifier.weight(1f))
      statusSummaryCard(Modifier.weight(1f))
    }
  } else {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
      financialPulseCard(Modifier.fillMaxWidth())
      if (state.orders.isNotEmpty()) {
        statusSummaryCard(Modifier.fillMaxWidth())
      }
    }
  }
}

@Composable
internal fun DashboardLowStockCard(
  part: InventoryItemEntity,
  onClick: () -> Unit,
) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  Card(
    onClick = onClick,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.medium,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(part.partName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
          if (part.isDemo) {
            Spacer(Modifier.width(6.dp))
            DemoBadge()
          }
        }
        Text(
          text = "SKU: ${part.sku} • ${strings.minStockThreshold}: ${part.minStockThreshold}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      Spacer(Modifier.width(8.dp))
      Surface(
        color = if (part.quantityAvailable <= 0) sem.danger.container else sem.warning.container,
        shape = RoundedCornerShape(8.dp),
      ) {
        Text(
          text = "${part.quantityAvailable}",
          style = MaterialTheme.typography.labelLarge.tabular(),
          color = if (part.quantityAvailable <= 0) sem.danger.content else sem.warning.content,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
      }
    }
  }
}

@Composable
internal fun DashboardRecentOrderCard(
  order: RepairOrderEntity,
  currency: String,
  isArabic: Boolean,
  onOpenOrder: (String) -> Unit,
) {
  val sem = fixFlowSemanticColors()
  Card(
    onClick = { onOpenOrder(order.id) },
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, if (sem.isDark) Teal400.copy(alpha = 0.28f) else sem.cardBorder),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(7.dp)) {
            Text(
              text = order.orderNumber,
              style = MaterialTheme.typography.labelLarge.tabular(),
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
          }
          if (order.isDemo) DemoBadge()
        }
        StatusBadge(order.status)
      }
      Text(
        text = "${order.deviceManufacturer} ${order.deviceModel} — ${order.customerNameSnapshot}",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      HorizontalDivider(color = sem.cardBorder)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.weight(1f),
        ) {
          Text(
            text = DateFormats.formatShort(order.dateReceived),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (order.technicianName.isNotBlank()) {
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(999.dp)) {
              Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(Icons.Default.Engineering, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(12.dp))
                Text(
                  text = order.technicianName,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                )
              }
            }
          }
        }
        Spacer(Modifier.width(8.dp))
        Text(
          text = CurrencyFormatter.format(order.totalAmountCents, currency, isArabic),
          style = MaterialTheme.typography.titleSmall.tabular(),
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.secondary,
        )
      }
    }
  }
}
