package com.example.pdf

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.local.CustomerEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.RepairPartUsageEntity
import com.example.data.local.ShopSettingsEntity
import com.example.domain.CurrencyFormatter
import com.example.domain.DocumentType
import com.example.domain.IntakeCheckItem
import com.example.domain.LiabilityShieldCodec
import com.example.domain.LiabilityShieldRecord
import com.example.i18n.AppStrings
import com.example.passport.RepairPassport
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfDocumentGenerator {
  private const val PAGE_WIDTH = 595
  private const val PAGE_HEIGHT = 842
  private const val MARGIN = 36f

  private val dateFormatter = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US)

  private fun safePdfFile(context: Context, prefix: String, docNum: String): File {
    val cleanNum = docNum.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "doc" }
    val outFile = File(context.cacheDir, "${prefix}_${cleanNum}.pdf")
    require(outFile.canonicalPath.startsWith(context.cacheDir.canonicalPath + File.separator))
    return outFile
  }

  fun generateIntakeReceiptPdf(
    context: Context,
    settings: ShopSettingsEntity,
    order: RepairOrderEntity,
    customer: CustomerEntity?,
    strings: AppStrings,
    isArabic: Boolean,
  ): File {
    val doc = PdfDocument()
    val outFile = safePdfFile(context, "Intake", order.orderNumber)
    try {
      val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
      val page = doc.startPage(pageInfo)
      val canvas = page.canvas

      var y = drawHeader(context, canvas, settings, if (isArabic) "إيصال استلام جهاز" else "REPAIR INTAKE RECEIPT", order.orderNumber)
      y += 14f

      y = drawKeyValueCard(
        canvas = canvas,
        top = y,
        title = if (isArabic) "بيانات العميل والطلب" else "Customer & Intake Details",
        rows = listOf(
          strings.orderNumber to order.orderNumber,
          strings.dateReceived to dateFormatter.format(Date(order.dateReceived)),
          strings.selectCustomer.removeSuffix(" *") to (customer?.fullName ?: order.customerNameSnapshot),
          strings.customerPhone.removeSuffix(" *") to (customer?.phoneNumber ?: order.customerPhoneSnapshot),
          strings.statusReceived to order.status.label(strings),
        ),
      )
      y += 14f

      y = drawKeyValueCard(
        canvas = canvas,
        top = y,
        title = if (isArabic) "بيانات الجهاز والعطل" else "Device & Reported Issue",
        rows = listOf(
          strings.manufacturer.removeSuffix(" *") to "${order.deviceManufacturer} ${order.deviceModel}",
          strings.serialOrImei to order.serialOrImei.ifBlank { "-" },
          strings.reportedProblem.removeSuffix(" *") to order.reportedProblem,
          strings.conditionAtIntake to order.conditionAtIntake.ifBlank { "-" },
          strings.estimatedCost to CurrencyFormatter.format(order.estimatedCostCents, settings.currencyCode, isArabic),
          strings.warrantyDays to "${order.warrantyDays} ${if (isArabic) "يوم" else "days"}",
        ),
      )
      y += 14f

      val shield = LiabilityShieldCodec.decodeFromIntakeChecklistJson(order.intakeChecklistJson)
      val shieldRows = buildList {
        add((if (isArabic) "مستوى المخاطرة" else "Pre-Repair Risk") to shield.riskLevel.localizedLabel(isArabic))
        add(
          (if (isArabic) "ملاحظات ظاهرية" else "Cosmetic Notes") to
            shield.preExistingCosmeticNotes.ifBlank { if (isArabic) "لا يوجد" else "None" },
        )
        add(
          (if (isArabic) "النسخ الاحتياطي" else "Backup Ack") to
            if (shield.dataBackupAcknowledged) (if (isArabic) "مؤكد" else "Confirmed") else (if (isArabic) "غير مؤكد" else "Pending"),
        )
        if (shield.requiresHighRiskConsent()) {
          add(
            (if (isArabic) "إقرار مخاطر عالية" else "High-Risk Ack") to
              if (shield.highRiskAcknowledged) (if (isArabic) "مؤكد" else "Confirmed") else (if (isArabic) "غير مؤكد" else "Pending"),
          )
        }
        add((if (isArabic) "فحص التسليم" else "Handover Check") to shield.handoverStatus.localizedLabel(isArabic))
      }
      y = drawKeyValueCard(
        canvas = canvas,
        top = y,
        title = if (isArabic) "درع المسؤولية وشروط الضمان" else "Liability Shield & Warranty Terms",
        rows = shieldRows,
      )

      drawFooter(canvas, settings, y + 24f, isArabic)
      doc.finishPage(page)

      FileOutputStream(outFile).use { doc.writeTo(it) }
    } finally {
      doc.close()
    }
    return outFile
  }

  fun generateInvoiceOrQuotationPdf(
    context: Context,
    settings: ShopSettingsEntity,
    order: RepairOrderEntity,
    invoice: InvoiceEntity,
    customer: CustomerEntity?,
    partUsages: List<RepairPartUsageEntity>,
    payments: List<PaymentEntity>,
    strings: AppStrings,
    isArabic: Boolean,
  ): File {
    val doc = PdfDocument()
    val prefix = if (invoice.documentType == DocumentType.QUOTATION) "Quotation" else "Invoice"
    val outFile = safePdfFile(context, prefix, invoice.invoiceNumber)
    try {
      val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
      val page = doc.startPage(pageInfo)
      val canvas = page.canvas

      val docTitle = invoice.documentType.label(strings)
      var y = drawHeader(context, canvas, settings, docTitle, invoice.invoiceNumber)
      y += 14f

      y = drawKeyValueCard(
        canvas = canvas,
        top = y,
        title = if (isArabic) "بيانات العميل والجهاز" else "Bill To & Device Summary",
        rows = listOf(
          strings.invoiceNumber to invoice.invoiceNumber,
          strings.orderNumber to order.orderNumber,
          strings.selectCustomer.removeSuffix(" *") to (customer?.fullName ?: order.customerNameSnapshot),
          strings.customerPhone.removeSuffix(" *") to (customer?.phoneNumber ?: order.customerPhoneSnapshot),
          strings.model.removeSuffix(" *") to "${order.deviceManufacturer} ${order.deviceModel}",
          (if (isArabic) "حالة الدفع" else "Payment Status") to invoice.paymentStatus.label(strings),
        ),
      )
      y += 16f

      val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F213D")
        style = Paint.Style.FILL
      }
      val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 10.5f
        typeface = Typeface.DEFAULT_BOLD
      }
      val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1E293B")
        textSize = 10.5f
      }
      val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F172A")
        textSize = 11f
        typeface = Typeface.DEFAULT_BOLD
      }
      val linePaint = Paint().apply {
        color = Color.parseColor("#E2E8F0")
        strokeWidth = 1f
      }

      val amountX = PAGE_WIDTH - MARGIN - 8f
      val headerAmountPaint = Paint(headerTextPaint).apply { textAlign = Paint.Align.RIGHT }
      val rowAmountPaint = Paint(rowPaint).apply { textAlign = Paint.Align.RIGHT }
      val boldAmountPaint = Paint(boldPaint).apply { textAlign = Paint.Align.RIGHT }

      canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 24f), 4f, 4f, headerPaint)
      canvas.drawText(if (isArabic) "البند" else "Description", MARGIN + 10f, y + 16f, headerTextPaint)
      canvas.drawText(if (isArabic) "الكمية" else "Qty", PAGE_WIDTH - 190f, y + 16f, headerTextPaint)
      canvas.drawText(if (isArabic) "المبلغ" else "Amount", amountX, y + 16f, headerAmountPaint)
      y += 32f

      canvas.drawText(if (isArabic) "أجور الصيانة والفحص (المصنعية)" else "Repair Labor & Service", MARGIN + 10f, y + 10f, rowPaint)
      canvas.drawText("1", PAGE_WIDTH - 185f, y + 10f, rowPaint)
      canvas.drawText(CurrencyFormatter.format(invoice.laborCostCents, settings.currencyCode, isArabic), amountX, y + 10f, rowAmountPaint)
      y += 22f
      canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
      y += 10f

      val maxPartsY = PAGE_HEIGHT - 220f
      partUsages.take(10).forEach { part ->
        if (y + 32f <= maxPartsY) {
          val lineTotal = part.unitSellingPriceCents * part.quantity
          canvas.drawText(part.partNameSnapshot.take(40), MARGIN + 10f, y + 10f, rowPaint)
          canvas.drawText("${part.quantity}", PAGE_WIDTH - 185f, y + 10f, rowPaint)
          canvas.drawText(CurrencyFormatter.format(lineTotal, settings.currencyCode, isArabic), amountX, y + 10f, rowAmountPaint)
          y += 22f
          canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
          y += 10f
        }
      }

      y += 8f
      val summaryLeft = PAGE_WIDTH - 265f
      fun drawSummaryLine(label: String, value: String, isBold: Boolean = false) {
        val labelPaint = if (isBold) boldPaint else rowPaint
        val valPaint = if (isBold) boldAmountPaint else rowAmountPaint
        canvas.drawText(label, summaryLeft, y + 10f, labelPaint)
        canvas.drawText(value, amountX, y + 10f, valPaint)
        y += 18f
      }

      if (invoice.discountCents > 0L) {
        drawSummaryLine(strings.discount, "-${CurrencyFormatter.format(invoice.discountCents, settings.currencyCode, isArabic)}")
      }
      if (invoice.taxAmountCents > 0L) {
        drawSummaryLine("${strings.tax} (${invoice.taxRatePercent}%)", CurrencyFormatter.format(invoice.taxAmountCents, settings.currencyCode, isArabic))
      }
      drawSummaryLine(strings.totalAmount, CurrencyFormatter.format(invoice.totalAmountCents, settings.currencyCode, isArabic), isBold = true)
      if (invoice.documentType == DocumentType.INVOICE) {
        drawSummaryLine(strings.amountPaid, CurrencyFormatter.format(invoice.amountPaidCents, settings.currencyCode, isArabic))
        drawSummaryLine(strings.remainingBalance, CurrencyFormatter.format(invoice.remainingBalanceCents, settings.currencyCode, isArabic), isBold = true)
      }

      val footerReserveY = PAGE_HEIGHT - 85f
      if (payments.isNotEmpty() && invoice.documentType == DocumentType.INVOICE && y + 32f < footerReserveY) {
        y += 10f
        canvas.drawText(strings.paymentHistory, MARGIN, y + 10f, boldPaint)
        y += 18f
        payments.take(4).forEach { p ->
          if (y + 17f < footerReserveY) {
            val desc = "${dateFormatter.format(Date(p.paidAt))} • ${p.method.label(strings)}"
            canvas.drawText(desc, MARGIN + 6f, y + 10f, rowPaint)
            canvas.drawText(CurrencyFormatter.format(p.amountCents, settings.currencyCode, isArabic), amountX, y + 10f, rowAmountPaint)
            y += 17f
          }
        }
      }

      drawFooter(canvas, settings, maxOf(y + 24f, PAGE_HEIGHT - 110f), isArabic)
      doc.finishPage(page)

      FileOutputStream(outFile).use { doc.writeTo(it) }
    } finally {
      doc.close()
    }
    return outFile
  }

  fun generateRepairPassportPdf(
    context: Context,
    settings: ShopSettingsEntity,
    passport: RepairPassport,
    strings: AppStrings,
    isArabic: Boolean,
    shield: LiabilityShieldRecord? = null,
  ): File {
    val doc = PdfDocument()
    val outFile = safePdfFile(context, "Passport", passport.passportCode)
    try {
      val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
      val page = doc.startPage(pageInfo)
      val canvas = page.canvas

      var y = drawHeader(
        context = context,
        canvas = canvas,
        settings = settings,
        docTitle = if (isArabic) "جواز الصيانة الرقمي" else "DIGITAL REPAIR PASSPORT",
        docNumber = passport.passportCode,
      )
      y += 16f

      val sealCardRect = RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + 116f)
      val sealBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F0FDFA")
        style = Paint.Style.FILL
      }
      val sealBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0D9488")
        style = Paint.Style.STROKE
        strokeWidth = 1.4f
      }
      canvas.drawRoundRect(sealCardRect, 10f, 10f, sealBgPaint)
      canvas.drawRoundRect(sealCardRect, 10f, 10f, sealBorderPaint)

      val cellDarkPaint = Paint().apply {
        color = Color.parseColor("#0F213D")
        style = Paint.Style.FILL
      }
      val matrixRows = passport.verificationMatrix.size.coerceAtLeast(1)
      val matrixOriginX = MARGIN + 14f
      val matrixOriginY = y + 14f
      val matrixSize = 88f
      val cellSize = matrixSize / matrixRows
      passport.verificationMatrix.forEachIndexed { r, row ->
        row.forEachIndexed { c, on ->
          if (on) {
            canvas.drawRect(
              matrixOriginX + c * cellSize,
              matrixOriginY + r * cellSize,
              matrixOriginX + (c + 1) * cellSize - 0.5f,
              matrixOriginY + (r + 1) * cellSize - 0.5f,
              cellDarkPaint,
            )
          }
        }
      }

      val infoX = matrixOriginX + matrixSize + 18f
      val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F213D")
        textSize = 13f
        typeface = Typeface.DEFAULT_BOLD
      }
      val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F766E")
        textSize = 11f
        typeface = Typeface.MONOSPACE
      }
      val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#475569")
        textSize = 10f
      }
      canvas.drawText(strings.passportVerifiedLabel, infoX, y + 30f, headingPaint)
      canvas.drawText(passport.passportCode, infoX, y + 50f, subPaint)
      canvas.drawText("Digest: ${passport.verificationDigest}", infoX, y + 68f, mutedPaint)
      canvas.drawText(
        if (isArabic) passport.warrantySummaryAr else passport.warrantySummaryEn,
        infoX,
        y + 88f,
        mutedPaint,
      )

      y += 132f

      y = drawKeyValueCard(
        canvas = canvas,
        top = y,
        title = if (isArabic) "بيانات الجهاز والطلب" else "Verified Device & Order Record",
        rows = listOf(
          strings.orderNumber to passport.orderNumber,
          strings.selectCustomer.removeSuffix(" *") to passport.customerName,
          strings.model.removeSuffix(" *") to passport.deviceSummary,
          strings.serialOrImei to passport.serialOrImei.ifBlank { "-" },
          strings.technician to passport.technicianName.ifBlank { "-" },
          (if (isArabic) "الحالة" else "Status") to passport.status.label(strings),
        ),
      )
      y += 14f

      y = drawKeyValueCard(
        canvas = canvas,
        top = y,
        title = if (isArabic) "ملخص الضمان والمالية" else "Warranty & Settlement Summary",
        rows = listOf(
          strings.dateReceived to dateFormatter.format(Date(passport.receivedAtMillis)),
          strings.actualDelivery to (passport.deliveredAtMillis?.let { dateFormatter.format(Date(it)) } ?: "-"),
          strings.warrantyDays to "${passport.warrantyDays} ${if (isArabic) "يوم" else "days"}",
          strings.totalAmount to CurrencyFormatter.format(passport.totalAmountCents, passport.currencyCode, isArabic),
          strings.amountPaid to CurrencyFormatter.format(passport.amountPaidCents, passport.currencyCode, isArabic),
          strings.remainingBalance to CurrencyFormatter.format(passport.remainingBalanceCents, passport.currencyCode, isArabic),
        ),
      )
      if (shield != null) {
        y += 14f
        y = drawKeyValueCard(
          canvas = canvas,
          top = y,
          title = if (isArabic) "درع المسؤولية وفحص التسليم" else "Liability & Handover Shield",
          rows = listOf(
            (if (isArabic) "مستوى المخاطرة" else "Pre-Repair Risk") to shield.riskLevel.localizedLabel(isArabic),
            (if (isArabic) "فحص التسليم" else "Handover Status") to shield.handoverStatus.localizedLabel(isArabic),
            (if (isArabic) "فحوصات ما بعد الصيانة" else "Post-Checks Passed") to "${shield.passedPostCheckCount()}/${IntakeCheckItem.entries.size}",
            (if (isArabic) "ملاحظات المعاينة" else "Shield Notes") to
              (shield.handoverNotes.ifBlank { shield.preExistingCosmeticNotes }.ifBlank { "-" }),
          ),
        )
      }

      drawFooter(canvas, settings, maxOf(y + 24f, PAGE_HEIGHT - 105f), isArabic)
      doc.finishPage(page)

      FileOutputStream(outFile).use { doc.writeTo(it) }
    } finally {
      doc.close()
    }
    return outFile
  }

  private fun drawHeader(
    context: Context,
    canvas: Canvas,
    settings: ShopSettingsEntity,
    docTitle: String,
    docNumber: String,
  ): Float {
    val navyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#0F213D")
      style = Paint.Style.FILL
    }
    val tealPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#0D9488")
      style = Paint.Style.FILL
    }
    val whiteTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textSize = 18f
      typeface = Typeface.DEFAULT_BOLD
    }
    val whiteSub = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#CBD5E1")
      textSize = 10f
    }

    canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 96f, navyPaint)
    canvas.drawRect(0f, 92f, PAGE_WIDTH.toFloat(), 96f, tealPaint)

    var leftX = MARGIN
    if (settings.logoUri.isNotBlank()) {
      runCatching {
        val logoFile = File(settings.logoUri)
        val filesRoot = context.filesDir.canonicalPath + File.separator
        if (logoFile.canonicalPath.startsWith(filesRoot) && logoFile.exists()) {
          val bmp = BitmapFactory.decodeFile(logoFile.canonicalPath)
          if (bmp != null) {
            try {
              canvas.drawBitmap(bmp, null, RectF(MARGIN, 20f, MARGIN + 52f, 72f), null)
              leftX += 64f
            } finally {
              bmp.recycle()
            }
          }
        }
      }
    }

    canvas.drawText(settings.shopName.ifBlank { "FixFlow Workshop" }, leftX, 38f, whiteTitle)
    val contactLine = listOf(settings.shopPhone, settings.shopEmail, settings.shopAddress)
      .filter { it.isNotBlank() }
      .joinToString("  |  ")
    if (contactLine.isNotBlank()) {
      canvas.drawText(contactLine.take(66), leftX, 58f, whiteSub)
    }

    val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.WHITE
      textSize = 14f
      typeface = Typeface.DEFAULT_BOLD
      textAlign = Paint.Align.RIGHT
    }
    val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#5EEAD4")
      textSize = 11f
      typeface = Typeface.MONOSPACE
      textAlign = Paint.Align.RIGHT
    }
    canvas.drawText(docTitle, PAGE_WIDTH - MARGIN, 40f, badgePaint)
    canvas.drawText(docNumber, PAGE_WIDTH - MARGIN, 60f, numPaint)
    return 108f
  }

  private fun drawKeyValueCard(
    canvas: Canvas,
    top: Float,
    title: String,
    rows: List<Pair<String, String>>,
  ): Float {
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#F8FAFC")
      style = Paint.Style.FILL
    }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#E2E8F0")
      style = Paint.Style.STROKE
      strokeWidth = 1f
    }
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#0F213D")
      textSize = 12f
      typeface = Typeface.DEFAULT_BOLD
    }
    val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#64748B")
      textSize = 10.5f
    }
    val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#0F172A")
      textSize = 10.5f
      typeface = Typeface.DEFAULT_BOLD
    }

    val cardHeight = 32f + rows.size * 20f
    val rect = RectF(MARGIN, top, PAGE_WIDTH - MARGIN, top + cardHeight)
    canvas.drawRoundRect(rect, 8f, 8f, bgPaint)
    canvas.drawRoundRect(rect, 8f, 8f, borderPaint)
    canvas.drawText(title, MARGIN + 12f, top + 20f, titlePaint)

    var rowY = top + 40f
    rows.forEach { (k, v) ->
      canvas.drawText(k.take(26), MARGIN + 12f, rowY, keyPaint)
      canvas.drawText(v.take(56), MARGIN + 150f, rowY, valPaint)
      rowY += 20f
    }
    return top + cardHeight
  }

  private fun drawFooter(canvas: Canvas, settings: ShopSettingsEntity, yPos: Float, isArabic: Boolean) {
    val safeY = minOf(yPos, PAGE_HEIGHT - 70f)
    val linePaint = Paint().apply {
      color = Color.parseColor("#CBD5E1")
      strokeWidth = 1f
    }
    val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = Color.parseColor("#64748B")
      textSize = 9.5f
    }
    canvas.drawLine(MARGIN, safeY, PAGE_WIDTH - MARGIN, safeY, linePaint)
    val note = settings.invoiceFooterNote.ifBlank {
      if (isArabic) "شكراً لتعاملكم مع ورشتنا" else "FixFlow Repair Shop Management"
    }
    canvas.drawText(note.take(92), MARGIN, safeY + 18f, footerPaint)
    canvas.drawText(
      if (isArabic) "توقيع المستلم: ___________________" else "Customer Signature: ___________________",
      MARGIN,
      safeY + 40f,
      footerPaint,
    )
  }

  fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
    val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = mimeType
      putExtra(Intent.EXTRA_STREAM, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(intent, chooserTitle).apply {
      if (context !is android.app.Activity) {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    }
    context.startActivity(chooser)
  }

  fun printPdfFile(context: Context, file: File, jobName: String) {
    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
    val adapter = object : PrintDocumentAdapter() {
      override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback?,
        extras: Bundle?,
      ) {
        if (cancellationSignal?.isCanceled == true) {
          callback?.onLayoutCancelled()
          return
        }
        val info = PrintDocumentInfo.Builder(file.name)
          .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
          .setPageCount(1)
          .build()
        callback?.onLayoutFinished(info, true)
      }

      override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor?,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback?,
      ) {
        if (cancellationSignal?.isCanceled == true || destination == null) {
          callback?.onWriteCancelled()
          return
        }
        runCatching {
          FileInputStream(file).use { input ->
            FileOutputStream(destination.fileDescriptor).use { output ->
              input.copyTo(output)
            }
          }
          callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        }.onFailure {
          callback?.onWriteFailed(it.message)
        }
      }
    }
    printManager.print(jobName, adapter, null)
  }
}
