package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.cloud.GoogleAuthUiState
import com.example.cloud.WorkshopAccountDoc
import com.example.cloud.openAddGoogleAccountSettings
import com.example.data.local.ShopSettingsEntity
import com.example.domain.SupportedCurrency
import com.example.domain.TaxCompliancePreset
import com.example.i18n.LocalAppStrings
import com.example.i18n.SupportedLanguage
import com.example.security.StaffRole
import com.example.ui.CloudSyncUiState
import com.example.ui.FixFlowUiState
import com.example.ui.components.DateFormats
import com.example.ui.components.EnterpriseAlertStrip
import com.example.ui.components.EnterprisePageHeader
import com.example.ui.components.FixFlowLogo
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.theme.fixFlowSemanticColors
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  state: FixFlowUiState,
  onSaveSettings: (ShopSettingsEntity, String?) -> Unit,
  onPickLogo: (Uri) -> Unit,
  onToggleLanguage: (String) -> Unit,
  onToggleDarkMode: (Boolean) -> Unit,
  onLoadDemoData: () -> Unit,
  onClearDemoData: () -> Unit,
  onExportBackupJson: suspend () -> String,
  onRestoreBackupJson: (String) -> Unit,
  onExportOrdersCsv: suspend () -> String,
  onExportCustomersCsv: suspend () -> String,
  onExportInventoryCsv: suspend () -> String,
  onShowMessage: (String) -> Unit,
  onSwitchOperator: (String?) -> Unit = {},
  onSaveStaffMember: (
    existingId: String?,
    fullName: String,
    role: StaffRole,
    phoneNumber: String,
    specialties: String,
    isActive: Boolean,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
  ) -> Unit = { _, _, _, _, _, _, _, _ -> },
  onDeleteStaffMember: (String) -> Unit = {},
  isSignedIn: Boolean = false,
  signedInUserId: String? = null,
  signedInDisplayName: String = "",
  signedInEmail: String = "",
  cloudAccount: WorkshopAccountDoc? = null,
  cloudSyncState: CloudSyncUiState = CloudSyncUiState.Idle,
  googleAuthUiState: GoogleAuthUiState = GoogleAuthUiState.Idle,
  onSignInGoogle: () -> Unit = {},
  onSwitchGoogleAccount: () -> Unit = {},
  onSignOutGoogle: () -> Unit = {},
  onSyncCloudNow: () -> Unit = {},
  onOpenEngineeringConsole: () -> Unit = {},
  onOpenHardwareBench: () -> Unit = {},
) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val s = state.settings
  val activeLang = SupportedLanguage.fromCode(s.languageCode)
  val isArabic = activeLang == SupportedLanguage.AR

  var shopName by remember(s.shopName) { mutableStateOf(s.shopName) }
  var shopAddress by remember(s.shopAddress) { mutableStateOf(s.shopAddress) }
  var shopPhone by remember(s.shopPhone) { mutableStateOf(s.shopPhone) }
  var shopEmail by remember(s.shopEmail) { mutableStateOf(s.shopEmail) }
  var taxRateText by remember(s.defaultTaxRatePercent) { mutableStateOf(s.defaultTaxRatePercent.toString()) }
  var taxEnabled by remember(s.taxEnabledByDefault) { mutableStateOf(s.taxEnabledByDefault) }
  var orderPrefix by remember(s.orderPrefix) { mutableStateOf(s.orderPrefix) }
  var invoicePrefix by remember(s.invoicePrefix) { mutableStateOf(s.invoicePrefix) }
  var warrantyDaysText by remember(s.defaultWarrantyDays) { mutableStateOf(s.defaultWarrantyDays.toString()) }
  var footerNote by remember(s.invoiceFooterNote) { mutableStateOf(s.invoiceFooterNote) }
  var techniciansCsv by remember(s.techniciansCsv) { mutableStateOf(s.techniciansCsv) }
  var settingsError by remember { mutableStateOf<String?>(null) }

  var showAboutDialog by remember { mutableStateOf(false) }
  var showLicensesDialog by remember { mutableStateOf(false) }
  var showLanguagePicker by remember { mutableStateOf(false) }

  val logoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia(),
  ) { uri -> uri?.let { onPickLogo(it) } }

  val backupExportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json"),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        runCatching {
          val json = onExportBackupJson()
          val out = context.contentResolver.openOutputStream(uri) ?: error(strings.errorGeneric)
          out.use { stream ->
            stream.write(json.toByteArray(Charsets.UTF_8))
          }
          onShowMessage(strings.exportJsonBackup)
        }.onFailure { onShowMessage(it.message ?: strings.errorGeneric) }
      }
    }
  }

  val backupImportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    if (uri != null) {
      scope.launch {
        runCatching {
          val stream = context.contentResolver.openInputStream(uri) ?: error(strings.errorGeneric)
          val raw = stream.bufferedReader().use { it.readText() }
          onRestoreBackupJson(raw)
        }.onFailure { onShowMessage(it.message ?: strings.errorGeneric) }
      }
    }
  }

  var pendingCsvType by remember { mutableStateOf<String?>(null) }
  val csvExportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("text/csv"),
  ) { uri ->
    if (uri != null && pendingCsvType != null) {
      scope.launch {
        runCatching {
          val csv = when (pendingCsvType) {
            "orders" -> onExportOrdersCsv()
            "customers" -> onExportCustomersCsv()
            else -> onExportInventoryCsv()
          }
          val out = context.contentResolver.openOutputStream(uri) ?: error(strings.errorGeneric)
          out.use { stream ->
            stream.write(csv.toByteArray(Charsets.UTF_8))
          }
          onShowMessage(if (isArabic) "تم تصدير ملف CSV بنجاح" else "CSV exported")
        }.onFailure { onShowMessage(it.message ?: strings.errorGeneric) }
      }
    }
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .testTag("settings_screen"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      EnterprisePageHeader(title = strings.settingsTitle)
    }

    item {
      SettingsSectionCard(
        title = strings.localizationAndCurrency,
        icon = Icons.Default.Language,
      ) {
        Text("${strings.languageLabel} (25)", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = activeLang == SupportedLanguage.EN,
            onClick = { onToggleLanguage("en") },
            label = { Text("English (LTR)") },
            modifier = Modifier.testTag("lang_en_chip"),
          )
          FilterChip(
            selected = activeLang == SupportedLanguage.AR,
            onClick = { onToggleLanguage("ar") },
            label = { Text("العربية (RTL)") },
            modifier = Modifier.testTag("lang_ar_chip"),
          )
        }
        val sem = fixFlowSemanticColors()
        Surface(
          onClick = { showLanguagePicker = true },
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (sem.isDark) 0.4f else 0.65f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .testTag("settings_language_picker_button"),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = activeLang.code.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${activeLang.nativeName} (${activeLang.code.uppercase()})",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "${strings.chooseLanguage25} • ${if (activeLang.isRtl) "RTL" else "LTR"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Icon(
              imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
          }
        }

        Text(strings.currencyLabel, style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          SupportedCurrency.entries.forEach { cur ->
            FilterChip(
              selected = s.currencyCode == cur.code,
              onClick = {
                onSaveSettings(s.copy(currencyCode = cur.code), "${strings.currencyLabel}: ${cur.code}")
              },
              label = { Text("${cur.code} (${if (s.languageCode == "ar") cur.arSymbol.trim() else cur.enSymbol.trim()})") },
              modifier = Modifier.testTag("currency_${cur.code}_chip"),
            )
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(strings.darkModeLabel, style = MaterialTheme.typography.bodyLarge)
          Switch(
            checked = s.darkModeEnabled,
            onCheckedChange = onToggleDarkMode,
            modifier = Modifier.testTag("dark_mode_switch"),
          )
        }
      }
    }

    item {
      StaffAndRolesCard(
        activeSession = state.activeSession,
        staffMembers = state.staffMembers,
        isArabic = isArabic,
        onSwitchOperator = onSwitchOperator,
        onSaveStaffMember = onSaveStaffMember,
        onDeleteStaffMember = onDeleteStaffMember,
      )
    }

    item {
      AuditLogSectionCard(auditLogs = state.auditLogs)
    }

    item {
      key(signedInUserId) {
        CloudSyncSectionCard(
          isArabic = isArabic,
          isSignedIn = isSignedIn,
          signedInDisplayName = signedInDisplayName,
          signedInEmail = signedInEmail,
          cloudAccount = cloudAccount,
          cloudSyncState = cloudSyncState,
          googleAuthUiState = googleAuthUiState,
          onSignInGoogle = onSignInGoogle,
          onSwitchGoogleAccount = onSwitchGoogleAccount,
          onSignOutGoogle = onSignOutGoogle,
          onSyncCloudNow = onSyncCloudNow,
          onOpenAddDeviceAccount = { openAddGoogleAccountSettings(context) },
        )
      }
    }

    item {
      SettingsSectionCard(
        title = strings.shopProfile,
        icon = Icons.Default.Storefront,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          if (s.logoUri.isNotBlank() && File(s.logoUri).exists()) {
            AsyncImage(
              model = File(s.logoUri),
              contentDescription = strings.shopLogo,
              contentScale = ContentScale.Crop,
              modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)),
            )
          } else {
            FixFlowLogo(size = 56.dp)
          }
          OutlinedButton(
            onClick = {
              logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            shape = RoundedCornerShape(10.dp),
          ) {
            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.pickLogo)
          }
        }

        OutlinedTextField(
          value = shopName,
          onValueChange = { shopName = it },
          label = { Text(strings.shopName) },
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("settings_shop_name"),
        )
        OutlinedTextField(
          value = shopPhone,
          onValueChange = { shopPhone = it },
          label = { Text(strings.shopPhone) },
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = shopEmail,
          onValueChange = { shopEmail = it },
          label = { Text(strings.shopEmail) },
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = shopAddress,
          onValueChange = { shopAddress = it },
          label = { Text(strings.shopAddress) },
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    }

    item {
      SettingsSectionCard(
        title = strings.invoiceAndTaxPrefs,
        icon = Icons.Default.Receipt,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(strings.enableTaxByDefault, style = MaterialTheme.typography.bodyMedium)
          Switch(checked = taxEnabled, onCheckedChange = { taxEnabled = it })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = taxRateText,
            onValueChange = { taxRateText = it },
            label = { Text(strings.defaultTaxRate) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = warrantyDaysText,
            onValueChange = { warrantyDaysText = it },
            label = { Text(strings.defaultWarranty) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          TaxCompliancePreset.entries.forEach { preset ->
            val currentRate = taxRateText.trim().toDoubleOrNull()
            FilterChip(
              selected = currentRate != null && kotlin.math.abs(currentRate - preset.ratePercent) < 0.01 &&
                (preset.ratePercent == 0.0 || taxEnabled),
              onClick = {
                taxRateText = preset.ratePercent.toString()
                taxEnabled = preset.ratePercent > 0.0
              },
              label = { Text(preset.shortTag) },
              modifier = Modifier.testTag("tax_preset_${preset.name}"),
            )
          }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = orderPrefix,
            onValueChange = { orderPrefix = it },
            label = { Text(strings.orderPrefix) },
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = invoicePrefix,
            onValueChange = { invoicePrefix = it },
            label = { Text(strings.invoicePrefix) },
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = techniciansCsv,
          onValueChange = { techniciansCsv = it },
          label = { Text(strings.techniciansList) },
          shape = RoundedCornerShape(12.dp),
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = footerNote,
          onValueChange = { footerNote = it },
          label = { Text(strings.invoiceFooterNote) },
          shape = RoundedCornerShape(12.dp),
          minLines = 2,
          modifier = Modifier.fillMaxWidth(),
        )

        settingsError?.let { message ->
          Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Button(
          onClick = {
            if (shopName.trim().isEmpty()) {
              settingsError = strings.requiredFieldError
              onShowMessage(strings.requiredFieldError)
              return@Button
            }
            val taxRate = taxRateText.trim().toDoubleOrNull()
            val warrantyDays = warrantyDaysText.trim().toIntOrNull()
            val cleanOrderPrefix = orderPrefix.trim().uppercase().replace(Regex("[^A-Za-z0-9-]"), "")
            val cleanInvoicePrefix = invoicePrefix.trim().uppercase().replace(Regex("[^A-Za-z0-9-]"), "")
            if (taxRate == null || taxRate.isNaN() || taxRate < 0.0 || taxRate > 100.0 ||
              warrantyDays == null || warrantyDays < 0
            ) {
              settingsError = strings.invalidNumberError
              onShowMessage(strings.invalidNumberError)
              return@Button
            }
            if (cleanOrderPrefix.isEmpty() || cleanInvoicePrefix.isEmpty()) {
              settingsError = strings.requiredFieldError
              onShowMessage(strings.requiredFieldError)
              return@Button
            }
            settingsError = null
            onSaveSettings(
              s.copy(
                shopName = shopName.trim(),
                shopAddress = shopAddress.trim(),
                shopPhone = shopPhone.trim(),
                shopEmail = shopEmail.trim(),
                defaultTaxRatePercent = taxRate,
                taxEnabledByDefault = taxEnabled,
                orderPrefix = cleanOrderPrefix.take(10),
                invoicePrefix = cleanInvoicePrefix.take(10),
                defaultWarrantyDays = warrantyDays,
                invoiceFooterNote = footerNote.trim(),
                techniciansCsv = techniciansCsv.trim().ifBlank { "Lead Tech" },
                onboardingCompleted = true,
              ),
              strings.save,
            )
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_settings_button"),
        ) {
          Text(strings.save, fontWeight = FontWeight.SemiBold)
        }
      }
    }

    item {
      SettingsSectionCard(
        title = strings.backupAndExport,
        icon = Icons.Default.Backup,
      ) {
        EnterpriseAlertStrip(
          icon = Icons.Default.Security,
          text = strings.localBackupNotice,
          token = sem.warning,
        )
        s.lastBackupAt?.let { lastAt ->
          Text(
            text = if (isArabic) {
              "آخر نسخة احتياطية: ${DateFormats.formatDateTime(lastAt)}"
            } else {
              "Last backup: ${DateFormats.formatDateTime(lastAt)}"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = { backupExportLauncher.launch("fixflow_backup_${System.currentTimeMillis()}.json") },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).testTag("export_backup_button"),
          ) {
            Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.exportJsonBackup)
          }
          OutlinedButton(
            onClick = { backupImportLauncher.launch(arrayOf("application/json", "*/*")) },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).testTag("import_backup_button"),
          ) {
            Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.importJsonBackup)
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          OutlinedButton(
            onClick = {
              pendingCsvType = "orders"
              csvExportLauncher.launch("fixflow_orders.csv")
            },
            shape = RoundedCornerShape(10.dp),
          ) {
            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(strings.exportOrdersCsv)
          }
          OutlinedButton(
            onClick = {
              pendingCsvType = "customers"
              csvExportLauncher.launch("fixflow_customers.csv")
            },
            shape = RoundedCornerShape(10.dp),
          ) {
            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(strings.exportCustomersCsv)
          }
          OutlinedButton(
            onClick = {
              pendingCsvType = "inventory"
              csvExportLauncher.launch("fixflow_inventory.csv")
            },
            shape = RoundedCornerShape(10.dp),
          ) {
            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(strings.exportInventoryCsv)
          }
        }
      }
    }

    item {
      SettingsSectionCard(
        title = if (isArabic) "سلامة النظام والتشخيص" else "System Integrity & Diagnostics",
        icon = Icons.Default.VerifiedUser,
      ) {
        Text(
          text = if (isArabic) {
            "تحقق من سلسلة التدقيق SHA-256، وتوقيع ECDSA، وميزان المراجعة المزدوج، ومعمل فحص الهاردوير الحي."
          } else {
            "Verify the SHA-256 audit hash-chain, ECDSA P-256 signer, balanced double-entry ledger, and live hardware bench."
          },
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Button(
            onClick = onOpenEngineeringConsole,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).testTag("open_engineering_console_button"),
          ) {
            Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (isArabic) "السلامة والقيود" else "Integrity & Ledger", maxLines = 1)
          }
          OutlinedButton(
            onClick = onOpenHardwareBench,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).testTag("open_hardware_bench_button"),
          ) {
            Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (isArabic) "معمل الهاردوير" else "HW Bench", maxLines = 1)
          }
        }
      }
    }

    item {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.medium,
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = onLoadDemoData,
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.weight(1f).testTag("load_demo_button"),
            ) {
              Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.loadDemoData)
            }
            if (state.hasDemoData) {
              OutlinedButton(
                onClick = onClearDemoData,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).testTag("clear_demo_button"),
              ) {
                Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(strings.clearDemoData)
              }
            }
          }
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { showAboutDialog = true }, modifier = Modifier.weight(1f)) {
              Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.aboutFixFlow)
            }
            TextButton(onClick = { showLicensesDialog = true }, modifier = Modifier.weight(1f)) {
              Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(strings.thirdPartyLicenses)
            }
          }
        }
      }
    }
  }

  if (showAboutDialog) {
    SettingsAboutDialog(isArabic = isArabic, onDismiss = { showAboutDialog = false })
  }

  if (showLicensesDialog) {
    SettingsLicensesDialog(onDismiss = { showLicensesDialog = false })
  }

  if (showLanguagePicker) {
    LanguagePickerDialog(
      selectedLanguageCode = activeLang.code,
      onSelectLanguage = { chosen -> onToggleLanguage(chosen.code) },
      onDismiss = { showLanguagePicker = false },
    )
  }
}
