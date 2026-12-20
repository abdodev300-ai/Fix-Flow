package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Exposure
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.InventoryItemEntity
import com.example.data.local.SupplierEntity
import com.example.data.repository.StockActionResult
import com.example.domain.CurrencyFormatter
import com.example.domain.FinancialCalculator
import com.example.i18n.LocalAppStrings
import com.example.ui.FixFlowUiState
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.DateFormats
import com.example.ui.components.DemoBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EnterprisePageHeader
import com.example.ui.theme.fixFlowSemanticColors
import com.example.ui.theme.tabular

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InventoryScreen(
  state: FixFlowUiState,
  initialLowStockOnly: Boolean,
  onSaveItem: (
    existingId: String?,
    partName: String,
    category: String,
    sku: String,
    qty: Int,
    minThreshold: Int,
    purchaseCostCents: Long,
    sellingPriceCents: Long,
    supplier: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
  ) -> Unit,
  onAdjustStock: (
    partId: String,
    delta: Int,
    note: String,
    allowNegativeOverride: Boolean,
    onResult: (StockActionResult) -> Unit,
  ) -> Unit,
  onDeleteItem: (String) -> Unit,
  onSaveSupplier: (
    existingId: String?,
    name: String,
    contactPerson: String,
    phoneNumber: String,
    email: String,
    address: String,
    leadTimeDays: Int,
    notes: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
  ) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
  onDeleteSupplier: (String) -> Unit = {},
) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  val isArabic = state.settings.languageCode == "ar"
  val currency = state.settings.currencyCode

  var searchQuery by remember { mutableStateOf("") }
  var lowStockOnly by remember(initialLowStockOnly) { mutableStateOf(initialLowStockOnly) }
  var selectedCategory by remember { mutableStateOf<String?>(null) }

  var showPartForm by remember { mutableStateOf(false) }
  var editingPart by remember { mutableStateOf<InventoryItemEntity?>(null) }
  var adjustingPart by remember { mutableStateOf<InventoryItemEntity?>(null) }
  var deletingPart by remember { mutableStateOf<InventoryItemEntity?>(null) }
  var showHistorySheet by remember { mutableStateOf(false) }
  var showSuppliersSheet by remember { mutableStateOf(false) }
  var pendingNegativeAdjust by remember { mutableStateOf<Triple<InventoryItemEntity, Int, String>?>(null) }

  val categories = remember(state.inventoryItems) {
    state.inventoryItems.map { it.category }.distinct().sorted()
  }

  val filteredItems = remember(searchQuery, lowStockOnly, selectedCategory, state.inventoryItems) {
    val q = searchQuery.trim().lowercase()
    state.inventoryItems.filter { item ->
      val lowOk = !lowStockOnly || item.quantityAvailable <= item.minStockThreshold
      val catOk = selectedCategory == null || item.category == selectedCategory
      val searchOk = q.isEmpty() ||
        item.partName.lowercase().contains(q) ||
        item.sku.lowercase().contains(q) ||
        item.category.lowercase().contains(q)
      lowOk && catOk && searchOk
    }
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          editingPart = null
          showPartForm = true
        },
        containerColor = MaterialTheme.colorScheme.secondary,
        contentColor = MaterialTheme.colorScheme.onSecondary,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.testTag("add_part_fab"),
      ) {
        Icon(Icons.Default.Add, contentDescription = strings.addPart)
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
        title = strings.inventoryTitle,
        badgeText = "${filteredItems.size}",
        actionContent = {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = { showSuppliersSheet = true },
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.testTag("manage_suppliers_button"),
            ) {
              Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(strings.suppliersTitle)
            }
            OutlinedButton(
              onClick = { showHistorySheet = true },
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.testTag("inventory_history_button"),
            ) {
              Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(strings.movementHistory)
            }
          }
        },
      )
      Spacer(Modifier.height(12.dp))

      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text(strings.searchInventoryHint) },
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
        modifier = Modifier.fillMaxWidth().testTag("search_inventory_input"),
      )

      Spacer(Modifier.height(10.dp))
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
          FilterChip(
            selected = lowStockOnly,
            onClick = { lowStockOnly = !lowStockOnly },
            label = { Text(strings.lowStockOnly) },
          )
        }
        item {
          FilterChip(
            selected = selectedCategory == null,
            onClick = { selectedCategory = null },
            label = { Text(strings.allStatuses) },
          )
        }
        items(categories) { cat ->
          FilterChip(
            selected = selectedCategory == cat,
            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
            label = { Text(cat) },
          )
        }
      }

      Spacer(Modifier.height(10.dp))
      if (filteredItems.isEmpty()) {
        EmptyStateCard(
          icon = Icons.Default.Inventory2,
          title = strings.emptyInventoryTitle,
          body = strings.emptyInventoryBody,
          primaryActionLabel = strings.addPart,
          onPrimaryAction = {
            editingPart = null
            showPartForm = true
          },
        )
      } else {
        LazyColumn(
          contentPadding = PaddingValues(bottom = 88.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(filteredItems, key = { it.id }) { item ->
            val isLow = item.quantityAvailable <= item.minStockThreshold
            val stockToken = when {
              item.quantityAvailable <= 0 -> sem.danger
              isLow -> sem.warning
              else -> sem.success
            }

            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(
                1.dp,
                if (item.quantityAvailable <= 0) sem.danger.accent.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
              ),
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier.fillMaxWidth().testTag("inventory_card_${item.sku}"),
            ) {
              Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                      text = item.partName,
                      style = MaterialTheme.typography.titleMedium,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    if (item.isDemo) DemoBadge()
                  }
                  Spacer(Modifier.width(8.dp))
                  Surface(
                    color = stockToken.container,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(0.5.dp, stockToken.accent.copy(alpha = 0.3f)),
                  ) {
                    Text(
                      text = "${item.quantityAvailable}",
                      style = MaterialTheme.typography.titleSmall.tabular(),
                      color = stockToken.content,
                      fontWeight = FontWeight.Bold,
                      modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp),
                    )
                  }
                }

                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(6.dp)) {
                    Text(
                      text = item.sku,
                      style = MaterialTheme.typography.labelSmall.tabular(),
                      modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                  }
                  Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(6.dp)) {
                    Text(
                      text = item.category,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onPrimaryContainer,
                      modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                  }
                  if (item.supplierName.isNotBlank()) {
                    Text(
                      text = item.supplierName,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.align(Alignment.CenterVertically),
                    )
                  }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column {
                    Text(
                      text = "${strings.purchaseCost}: ${CurrencyFormatter.format(item.purchaseCostCents, currency, isArabic)}",
                      style = MaterialTheme.typography.labelSmall.tabular(),
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                      text = "${strings.sellingPrice}: ${CurrencyFormatter.format(item.sellingPriceCents, currency, isArabic)}",
                      style = MaterialTheme.typography.labelMedium.tabular(),
                      fontWeight = FontWeight.SemiBold,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                  }
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { adjustingPart = item }) {
                      Icon(Icons.Default.Exposure, contentDescription = null, modifier = Modifier.size(16.dp))
                      Spacer(Modifier.width(4.dp))
                      Text(strings.adjustStock)
                    }
                    IconButton(onClick = {
                      editingPart = item
                      showPartForm = true
                    }) {
                      Icon(Icons.Default.Edit, contentDescription = strings.edit)
                    }
                    IconButton(onClick = { deletingPart = item }) {
                      Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = sem.danger.content)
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

  if (showPartForm) {
    InventoryItemFormDialog(
      existing = editingPart,
      suppliers = state.suppliers,
      onDismiss = { showPartForm = false },
      onSave = { name, cat, sku, qty, minTh, costCents, sellCents, supplier, onError ->
        onSaveItem(
          editingPart?.id,
          name,
          cat,
          sku,
          qty,
          minTh,
          costCents,
          sellCents,
          supplier,
          { showPartForm = false },
          { err ->
            onError(if (err == "DUPLICATE_SKU") strings.duplicateSkuError else err)
          },
        )
      },
    )
  }

  adjustingPart?.let { target ->
    AdjustStockDialog(
      item = target,
      onDismiss = { adjustingPart = null },
      onConfirm = { delta, note ->
        onAdjustStock(target.id, delta, note, false) { res ->
          when (res) {
            is StockActionResult.Success -> adjustingPart = null
            is StockActionResult.InsufficientStock -> {
              adjustingPart = null
              pendingNegativeAdjust = Triple(target, delta, note)
            }
            is StockActionResult.Error -> adjustingPart = null
          }
        }
      },
    )
  }

  pendingNegativeAdjust?.let { (item, delta, note) ->
    AlertDialog(
      onDismissRequest = { pendingNegativeAdjust = null },
      title = { Text(strings.insufficientStockTitle) },
      text = { Text(strings.insufficientStockBody) },
      confirmButton = {
        Button(
          onClick = {
            onAdjustStock(item.id, delta, note, true) {
              pendingNegativeAdjust = null
            }
          },
        ) {
          Text(strings.authorizeNegativeStock)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingNegativeAdjust = null }) { Text(strings.cancel) }
      },
    )
  }

  deletingPart?.let { target ->
    ConfirmDestructiveDialog(
      title = strings.deletePart,
      message = strings.deletePartConfirm,
      confirmLabel = strings.delete,
      onConfirm = {
        onDeleteItem(target.id)
        deletingPart = null
      },
      onDismiss = { deletingPart = null },
    )
  }

  if (showHistorySheet) {
    ModalBottomSheet(
      onDismissRequest = { showHistorySheet = false },
      containerColor = MaterialTheme.colorScheme.surface,
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
        Text(strings.movementHistory, style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(10.dp))
        LazyColumn(
          modifier = Modifier.fillMaxWidth().height(360.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(state.inventoryMovements, key = { it.id }) { mov ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(mov.partNameSnapshot, style = MaterialTheme.typography.titleSmall)
                Text(
                  "${mov.movementType.label(isArabic)} • ${mov.note}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(DateFormats.formatDateTime(mov.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Text(
                text = if (mov.quantityDelta >= 0) "+${mov.quantityDelta} (=${mov.resultingQuantity})" else "${mov.quantityDelta} (=${mov.resultingQuantity})",
                style = MaterialTheme.typography.titleSmall.tabular(),
                color = if (mov.quantityDelta >= 0) sem.success.content else sem.danger.content,
                fontWeight = FontWeight.Bold,
              )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          }
        }
      }
    }
  }

  if (showSuppliersSheet) {
    SuppliersDirectorySheet(
      suppliers = state.suppliers,
      isArabic = isArabic,
      onDismiss = { showSuppliersSheet = false },
      onSaveSupplier = onSaveSupplier,
      onDeleteSupplier = onDeleteSupplier,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InventoryItemFormDialog(
  existing: InventoryItemEntity?,
  suppliers: List<SupplierEntity> = emptyList(),
  onDismiss: () -> Unit,
  onSave: (
    partName: String,
    category: String,
    sku: String,
    qty: Int,
    minThreshold: Int,
    purchaseCostCents: Long,
    sellingPriceCents: Long,
    supplier: String,
    onError: (String) -> Unit,
  ) -> Unit,
) {
  val strings = LocalAppStrings.current
  var partName by remember(existing) { mutableStateOf(existing?.partName ?: "") }
  var category by remember(existing) { mutableStateOf(existing?.category ?: "Screens") }
  var sku by remember(existing) { mutableStateOf(existing?.sku ?: "") }
  var qtyText by remember(existing) { mutableStateOf((existing?.quantityAvailable ?: 0).toString()) }
  var minText by remember(existing) { mutableStateOf((existing?.minStockThreshold ?: 2).toString()) }
  var costText by remember(existing) {
    mutableStateOf(if (existing != null) FinancialCalculator.centsToEditableString(existing.purchaseCostCents) else "0.00")
  }
  var priceText by remember(existing) {
    mutableStateOf(if (existing != null) FinancialCalculator.centsToEditableString(existing.sellingPriceCents) else "0.00")
  }
  var supplier by remember(existing) { mutableStateOf(existing?.supplierName ?: "") }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  Dialog(onDismissRequest = onDismiss) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
      Column(
        modifier = Modifier
          .verticalScroll(rememberScrollState())
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(if (existing == null) strings.addPart else strings.edit, style = MaterialTheme.typography.titleLarge)

        OutlinedTextField(
          value = partName,
          onValueChange = { partName = it; errorMsg = null },
          label = { Text(strings.partName) },
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("part_name_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = sku,
            onValueChange = { sku = it; errorMsg = null },
            label = { Text(strings.sku) },
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("part_sku_input"),
          )
          OutlinedTextField(
            value = category,
            onValueChange = { category = it },
            label = { Text(strings.category) },
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = qtyText,
            onValueChange = { qtyText = it; errorMsg = null },
            enabled = existing == null,
            label = { Text(strings.quantityAvailable) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("part_qty_field"),
          )
          OutlinedTextField(
            value = minText,
            onValueChange = { minText = it; errorMsg = null },
            label = { Text(strings.minStockThreshold) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = costText,
            onValueChange = { costText = it; errorMsg = null },
            label = { Text(strings.purchaseCost) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("part_cost_input"),
          )
          OutlinedTextField(
            value = priceText,
            onValueChange = { priceText = it; errorMsg = null },
            label = { Text(strings.sellingPrice) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("part_price_input"),
          )
        }
        OutlinedTextField(
          value = supplier,
          onValueChange = { supplier = it },
          label = { Text(strings.supplierName) },
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        if (suppliers.isNotEmpty()) {
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            suppliers.take(6).forEach { sup ->
              FilterChip(
                selected = supplier.equals(sup.name, ignoreCase = true),
                onClick = { supplier = sup.name },
                label = { Text(sup.name) },
              )
            }
          }
        }

        errorMsg?.let { message ->
          Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          TextButton(onClick = onDismiss) { Text(strings.cancel) }
          Spacer(Modifier.width(8.dp))
          Button(
            onClick = {
              val qty = qtyText.toIntOrNull()
              val minTh = minText.toIntOrNull()
              val costCents = FinancialCalculator.parseMajorUnitsToCents(costText)
              val sellCents = FinancialCalculator.parseMajorUnitsToCents(priceText)
              when {
                partName.trim().isEmpty() || sku.trim().isEmpty() -> errorMsg = strings.requiredFieldError
                qty == null || (existing == null && qty < 0) || minTh == null || minTh < 0 || costCents == null || sellCents == null ->
                  errorMsg = strings.invalidNumberError
                else -> onSave(partName, category, sku, qty, minTh, costCents, sellCents, supplier) { err -> errorMsg = err }
              }
            },
            modifier = Modifier.testTag("save_part_button"),
          ) {
            Text(strings.save)
          }
        }
      }
    }
  }
}

@Composable
private fun AdjustStockDialog(
  item: InventoryItemEntity,
  onDismiss: () -> Unit,
  onConfirm: (delta: Int, note: String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var deltaText by remember { mutableStateOf("1") }
  var note by remember { mutableStateOf("") }
  var error by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("${strings.adjustStock}: ${item.partName}") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("${strings.quantityAvailable}: ${item.quantityAvailable}", style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(
          value = deltaText,
          onValueChange = { deltaText = it; error = false },
          label = { Text(strings.adjustmentDelta) },
          isError = error,
          shape = RoundedCornerShape(12.dp),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text(strings.adjustmentReason) },
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val delta = deltaText.toIntOrNull()
          if (delta == null || delta == 0) {
            error = true
          } else {
            onConfirm(delta, note)
          }
        },
      ) {
        Text(strings.save)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(strings.cancel) }
    },
  )
}
