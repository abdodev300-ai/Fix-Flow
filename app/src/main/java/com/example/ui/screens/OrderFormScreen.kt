package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.CurrencyFormatter
import com.example.domain.DeviceCategory
import com.example.domain.FinancialCalculator
import com.example.domain.IntakeCheckItem
import com.example.domain.LiabilityShieldCodec
import com.example.domain.PreRepairRiskLevel
import com.example.i18n.LocalAppStrings
import com.example.ui.FixFlowUiState
import com.example.ui.VisionOrderPrefill
import com.example.ui.components.EnterpriseLedgerRow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OrderFormScreen(
  existingOrderId: String?,
  preselectedCustomerId: String?,
  visionPrefill: VisionOrderPrefill? = null,
  state: FixFlowUiState,
  onBack: () -> Unit,
  onCopyPhoto: suspend (Uri) -> String?,
  onQuickAddCustomer: (
    fullName: String,
    phoneNumber: String,
    email: String,
    address: String,
    notes: String,
    onCreated: (String) -> Unit,
  ) -> Unit,
  onCreateOrder: (
    customerId: String,
    deviceCategory: String,
    deviceManufacturer: String,
    deviceModel: String,
    serialOrImei: String,
    reportedProblem: String,
    diagnosticNotes: String,
    conditionAtIntake: String,
    intakeChecklistJson: String,
    photoUrisJson: String,
    technicianName: String,
    warrantyDays: Int,
    estimatedCostCents: Long,
    laborCostCents: Long,
    discountCents: Long,
    taxRatePercent: Double,
    expectedCompletionDate: Long?,
    onSuccess: (String) -> Unit,
  ) -> Unit,
  onUpdateOrder: (
    orderId: String,
    deviceCategory: String,
    deviceManufacturer: String,
    deviceModel: String,
    serialOrImei: String,
    reportedProblem: String,
    diagnosticNotes: String,
    conditionAtIntake: String,
    intakeChecklistJson: String,
    photoUrisJson: String,
    technicianName: String,
    warrantyDays: Int,
    estimatedCostCents: Long,
    laborCostCents: Long,
    discountCents: Long,
    taxRatePercent: Double,
    expectedCompletionDate: Long?,
    onSuccess: (String) -> Unit,
  ) -> Unit,
) {
  val strings = LocalAppStrings.current
  val isArabic = state.settings.languageCode == "ar"
  val existing = existingOrderId?.let { id -> state.orders.firstOrNull { it.id == id } }
  val scope = rememberCoroutineScope()

  var selectedCustomerId by remember(existing, preselectedCustomerId) {
    mutableStateOf(existing?.customerId ?: preselectedCustomerId ?: state.customers.firstOrNull()?.id ?: "")
  }
  var customerDropdownExpanded by remember { mutableStateOf(false) }
  var showQuickCustomerDialog by remember { mutableStateOf(false) }

  var category by remember(existing, visionPrefill) { mutableStateOf(existing?.deviceCategory ?: visionPrefill?.deviceCategory ?: DeviceCategory.PHONE.name) }
  var manufacturer by remember(existing, visionPrefill) { mutableStateOf(existing?.deviceManufacturer ?: visionPrefill?.manufacturer.orEmpty()) }
  var model by remember(existing, visionPrefill) { mutableStateOf(existing?.deviceModel ?: visionPrefill?.model.orEmpty()) }
  var serialOrImei by remember(existing) { mutableStateOf(existing?.serialOrImei ?: "") }
  var problem by remember(existing, visionPrefill) { mutableStateOf(existing?.reportedProblem ?: visionPrefill?.reportedProblem.orEmpty()) }
  var diagnosticNotes by remember(existing, visionPrefill) { mutableStateOf(existing?.diagnosticNotes ?: visionPrefill?.diagnosticNotes.orEmpty()) }
  var conditionAtIntake by remember(existing) { mutableStateOf(existing?.conditionAtIntake ?: "") }

  val initialChecklist = remember(existing) {
    val map = mutableMapOf<String, Boolean>()
    runCatching {
      val obj = JSONObject(existing?.intakeChecklistJson ?: "{}")
      IntakeCheckItem.entries.forEach { item ->
        map[item.key] = obj.optBoolean(item.key, false)
      }
    }
    map
  }
  val checklistState = remember(existing) {
    mutableStateMapOf<String, Boolean>().apply { putAll(initialChecklist) }
  }
  val initialShield = remember(existing) {
    LiabilityShieldCodec.decodeFromIntakeChecklistJson(existing?.intakeChecklistJson)
  }
  var riskLevel by remember(existing) { mutableStateOf(initialShield.riskLevel) }
  var cosmeticNotes by remember(existing) { mutableStateOf(initialShield.preExistingCosmeticNotes) }
  var backupAck by remember(existing) { mutableStateOf(initialShield.dataBackupAcknowledged) }
  var highRiskAck by remember(existing) { mutableStateOf(initialShield.highRiskAcknowledged) }

  val initialPhotos = remember(existing, visionPrefill) {
    val list = mutableListOf<String>()
    runCatching {
      val arr = JSONArray(existing?.photoUrisJson ?: "[]")
      for (i in 0 until arr.length()) list.add(arr.getString(i))
    }
    val prefillPhoto = visionPrefill?.copiedPhotoPath
    if (existing == null && !prefillPhoto.isNullOrBlank()) {
      list.add(prefillPhoto)
    }
    list
  }
  var photoPaths by remember(existing, visionPrefill) { mutableStateOf(initialPhotos.toList()) }

  val technicians = remember(state.settings.techniciansCsv) {
    state.settings.techniciansCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf("Lead Tech") }
  }
  var selectedTech by remember(existing) { mutableStateOf(existing?.technicianName ?: technicians.first()) }
  var warrantyText by remember(existing) {
    mutableStateOf((existing?.warrantyDays ?: state.settings.defaultWarrantyDays).toString())
  }
  var expectedDaysText by remember(existing) {
    mutableStateOf(
      if (existing?.expectedCompletionDate != null) {
        val diff = ((existing.expectedCompletionDate - existing.dateReceived) / 86_400_000L).toInt()
        diff.coerceIn(0, 365).toString()
      } else "2",
    )
  }

  var estimatedText by remember(existing, visionPrefill) {
    mutableStateOf(
      when {
        existing != null -> FinancialCalculator.centsToEditableString(existing.estimatedCostCents)
        visionPrefill != null && visionPrefill.estimatedCostCents > 0L ->
          FinancialCalculator.centsToEditableString(visionPrefill.estimatedCostCents)
        else -> "0.00"
      },
    )
  }
  var laborText by remember(existing) {
    mutableStateOf(if (existing != null) FinancialCalculator.centsToEditableString(existing.laborCostCents) else "0.00")
  }
  var discountText by remember(existing) {
    mutableStateOf(if (existing != null) FinancialCalculator.centsToEditableString(existing.discountCents) else "0.00")
  }
  var taxEnabled by remember(existing) {
    mutableStateOf(existing?.let { it.taxRatePercent > 0.0 } ?: state.settings.taxEnabledByDefault)
  }
  var taxRateText by remember(existing) {
    mutableStateOf((existing?.taxRatePercent ?: state.settings.defaultTaxRatePercent).toString())
  }

  var customerError by remember { mutableStateOf(false) }
  var manufacturerError by remember { mutableStateOf(false) }
  var modelError by remember { mutableStateOf(false) }
  var problemError by remember { mutableStateOf(false) }
  var formErrorText by remember { mutableStateOf<String?>(null) }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        val copiedPath = onCopyPhoto(uri)
        if (copiedPath != null) {
          photoPaths = photoPaths + copiedPath
        }
      }
    }
  }

  val partsCostCents = existing?.partsCostCents ?: 0L
  val parsedLabor = FinancialCalculator.parseMajorUnitsToCents(laborText) ?: 0L
  val parsedDiscount = FinancialCalculator.parseMajorUnitsToCents(discountText) ?: 0L
  val parsedTaxRate = if (taxEnabled) (taxRateText.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0) else 0.0
  val liveBreakdown = FinancialCalculator.calculateBreakdown(parsedLabor, partsCostCents, parsedDiscount, parsedTaxRate)

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        title = {
          Text(
            text = if (existing == null) strings.newRepairOrder else "${strings.editOrder} ${existing.orderNumber}",
            style = MaterialTheme.typography.titleLarge,
          )
        },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.close)
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      FormSectionCard(
        title = strings.selectCustomer.removeSuffix(" *"),
        icon = Icons.Default.Person,
      ) {
        val selectedCustomer = state.customers.firstOrNull { it.id == selectedCustomerId }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ExposedDropdownMenuBox(
            expanded = customerDropdownExpanded && existing == null,
            onExpandedChange = { if (existing == null) customerDropdownExpanded = !customerDropdownExpanded },
            modifier = Modifier.weight(1f),
          ) {
            OutlinedTextField(
              value = selectedCustomer?.let { "${it.fullName} (${it.phoneNumber})" } ?: "",
              onValueChange = {},
              readOnly = true,
              enabled = existing == null,
              label = { Text(strings.selectCustomer) },
              isError = customerError,
              trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerDropdownExpanded) },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
                .testTag("order_customer_dropdown"),
            )
            ExposedDropdownMenu(
              expanded = customerDropdownExpanded,
              onDismissRequest = { customerDropdownExpanded = false },
            ) {
              state.customers.forEach { c ->
                DropdownMenuItem(
                  text = { Text("${c.fullName} • ${c.phoneNumber}") },
                  onClick = {
                    selectedCustomerId = c.id
                    customerError = false
                    customerDropdownExpanded = false
                  },
                )
              }
            }
          }

          if (existing == null) {
            OutlinedButton(
              onClick = { showQuickCustomerDialog = true },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.height(54.dp).testTag("order_quick_add_customer"),
            ) {
              Icon(Icons.Default.PersonAdd, contentDescription = strings.addCustomer)
            }
          }
        }
      }

      FormSectionCard(
        title = strings.deviceCategory,
        icon = Icons.Default.Devices,
      ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          DeviceCategory.entries.forEach { cat ->
            FilterChip(
              selected = category == cat.name,
              onClick = { category = cat.name },
              label = { Text(cat.label(isArabic)) },
            )
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = manufacturer,
            onValueChange = { manufacturer = it; manufacturerError = false },
            label = { Text(strings.manufacturer) },
            isError = manufacturerError,
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("order_manufacturer_input"),
          )
          OutlinedTextField(
            value = model,
            onValueChange = { model = it; modelError = false },
            label = { Text(strings.model) },
            isError = modelError,
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("order_model_input"),
          )
        }

        OutlinedTextField(
          value = serialOrImei,
          onValueChange = { serialOrImei = it },
          label = { Text(strings.serialOrImei) },
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("order_imei_input"),
        )
      }

      FormSectionCard(
        title = strings.reportedProblem.removeSuffix(" *"),
        icon = Icons.Default.Build,
      ) {
        OutlinedTextField(
          value = problem,
          onValueChange = { problem = it; problemError = false },
          label = { Text(strings.reportedProblem) },
          isError = problemError,
          shape = RoundedCornerShape(12.dp),
          minLines = 2,
          modifier = Modifier.fillMaxWidth().testTag("order_problem_input"),
        )

        OutlinedTextField(
          value = conditionAtIntake,
          onValueChange = { conditionAtIntake = it },
          label = { Text(strings.conditionAtIntake) },
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
          value = diagnosticNotes,
          onValueChange = { diagnosticNotes = it },
          label = { Text(strings.diagnosticNotes) },
          shape = RoundedCornerShape(12.dp),
          minLines = 2,
          modifier = Modifier.fillMaxWidth(),
        )
      }

      FormSectionCard(
        title = strings.intakeChecklist,
        icon = Icons.Default.Checklist,
      ) {
        IntakeCheckItem.entries.forEach { item ->
          val checked = checklistState[item.key] == true
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(8.dp))
              .clickable { checklistState[item.key] = !checked }
              .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Checkbox(checked = checked, onCheckedChange = { checklistState[item.key] = it })
            Text(item.label(isArabic), style = MaterialTheme.typography.bodyMedium)
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(strings.devicePhotos, style = MaterialTheme.typography.titleSmall)
          OutlinedButton(
            onClick = {
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
              )
            },
            shape = RoundedCornerShape(10.dp),
          ) {
            Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.addPhoto)
          }
        }
        if (photoPaths.isNotEmpty()) {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(photoPaths) { path ->
              Box(modifier = Modifier.size(84.dp)) {
                AsyncImage(
                  model = File(path),
                  contentDescription = strings.devicePhotos,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(10.dp)),
                )
                IconButton(
                  onClick = { photoPaths = photoPaths - path },
                  modifier = Modifier.align(Alignment.TopEnd).size(24.dp),
                ) {
                  Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)) {
                    Icon(Icons.Default.Close, contentDescription = strings.delete, modifier = Modifier.size(16.dp))
                  }
                }
              }
            }
          }
        }
      }

      FormSectionCard(
        title = if (isArabic) "درع المسؤولية والمخاطر المسبقة" else "Liability & Damage Shield",
        icon = Icons.Default.VerifiedUser,
      ) {
        Column(
          modifier = Modifier.testTag("liability_shield_form_section"),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = if (isArabic) "تقييم مخاطرة ما قبل الصيانة" else "Pre-Repair Risk Assessment",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            PreRepairRiskLevel.entries.forEach { level ->
              FilterChip(
                selected = riskLevel == level,
                onClick = { riskLevel = level },
                label = { Text(level.localizedLabel(isArabic)) },
                modifier = Modifier.testTag("liability_risk_chip_${level.name}"),
              )
            }
          }
          Text(
            text = riskLevel.localizedSummary(isArabic),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = cosmeticNotes,
            onValueChange = { cosmeticNotes = it },
            label = {
              Text(
                if (isArabic) {
                  "ملاحظات الأضرار الظاهرية المسبقة"
                } else {
                  "Pre-Existing Cosmetic Damage Notes"
                },
              )
            },
            shape = RoundedCornerShape(12.dp),
            minLines = 2,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("liability_cosmetic_notes_input"),
          )
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(8.dp))
              .clickable { backupAck = !backupAck }
              .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Checkbox(
              checked = backupAck,
              onCheckedChange = { backupAck = it },
              modifier = Modifier.testTag("liability_backup_ack_checkbox"),
            )
            Text(
              text = if (isArabic) {
                "تم إقرار العميل بمسؤولية النسخ الاحتياطي للبيانات"
              } else {
                "Customer acknowledged data backup responsibility"
              },
              style = MaterialTheme.typography.bodyMedium,
            )
          }
          if (riskLevel.requiresExplicitRiskAck) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { highRiskAck = !highRiskAck }
              .padding(vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(
                checked = highRiskAck,
                onCheckedChange = { highRiskAck = it },
                modifier = Modifier.testTag("liability_high_risk_ack_checkbox"),
              )
              Text(
                text = if (isArabic) {
                  "تم إقرار العميل بمخاطر الفك/الصيانة العالية"
                } else {
                  "Customer acknowledged high-risk repair disclosure"
                },
                style = MaterialTheme.typography.bodyMedium,
              )
            }
          }
        }
      }

      FormSectionCard(
        title = strings.technician,
        icon = Icons.Default.Engineering,
      ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          technicians.forEach { tech ->
            FilterChip(
              selected = selectedTech == tech,
              onClick = { selectedTech = tech },
              label = { Text(tech) },
            )
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = warrantyText,
            onValueChange = { warrantyText = it; formErrorText = null },
            label = { Text(strings.warrantyDays) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("order_warranty_input"),
          )
          OutlinedTextField(
            value = expectedDaysText,
            onValueChange = { expectedDaysText = it; formErrorText = null },
            label = { Text("${strings.expectedCompletion} ${if (isArabic) "(+أيام)" else "(+days)"}") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("order_expected_days_input"),
          )
        }
      }

      FormSectionCard(
        title = strings.quotationAndInvoice,
        icon = Icons.Default.Payments,
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = estimatedText,
            onValueChange = { estimatedText = it },
            label = { Text(strings.estimatedCost) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("order_estimated_input"),
          )
          OutlinedTextField(
            value = laborText,
            onValueChange = { laborText = it },
            label = { Text(strings.laborCost) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("order_labor_input"),
          )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
          OutlinedTextField(
            value = discountText,
            onValueChange = { discountText = it },
            label = { Text(strings.discount) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.weight(1f).testTag("order_discount_input"),
          )
          OutlinedTextField(
            value = taxRateText,
            onValueChange = { taxRateText = it },
            enabled = taxEnabled,
            label = { Text("${strings.tax} (%)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(strings.tax, style = MaterialTheme.typography.bodyMedium)
          Switch(checked = taxEnabled, onCheckedChange = { taxEnabled = it })
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        EnterpriseLedgerRow(
          label = strings.partsCost,
          value = CurrencyFormatter.format(liveBreakdown.partsCents, state.settings.currencyCode, isArabic),
        )
        EnterpriseLedgerRow(
          label = strings.totalAmount,
          value = CurrencyFormatter.format(liveBreakdown.totalAmountCents, state.settings.currencyCode, isArabic),
          bold = true,
          valueColor = MaterialTheme.colorScheme.secondary,
        )
      }

      formErrorText?.let { message ->
        Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
      }

      Button(
        onClick = {
          val cErr = selectedCustomerId.isBlank()
          val mErr = manufacturer.trim().isEmpty()
          val moErr = model.trim().isEmpty()
          val pErr = problem.trim().isEmpty()
          customerError = cErr
          manufacturerError = mErr
          modelError = moErr
          problemError = pErr

          val estCents = FinancialCalculator.parseMajorUnitsToCents(estimatedText)
          val labCents = FinancialCalculator.parseMajorUnitsToCents(laborText)
          val discCents = FinancialCalculator.parseMajorUnitsToCents(discountText)
          val warranty = warrantyText.trim().ifEmpty { "0" }.toIntOrNull()
          val expectedDays = expectedDaysText.trim().ifEmpty { "0" }.toIntOrNull()
          val taxRateValid = !taxEnabled || (taxRateText.toDoubleOrNull()?.let { !it.isNaN() && it in 0.0..100.0 } == true)
          if (estCents == null || labCents == null || discCents == null ||
            warranty == null || warranty < 0 ||
            expectedDays == null || expectedDays !in 0..365 ||
            !taxRateValid
          ) {
            formErrorText = strings.invalidNumberError
            return@Button
          }
          if (cErr || mErr || moErr || pErr) {
            formErrorText = strings.requiredFieldError
            return@Button
          }

          val rawChecklistJson = JSONObject().apply {
            checklistState.forEach { (k, v) -> put(k, v) }
          }.toString()
          val updatedShield = initialShield.copy(
            riskLevel = riskLevel,
            preExistingCosmeticNotes = cosmeticNotes.trim(),
            dataBackupAcknowledged = backupAck,
            highRiskAcknowledged = if (riskLevel.requiresExplicitRiskAck) highRiskAck else false,
          )
          val checklistJson = LiabilityShieldCodec.mergeIntoIntakeChecklistJson(
            existingJson = rawChecklistJson,
            shield = updatedShield,
          )
          val photosJson = JSONArray().apply {
            photoPaths.forEach { put(it) }
          }.toString()
          val baseDate = existing?.dateReceived ?: System.currentTimeMillis()
          val expectedDate = baseDate + expectedDays * 86_400_000L

          if (existing == null) {
            onCreateOrder(
              selectedCustomerId,
              category,
              manufacturer,
              model,
              serialOrImei,
              problem,
              diagnosticNotes,
              conditionAtIntake,
              checklistJson,
              photosJson,
              selectedTech,
              warranty,
              estCents,
              labCents,
              discCents,
              parsedTaxRate,
              expectedDate,
            ) {}
          } else {
            onUpdateOrder(
              existing.id,
              category,
              manufacturer,
              model,
              serialOrImei,
              problem,
              diagnosticNotes,
              conditionAtIntake,
              checklistJson,
              photosJson,
              selectedTech,
              warranty,
              estCents,
              labCents,
              discCents,
              parsedTaxRate,
              expectedDate,
            ) {}
          }
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp)
          .testTag("save_order_button"),
      ) {
        Text(strings.save, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
      }
      Spacer(Modifier.height(24.dp))
    }
  }

  if (showQuickCustomerDialog) {
    CustomerFormDialog(
      existing = null,
      onDismiss = { showQuickCustomerDialog = false },
      onSave = { name, phone, email, address, notes ->
        onQuickAddCustomer(name, phone, email, address, notes) { newId ->
          selectedCustomerId = newId
          customerError = false
          showQuickCustomerDialog = false
        }
      },
    )
  }
}

@Composable
private fun FormSectionCard(
  title: String,
  icon: ImageVector,
  content: @Composable () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
          modifier = Modifier
            .size(28.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
      content()
    }
  }
}
