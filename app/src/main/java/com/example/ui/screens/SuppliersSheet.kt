package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.local.SupplierEntity
import com.example.i18n.LocalAppStrings
import com.example.ui.components.ConfirmDestructiveDialog
import com.example.ui.theme.fixFlowSemanticColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuppliersDirectorySheet(
  suppliers: List<SupplierEntity>,
  isArabic: Boolean,
  onDismiss: () -> Unit,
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
  ) -> Unit,
  onDeleteSupplier: (String) -> Unit,
) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  var showForm by remember { mutableStateOf(false) }
  var editingSupplier by remember { mutableStateOf<SupplierEntity?>(null) }
  var deletingSupplier by remember { mutableStateOf<SupplierEntity?>(null) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp)
        .testTag("suppliers_sheet"),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Default.LocalShipping, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
          Text(strings.suppliersTitle, style = MaterialTheme.typography.titleLarge)
        }
        Button(
          onClick = {
            editingSupplier = null
            showForm = true
          },
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.testTag("add_supplier_button"),
        ) {
          Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text(strings.addSupplier)
        }
      }
      Spacer(Modifier.height(12.dp))

      if (suppliers.isEmpty()) {
        Text(
          text = strings.noSuppliersYet,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 24.dp),
        )
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().height(360.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(suppliers, key = { it.id }) { sup ->
            Card(
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              shape = MaterialTheme.shapes.medium,
              modifier = Modifier.fillMaxWidth().testTag("supplier_card_${sup.id}"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                  Text(sup.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                  val details = buildList {
                    if (sup.contactPerson.isNotBlank()) add(sup.contactPerson)
                    if (sup.phoneNumber.isNotBlank()) add(sup.phoneNumber)
                    if (sup.email.isNotBlank()) add(sup.email)
                  }.joinToString(" • ")
                  if (details.isNotBlank()) {
                    Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  }
                  Text(
                    text = if (isArabic) "${strings.supplierLeadTimeDays}: ${sup.leadTimeDays}" else "${strings.supplierLeadTimeDays}: ${sup.leadTimeDays}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                  )
                }
                Row {
                  IconButton(
                    onClick = {
                      editingSupplier = sup
                      showForm = true
                    },
                  ) {
                    Icon(Icons.Default.Edit, contentDescription = strings.edit)
                  }
                  IconButton(onClick = { deletingSupplier = sup }) {
                    Icon(Icons.Default.Delete, contentDescription = strings.delete, tint = sem.danger.content)
                  }
                }
              }
            }
          }
        }
      }
      Spacer(Modifier.height(16.dp))
    }
  }

  if (showForm) {
    SupplierFormDialog(
      existing = editingSupplier,
      onDismiss = { showForm = false },
      onSave = { name, contact, phone, email, address, leadDays, notes, onError ->
        onSaveSupplier(
          editingSupplier?.id,
          name,
          contact,
          phone,
          email,
          address,
          leadDays,
          notes,
          { showForm = false },
          onError,
        )
      },
    )
  }

  deletingSupplier?.let { target ->
    ConfirmDestructiveDialog(
      title = strings.delete,
      message = strings.deleteSupplierConfirm,
      confirmLabel = strings.delete,
      onConfirm = {
        onDeleteSupplier(target.id)
        deletingSupplier = null
      },
      onDismiss = { deletingSupplier = null },
    )
  }
}

@Composable
private fun SupplierFormDialog(
  existing: SupplierEntity?,
  onDismiss: () -> Unit,
  onSave: (
    name: String,
    contactPerson: String,
    phoneNumber: String,
    email: String,
    address: String,
    leadTimeDays: Int,
    notes: String,
    onError: (String) -> Unit,
  ) -> Unit,
) {
  val strings = LocalAppStrings.current
  var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
  var contact by remember(existing) { mutableStateOf(existing?.contactPerson ?: "") }
  var phone by remember(existing) { mutableStateOf(existing?.phoneNumber ?: "") }
  var email by remember(existing) { mutableStateOf(existing?.email ?: "") }
  var address by remember(existing) { mutableStateOf(existing?.address ?: "") }
  var leadDaysText by remember(existing) { mutableStateOf((existing?.leadTimeDays ?: 3).toString()) }
  var notes by remember(existing) { mutableStateOf(existing?.notes ?: "") }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  Dialog(onDismissRequest = onDismiss) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface) {
      Column(
        modifier = Modifier
          .verticalScroll(rememberScrollState())
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(if (existing == null) strings.addSupplier else strings.editSupplier, style = MaterialTheme.typography.titleLarge)

        OutlinedTextField(
          value = name,
          onValueChange = { name = it; errorMsg = null },
          label = { Text("${strings.supplierName.removeSuffix(" (Optional)").removeSuffix(" (اختياري)")} *") },
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("supplier_name_input"),
        )
        OutlinedTextField(
          value = contact,
          onValueChange = { contact = it },
          label = { Text(strings.supplierContact) },
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("supplier_contact_input"),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text(strings.shopPhone) },
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("supplier_phone_input"),
          )
          OutlinedTextField(
            value = leadDaysText,
            onValueChange = { leadDaysText = it; errorMsg = null },
            label = { Text(strings.supplierLeadTimeDays) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("supplier_lead_days_input"),
          )
        }
        OutlinedTextField(
          value = email,
          onValueChange = { email = it; errorMsg = null },
          label = { Text(strings.shopEmail) },
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = address,
          onValueChange = { address = it },
          label = { Text(strings.shopAddress) },
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text(strings.customerNotes) },
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        errorMsg?.let { message ->
          Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          TextButton(onClick = onDismiss) { Text(strings.cancel) }
          Spacer(Modifier.width(8.dp))
          Button(
            onClick = {
              val days = leadDaysText.trim().toIntOrNull()
              when {
                name.trim().isEmpty() -> errorMsg = strings.requiredFieldError
                days == null || days < 0 -> errorMsg = strings.invalidNumberError
                else -> onSave(name, contact, phone, email, address, days, notes) { errorMsg = it }
              }
            },
            modifier = Modifier.testTag("save_supplier_button"),
          ) {
            Text(strings.save)
          }
        }
      }
    }
  }
}
