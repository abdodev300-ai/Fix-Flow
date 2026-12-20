package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.RepairOrderEntity
import com.example.domain.CurrencyFormatter
import com.example.domain.RepairStatus
import com.example.i18n.AppStrings
import com.example.ui.components.repairStatusToken
import com.example.ui.theme.fixFlowSemanticColors
import com.example.ui.theme.tabular

private val PipelineStages = listOf(
  RepairStatus.RECEIVED,
  RepairStatus.DIAGNOSING,
  RepairStatus.WAITING_FOR_PARTS,
  RepairStatus.IN_PROGRESS,
  RepairStatus.READY_FOR_PICKUP,
)

private fun nextPipelineStage(current: RepairStatus): RepairStatus? = when (current) {
  RepairStatus.RECEIVED -> RepairStatus.DIAGNOSING
  RepairStatus.DIAGNOSING -> RepairStatus.WAITING_FOR_PARTS
  RepairStatus.WAITING_FOR_PARTS -> RepairStatus.IN_PROGRESS
  RepairStatus.IN_PROGRESS -> RepairStatus.READY_FOR_PICKUP
  RepairStatus.READY_FOR_PICKUP -> RepairStatus.DELIVERED
  else -> null
}

@Composable
internal fun WorkshopPipelineBoard(
  orders: List<RepairOrderEntity>,
  currencyCode: String,
  strings: AppStrings,
  isArabic: Boolean,
  onOpenOrder: (String) -> Unit,
  onAdvanceStatus: (String, RepairStatus) -> Unit,
) {
  val sem = fixFlowSemanticColors()
  val now = remember(orders) { System.currentTimeMillis() }

  LazyRow(
    modifier = Modifier
      .fillMaxSize()
      .testTag("orders_kanban_board"),
    contentPadding = PaddingValues(bottom = 16.dp, end = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    items(PipelineStages, key = { it.name }) { stage ->
      val stageOrders = orders.filter { it.status == stage }
      val token = repairStatusToken(stage)
      val nextStage = nextPipelineStage(stage)

      Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
          .width(276.dp)
          .fillMaxHeight()
          .testTag("kanban_column_${stage.name}"),
      ) {
        Column(modifier = Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Box(Modifier.size(9.dp).clip(CircleShape).background(token.accent))
              Text(
                text = stage.label(strings),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Surface(color = token.container, shape = RoundedCornerShape(8.dp)) {
              Text(
                text = "${stageOrders.size}",
                style = MaterialTheme.typography.labelMedium.tabular(),
                fontWeight = FontWeight.Bold,
                color = token.content,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
              )
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

          if (stageOrders.isEmpty()) {
            Box(
              modifier = Modifier.fillMaxWidth().weight(1f),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = if (isArabic) "لا توجد أجهزة في هذه المرحلة" else "No active units",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          } else {
            LazyColumn(
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("kanban_list_${stage.name}"),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              items(stageOrders, key = { it.id }) { order ->
                val isOverdue = order.status != RepairStatus.READY_FOR_PICKUP &&
                  order.expectedCompletionDate != null &&
                  order.expectedCompletionDate < now

                Card(
                  colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                  border = BorderStroke(
                    1.dp,
                    if (isOverdue) sem.danger.accent.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant,
                  ),
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.fillMaxWidth().testTag("kanban_card_${order.orderNumber}"),
                ) {
                  Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                      modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenOrder(order.id) }
                        .padding(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
                      verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Text(
                        text = order.orderNumber,
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                      )
                      if (isOverdue) {
                        Surface(color = sem.danger.container, shape = RoundedCornerShape(6.dp)) {
                          Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                          ) {
                            Icon(
                              Icons.Default.WarningAmber,
                              contentDescription = strings.overdueAlerts,
                              tint = sem.danger.content,
                              modifier = Modifier.size(12.dp),
                            )
                            Text(
                              text = "SLA",
                              style = MaterialTheme.typography.labelSmall,
                              color = sem.danger.content,
                              fontWeight = FontWeight.Bold,
                            )
                          }
                        }
                      }
                    }

                    Text(
                      text = "${order.deviceManufacturer} ${order.deviceModel}",
                      style = MaterialTheme.typography.titleSmall,
                      fontWeight = FontWeight.SemiBold,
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

                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(
                          Icons.Default.Engineering,
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.onSurfaceVariant,
                          modifier = Modifier.size(13.dp),
                        )
                        Text(
                          text = order.technicianName.ifBlank { "-" },
                          style = MaterialTheme.typography.labelSmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                      }
                      Text(
                        text = CurrencyFormatter.format(order.totalAmountCents, currencyCode, isArabic),
                        style = MaterialTheme.typography.labelLarge.tabular(),
                        fontWeight = FontWeight.Bold,
                      )
                    }

                    }
                    if (nextStage != null) {
                      OutlinedButton(
                        onClick = { onAdvanceStatus(order.id, nextStage) },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                          .fillMaxWidth()
                          .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                          .heightIn(min = 48.dp)
                          .testTag("kanban_advance_${order.orderNumber}"),
                      ) {
                        Text(
                          text = nextStage.label(strings),
                          style = MaterialTheme.typography.labelMedium,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(15.dp))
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
