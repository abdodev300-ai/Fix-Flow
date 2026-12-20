package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.CustomerEntity
import com.example.domain.CurrencyFormatter
import com.example.domain.RepairStatus
import com.example.i18n.LocalAppStrings
import com.example.ui.FixFlowUiState
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.components.DateFormats
import com.example.ui.components.DemoBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EnterprisePageHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.fixFlowSemanticColors
import com.example.ui.theme.tabular

@Composable
fun CustomersScreen(
  state: FixFlowUiState,
  onOpenCustomerDetail: (String) -> Unit,
  onSaveCustomer: (
    existingId: String?,
    fullName: String,
    phoneNumber: String,
    email: String,
    address: String,
    notes: String,
    onDone: () -> Unit,
  ) -> Unit,
  onDeleteCustomer: (String) -> Unit,
) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  val isArabic = state.settings.languageCode == "ar"
  var searchQuery by remember { mutableStateOf("") }
  var showFormDialog by remember { mutableStateOf(false) }
  var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
  var deletingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }

  val filtered = remember(searchQuery, state.customers) {
    val q = searchQuery.trim().lowercase()
    if (q.isEmpty()) state.customers
    else state.customers.filter {
      it.fullName.lowercase().contains(q) || it.phoneNumber.lowercase().contains(q)
    }
  }
  val ordersByCustomer = remember(state.orders) {
    state.orders.groupBy { it.customerId }
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          editingCustomer = null
          showFormDialog = true
        },
        containerColor = MaterialTheme.colorScheme.secondary,
        contentColor = MaterialTheme.colorScheme.onSecondary,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.testTag("add_customer_fab"),
      ) {
        Icon(Icons.Default.Add, contentDescription = strings.addCustomer)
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
        title = strings.customersTitle,
        badgeText = "${filtered.size}",
      )
      Spacer(Modifier.height(12.dp))

      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text(strings.searchCustomersHint) },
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
          .testTag("search_customers_input"),
      )

      Spacer(Modifier.height(12.dp))

      if (filtered.isEmpty()) {
        EmptyStateCard(
          icon = Icons.Default.People,
          title = strings.emptyCustomersTitle,
          body = strings.emptyCustomersBody,
          primaryActionLabel = strings.addCustomer,
          onPrimaryAction = {
            editingCustomer = null
            showFormDialog = true
          },
        )
      } else {
        LazyColumn(
          contentPadding = PaddingValues(bottom = 88.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(filtered, key = { it.id }) { customer ->
            val customerOrders = ordersByCustomer[customer.id].orEmpty()
            val balanceDue = customerOrders
              .filter { it.status != RepairStatus.CANCELLED }
              .sumOf { it.remainingBalanceCents }
            val initials = customer.fullName
              .trim()
              .split(Regex("\\s+"))
              .take(2)
              .mapNotNull { it.firstOrNull()?.uppercaseChar() }
              .joinToString("")
              .ifEmpty { "?" }

            Card(
              onClick = { onOpenCustomerDetail(customer.id) },
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("customer_card_${customer.id}"),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = initials,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary,
                  )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                      text = customer.fullName,
                      style = MaterialTheme.typography.titleMedium,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    if (customer.isDemo) {
                      DemoBadge()
                    }
                  }
                  Text(
                    text = customer.phoneNumber,
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                      color = sem.teal.container,
                      shape = RoundedCornerShape(6.dp),
                    ) {
                      Text(
                        text = "${customerOrders.size} ${strings.ordersTitle}",
                        style = MaterialTheme.typography.labelSmall,
                        color = sem.teal.content,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                      )
                    }
                    if (balanceDue > 0L) {
                      Surface(
                        color = sem.danger.container,
                        shape = RoundedCornerShape(6.dp),
                      ) {
                        Text(
                          text = CurrencyFormatter.format(balanceDue, state.settings.currencyCode, isArabic),
                          style = MaterialTheme.typography.labelSmall.tabular(),
                          color = sem.danger.content,
                          fontWeight = FontWeight.SemiBold,
                          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                      }
                    }
                  }
                }
                IconButton(onClick = {
                  editingCustomer = customer
                  showFormDialog = true
                }) {
                  Icon(Icons.Default.Edit, contentDescription = strings.editCustomer)
                }
                IconButton(onClick = { deletingCustomer = customer }) {
                  Icon(Icons.Default.Delete, contentDescription = strings.deleteCustomer, tint = sem.danger.content)
                }
              }
            }
          }
        }
      }
    }
  }

  if (showFormDialog) {
    CustomerFormDialog(
      existing = editingCustomer,
      onDismiss = { showFormDialog = false },
      onSave = { name, phone, email, address, notes ->
        onSaveCustomer(editingCustomer?.id, name, phone, email, address, notes) {
          showFormDialog = false
        }
      },
    )
  }

  deletingCustomer?.let { target ->
    ConfirmDestructiveDialog(
      title = strings.deleteCustomer,
      message = strings.deleteCustomerConfirm,
      confirmLabel = strings.delete,
      onConfirm = {
        onDeleteCustomer(target.id)
        deletingCustomer = null
      },
      onDismiss = { deletingCustomer = null },
    )
  }
}

@Composable
fun CustomerFormDialog(
  existing: CustomerEntity?,
  onDismiss: () -> Unit,
  onSave: (fullName: String, phone: String, email: String, address: String, notes: String) -> Unit,
) {
  val strings = LocalAppStrings.current
  var fullName by remember(existing) { mutableStateOf(existing?.fullName ?: "") }
  var phone by remember(existing) { mutableStateOf(existing?.phoneNumber ?: "") }
  var email by remember(existing) { mutableStateOf(existing?.email ?: "") }
  var address by remember(existing) { mutableStateOf(existing?.address ?: "") }
  var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
  var nameError by remember { mutableStateOf(false) }
  var phoneError by remember { mutableStateOf(false) }
  var emailError by remember { mutableStateOf(false) }

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = MaterialTheme.shapes.large,
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Column(
        modifier = Modifier
          .verticalScroll(rememberScrollState())
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = if (existing == null) strings.addCustomer else strings.editCustomer,
          style = MaterialTheme.typography.titleLarge,
        )

        OutlinedTextField(
          value = fullName,
          onValueChange = {
            fullName = it
            nameError = false
          },
          label = { Text(strings.customerFullName) },
          isError = nameError,
          supportingText = if (nameError) { { Text(strings.requiredFieldError) } } else null,
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("customer_name_input"),
        )

        OutlinedTextField(
          value = phone,
          onValueChange = {
            phone = it
            phoneError = false
          },
          label = { Text(strings.customerPhone) },
          isError = phoneError,
          supportingText = if (phoneError) { { Text(strings.requiredFieldError) } } else null,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("customer_phone_input"),
        )

        OutlinedTextField(
          value = email,
          onValueChange = {
            email = it
            emailError = false
          },
          label = { Text(strings.customerEmail) },
          isError = emailError,
          supportingText = if (emailError) { { Text(strings.errorGeneric) } } else null,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("customer_email_input"),
        )

        OutlinedTextField(
          value = address,
          onValueChange = { address = it },
          label = { Text(strings.customerAddress) },
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text(strings.customerNotes) },
          shape = RoundedCornerShape(12.dp),
          minLines = 2,
          modifier = Modifier.fillMaxWidth(),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
        ) {
          TextButton(onClick = onDismiss) { Text(strings.cancel) }
          Spacer(Modifier.width(8.dp))
          Button(
            onClick = {
              val nErr = fullName.trim().isEmpty()
              val pErr = phone.trim().isEmpty()
              val trimmedEmail = email.trim()
              val eErr = trimmedEmail.isNotEmpty() && (!trimmedEmail.contains("@") || !trimmedEmail.contains("."))
              nameError = nErr
              phoneError = pErr
              emailError = eErr
              if (!nErr && !pErr && !eErr) {
                onSave(fullName, phone, email, address, notes)
              }
            },
            modifier = Modifier.testTag("save_customer_button"),
          ) {
            Text(strings.save)
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomerDetailScreen(
  customerId: String,
  state: FixFlowUiState,
  onBack: () -> Unit,
  onOpenOrder: (String) -> Unit,
  onCreateOrderForCustomer: (String) -> Unit,
  onSaveCustomer: (
    existingId: String?,
    fullName: String,
    phoneNumber: String,
    email: String,
    address: String,
    notes: String,
    onDone: () -> Unit,
  ) -> Unit,
  onDeleteCustomer: (String) -> Unit,
) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  val isArabic = state.settings.languageCode == "ar"
  val customer = state.customers.firstOrNull { it.id == customerId }
  var showEditDialog by remember { mutableStateOf(false) }
  var showDeleteDialog by remember { mutableStateOf(false) }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        title = { Text(customer?.fullName ?: strings.customersTitle) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close)
          }
        },
        actions = {
          if (customer != null) {
            IconButton(onClick = { showEditDialog = true }) {
              Icon(Icons.Default.Edit, contentDescription = strings.editCustomer)
            }
            IconButton(onClick = { showDeleteDialog = true }) {
              Icon(Icons.Default.Delete, contentDescription = strings.deleteCustomer, tint = sem.danger.content)
            }
          }
        },
      )
    },
  ) { innerPadding ->
    if (customer == null) {
      Column(modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp)) {
        Text(strings.noSearchResults)
      }
      return@Scaffold
    }

    val history = remember(state.statusHistory, state.orders, customer.id) {
      state.orders.filter { it.customerId == customer.id }
    }
    val validOrders = remember(history) { history.filter { it.status != RepairStatus.CANCELLED } }
    val totalBilled = remember(validOrders) { validOrders.sumOf { it.totalAmountCents } }
    val balanceDue = remember(validOrders) { validOrders.sumOf { it.remainingBalanceCents } }
    val initials = customer.fullName
      .trim()
      .split(Regex("\\s+"))
      .take(2)
      .mapNotNull { it.firstOrNull()?.uppercaseChar() }
      .joinToString("")
      .ifEmpty { "?" }

    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding),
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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              Box(
                modifier = Modifier
                  .size(50.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = initials,
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.secondary,
                )
              }
              Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(customer.fullName, style = MaterialTheme.typography.headlineSmall)
                  if (customer.isDemo) DemoBadge()
                }
                Text(
                  text = "ID: ${customer.id.take(12)}",
                  style = MaterialTheme.typography.labelSmall.tabular(),
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
              Spacer(Modifier.width(8.dp))
              Text(customer.phoneNumber, style = MaterialTheme.typography.bodyLarge.tabular())
            }
            if (customer.email.isNotBlank()) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.MailOutline, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(8.dp))
                Text(customer.email, style = MaterialTheme.typography.bodyMedium)
              }
            }
            if (customer.address.isNotBlank()) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                Spacer(Modifier.width(8.dp))
                Text(customer.address, style = MaterialTheme.typography.bodyMedium)
              }
            }
            if (customer.notes.isNotBlank()) {
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  customer.notes,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(10.dp),
                )
              }
            }
            Text(
              text = DateFormats.formatDateTime(customer.createdAt),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      item {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Card(
            modifier = Modifier.weight(1f),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = MaterialTheme.shapes.medium,
          ) {
            Column(modifier = Modifier.padding(14.dp)) {
              Text(strings.customerTotalSpent, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Spacer(Modifier.height(4.dp))
              Text(
                CurrencyFormatter.format(totalBilled, state.settings.currencyCode, isArabic),
                style = MaterialTheme.typography.titleMedium.tabular(),
                fontWeight = FontWeight.Bold,
              )
            }
          }
          Card(
            modifier = Modifier.weight(1f),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = MaterialTheme.shapes.medium,
          ) {
            Column(modifier = Modifier.padding(14.dp)) {
              Text(strings.customerBalanceDue, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Spacer(Modifier.height(4.dp))
              Text(
                CurrencyFormatter.format(balanceDue, state.settings.currencyCode, isArabic),
                style = MaterialTheme.typography.titleMedium.tabular(),
                color = if (balanceDue > 0L) sem.danger.content else sem.success.content,
                fontWeight = FontWeight.Bold,
              )
            }
          }
        }
      }

      item {
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(strings.customerRepairHistory, style = MaterialTheme.typography.titleMedium)
          OutlinedButton(onClick = { onCreateOrderForCustomer(customer.id) }, shape = RoundedCornerShape(10.dp)) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(strings.newRepairOrder)
          }
        }
      }

      if (history.isEmpty()) {
        item {
          Text(
            strings.emptyOrdersTitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        items(history, key = { it.id }) { order ->
          Card(
            onClick = { onOpenOrder(order.id) },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            shape = MaterialTheme.shapes.medium,
          ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(order.orderNumber, style = MaterialTheme.typography.titleSmall.tabular(), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                StatusBadge(order.status)
              }
              Text("${order.deviceManufacturer} ${order.deviceModel}", style = MaterialTheme.typography.titleMedium)
              Text(order.reportedProblem, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(DateFormats.formatShort(order.dateReceived), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                  CurrencyFormatter.format(order.totalAmountCents, state.settings.currencyCode, isArabic),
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

  if (showEditDialog && customer != null) {
    CustomerFormDialog(
      existing = customer,
      onDismiss = { showEditDialog = false },
      onSave = { name, phone, email, address, notes ->
        onSaveCustomer(customer.id, name, phone, email, address, notes) {
          showEditDialog = false
        }
      },
    )
  }

  if (showDeleteDialog && customer != null) {
    ConfirmDestructiveDialog(
      title = strings.deleteCustomer,
      message = strings.deleteCustomerConfirm,
      confirmLabel = strings.delete,
      onConfirm = {
        onDeleteCustomer(customer.id)
        showDeleteDialog = false
        onBack()
      },
      onDismiss = { showDeleteDialog = false },
    )
  }
}
