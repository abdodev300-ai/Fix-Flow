package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.cloud.GoogleAuthUiState
import com.example.cloud.GoogleSignInButton
import com.example.cloud.WorkshopAccountDoc
import com.example.i18n.LocalAppStrings
import com.example.ui.CloudSyncUiState
import com.example.ui.components.DateFormats
import com.example.ui.components.FixFlowLogo
import com.example.ui.theme.Navy950
import com.example.ui.theme.Teal400
import com.example.ui.theme.Teal500
import com.example.ui.theme.fixFlowSemanticColors

@Composable
internal fun SettingsAboutDialog(
  isArabic: Boolean,
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(verticalAlignment = Alignment.CenterVertically) {
        FixFlowLogo(size = 36.dp)
        Spacer(Modifier.width(10.dp))
        Text("FixFlow v1.0.0", fontWeight = FontWeight.Bold)
      }
    },
    text = {
      Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (isArabic) {
          Text("نظام إدارة مراكز وورش الصيانة بدون إنترنت للهواتف واللابتوب والإلكترونيات والأجهزة المنزلية.")
          Text("دليل الاستخدام الأساسي:", fontWeight = FontWeight.Bold)
          Text("١. العملاء: أضف ملفات العملاء أو أنشئ عميلاً مباشرة أثناء استلام الجهاز.")
          Text("٢. طلبات الصيانة: سجّل الجهاز مع قائمة الفحص من ٧ نقاط، الصور، المصنعية، الضمان، واطبع أو شارك إيصال الاستلام.")
          Text("٣. المخزون: تابع قطع الغيار برمز SKU. أي قطعة مضافة للطلب تُخصم تلقائياً وتُحدث الإجمالي.")
          Text("٤. الفواتير والمدفوعات: أنشئ عروض أسعار أو فواتير، سجّل الدفعات الجزئية أو الكاملة، وصدّر ملفات PDF للطباعة.")
          Text("٥. التقارير والنسخ الاحتياطي: راقب الإيرادات والمصروفات وصافي التشغيل، وصدّر نسخ JSON دورياً.")
        } else {
          Text("Offline-first Repair Shop Management System for mobile, laptop, electronics, and appliance workshops.")
          Text("Core Workflow Guide:", fontWeight = FontWeight.Bold)
          Text("1. Customers: Add customer profiles or create one inline during device check-in.")
          Text("2. Repair Orders: Log devices with 7-point intake inspection, photos, labor, warranty, and print/share intake receipts.")
          Text("3. Inventory: Track spare parts by SKU. Parts assigned to a repair automatically deduct stock and update order totals.")
          Text("4. Invoices & Payments: Generate quotations or invoices, record partial/full payments, and export/print A4 PDFs.")
          Text("5. Reports & Backup: Monitor billed revenue vs collected payments vs gross profit, and export JSON backups regularly.")
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text(strings.close) }
    },
  )
}

@Composable
internal fun SettingsLicensesDialog(
  onDismiss: () -> Unit,
) {
  val strings = LocalAppStrings.current
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.thirdPartyLicenses) },
    text = {
      Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("• Jetpack Compose, Material3, Navigation, Room, Lifecycle (AndroidX) — Apache License 2.0")
        Text("• Kotlin & Kotlinx Coroutines — Apache License 2.0")
        Text("• Coil Image Loading — Apache License 2.0")
        Text("• Google Fonts (Plus Jakarta Sans, Inter, JetBrains Mono, Cairo) — SIL Open Font License 1.1")
        Text("• JUnit 4 & Robolectric (Test Suite) — EPL 1.0 / Apache License 2.0 / MIT")
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) { Text(strings.close) }
    },
  )
}

@Composable
internal fun SettingsSectionCard(
  title: String,
  icon: ImageVector,
  content: @Composable () -> Unit,
) {
  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.medium,
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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

@Composable
internal fun CloudSyncSectionCard(
  isArabic: Boolean,
  isSignedIn: Boolean,
  signedInDisplayName: String,
  signedInEmail: String,
  cloudAccount: WorkshopAccountDoc?,
  cloudSyncState: CloudSyncUiState,
  googleAuthUiState: GoogleAuthUiState = GoogleAuthUiState.Idle,
  onSignInGoogle: () -> Unit,
  onSwitchGoogleAccount: () -> Unit = {},
  onSignOutGoogle: () -> Unit,
  onSyncCloudNow: () -> Unit,
  onOpenAddDeviceAccount: () -> Unit = {},
) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()

  Card(
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    shape = MaterialTheme.shapes.medium,
    modifier = Modifier.fillMaxWidth().testTag("cloud_sync_card"),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
          modifier = Modifier
            .size(28.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            if (isSignedIn) Icons.Default.CloudDone else Icons.Default.CloudSync,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(16.dp),
          )
        }
        Text(strings.cloudSyncTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
      }
      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      if (!isSignedIn) {
        Text(
          text = strings.cloudNotSignedInNotice,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        GoogleSignInButton(
          isLoading = googleAuthUiState is GoogleAuthUiState.SelectingAccount,
          onClick = onSignInGoogle,
        )
      } else {
        val displayLabel = signedInDisplayName.ifBlank { signedInEmail.ifBlank { "Google" } }
        val initial = displayLabel.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "G"
        Surface(
          color = sem.success.container.copy(alpha = if (sem.isDark) 0.55f else 0.8f),
          border = BorderStroke(1.dp, sem.success.accent.copy(alpha = 0.45f)),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Box(
              modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Teal400, Teal500))),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = initial,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
                color = Navy950,
              )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = signedInDisplayName.ifBlank { "Google Account" },
                  style = MaterialTheme.typography.titleSmall,
                  color = sem.success.content,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false),
                )
                Icon(
                  imageVector = Icons.Default.CheckCircle,
                  contentDescription = null,
                  tint = sem.success.accent,
                  modifier = Modifier.size(15.dp),
                )
              }
              if (signedInEmail.isNotBlank()) {
                Text(
                  text = signedInEmail,
                  style = MaterialTheme.typography.bodySmall,
                  color = sem.success.content.copy(alpha = 0.9f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }

        cloudAccount?.let { acc ->
          val lastSyncText = acc.lastSyncAt?.toDate()?.time?.let { DateFormats.formatDateTime(it) } ?: "-"
          Text(
            text = if (isArabic) {
              "آخر مزامنة: $lastSyncText • طلبات: ${acc.ordersSyncedCount} • عملاء: ${acc.customersSyncedCount} • قطع: ${acc.partsSyncedCount} • جوازات: ${acc.passportsSyncedCount}"
            } else {
              "Last cloud sync: $lastSyncText • Orders: ${acc.ordersSyncedCount} • Customers: ${acc.customersSyncedCount} • Parts: ${acc.partsSyncedCount} • Passports: ${acc.passportsSyncedCount}"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("cloud_sync_summary"),
          )
        }

        when (cloudSyncState) {
          is CloudSyncUiState.Syncing -> {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
              Text(strings.syncingToCloud, style = MaterialTheme.typography.bodySmall)
            }
          }
          is CloudSyncUiState.Success -> {
            Text(
              text = "${strings.cloudSyncSuccess} (${cloudSyncState.report.syncedOrders} orders, ${cloudSyncState.report.syncedPassports} passports)",
              style = MaterialTheme.typography.bodySmall,
              color = sem.success.content,
            )
          }
          is CloudSyncUiState.Error -> {
            Text(
              text = cloudSyncState.message,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          }
          CloudSyncUiState.Idle -> Unit
        }

        Button(
          onClick = onSyncCloudNow,
          enabled = cloudSyncState !is CloudSyncUiState.Syncing,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sync_to_cloud_button"),
        ) {
          Icon(Icons.Default.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text(strings.syncWorkshopNow)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = onSwitchGoogleAccount,
            enabled = googleAuthUiState !is GoogleAuthUiState.SelectingAccount,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).height(48.dp).testTag("switch_google_account_button"),
          ) {
            Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.switchGoogleAccount)
          }
          OutlinedButton(
            onClick = onSignOutGoogle,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
            modifier = Modifier.height(48.dp).testTag("google_sign_out_button"),
          ) {
            Icon(
              Icons.AutoMirrored.Filled.Logout,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(strings.signOutGoogle, color = MaterialTheme.colorScheme.error)
          }
        }
      }

      when (googleAuthUiState) {
        GoogleAuthUiState.Cancelled -> {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = sem.warning.container,
            border = BorderStroke(1.dp, sem.warning.accent.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(Icons.Default.CloudOff, contentDescription = null, tint = sem.warning.content, modifier = Modifier.size(15.dp))
              Text(
                text = strings.googleSignInCancelled,
                style = MaterialTheme.typography.bodySmall,
                color = sem.warning.content,
                modifier = Modifier.testTag("settings_google_cancelled_text"),
              )
            }
          }
        }
        GoogleAuthUiState.NoAccountsOnDevice -> {
          OutlinedButton(
            onClick = onOpenAddDeviceAccount,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_add_google_account_button"),
          ) {
            Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.addGoogleAccountDevice)
          }
        }
        is GoogleAuthUiState.Error -> {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = sem.danger.container,
            border = BorderStroke(1.dp, sem.danger.accent.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = sem.danger.content, modifier = Modifier.size(15.dp))
              Text(
                text = googleAuthUiState.message,
                style = MaterialTheme.typography.bodySmall,
                color = sem.danger.content,
                modifier = Modifier.testTag("settings_google_error_text"),
              )
            }
          }
        }
        else -> Unit
      }
    }
  }
}
