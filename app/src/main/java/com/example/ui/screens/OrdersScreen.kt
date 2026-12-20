package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ViewKanban
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.CurrencyFormatter
import com.example.domain.DeviceCategory
import com.example.domain.RepairStatus
import com.example.i18n.LocalAppStrings
import com.example.ui.FixFlowUiState
import com.example.ui.components.DateFormats
import com.example.ui.components.DemoBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EnterprisePageHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.repairStatusToken
import com.example.ui.theme.fixFlowSemanticColors
import com.example.ui.theme.tabular

enum class OrderQuickFilter {
  NONE,
  ACTIVE_WORKSHOP,
  OVERDUE,
}

@Composable
fun OrdersScreen(
  state: FixFlowUiState,
  isWideLayout: Boolean = false,
  initialStatusFilter: RepairStatus?,
  initialQuickFilter: OrderQuickFilter = OrderQuickFilter.NONE,
  onNewOrder: () -> Unit,
  onOpenOrder: (String) -> Unit,
  onAdvanceStatus: (String, RepairStatus) -> Unit = { _, _ -> },
) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  val isArabic = state.settings.languageCode == "ar"
  val currency = state.settings.currencyCode

  var searchQuery by remember { mutableStateOf("") }
  var selectedStatus by remember(initialStatusFilter) { mutableStateOf(initialStatusFilter) }
  var quickFilter by remember(initialQuickFilter) { mutableStateOf(initialQuickFilter) }
  var unpaidOnly by remember { mutableStateOf(false) }
  var isBoardView by remember { mutableStateOf(false) }

  val filteredOrders = remember(searchQuery, selectedStatus, quickFilter, unpaidOnly, state.orders) {
    val q = searchQuery.trim().lowercase()
    val now = System.currentTimeMillis()
    state.orders.filter { order ->
      val quickOk = when (quickFilter) {
        OrderQuickFilter.NONE -> true
        OrderQuickFilter.ACTIVE_WORKSHOP -> order.status.isActiveWorkshopJob
        OrderQuickFilter.OVERDUE -> !order.status.isTerminal &&
          order.status != RepairStatus.READY_FOR_PICKUP &&
          order.expectedCompletionDate != null &&
          order.expectedCompletionDate < now
      }
      val statusOk = selectedStatus == null || order.status == selectedStatus
      val unpaidOk = !unpaidOnly || (order.remainingBalanceCents > 0L && order.status != RepairStatus.CANCELLED)
      val searchOk = q.isEmpty() ||
        order.orderNumber.lowercase().contains(q) ||
        order.customerNameSnapshot.lowercase().contains(q) ||
        order.customerPhoneSnapshot.lowercase().contains(q) ||
        order.deviceManufacturer.lowercase().contains(q) ||
        order.deviceModel.lowercase().contains(q) ||
        order.serialOrImei.lowercase().contains(q)
      quickOk && statusOk && unpaidOk && searchOk
    }
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    floatingActionButton = {
      if (!isBoardView) {
        ExtendedFloatingActionButton(
          onClick = onNewOrder,
          icon = { Icon(Icons.Default.Add, contentDescription = null) },
          text = { Text(strings.newRepairOrder, fontWeight = FontWeight.SemiBold) },
          containerColor = MaterialTheme.colorScheme.secondary,
          contentColor = MaterialTheme.colorScheme.onSecondary,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.testTag("orders_new_order_fab"),
        )
      }
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .padding(horizontal = 16.dp),
    ) {
      Spacer(Modifier.height(14.dp))
      EnterprisePageHeader(
        title = strings.ordersTitle,
        badgeText = "${filteredOrders.size} / ${state.orders.size}",
        actionContent = {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (isBoardView) {
              IconButton(
                onClick = onNewOrder,
                modifier = Modifier.testTag("orders_board_add_button"),
              ) {
                Icon(Icons.Default.Add, contentDescription = strings.newRepairOrder)
              }
            }
            FilterChip(
              selected = !isBoardView,
              onClick = { isBoardView = false },
              leadingIcon = { Icon(Icons.AutoMirrored.Filled.ViewList, contentDescription = null, modifier = Modifier.size(16.dp)) },
              label = { Text(if (isArabic) "قائمة" else "List") },
              modifier = Modifier.testTag("orders_view_list_chip"),
            )
            FilterChip(
              selected = isBoardView,
              onClick = { isBoardView = true },
              leadingIcon = { Icon(Icons.Default.ViewKanban, contentDescription = null, modifier = Modifier.size(16.dp)) },
              label = { Text(if (isArabic) "كانبان" else "Board") },
              modifier = Modifier.testTag("orders_view_board_chip"),
            )
          }
        },
      )
      Spacer(Modifier.height(12.dp))

      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text(strings.searchOrdersHint) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
          if (searchQuery.isNotEmpty()) {
            IconButton(onClick = { searchQuery = "" }) {
              Icon(Icons.Default.Close, contentDescription = strings.cancel)
            }
          }
        },
        shape = RoundedCornerShape(12.dp),
        singleLine = true,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("search_orders_input"),
      )

      if (!isBoardView) {
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          item {
            FilterChip(
              selected = selectedStatus == null && quickFilter == OrderQuickFilter.NONE && !unpaidOnly,
              onClick = {
                selectedStatus = null
                quickFilter = OrderQuickFilter.NONE
                unpaidOnly = false
              },
              label = { Text("${strings.allStatuses} (${state.orders.size})") },
            )
          }
          item {
            FilterChip(
              selected = quickFilter == OrderQuickFilter.ACTIVE_WORKSHOP,
              onClick = {
                selectedStatus = null
                quickFilter = if (quickFilter == OrderQuickFilter.ACTIVE_WORKSHOP) OrderQuickFilter.NONE else OrderQuickFilter.ACTIVE_WORKSHOP
              },
              label = { Text("${strings.inProgress} (${state.orders.count { it.status.isActiveWorkshopJob }})") },
            )
          }
          item {
            FilterChip(
              selected = unpaidOnly,
              onClick = { unpaidOnly = !unpaidOnly },
              label = { Text(strings.outstandingBalances) },
            )
          }
          items(RepairStatus.entries) { status ->
            val count = state.orders.count { it.status == status }
            FilterChip(
              selected = selectedStatus == status,
              onClick = {
                quickFilter = OrderQuickFilter.NONE
                selectedStatus = if (selectedStatus == status) null else status
              },
              label = { Text("${status.label(strings)} ($count)") },
            )
          }
        }
      }

      Spacer(Modifier.height(10.dp))
      if (isBoardView) {
        WorkshopPipelineBoard(
          orders = filteredOrders,
          currencyCode = currency,
          strings = strings,
          isArabic = isArabic,
          onOpenOrder = onOpenOrder,
          onAdvanceStatus = onAdvanceStatus,
        )
      } else if (filteredOrders.isEmpty()) {
        EmptyStateCard(
          icon = Icons.Default.Build,
          title = strings.emptyOrdersTitle,
          body = strings.emptyOrdersBody,
          primaryActionLabel = strings.newRepairOrder,
          onPrimaryAction = onNewOrder,
        )
      } else {
        val now = System.currentTimeMillis()
        if (isWideLayout) {
          Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(strings.orderNumber, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.1f))
              Text(strings.selectCustomer.removeSuffix(" *"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.5f))
              Text(strings.statusSummary, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1.2f))
              Text(strings.totalAmount, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.9f))
            }
          }
        }

        LazyColumn(
          contentPadding = PaddingValues(bottom = 96.dp, top = if (isWideLayout) 8.dp else 0.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(filteredOrders, key = { it.id }) { order ->
            val isOverdue = !order.status.isTerminal &&
              order.status != RepairStatus.READY_FOR_PICKUP &&
              order.expectedCompletionDate != null &&
              order.expectedCompletionDate < now
            val statusToken = repairStatusToken(order.status)
            val catLabel = DeviceCategory.entries.firstOrNull { it.name == order.deviceCategory }?.label(isArabic) ?: order.deviceCategory

            Card(
              onClick = { onOpenOrder(order.id) },
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(
                1.dp,
                if (isOverdue) sem.danger.accent.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant,
              ),
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("order_card_${order.orderNumber}"),
            ) {
              Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                Box(
                  modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(if (isOverdue) sem.danger.accent else statusToken.accent),
                )

                if (isWideLayout) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Column(modifier = Modifier.weight(1.1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                          text = order.orderNumber,
                          style = MaterialTheme.typography.titleSmall.tabular(),
                          fontWeight = FontWeight.Bold,
                          color = MaterialTheme.colorScheme.primary,
                        )
                        if (order.isDemo) DemoBadge()
                      }
                      Text(
                        text = "${order.deviceManufacturer} ${order.deviceModel}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    Column(modifier = Modifier.weight(1.5f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                      Text(
                        text = order.customerNameSnapshot,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = "${DateFormats.formatShort(order.dateReceived)} • ${order.reportedProblem}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    Box(modifier = Modifier.weight(1.2f)) {
                      StatusBadge(order.status)
                    }
                    Column(modifier = Modifier.weight(0.9f), horizontalAlignment = Alignment.End) {
                      Text(
                        text = CurrencyFormatter.format(order.totalAmountCents, currency, isArabic),
                        style = MaterialTheme.typography.titleSmall.tabular(),
                        fontWeight = FontWeight.Bold,
                      )
                      if (order.remainingBalanceCents > 0L && order.status != RepairStatus.CANCELLED) {
                        Text(
                          text = "${strings.remainingBalance}: ${CurrencyFormatter.format(order.remainingBalanceCents, currency, isArabic)}",
                          style = MaterialTheme.typography.labelSmall.tabular(),
                          color = sem.danger.content,
                        )
                      }
                    }
                  }
                } else {
                  Column(
                    modifier = Modifier
                      .weight(1f)
                      .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                          color = MaterialTheme.colorScheme.surfaceVariant,
                          shape = RoundedCornerShape(6.dp),
                        ) {
                          Text(
                            text = order.orderNumber,
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                          )
                        }
                        if (order.isDemo) DemoBadge()
                        if (isOverdue) {
                          Surface(
                            color = sem.danger.container,
                            shape = RoundedCornerShape(6.dp),
                          ) {
                            Icon(
                              Icons.Default.WarningAmber,
                              contentDescription = strings.overdueAlerts,
                              tint = sem.danger.content,
                              modifier = Modifier.padding(4.dp).size(14.dp),
                            )
                          }
                        }
                      }
                      StatusBadge(order.status)
                    }

                    Text(
                      text = "${order.deviceManufacturer} ${order.deviceModel}",
                      style = MaterialTheme.typography.titleMedium,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "${order.customerNameSnapshot} • ${order.reportedProblem}",
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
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
                          text = "${DateFormats.formatShort(order.dateReceived)} • $catLabel",
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                        if (order.technicianName.isNotBlank()) {
                          Icon(
                            Icons.Default.Engineering,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                          )
                          Text(
                            text = order.technicianName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                        }
                      }
                      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (order.remainingBalanceCents > 0L && order.status != RepairStatus.CANCELLED) {
                          Text(
                            text = CurrencyFormatter.format(order.remainingBalanceCents, currency, isArabic),
                            style = MaterialTheme.typography.labelSmall.tabular(),
                            color = sem.danger.content,
                          )
                        }
                        Text(
                          text = CurrencyFormatter.format(order.totalAmountCents, currency, isArabic),
                          style = MaterialTheme.typography.titleSmall.tabular(),
                          fontWeight = FontWeight.Bold,
                        )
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
  }
}
