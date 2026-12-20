package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupManager
import com.example.data.local.FixFlowDatabase
import com.example.data.local.RepairOrderEntity
import com.example.data.local.ShopSettingsEntity
import com.example.data.repository.FixFlowRepository
import com.example.data.repository.StockActionResult
import com.example.domain.DeviceCategory
import com.example.domain.DocumentType
import com.example.domain.HandoverVerificationStatus
import com.example.domain.IntakeCheckItem
import com.example.domain.LiabilityShieldCodec
import com.example.domain.LiabilityShieldRecord
import com.example.domain.PaymentMethod
import com.example.domain.PaymentStatus
import com.example.domain.PreRepairRiskLevel
import com.example.domain.RepairPitfallsCatalog
import com.example.domain.RepairStatus
import com.example.domain.ReportCalculator
import com.example.domain.ReportDateRange
import com.example.i18n.EnglishStrings
import com.example.i18n.LocalAppStrings
import com.example.security.AuditAction
import com.example.security.AuditLogger
import com.example.security.AuditSeverity
import com.example.security.FixFlowPermission
import com.example.security.InMemoryAuditSink
import com.example.security.RbacPolicy
import com.example.security.StaffRole
import com.example.security.TenantBoundaryException
import com.example.security.TenantContext
import com.example.security.TenantSession
import com.example.ui.FixFlowUiState
import com.example.ui.screens.OrderDetailScreen
import com.example.ui.theme.FixFlowTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RealisticWorkshopStressRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private fun newInMemoryDb(context: Context): FixFlowDatabase =
    Room.inMemoryDatabaseBuilder(context, FixFlowDatabase::class.java)
      .allowMainThreadQueries()
      .build()

  @Test
  fun `stress migration v1 to v2 preserves multi record workshop dataset without data loss`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "stress_migration_v1_v2_${System.currentTimeMillis()}.db"
    val dbFile = context.getDatabasePath(dbName)
    dbFile.parentFile?.mkdirs()
    if (dbFile.exists()) dbFile.delete()

    val customerCount = 25
    val orderCount = 40
    val partCount = 15
    val invoiceCount = 20
    val paymentCount = 30
    val expenseCount = 10

    val v1Db = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
    try {
      v1Db.execSQL("CREATE TABLE IF NOT EXISTS `customers` (`id` TEXT NOT NULL, `fullName` TEXT NOT NULL, `phoneNumber` TEXT NOT NULL, `email` TEXT NOT NULL, `address` TEXT NOT NULL, `notes` TEXT NOT NULL, `isDemo` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
      v1Db.execSQL("CREATE TABLE IF NOT EXISTS `repair_orders` (`id` TEXT NOT NULL, `orderNumber` TEXT NOT NULL, `customerId` TEXT NOT NULL, `customerNameSnapshot` TEXT NOT NULL, `customerPhoneSnapshot` TEXT NOT NULL, `deviceCategory` TEXT NOT NULL, `deviceManufacturer` TEXT NOT NULL, `deviceModel` TEXT NOT NULL, `serialOrImei` TEXT NOT NULL, `reportedProblem` TEXT NOT NULL, `diagnosticNotes` TEXT NOT NULL, `conditionAtIntake` TEXT NOT NULL, `intakeChecklistJson` TEXT NOT NULL, `photoUrisJson` TEXT NOT NULL, `technicianName` TEXT NOT NULL, `warrantyDays` INTEGER NOT NULL, `estimatedCostCents` INTEGER NOT NULL, `laborCostCents` INTEGER NOT NULL, `partsCostCents` INTEGER NOT NULL, `discountCents` INTEGER NOT NULL, `taxRatePercent` REAL NOT NULL, `taxAmountCents` INTEGER NOT NULL, `totalAmountCents` INTEGER NOT NULL, `amountPaidCents` INTEGER NOT NULL, `remainingBalanceCents` INTEGER NOT NULL, `dateReceived` INTEGER NOT NULL, `expectedCompletionDate` INTEGER, `actualDeliveryDate` INTEGER, `status` TEXT NOT NULL, `isDemo` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
      v1Db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_repair_orders_orderNumber` ON `repair_orders` (`orderNumber`)")
      v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_repair_orders_customerId` ON `repair_orders` (`customerId`)")
      v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_repair_orders_status` ON `repair_orders` (`status`)")
      v1Db.execSQL("CREATE TABLE IF NOT EXISTS `repair_status_history` (`id` TEXT NOT NULL, `orderId` TEXT NOT NULL, `fromStatus` TEXT, `toStatus` TEXT NOT NULL, `note` TEXT NOT NULL, `changedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
      v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_repair_status_history_orderId` ON `repair_status_history` (`orderId`)")
      v1Db.execSQL("CREATE TABLE IF NOT EXISTS `repair_part_usages` (`id` TEXT NOT NULL, `orderId` TEXT NOT NULL, `partId` TEXT NOT NULL, `partNameSnapshot` TEXT NOT NULL, `skuSnapshot` TEXT NOT NULL, `quantity` INTEGER NOT NULL, `unitPurchaseCostCents` INTEGER NOT NULL, `unitSellingPriceCents` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
      v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_repair_part_usages_orderId` ON `repair_part_usages` (`orderId`)")
      v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_repair_part_usages_partId` ON `repair_part_usages` (`partId`)")
      v1Db.execSQL("CREATE TABLE IF NOT EXISTS `invoices` (`id` TEXT NOT NULL, `invoiceNumber` TEXT NOT NULL, `orderId` TEXT NOT NULL, `customerId` TEXT NOT NULL, `documentType` TEXT NOT NULL, `laborCostCents` INTEGER NOT NULL, `partsCostCents` INTEGER NOT NULL, `discountCents` INTEGER NOT NULL, `taxRatePercent` REAL NOT NULL, `taxAmountCents` INTEGER NOT NULL, `totalAmountCents` INTEGER NOT NULL, `amountPaidCents` INTEGER NOT NULL, `remainingBalanceCents` INTEGER NOT NULL, `paymentStatus` TEXT NOT NULL, `notes` TEXT NOT NULL, `isDemo` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
      v1Db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_invoices_invoiceNumber` ON `invoices` (`invoiceNumber`)")
      v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_invoices_orderId` ON `invoices` (`orderId`)")
      v1Db.execSQL("CREATE TABLE IF NOT EXISTS `payments` (`id` TEXT NOT NULL, `orderId` TEXT NOT NULL, `invoiceId` TEXT, `amountCents` INTEGER NOT NULL, `method` TEXT NOT NULL, `referenceNote` TEXT NOT NULL, `paidAt` INTEGER NOT NULL, `isDemo` INTEGER NOT NULL, PRIMARY KEY(`id`))")
      v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_orderId` ON `payments` (`orderId`)")
      v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_payments_invoiceId` ON `payments` (`invoiceId`)")
      v1Db.execSQL("CREATE TABLE IF NOT EXISTS `inventory_items` (`id` TEXT NOT NULL, `partName` TEXT NOT NULL, `category` TEXT NOT NULL, `sku` TEXT NOT NULL, `quantityAvailable` INTEGER NOT NULL, `minStockThreshold` INTEGER NOT NULL, `purchaseCostCents` INTEGER NOT NULL, `sellingPriceCents` INTEGER NOT NULL, `supplierName` TEXT NOT NULL, `isDemo` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
      v1Db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_inventory_items_sku` ON `inventory_items` (`sku`)")
      v1Db.execSQL("CREATE TABLE IF NOT EXISTS `inventory_movements` (`id` TEXT NOT NULL, `partId` TEXT NOT NULL, `partNameSnapshot` TEXT NOT NULL, `movementType` TEXT NOT NULL, `quantityDelta` INTEGER NOT NULL, `resultingQuantity` INTEGER NOT NULL, `orderId` TEXT, `note` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))")
      v1Db.execSQL("CREATE INDEX IF NOT EXISTS `index_inventory_movements_partId` ON `inventory_movements` (`partId`)")
      v1Db.execSQL("CREATE TABLE IF NOT EXISTS `expenses` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `category` TEXT NOT NULL, `amountCents` INTEGER NOT NULL, `date` INTEGER NOT NULL, `note` TEXT NOT NULL, `isDemo` INTEGER NOT NULL, PRIMARY KEY(`id`))")
      v1Db.execSQL("CREATE TABLE IF NOT EXISTS `shop_settings` (`id` INTEGER NOT NULL, `shopName` TEXT NOT NULL, `shopAddress` TEXT NOT NULL, `shopPhone` TEXT NOT NULL, `shopEmail` TEXT NOT NULL, `logoUri` TEXT NOT NULL, `currencyCode` TEXT NOT NULL, `languageCode` TEXT NOT NULL, `defaultTaxRatePercent` REAL NOT NULL, `taxEnabledByDefault` INTEGER NOT NULL, `invoicePrefix` TEXT NOT NULL, `orderPrefix` TEXT NOT NULL, `invoiceFooterNote` TEXT NOT NULL, `defaultWarrantyDays` INTEGER NOT NULL, `onboardingCompleted` INTEGER NOT NULL, `darkModeEnabled` INTEGER NOT NULL, `techniciansCsv` TEXT NOT NULL, `lastBackupAt` INTEGER, PRIMARY KEY(`id`))")
      v1Db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)")
      v1Db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'eb78142b9c3f2eeccb7891eb200eec58')")

      v1Db.execSQL("INSERT INTO shop_settings VALUES (1, 'FixFlow Central', '14 Bench St', '+201099', 'ops@fixflow.local', '', 'USD', 'en', 10.0, 1, 'INV', 'FF', 'Warranty terms apply', 60, 1, 0, 'Tarek,Nadia', NULL)")

      for (i in 1..customerCount) {
        v1Db.execSQL(
          "INSERT INTO customers VALUES ('cust-$i', 'Customer $i', '+2010000$i', 'c$i@test.local', 'Street $i', 'Note $i', 0, ${1700000000000L + i * 1000L})",
        )
      }
      for (i in 1..partCount) {
        v1Db.execSQL(
          "INSERT INTO inventory_items VALUES ('part-$i', 'Spare Part $i', 'Displays', 'SKU-V1-$i', ${10 + i}, 3, ${1500 + i * 100}, ${3000 + i * 200}, 'Main Supplier', 0, 1700000000000)",
        )
      }
      for (i in 1..orderCount) {
        val custIdx = ((i - 1) % customerCount) + 1
        val checklist = if (i % 2 == 0) "{\"power_on\":true,\"touch_ok\":true}" else "{}"
        val status = if (i % 4 == 0) "DELIVERED" else "IN_PROGRESS"
        v1Db.execSQL(
          "INSERT INTO repair_orders VALUES ('ord-$i', 'FF-2025-${i.toString().padStart(4, '0')}', 'cust-$custIdx', 'Customer $custIdx', '+2010000$custIdx', 'PHONE', 'Apple', 'iPhone ${12 + (i % 4)}', 'IMEI-$i', 'Issue $i', 'Diag $i', 'Fair', '$checklist', '[]', 'Tarek', 30, 12000, 8000, 4000, 0, 0.0, 0, 12000, 6000, 6000, ${1700000000000L + i * 10000L}, NULL, NULL, '$status', 0, 1700000000000)",
        )
      }
      for (i in 1..invoiceCount) {
        val custIdx = ((i - 1) % customerCount) + 1
        v1Db.execSQL(
          "INSERT INTO invoices VALUES ('inv-$i', 'INV-2025-${i.toString().padStart(4, '0')}', 'ord-$i', 'cust-$custIdx', 'INVOICE', 8000, 4000, 0, 0.0, 0, 12000, 6000, 6000, 'PARTIALLY_PAID', '', 0, 1700000000000, 1700000000000)",
        )
      }
      for (i in 1..paymentCount) {
        val ordIdx = ((i - 1) % invoiceCount) + 1
        v1Db.execSQL(
          "INSERT INTO payments VALUES ('pay-$i', 'ord-$ordIdx', 'inv-$ordIdx', 4000, 'CASH', 'Installment $i', ${1700000000000L + i * 5000L}, 0)",
        )
      }
      for (i in 1..expenseCount) {
        v1Db.execSQL(
          "INSERT INTO expenses VALUES ('exp-$i', 'Bench Expense $i', 'Utilities', ${500 * i}, ${1700000000000L + i * 5000L}, 'Migrated expense', 0)",
        )
      }
      v1Db.version = 1
    } finally {
      v1Db.close()
    }

    val migratedDb = Room.databaseBuilder(context, FixFlowDatabase::class.java, dbName)
      .addMigrations(FixFlowDatabase.MIGRATION_1_2)
      .allowMainThreadQueries()
      .build()

    try {
      assertEquals(2, migratedDb.openHelper.writableDatabase.version)
      val dao = migratedDb.dao()
      assertEquals("FixFlow Central", dao.getShopSettingsOnce()?.shopName)
      assertEquals(customerCount, dao.getAllCustomersOnce().size)
      assertEquals(orderCount, dao.getAllOrdersOnce().size)
      assertEquals(partCount, dao.getAllInventoryItemsOnce().size)
      assertEquals(invoiceCount, dao.getAllInvoicesOnce().size)
      assertEquals(paymentCount, dao.getAllPaymentsOnce().size)
      assertEquals(expenseCount, dao.getAllExpensesOnce().size)
      assertEquals(orderCount * 12000L, dao.getAllOrdersOnce().sumOf { it.totalAmountCents })

      dao.getAllOrdersOnce().forEach { migratedOrder ->
        val shield = LiabilityShieldCodec.decodeFromIntakeChecklistJson(migratedOrder.intakeChecklistJson)
        assertEquals(PreRepairRiskLevel.LOW, shield.riskLevel)
        assertEquals(HandoverVerificationStatus.PENDING, shield.handoverStatus)
      }
    } finally {
      migratedDb.close()
      dbFile.delete()
    }
  }

  @Test
  fun `partial payments multiple refunds over refund guard and report summary reconciliation`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = newInMemoryDb(context)
    try {
      val repo = FixFlowRepository(db, context)
      repo.ensureDefaultSettings()

      val customer = repo.saveCustomer(null, "Mona Adel", "+201112223344", "", "", "").getOrThrow()
      val part = repo.saveInventoryItem(
        existingId = null,
        partName = "OLED Display",
        category = "Displays",
        sku = "OLED-15",
        quantityAvailable = 5,
        minStockThreshold = 2,
        purchaseCostCents = 2000L,
        sellingPriceCents = 6000L,
        supplierName = "PrimeParts",
      ).getOrThrow()

      val order = repo.createRepairOrder(
        customerId = customer.id,
        deviceCategory = DeviceCategory.PHONE.name,
        deviceManufacturer = "Apple",
        deviceModel = "iPhone 15",
        serialOrImei = "SN-IP15-1",
        reportedProblem = "Cracked screen",
        diagnosticNotes = "",
        conditionAtIntake = "Frame scratch",
        intakeChecklistJson = "{}",
        photoUrisJson = "[]",
        technicianName = "Lead Tech",
        warrantyDays = 90,
        estimatedCostCents = 16500L,
        laborCostCents = 10000L,
        discountCents = 1000L,
        taxRatePercent = 10.0,
        expectedCompletionDate = null,
      ).getOrThrow()

      assertEquals(StockActionResult.Success, repo.addPartToOrder(order.id, part.id, 1))
      // Total = (10000 + 6000 - 1000) * 1.10 = 16500
      val afterPart = db.dao().getOrderById(order.id)!!
      assertEquals(16500L, afterPart.totalAmountCents)

      repo.recordPayment(order.id, 5000L, PaymentMethod.CASH, "Deposit").getOrThrow()
      repo.recordPayment(order.id, 6500L, PaymentMethod.CARD_TERMINAL_REF, "Second tranche").getOrThrow()
      val invoiceMid = repo.generateOrUpgradeDocument(order.id, DocumentType.INVOICE).getOrThrow()
      assertEquals(11500L, invoiceMid.amountPaidCents)
      assertEquals(5000L, invoiceMid.remainingBalanceCents)
      assertEquals(PaymentStatus.PARTIALLY_PAID, invoiceMid.paymentStatus)

      repo.issueRefund(order.id, 1500L, PaymentMethod.CASH, "Accessory adjustment").getOrThrow()
      repo.issueRefund(order.id, 1000L, PaymentMethod.CARD_TERMINAL_REF, "Service discount").getOrThrow()
      val afterRefunds = db.dao().getOrderById(order.id)!!
      assertEquals(9000L, afterRefunds.amountPaidCents)
      assertEquals(7500L, afterRefunds.remainingBalanceCents)

      // Over-refund guard must reject 9001c and keep database net paid unchanged
      val overRefundResult = repo.issueRefund(order.id, 9001L, PaymentMethod.CASH, "Over-refund attempt")
      assertTrue(overRefundResult.isFailure)
      assertEquals(9000L, db.dao().getOrderById(order.id)!!.amountPaidCents)

      repo.addExpense("Soldering Tips", "Supplies", 3000L, "Monthly consumable").getOrThrow()

      val summary = ReportCalculator.calculateSummary(
        orders = db.dao().getAllOrdersOnce(),
        partUsages = db.dao().getAllPartUsagesOnce(),
        payments = db.dao().getAllPaymentsOnce(),
        expenses = db.dao().getAllExpensesOnce(),
        inventoryItems = db.dao().getAllInventoryItemsOnce(),
        rangeStartMillis = ReportCalculator.rangeStartMillis(ReportDateRange.ALL_TIME),
        refunds = db.dao().getAllRefundsOnce(),
      )
      assertEquals(16500L, summary.billedRevenueCents)
      assertEquals(9000L, summary.paymentsReceivedCents)
      assertEquals(7500L, summary.outstandingBalancesCents)
      assertEquals(2000L, summary.partsPurchaseCostCents)
      assertEquals(14500L, summary.estimatedGrossProfitCents)
      assertEquals(3000L, summary.totalExpensesCents)
      assertEquals(11500L, summary.netOperatingEstimateCents)
    } finally {
      db.close()
    }
  }

  @Test
  fun `inventory duplicate sku guard sequential stock adjustments rbac negative override and ledger balance`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = newInMemoryDb(context)
    try {
      val tenantContext = TenantContext()
      val repo = FixFlowRepository(db, context, externalTenantContext = tenantContext)
      repo.ensureDefaultSettings()

      val customer = repo.saveCustomer(null, "Sami Hassan", "+201200001111", "", "", "").getOrThrow()
      val part = repo.saveInventoryItem(
        existingId = null,
        partName = "Charging Flex",
        category = "Ports",
        sku = "FLEX-IP15",
        quantityAvailable = 10,
        minStockThreshold = 2,
        purchaseCostCents = 800L,
        sellingPriceCents = 2500L,
        supplierName = "PartsHub",
      ).getOrThrow()

      // Duplicate SKU guard (including lowercase/whitespace normalized match)
      val dupSku = repo.saveInventoryItem(
        existingId = null,
        partName = "Duplicate Flex",
        category = "Ports",
        sku = "flex-ip15",
        quantityAvailable = 4,
        minStockThreshold = 1,
        purchaseCostCents = 500L,
        sellingPriceCents = 1500L,
        supplierName = "Other",
      )
      assertTrue(dupSku.isFailure)
      assertEquals("DUPLICATE_SKU", dupSku.exceptionOrNull()?.message)

      // Sequential stock adjustments: 10 + 5 - 3 = 12
      assertEquals(StockActionResult.Success, repo.adjustInventoryStock(part.id, 5, "Restock shipment"))
      assertEquals(StockActionResult.Success, repo.adjustInventoryStock(part.id, -3, "Bench inspection loss"))

      val order = repo.createRepairOrder(
        customerId = customer.id,
        deviceCategory = DeviceCategory.PHONE.name,
        deviceManufacturer = "Apple",
        deviceModel = "iPhone 15",
        serialOrImei = "",
        reportedProblem = "No charging",
        diagnosticNotes = "",
        conditionAtIntake = "",
        intakeChecklistJson = "{}",
        photoUrisJson = "[]",
        technicianName = "Lead Tech",
        warrantyDays = 30,
        estimatedCostCents = 5000L,
        laborCostCents = 2500L,
        discountCents = 0L,
        taxRatePercent = 0.0,
        expectedCompletionDate = null,
      ).getOrThrow()

      // Deduct 2 units via order -> 12 - 2 = 10
      assertEquals(StockActionResult.Success, repo.addPartToOrder(order.id, part.id, 2))
      assertEquals(10, db.dao().getInventoryItemById(part.id)!!.quantityAvailable)

      // Requesting 12 when 10 available without override -> InsufficientStock(10, 12)
      val insufficient = repo.adjustInventoryStock(part.id, -12, "Need override", allowNegativeOverride = false)
      assertTrue(insufficient is StockActionResult.InsufficientStock)
      assertEquals(10, (insufficient as StockActionResult.InsufficientStock).available)
      assertEquals(12, insufficient.requested)

      // Technician cannot authorize negative stock override
      tenantContext.updateSession(TenantSession(actorUserId = "tech-1", role = StaffRole.TECHNICIAN))
      val techDenied = repo.adjustInventoryStock(part.id, -12, "Tech attempt", allowNegativeOverride = true)
      assertTrue(techDenied is StockActionResult.Error)
      assertEquals(10, db.dao().getInventoryItemById(part.id)!!.quantityAvailable)

      // Manager CAN authorize negative stock override: 10 - 12 = -2
      tenantContext.updateSession(TenantSession(actorUserId = "mgr-1", role = StaffRole.MANAGER))
      assertEquals(
        StockActionResult.Success,
        repo.adjustInventoryStock(part.id, -12, "Approved backorder", allowNegativeOverride = true),
      )

      val finalPart = db.dao().getInventoryItemById(part.id)!!
      val movements = db.dao().getAllInventoryMovementsOnce().filter { it.partId == part.id }
      assertEquals(-2, finalPart.quantityAvailable)
      assertEquals(finalPart.quantityAvailable, movements.sumOf { it.quantityDelta })
    } finally {
      db.close()
    }
  }

  @Test
  fun `security rbac matrix tenant boundary audit redaction pitfalls catalog and liability shield codec`() {
    // 1. RBAC matrix across all 6 roles
    assertTrue(RbacPolicy.hasPermission(StaffRole.OWNER, FixFlowPermission.MANAGE_STAFF_AND_ROLES))
    assertTrue(RbacPolicy.hasPermission(StaffRole.OWNER, FixFlowPermission.EDIT_REPAIR_ORDER))
    assertTrue(RbacPolicy.hasPermission(StaffRole.MANAGER, FixFlowPermission.EDIT_REPAIR_ORDER))
    assertTrue(RbacPolicy.hasPermission(StaffRole.MANAGER, FixFlowPermission.AUTHORIZE_NEGATIVE_STOCK))
    assertFalse(RbacPolicy.hasPermission(StaffRole.MANAGER, FixFlowPermission.MANAGE_STAFF_AND_ROLES))
    assertTrue(RbacPolicy.hasPermission(StaffRole.TECHNICIAN, FixFlowPermission.EDIT_REPAIR_ORDER))
    assertFalse(RbacPolicy.hasPermission(StaffRole.TECHNICIAN, FixFlowPermission.ISSUE_REFUND))
    assertTrue(RbacPolicy.hasPermission(StaffRole.CASHIER, FixFlowPermission.RECORD_PAYMENT))
    assertFalse(RbacPolicy.hasPermission(StaffRole.CASHIER, FixFlowPermission.EDIT_REPAIR_ORDER))
    assertTrue(RbacPolicy.hasPermission(StaffRole.INVENTORY_CLERK, FixFlowPermission.MODIFY_INVENTORY_STOCK))
    assertFalse(RbacPolicy.hasPermission(StaffRole.INVENTORY_CLERK, FixFlowPermission.EDIT_REPAIR_ORDER))
    assertTrue(RbacPolicy.hasPermission(StaffRole.VIEWER, FixFlowPermission.VIEW_DASHBOARD))
    assertFalse(RbacPolicy.hasPermission(StaffRole.VIEWER, FixFlowPermission.EDIT_REPAIR_ORDER))

    // 2. Tenant boundary & audit credential redaction
    val sink = InMemoryAuditSink()
    val logger = AuditLogger(sink)
    val tenantCtx = TenantContext(
      initialSession = TenantSession(tenantId = "workshop-alpha", branchId = "branch-1", role = StaffRole.MANAGER),
      auditLogger = logger,
    )
    var thrown: TenantBoundaryException? = null
    try {
      tenantCtx.validateTenantBoundary("workshop-beta", "RepairOrder", "ord-foreign")
    } catch (e: TenantBoundaryException) {
      thrown = e
    }
    assertNotNull(thrown)
    assertEquals(AuditAction.TENANT_BOUNDARY_VIOLATION, sink.readRecent(1).first().action)

    val redactedEntry = logger.log(
      session = tenantCtx.current(),
      action = AuditAction.AI_DIAGNOSTIC_RUN,
      targetType = "Diagnostic",
      targetId = "ord-1",
      summary = "Call failed using AIzaSyDTestSecretKey1234567890abcd and Bearer tok-999",
      severity = AuditSeverity.WARNING,
      metadata = mapOf("apiKey" to "should_strip", "password" to "secret123", "engine" to "awn-core"),
    )
    assertFalse(redactedEntry.summary.contains("AIza"))
    assertFalse(redactedEntry.summary.contains("tok-999"))
    assertTrue(redactedEntry.summary.contains("[REDACTED]"))
    assertFalse(redactedEntry.metadataJson.contains("should_strip"))
    assertFalse(redactedEntry.metadataJson.contains("secret123"))
    assertTrue(redactedEntry.metadataJson.contains("awn-core"))

    // 3. Repair Pitfalls catalog search (EN & AR) and isolation
    assertEquals(10, RepairPitfallsCatalog.entries.size)
    assertTrue(RepairPitfallsCatalog.search("boot loop", null).any { it.id == "pitfall_phone_bootloop_sensor_flex" })
    assertTrue(RepairPitfallsCatalog.search("فيوز حراري", null).any { it.id == "pitfall_appliance_thermal_fuse" })
    assertEquals(DeviceCategory.PHONE, RepairPitfallsCatalog.mapWorkshopCategory("Smartphone"))
    assertTrue(RepairPitfallsCatalog.entries.none { it.apparentSymptomEn.contains("ORA", ignoreCase = true) })

    // 4. LiabilityShieldCodec preserves intake booleans and round-trips shield metadata
    val baseChecklist = "{\"${IntakeCheckItem.POWER_ON.key}\":true,\"${IntakeCheckItem.TOUCH_RESPONSIVE.key}\":false}"
    val shield = LiabilityShieldRecord(
      riskLevel = PreRepairRiskLevel.HIGH,
      preExistingCosmeticNotes = "Hairline crack near lower bezel",
      dataBackupAcknowledged = true,
      highRiskAcknowledged = true,
      handoverStatus = HandoverVerificationStatus.PASSED,
      postCheckMap = mapOf(
        IntakeCheckItem.POWER_ON.key to true,
        IntakeCheckItem.TOUCH_RESPONSIVE.key to true,
      ),
      handoverNotes = "Tested brightness & touch response",
      verifiedAtMillis = 1765000000000L,
    )
    val mergedJson = LiabilityShieldCodec.mergeIntoIntakeChecklistJson(baseChecklist, shield)
    val booleans = LiabilityShieldCodec.extractChecklistBooleans(mergedJson)
    assertEquals(true, booleans[IntakeCheckItem.POWER_ON.key])
    assertEquals(false, booleans[IntakeCheckItem.TOUCH_RESPONSIVE.key])
    val decoded = LiabilityShieldCodec.decodeFromIntakeChecklistJson(mergedJson)
    assertEquals(shield, decoded)

    val shareText = LiabilityShieldCodec.buildTechnicalShareSummary("FF-2026-0099", "Apple iPhone 14", decoded, false)
    assertTrue(shareText.contains("FF-2026-0099"))
    assertTrue(shareText.contains("High Risk"))
    assertTrue(shareText.contains("All Checks Passed"))
  }

  @Test
  fun `backup restore preserves fifty plus records rejects corrupt payload and neutralizes csv formulas`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val sourceDb = newInMemoryDb(context)
    val targetDb = newInMemoryDb(context)
    try {
      val sourceRepo = FixFlowRepository(sourceDb, context)
      sourceRepo.ensureDefaultSettings()

      val customerIds = mutableListOf<String>()
      for (i in 1..15) {
        val c = sourceRepo.saveCustomer(
          existingId = null,
          fullName = if (i == 1) "=cmd|' /C calc'!A0" else "Workshop Client $i",
          phoneNumber = "+2010000${i.toString().padStart(2, '0')}",
          email = "client$i@workshop.local",
          address = "District $i",
          notes = "+1+1 formula note",
        ).getOrThrow()
        customerIds.add(c.id)
      }

      for (i in 1..12) {
        sourceRepo.saveInventoryItem(
          existingId = null,
          partName = "Stock Part $i",
          category = "Hardware",
          sku = "BK-SKU-$i",
          quantityAvailable = 10 + i,
          minStockThreshold = 2,
          purchaseCostCents = 1000L * i,
          sellingPriceCents = 2000L * i,
          supplierName = "Supplier $i",
        ).getOrThrow()
      }

      val shieldedChecklist = LiabilityShieldCodec.mergeIntoIntakeChecklistJson(
        existingJson = "{\"${IntakeCheckItem.POWER_ON.key}\":true}",
        shield = LiabilityShieldRecord(
          riskLevel = PreRepairRiskLevel.CRITICAL,
          preExistingCosmeticNotes = "Liquid indicator red",
          dataBackupAcknowledged = true,
          highRiskAcknowledged = true,
          handoverStatus = HandoverVerificationStatus.ISSUES_NOTED,
          postCheckMap = mapOf(
            IntakeCheckItem.POWER_ON.key to true,
            IntakeCheckItem.TOUCH_RESPONSIVE.key to false,
          ),
          handoverNotes = "Board repaired; proximity sensor weak",
        ),
      )

      var shieldedOrderNumber = ""
      for (i in 1..25) {
        val custId = customerIds[(i - 1) % customerIds.size]
        val order = sourceRepo.createRepairOrder(
          customerId = custId,
          deviceCategory = DeviceCategory.LAPTOP.name,
          deviceManufacturer = "Dell",
          deviceModel = if (i == 1) "@SUM(1+1)" else "XPS $i",
          serialOrImei = "-2+3",
          reportedProblem = "Power rail check $i",
          diagnosticNotes = "Bench note $i",
          conditionAtIntake = "Scuffs",
          intakeChecklistJson = if (i == 1) shieldedChecklist else "{}",
          photoUrisJson = "[]",
          technicianName = "Lead Tech",
          warrantyDays = 45,
          estimatedCostCents = 9000L,
          laborCostCents = 5000L,
          discountCents = 0L,
          taxRatePercent = 0.0,
          expectedCompletionDate = null,
        ).getOrThrow()
        if (i == 1) shieldedOrderNumber = order.orderNumber
      }

      for (i in 1..10) {
        sourceRepo.addExpense("Utility $i", "Rent", 1500L * i, "Expense $i").getOrThrow()
      }

      val backupJson = sourceRepo.exportBackupJson()

      // Corrupt backup must fail safely without deleting source data
      val corruptResult = sourceRepo.restoreBackupJson("{not_valid_json")
      assertTrue(corruptResult.isFailure)
      assertEquals(25, sourceDb.dao().getAllOrdersOnce().size)

      // CSV injection neutralization check
      val ordersCsv = sourceRepo.exportOrdersCsv()
      val customersCsv = sourceRepo.exportCustomersCsv()
      assertTrue(ordersCsv.contains("\"'=cmd|' /C calc'!A0\""))
      assertTrue(ordersCsv.contains("\"'@SUM(1+1)\""))
      assertTrue(ordersCsv.contains("\"'-2+3\""))
      assertTrue(customersCsv.contains("\"'+1+1 formula note\""))

      // Restore into target DB and verify 62+ records and Liability Shield fidelity
      val targetRepo = FixFlowRepository(targetDb, context)
      targetRepo.ensureDefaultSettings()
      assertTrue(targetRepo.restoreBackupJson(backupJson).isSuccess)

      assertEquals(15, targetDb.dao().getAllCustomersOnce().size)
      assertEquals(12, targetDb.dao().getAllInventoryItemsOnce().size)
      assertEquals(25, targetDb.dao().getAllOrdersOnce().size)
      assertEquals(10, targetDb.dao().getAllExpensesOnce().size)

      val restoredShieldedOrder = targetDb.dao().getAllOrdersOnce().first { it.orderNumber == shieldedOrderNumber }
      val restoredBooleans = LiabilityShieldCodec.extractChecklistBooleans(restoredShieldedOrder.intakeChecklistJson)
      val restoredShield = LiabilityShieldCodec.decodeFromIntakeChecklistJson(restoredShieldedOrder.intakeChecklistJson)
      assertEquals(true, restoredBooleans[IntakeCheckItem.POWER_ON.key])
      assertEquals(PreRepairRiskLevel.CRITICAL, restoredShield.riskLevel)
      assertEquals(HandoverVerificationStatus.ISSUES_NOTED, restoredShield.handoverStatus)
      assertEquals("Liquid indicator red", restoredShield.preExistingCosmeticNotes)
      assertEquals(true, restoredShield.postCheckMap[IntakeCheckItem.POWER_ON.key])
      assertEquals(false, restoredShield.postCheckMap[IntakeCheckItem.TOUCH_RESPONSIVE.key])
    } finally {
      sourceDb.close()
      targetDb.close()
    }
  }

  @Test
  fun `order detail screen displays liability shield card and persists handover verification dialog`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = newInMemoryDb(context)
    try {
      val repo = FixFlowRepository(db, context)
      val initialOrder: RepairOrderEntity = runBlocking {
        repo.ensureDefaultSettings()
        val cust = repo.saveCustomer(null, "Tariq Nabil", "+201555112233", "", "", "").getOrThrow()
        val initialChecklist = LiabilityShieldCodec.mergeIntoIntakeChecklistJson(
          existingJson = "{\"${IntakeCheckItem.POWER_ON.key}\":true}",
          shield = LiabilityShieldRecord(
            riskLevel = PreRepairRiskLevel.HIGH,
            preExistingCosmeticNotes = "Corner dent on housing",
            dataBackupAcknowledged = true,
            highRiskAcknowledged = true,
          ),
        )
        repo.createRepairOrder(
          customerId = cust.id,
          deviceCategory = DeviceCategory.PHONE.name,
          deviceManufacturer = "Samsung",
          deviceModel = "Galaxy S23",
          serialOrImei = "IMEI-S23",
          reportedProblem = "Battery swap",
          diagnosticNotes = "Bench test",
          conditionAtIntake = "Corner dent",
          intakeChecklistJson = initialChecklist,
          photoUrisJson = "[]",
          technicianName = "Lead Tech",
          warrantyDays = 90,
          estimatedCostCents = 7500L,
          laborCostCents = 4000L,
          discountCents = 0L,
          taxRatePercent = 0.0,
          expectedCompletionDate = null,
        ).getOrThrow()
      }

      composeTestRule.setContent {
        var currentOrder by remember { mutableStateOf(initialOrder) }
        val scope = rememberCoroutineScope()
        FixFlowTheme(darkTheme = false) {
          CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
            OrderDetailScreen(
              orderId = currentOrder.id,
              state = FixFlowUiState(
                isLoading = false,
                settings = ShopSettingsEntity(languageCode = "en", shopName = "FixFlow Stress Shop"),
                orders = listOf(currentOrder),
              ),
              onBack = {},
              onEditOrder = {},
              onDeleteOrder = {},
              onUpdateStatus = { _, _, _ -> },
              onAddPartToOrder = { _, _, _, _, _ -> },
              onRemovePartFromOrder = {},
              onRecordPayment = { _, _, _, _, _ -> },
              onOpenDocumentPreview = { _, _ -> },
              onShowMessage = {},
              onUpdateLiabilityShield = { orderId, updatedShield ->
                scope.launch {
                  repo.updateOrderLiabilityShield(orderId, updatedShield).onSuccess { saved ->
                    currentOrder = saved
                  }
                }
              },
            )
          }
        }
      }

      composeTestRule.onNodeWithTag("order_detail_screen")
        .performScrollToNode(hasTestTag("order_liability_shield_card"))
      composeTestRule.onNodeWithTag("order_liability_shield_card").assertIsDisplayed()

      composeTestRule.onNodeWithTag("open_handover_shield_dialog_button")
        .performScrollTo()
        .performClick()
      composeTestRule.onNodeWithTag("handover_shield_dialog").assertIsDisplayed()

      composeTestRule.onNodeWithTag("handover_status_chip_PASSED")
        .performScrollTo()
        .performClick()
      composeTestRule.onNodeWithTag("post_check_checkbox_${IntakeCheckItem.POWER_ON.key}")
        .performScrollTo()
        .performClick()
      composeTestRule.onNodeWithTag("post_check_checkbox_${IntakeCheckItem.TOUCH_RESPONSIVE.key}")
        .performScrollTo()
        .performClick()
      composeTestRule.onNodeWithTag("handover_notes_input")
        .performScrollTo()
        .performTextInput("Full post-repair test passed")
      composeTestRule.onNodeWithTag("confirm_handover_shield_button")
        .performScrollTo()
        .performClick()

      composeTestRule.waitUntil(timeoutMillis = 5000) {
        ShadowLooper.idleMainLooper()
        val persisted = runBlocking { db.dao().getOrderById(initialOrder.id) }
        persisted != null &&
          LiabilityShieldCodec.decodeFromIntakeChecklistJson(persisted.intakeChecklistJson).handoverStatus ==
          HandoverVerificationStatus.PASSED
      }

      val persisted = runBlocking { db.dao().getOrderById(initialOrder.id)!! }
      val savedShield = LiabilityShieldCodec.decodeFromIntakeChecklistJson(persisted.intakeChecklistJson)
      val savedBooleans = LiabilityShieldCodec.extractChecklistBooleans(persisted.intakeChecklistJson)
      assertEquals(HandoverVerificationStatus.PASSED, savedShield.handoverStatus)
      assertEquals(true, savedShield.postCheckMap[IntakeCheckItem.POWER_ON.key])
      assertEquals(true, savedShield.postCheckMap[IntakeCheckItem.TOUCH_RESPONSIVE.key])
      assertEquals("Full post-repair test passed", savedShield.handoverNotes)
      assertEquals(true, savedBooleans[IntakeCheckItem.POWER_ON.key])
    } finally {
      db.close()
    }
  }
}
