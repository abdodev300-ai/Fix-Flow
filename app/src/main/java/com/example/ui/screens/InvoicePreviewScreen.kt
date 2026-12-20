package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.CurrencyFormatter
import com.example.domain.DocumentType
import com.example.domain.LiabilityShieldCodec
import com.example.i18n.LocalAppStrings
import com.example.passport.RepairPassport
import com.example.passport.RepairPassportDialog
import com.example.passport.RepairPassportGenerator
import com.example.pdf.PdfDocumentGenerator
import com.example.ui.FixFlowUiState
import com.example.ui.components.DateFormats
import com.example.ui.components.EnterpriseLedgerRow
import com.example.ui.components.FixFlowLogo
import com.example.ui.components.PaymentStatusBadge
import com.example.ui.theme.Navy800
import com.example.ui.theme.Navy950
import com.example.ui.theme.PureWhite
import com.example.ui.theme.Teal400
import com.example.ui.theme.fixFlowSemanticColors
import com.example.ui.theme.tabular
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InvoicePreviewScreen(
  orderId: String,
  requestedType: DocumentType,
  state: FixFlowUiState,
  onBack: () -> Unit,
  onEnsureDocument: (orderId: String, type: DocumentType) -> Unit,
  onShowMessage: (String) -> Unit,
  isSignedIn: Boolean = false,
  isSavingPassportCloud: Boolean = false,
  onSavePassportToCloud: (RepairPassport) -> Unit = {},
  onPassportOpened: (orderId: String, passportCode: String) -> Unit = { _, _ -> },
) {
  val strings = LocalAppStrings.current
  val sem = fixFlowSemanticColors()
  val context = LocalContext.current
  val isArabic = state.settings.languageCode == "ar"
  val currency = state.settings.currencyCode
  var showPassportDialog by remember { mutableStateOf(false) }

  val order = state.orders.firstOrNull { it.id == orderId }
  val invoice = state.invoices.firstOrNull { it.orderId == orderId }
  val customer = order?.let { o -> state.customers.firstOrNull { it.id == o.customerId } }
  val partUsages = state.partUsages.filter { it.orderId == orderId }
  val payments = state.payments.filter { it.orderId == orderId }

  LaunchedEffect(orderId, requestedType, invoice == null) {
    if (order != null && invoice == null) {
      onEnsureDocument(orderId, requestedType)
    }
  }

  val savePdfLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/pdf"),
  ) { uri ->
    if (uri != null && order != null && invoice != null) {
      runCatching {
        val pdfFile = PdfDocumentGenerator.generateInvoiceOrQuotationPdf(
          context = context,
          settings = state.settings,
          order = order,
          invoice = invoice,
          customer = customer,
          partUsages = partUsages,
          payments = payments,
          strings = strings,
          isArabic = isArabic,
        )
        val out = context.contentResolver.openOutputStream(uri) ?: error(strings.errorGeneric)
        out.use { stream ->
          pdfFile.inputStream().use { input -> input.copyTo(stream) }
        }
        onShowMessage("${strings.exportPdf}: ${invoice.invoiceNumber}")
      }.onFailure {
        onShowMessage(it.message ?: strings.errorGeneric)
      }
    }
  }

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
        title = {
          Text(
            text = invoice?.invoiceNumber ?: strings.quotationAndInvoice,
            style = MaterialTheme.typography.titleLarge.tabular(),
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
    if (order == null || invoice == null) {
      Box(modifier = Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
        Text(strings.quotationAndInvoice)
      }
      return@Scaffold
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .verticalScroll(rememberScrollState())
        .padding(16.dp)
        .testTag("invoice_preview_screen"),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.large,
      ) {
        Column {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .background(Brush.linearGradient(listOf(Navy950, Navy800)))
              .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.settings.logoUri.isNotBlank() && File(state.settings.logoUri).exists()) {
                  AsyncImage(
                    model = File(state.settings.logoUri),
                    contentDescription = strings.shopLogo,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp)),
                  )
                } else {
                  FixFlowLogo(size = 46.dp, backgroundColor = Navy950)
                }
                Spacer(Modifier.width(12.dp))
                Column {
                  Text(state.settings.shopName, style = MaterialTheme.typography.titleMedium, color = PureWhite)
                  if (state.settings.shopPhone.isNotBlank()) {
                    Text(state.settings.shopPhone, style = MaterialTheme.typography.bodySmall.tabular(), color = PureWhite.copy(alpha = 0.78f))
                  }
                  if (state.settings.shopAddress.isNotBlank()) {
                    Text(state.settings.shopAddress, style = MaterialTheme.typography.bodySmall, color = PureWhite.copy(alpha = 0.72f))
                  }
                }
              }
              Column(horizontalAlignment = Alignment.End) {
                Surface(
                  color = Teal400.copy(alpha = 0.18f),
                  shape = RoundedCornerShape(8.dp),
                  border = BorderStroke(1.dp, Teal400.copy(alpha = 0.45f)),
                ) {
                  Text(
                    text = invoice.documentType.label(strings),
                    style = MaterialTheme.typography.labelLarge,
                    color = Teal400,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                  text = invoice.invoiceNumber,
                  style = MaterialTheme.typography.titleSmall.tabular(),
                  color = PureWhite,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }

          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(customer?.fullName ?: order.customerNameSnapshot, style = MaterialTheme.typography.titleMedium)
                Text(customer?.phoneNumber ?: order.customerPhoneSnapshot, style = MaterialTheme.typography.bodySmall.tabular(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${order.deviceManufacturer} ${order.deviceModel} (${order.orderNumber})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
              Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PaymentStatusBadge(invoice.paymentStatus)
                Text(DateFormats.formatShort(invoice.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant,
              shape = RoundedCornerShape(10.dp),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EnterpriseLedgerRow(
                  label = strings.laborCost,
                  value = CurrencyFormatter.format(invoice.laborCostCents, currency, isArabic),
                )
                partUsages.forEach { part ->
                  EnterpriseLedgerRow(
                    label = "${part.partNameSnapshot} x${part.quantity}",
                    value = CurrencyFormatter.format(part.unitSellingPriceCents * part.quantity, currency, isArabic),
                  )
                }
                if (partUsages.isEmpty() && invoice.partsCostCents > 0L) {
                  EnterpriseLedgerRow(
                    label = strings.partsCost,
                    value = CurrencyFormatter.format(invoice.partsCostCents, currency, isArabic),
                  )
                }
              }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (invoice.discountCents > 0L) {
              EnterpriseLedgerRow(strings.discount, "-${CurrencyFormatter.format(invoice.discountCents, currency, isArabic)}")
            }
            if (invoice.taxAmountCents > 0L) {
              EnterpriseLedgerRow("${strings.tax} (${invoice.taxRatePercent}%)", CurrencyFormatter.format(invoice.taxAmountCents, currency, isArabic))
            }
            EnterpriseLedgerRow(strings.totalAmount, CurrencyFormatter.format(invoice.totalAmountCents, currency, isArabic), bold = true)
            if (invoice.documentType == DocumentType.INVOICE) {
              EnterpriseLedgerRow(strings.amountPaid, CurrencyFormatter.format(invoice.amountPaidCents, currency, isArabic), valueColor = sem.success.content)
              EnterpriseLedgerRow(
                strings.remainingBalance,
                CurrencyFormatter.format(invoice.remainingBalanceCents, currency, isArabic),
                bold = true,
                valueColor = if (invoice.remainingBalanceCents > 0L) sem.danger.content else sem.success.content,
              )
            }

            if (invoice.notes.isNotBlank()) {
              Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = invoice.notes,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(10.dp),
                )
              }
            }
          }
        }
      }

      if (invoice.documentType == DocumentType.QUOTATION) {
        Button(
          onClick = { onEnsureDocument(order.id, DocumentType.INVOICE) },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth().height(48.dp).testTag("convert_quotation_button"),
        ) {
          Icon(Icons.Default.SwapHoriz, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text(strings.convertToInvoice, fontWeight = FontWeight.SemiBold)
        }
      }

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = {
            savePdfLauncher.launch("${invoice.invoiceNumber}.pdf")
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).testTag("save_pdf_button"),
        ) {
          Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text(strings.exportPdf)
        }
        OutlinedButton(
          onClick = {
            runCatching {
              val file = PdfDocumentGenerator.generateInvoiceOrQuotationPdf(
                context = context,
                settings = state.settings,
                order = order,
                invoice = invoice,
                customer = customer,
                partUsages = partUsages,
                payments = payments,
                strings = strings,
                isArabic = isArabic,
              )
              PdfDocumentGenerator.printPdfFile(context, file, invoice.invoiceNumber)
            }.onFailure { onShowMessage(it.message ?: strings.errorGeneric) }
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).testTag("print_pdf_button"),
        ) {
          Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text(strings.printDocument)
        }
        Button(
          onClick = {
            runCatching {
              val file = PdfDocumentGenerator.generateInvoiceOrQuotationPdf(
                context = context,
                settings = state.settings,
                order = order,
                invoice = invoice,
                customer = customer,
                partUsages = partUsages,
                payments = payments,
                strings = strings,
                isArabic = isArabic,
              )
              PdfDocumentGenerator.shareFile(context, file, "application/pdf", strings.sharePdf)
            }.onFailure { onShowMessage(it.message ?: strings.errorGeneric) }
          },
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.weight(1f).testTag("share_pdf_button"),
        ) {
          Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text(strings.sharePdf)
        }
      }

      OutlinedButton(
        onClick = {
          onPassportOpened(order.id, RepairPassportGenerator.buildCode(order))
          showPassportDialog = true
        },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("invoice_passport_button"),
      ) {
        Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(strings.digitalPassportButton, fontWeight = FontWeight.SemiBold)
      }
    }

    if (showPassportDialog) {
      val shield = remember(order.intakeChecklistJson) {
        LiabilityShieldCodec.decodeFromIntakeChecklistJson(order.intakeChecklistJson)
      }
      val passport = remember(order, customer, state.settings, partUsages) {
        RepairPassportGenerator.generate(
          order = order,
          customer = customer,
          settings = state.settings,
          partUsages = partUsages,
        )
      }
      RepairPassportDialog(
        passport = passport,
        settings = state.settings,
        isArabic = isArabic,
        isSignedIn = isSignedIn,
        isSavingCloud = isSavingPassportCloud,
        onSaveToCloud = onSavePassportToCloud,
        onShowMessage = onShowMessage,
        onDismiss = { showPassportDialog = false },
        shield = shield.takeIf { it.hasConfiguredData() },
      )
    }
  }
}
