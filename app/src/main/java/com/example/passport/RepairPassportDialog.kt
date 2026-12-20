package com.example.passport

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.ShopSettingsEntity
import com.example.domain.CurrencyFormatter
import com.example.domain.IntakeCheckItem
import com.example.domain.LiabilityShieldRecord
import com.example.i18n.LocalAppStrings
import com.example.pdf.PdfDocumentGenerator
import com.example.ui.components.DateFormats
import com.example.ui.components.EnterpriseLedgerRow
import com.example.ui.components.StatusBadge
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy950
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Teal400
import com.example.ui.theme.fixFlowSemanticColors
import com.example.ui.theme.tabular

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RepairPassportDialog(
  passport: RepairPassport,
  settings: ShopSettingsEntity,
  isArabic: Boolean,
  isSignedIn: Boolean,
  isSavingCloud: Boolean,
  onSaveToCloud: (RepairPassport) -> Unit,
  onShowMessage: (String) -> Unit,
  onDismiss: () -> Unit,
  shield: LiabilityShieldRecord? = null,
) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  val context = LocalContext.current

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = MaterialTheme.shapes.large,
      color = MaterialTheme.colorScheme.surface,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 12.dp)
        .testTag("repair_passport_dialog"),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = Navy950,
          border = BorderStroke(1.dp, Teal400.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier
              .background(Brush.linearGradient(listOf(Navy950, Navy800)))
              .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = Teal400, modifier = Modifier.size(18.dp))
                Text(
                  text = strings.digitalPassportTitle,
                  style = MaterialTheme.typography.titleMedium,
                  color = PureWhite,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Spacer(Modifier.width(8.dp))
              StatusBadge(passport.status)
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Box(
                modifier = Modifier
                  .size(86.dp)
                  .background(PureWhite, RoundedCornerShape(10.dp))
                  .padding(6.dp),
              ) {
                PassportSealCanvas(
                  matrix = passport.verificationMatrix,
                  modifier = Modifier.matchParentSize(),
                )
              }
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                  text = strings.passportCodeLabel,
                  style = MaterialTheme.typography.labelSmall,
                  color = PureWhite.copy(alpha = 0.72f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = passport.passportCode,
                  style = MaterialTheme.typography.titleSmall.tabular(),
                  color = Teal400,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.testTag("passport_code_value"),
                )
                Text(
                  text = passport.deviceSummary,
                  style = MaterialTheme.typography.bodyMedium,
                  color = PureWhite,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = "${passport.workshopName} • ${passport.orderNumber}",
                  style = MaterialTheme.typography.labelSmall,
                  color = PureWhite.copy(alpha = 0.75f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }

        Column(
          modifier = Modifier
            .weight(1f, fill = false)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Surface(
            color = if (passport.warrantyActive) sem.success.container else MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                Icons.Default.VerifiedUser,
                contentDescription = null,
                tint = if (passport.warrantyActive) sem.success.content else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = if (isArabic) passport.warrantySummaryAr else passport.warrantySummaryEn,
                style = MaterialTheme.typography.bodySmall,
                color = if (passport.warrantyActive) sem.success.content else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Medium,
              )
            }
          }

          if (shield != null) {
            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("passport_shield_summary"),
            ) {
              Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
              ) {
                Text(
                  text = if (isArabic) "درع المسؤولية والتسليم" else "Liability & Handover Shield",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.Bold,
                )
                Text(
                  text = if (isArabic) {
                    "${shield.riskLevel.localizedLabel(true)} • ${shield.handoverStatus.localizedLabel(true)} (${shield.passedPostCheckCount()}/${IntakeCheckItem.entries.size})"
                  } else {
                    "${shield.riskLevel.localizedLabel(false)} • ${shield.handoverStatus.localizedLabel(false)} (${shield.passedPostCheckCount()}/${IntakeCheckItem.entries.size})"
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (shield.preExistingCosmeticNotes.isNotBlank()) {
                  Text(
                    text = shield.preExistingCosmeticNotes,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }

          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            EnterpriseLedgerRow(strings.selectCustomer.removeSuffix(" *"), passport.customerName)
            if (passport.serialOrImei.isNotBlank()) {
              EnterpriseLedgerRow("SN / IMEI", passport.serialOrImei)
            }
            EnterpriseLedgerRow(strings.dateReceived, DateFormats.formatShort(passport.receivedAtMillis))
            passport.deliveredAtMillis?.let {
              EnterpriseLedgerRow(strings.actualDelivery, DateFormats.formatShort(it))
            }
            EnterpriseLedgerRow(
              strings.totalAmount,
              CurrencyFormatter.format(passport.totalAmountCents, passport.currencyCode, isArabic),
              bold = true,
            )
            EnterpriseLedgerRow(
              strings.amountPaid,
              CurrencyFormatter.format(passport.amountPaidCents, passport.currencyCode, isArabic),
              valueColor = sem.success.content,
            )
            if (passport.batteryHealthDelta.isNotBlank()) {
              EnterpriseLedgerRow(
                if (isArabic) "صحة البطارية" else "Battery SoH",
                passport.batteryHealthDelta,
              )
            }
            if (passport.gs1DigitalLink.isNotBlank() || passport.signature != null) {
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  if (passport.gs1DigitalLink.isNotBlank()) {
                    Text(
                      text = "GS1: ${passport.gs1DigitalLink.removePrefix("https://")}",
                      style = MaterialTheme.typography.labelSmall.tabular(),
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  passport.signature?.let { sig ->
                    Text(
                      text = "ECDSA: ${sig.keyFingerprint}",
                      style = MaterialTheme.typography.labelSmall.tabular(),
                      color = sem.success.content,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
          }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = {
              runCatching {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_TEXT, passport.shareText(strings, isArabic))
                }
                context.startActivity(Intent.createChooser(shareIntent, strings.passportShareText))
              }.onFailure { onShowMessage(it.message ?: strings.errorGeneric) }
            },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("share_passport_text_button"),
          ) {
            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.passportShareText)
          }

          OutlinedButton(
            onClick = {
              runCatching {
                val pdf = PdfDocumentGenerator.generateRepairPassportPdf(
                  context = context,
                  settings = settings,
                  passport = passport,
                  strings = strings,
                  isArabic = isArabic,
                  shield = shield,
                )
                PdfDocumentGenerator.shareFile(context, pdf, "application/pdf", strings.passportExportPdf)
              }.onFailure { onShowMessage(it.message ?: strings.errorGeneric) }
            },
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("export_passport_pdf_button"),
          ) {
            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(strings.passportExportPdf)
          }

          if (isSignedIn) {
            Button(
              onClick = { onSaveToCloud(passport) },
              enabled = !isSavingCloud,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.testTag("save_passport_cloud_button"),
            ) {
              if (isSavingCloud) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = PureWhite)
              } else {
                Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
              }
              Spacer(Modifier.width(6.dp))
              Text(strings.passportSaveCloud)
            }
          }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          TextButton(onClick = onDismiss, modifier = Modifier.testTag("close_passport_dialog_button")) {
            Text(strings.close)
          }
        }
      }
    }
  }
}

@Composable
fun PassportSealCanvas(
  matrix: List<List<Boolean>>,
  modifier: Modifier = Modifier,
  darkColor: Color = Navy950,
) {
  Canvas(modifier = modifier) {
    val rows = matrix.size.coerceAtLeast(1)
    val cellW = size.width / rows
    val cellH = size.height / rows
    matrix.forEachIndexed { r, row ->
      row.forEachIndexed { c, on ->
        if (on) {
          drawRect(
            color = darkColor,
            topLeft = Offset(c * cellW, r * cellH),
            size = Size(cellW * 0.94f, cellH * 0.94f),
          )
        }
      }
    }
  }
}
