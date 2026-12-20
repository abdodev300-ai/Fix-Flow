package com.example

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.BackupManager
import com.example.data.local.FixFlowDatabase
import com.example.data.local.ShopSettingsEntity
import com.example.data.repository.FixFlowRepository
import com.example.data.repository.StockActionResult
import com.example.domain.DeviceCategory
import com.example.domain.DocumentType
import com.example.domain.PaymentMethod
import com.example.domain.PaymentStatus
import com.example.domain.RepairStatus
import com.example.domain.ReportCalculator
import com.example.security.AuditAction
import com.example.security.AuditSeverity
import com.example.security.RbacDeniedException
import com.example.security.StaffRole
import com.example.ui.FixFlowApp
import com.example.ui.FixFlowViewModel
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
class Phase2UpgradeRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `migration 1 to 2 preserves all v1 data and creates v2 enterprise tables cleanly`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val dbName = "phase2_migration_test_${System.currentTimeMillis()}.db"
    val dbFile = context.getDatabasePath(dbName)
    dbFile.parentFile?.mkdirs()
    if (dbFile.exists()) dbFile.delete()

    // 1. Create a genuine v1 SQLite database matching 1.json DDL + populate rows across baseline tables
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

      v1Db.execSQL("INSERT INTO shop_settings VALUES (1, 'Legacy Shop', 'Main St', '+20111', 'legacy@shop.com', '', 'EGP', 'ar', 14.0, 1, 'INV', 'FF', 'Thanks', 30, 1, 0, 'Ali', NULL)")
      v1Db.execSQL("INSERT INTO customers VALUES ('cust-v1', 'Hossam Ali', '+20100001', 'h@e.com', 'Giza', 'VIP', 0, 1700000000000)")
      v1Db.execSQL("INSERT INTO repair_orders VALUES ('ord-v1', 'FF-1001', 'cust-v1', 'Hossam Ali', '+20100001', 'SMARTPHONE', 'Apple', 'iPhone 14', 'IMEI-99', 'Screen cracked', 'Checked', 'Good', '{}', '[]', 'Ali', 30, 10000, 5000, 5000, 0, 0.0, 0, 10000, 10000, 0, 1700000000000, NULL, NULL, 'DELIVERED', 0, 1700000000000)")
      v1Db.execSQL("INSERT INTO invoices VALUES ('inv-v1', 'INV-1001', 'ord-v1', 'cust-v1', 'INVOICE', 5000, 5000, 0, 0.0, 0, 10000, 10000, 0, 'PAID', '', 0, 1700000000000, 1700000000000)")
      v1Db.execSQL("INSERT INTO payments VALUES ('pay-v1', 'ord-v1', 'inv-v1', 10000, 'CASH', 'Full', 1700000000000, 0)")
      v1Db.version = 1
    } finally {
      v1Db.close()
    }

    // 2. Open with Room v2 + explicit MIGRATION_1_2 (Room validates exact v2 table schemas!)
    val migratedDb = Room.databaseBuilder(context, FixFlowDatabase::class.java, dbName)
      .addMigrations(FixFlowDatabase.MIGRATION_1_2)
      .allowMainThreadQueries()
      .build()

    try {
      val sqlite = migratedDb.openHelper.writableDatabase
      assertEquals(2, sqlite.version)

      val dao = migratedDb.dao()
      assertEquals("Legacy Shop", dao.getShopSettingsOnce()?.shopName)
      assertEquals("ar", dao.getShopSettingsOnce()?.languageCode)
      assertEquals(1, dao.getAllCustomersOnce().size)
      assertEquals("Hossam Ali", dao.getAllCustomersOnce().first().fullName)
      assertEquals(1, dao.getAllOrdersOnce().size)
      assertEquals(10000L, dao.getAllOrdersOnce().first().amountPaidCents)
      assertEquals(1, dao.getAllInvoicesOnce().size)
      assertEquals(1, dao.getAllPaymentsOnce().size)

      // Verify enterprise tables exist and support read/write
      val repo = FixFlowRepository(migratedDb, context)
      val supplier = repo.saveSupplier(null, "Cairo Screens", "Mona", "+20122", "mona@parts.com", "DownTown", 2, "Primary").getOrThrow()
      assertEquals(1, dao.getAllSuppliersOnce().size)
      assertEquals(supplier.id, dao.getAllSuppliersOnce().first().id)

      val staff = repo.saveStaffMember(null, "Karim Tech", StaffRole.TECHNICIAN, "+20155", "Microsoldering").getOrThrow()
      assertEquals(1, dao.getAllStaffMembersOnce().size)
      assertEquals(staff.id, dao.getAllStaffMembersOnce().first().id)

      val refund = repo.issueRefund("ord-v1", 2500L, PaymentMethod.CASH, "Partial goodwill discount").getOrThrow()
      assertEquals(2500L, refund.amountCents)
      assertEquals(7500L, dao.getOrderById("ord-v1")?.amountPaidCents)
      assertEquals(2500L, dao.getOrderById("ord-v1")?.remainingBalanceCents)
      assertEquals(PaymentStatus.PARTIALLY_PAID, dao.getInvoiceByOrderId("ord-v1")?.paymentStatus)

      val logs = dao.getAuditLogsOnce()
      assertTrue(logs.any { it.action == AuditAction.SUPPLIER_SAVED.name })
      assertTrue(logs.any { it.action == AuditAction.STAFF_SAVED.name })
      assertTrue(logs.any { it.action == AuditAction.REFUND_ISSUED.name })
    } finally {
      migratedDb.close()
      dbFile.delete()
    }
  }

  @Test
  fun `rbac enforces active staff role permissions and persists denial audit logs`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, FixFlowDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = FixFlowRepository(db, context)
      repo.ensureDefaultSettings()

      val customer = repo.saveCustomer(null, "Omar", "+2010", "", "", "").getOrThrow()
      val part = repo.saveInventoryItem(null, "USB-C Port", "Charging", "USBC-1", 1, 1, 200L, 500L, "").getOrThrow()
      val order = repo.createRepairOrder(
        customerId = customer.id,
        deviceCategory = DeviceCategory.PHONE.name,
        deviceManufacturer = "Samsung",
        deviceModel = "A54",
        serialOrImei = "",
        reportedProblem = "No charge",
        diagnosticNotes = "",
        conditionAtIntake = "",
        intakeChecklistJson = "{}",
        photoUrisJson = "[]",
        technicianName = "Youssef",
        warrantyDays = 30,
        estimatedCostCents = 1000L,
        laborCostCents = 1000L,
        discountCents = 0L,
        taxRatePercent = 0.0,
        expectedCompletionDate = null,
      ).getOrThrow()
      repo.recordPayment(order.id, 1000L, PaymentMethod.CASH, "Paid").getOrThrow()

      val tech = repo.saveStaffMember(null, "Youssef", StaffRole.TECHNICIAN, "", "Boards").getOrThrow()
      val cashier = repo.saveStaffMember(null, "Noura", StaffRole.CASHIER, "", "Front Desk").getOrThrow()
      val manager = repo.saveStaffMember(null, "Rami", StaffRole.MANAGER, "", "Ops").getOrThrow()

      // Switch to TECHNICIAN
      repo.switchActiveOperator(tech.id).getOrThrow()

      // Technician CAN update status
      repo.updateOrderStatus(order.id, RepairStatus.IN_PROGRESS, "Diagnostics complete")
      assertEquals(RepairStatus.IN_PROGRESS, db.dao().getOrderById(order.id)?.status)

      // Technician CANNOT delete customer, issue refund, export backup, or authorize negative stock
      val refundRes = repo.issueRefund(order.id, 500L, PaymentMethod.CASH, "Not allowed")
      assertTrue(refundRes.isFailure)
      assertTrue(refundRes.exceptionOrNull() is RbacDeniedException)

      val negStock = repo.addPartToOrder(order.id, part.id, 3, allowNegativeOverride = true)
      assertTrue(negStock is StockActionResult.Error)

      var deleteBlocked = false
      try {
        repo.deleteCustomer(customer.id)
      } catch (_: RbacDeniedException) {
        deleteBlocked = true
      }
      assertTrue(deleteBlocked)
      assertNotNull(db.dao().getCustomerById(customer.id))

      // Switch to CASHIER -> CAN save customer, CANNOT issue refund or modify inventory stock
      repo.switchActiveOperator(cashier.id).getOrThrow()
      assertTrue(repo.saveCustomer(null, "Cashier Client", "+2011", "", "", "").isSuccess)
      val cashierRefund = repo.issueRefund(order.id, 200L, PaymentMethod.CASH, "Cashier blocked")
      assertTrue(cashierRefund.isFailure)
      val cashierInv = repo.saveInventoryItem(null, "Blocked Part", "Cat", "BLK-1", 1, 1, 100L, 200L, "")
      assertTrue(cashierInv.isFailure)

      // Switch to MANAGER -> CAN issue refund, CANNOT manage staff & roles
      repo.switchActiveOperator(manager.id).getOrThrow()
      assertTrue(repo.issueRefund(order.id, 200L, PaymentMethod.CASH, "Manager approved").isSuccess)
      assertTrue(repo.saveStaffMember(null, "Blocked Staff", StaffRole.VIEWER, "", "").isFailure)

      // Switch back to OWNER -> full access restored
      repo.switchActiveOperator(null).getOrThrow()
      val exportJson = repo.exportBackupJson()
      assertTrue(exportJson.contains("\"schemaVersion\": 2"))

      val auditLogs = db.dao().getAuditLogsOnce()
      val denials = auditLogs.filter { it.action == AuditAction.RBAC_ACCESS_DENIED.name }
      assertTrue(denials.size >= 6)
      assertTrue(denials.all { it.severity == AuditSeverity.WARNING.name })
      assertTrue(auditLogs.count { it.action == AuditAction.SESSION_CHANGED.name } >= 4)
    } finally {
      db.close()
    }
  }

  @Test
  fun `v1 backup restores cleanly into v2 and v2 backup roundtrips refunds suppliers and staff while keeping audit logs`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, FixFlowDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = FixFlowRepository(db, context)
      repo.ensureDefaultSettings()

      // A. Restore legacy v1 backup payload (no refunds/suppliers/staffMembers fields in JSON)
      val legacyV1Json = """
        {
          "app": "FixFlow",
          "schemaVersion": 1,
          "exportedAt": 1700000000000,
          "settings": {
            "id": 1,
            "shopName": "Restored V1 Shop",
            "shopAddress": "",
            "shopPhone": "",
            "shopEmail": "",
            "logoUri": "",
            "currencyCode": "USD",
            "languageCode": "en",
            "defaultTaxRatePercent": 0.0,
            "taxEnabledByDefault": false,
            "invoicePrefix": "INV",
            "orderPrefix": "FF",
            "invoiceFooterNote": "",
            "defaultWarrantyDays": 30,
            "onboardingCompleted": true,
            "darkModeEnabled": false,
            "techniciansCsv": "Lead Tech",
            "lastBackupAt": null
          },
          "customers": [
            {"id":"c1","fullName":"Legacy Client","phoneNumber":"555","email":"","address":"","notes":"","isDemo":false,"createdAt":1700000000000}
          ],
          "orders": [],
          "statusHistory": [],
          "partUsages": [],
          "invoices": [],
          "payments": [],
          "inventoryItems": [],
          "inventoryMovements": [],
          "expenses": []
        }
      """.trimIndent()
      assertTrue(BackupManager.decodeAndValidateBackupJson(legacyV1Json).isSuccess)
      assertTrue(repo.restoreBackupJson(legacyV1Json).isSuccess)
      assertEquals("Restored V1 Shop", db.dao().getShopSettingsOnce()?.shopName)
      assertEquals(1, db.dao().getAllCustomersOnce().size)

      // Add enterprise records, export v2, clear/restore, verify round-trip and audit retention
      val c = db.dao().getAllCustomersOnce().first()
      val ord = repo.createRepairOrder(
        customerId = c.id,
        deviceCategory = DeviceCategory.LAPTOP.name,
        deviceManufacturer = "Lenovo",
        deviceModel = "ThinkPad",
        serialOrImei = "",
        reportedProblem = "Battery",
        diagnosticNotes = "",
        conditionAtIntake = "",
        intakeChecklistJson = "{}",
        photoUrisJson = "[]",
        technicianName = "Lead Tech",
        warrantyDays = 30,
        estimatedCostCents = 8000L,
        laborCostCents = 8000L,
        discountCents = 0L,
        taxRatePercent = 0.0,
        expectedCompletionDate = null,
      ).getOrThrow()
      val pay = repo.recordPayment(ord.id, 8000L, PaymentMethod.CARD_TERMINAL_REF, "POS").getOrThrow()
      val ref = repo.issueRefund(ord.id, 2000L, PaymentMethod.CASH, "Adjustment").getOrThrow()
      val sup = repo.saveSupplier(null, "Delta Parts", "Sami", "+2019", "s@delta.com", "Alex", 4, "").getOrThrow()
      val stf = repo.saveStaffMember(null, "Maha", StaffRole.MANAGER, "+2018", "Ops").getOrThrow()

      // Verify ReportCalculator accounts for refunds
      val summary = ReportCalculator.calculateSummary(
        orders = db.dao().getAllOrdersOnce(),
        partUsages = emptyList(),
        payments = listOf(pay),
        expenses = emptyList(),
        inventoryItems = emptyList(),
        rangeStartMillis = 0L,
        refunds = listOf(ref),
      )
      assertEquals(6000L, summary.paymentsReceivedCents)

      val v2Json = repo.exportBackupJson()
      val logsCountBeforeRestore = db.dao().getAuditLogsOnce().size

      // Clear and restore v2
      db.dao().clearAllRefunds()
      db.dao().clearAllSuppliers()
      db.dao().clearAllStaffMembers()
      assertTrue(repo.restoreBackupJson(v2Json).isSuccess)

      assertEquals(1, db.dao().getAllRefundsOnce().size)
      assertEquals(ref.id, db.dao().getAllRefundsOnce().first().id)
      assertEquals(1, db.dao().getAllSuppliersOnce().size)
      assertEquals(sup.name, db.dao().getAllSuppliersOnce().first().name)
      assertEquals(1, db.dao().getAllStaffMembersOnce().size)
      assertEquals(stf.fullName, db.dao().getAllStaffMembersOnce().first().fullName)

      val logsAfterRestore = db.dao().getAuditLogsOnce()
      assertTrue(logsAfterRestore.size > logsCountBeforeRestore)
      assertTrue(logsAfterRestore.any { it.action == AuditAction.BACKUP_RESTORED.name })
    } finally {
      db.close()
    }
  }

  @Test
  fun `compose ui navigates staff switching, profit restriction, audit log viewer, and suppliers sheet`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    FixFlowDatabase.getInstance(app).close()
    app.deleteDatabase("fixflow_workshop.db")
    val vm = FixFlowViewModel(app)

    composeTestRule.setContent {
      FixFlowApp(viewModel = vm)
    }
    composeTestRule.waitUntil(timeoutMillis = 10_000) {
      ShadowLooper.idleMainLooper()
      !vm.uiState.value.isLoading
    }
    composeTestRule.onNodeWithTag("wizard_skip_button").performScrollTo().performClick()
    composeTestRule.waitUntil(timeoutMillis = 10_000) {
      ShadowLooper.idleMainLooper()
      vm.uiState.value.settings.onboardingCompleted
    }
    composeTestRule.waitForIdle()

    // 1. Go to Settings -> Scroll to Staff card -> Add a Technician -> Switch active operator to Technician
    composeTestRule.onNodeWithTag("nav_settings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_screen").performScrollToNode(hasTestTag("staff_roles_card"))
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("add_staff_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("staff_name_input").performTextInput("Tariq Tech")
    composeTestRule.onNodeWithTag("staff_role_chip_TECHNICIAN").performClick()
    composeTestRule.onNodeWithTag("save_staff_button").performScrollTo().performClick()

    composeTestRule.waitUntil(timeoutMillis = 10_000) {
      ShadowLooper.idleMainLooper()
      vm.uiState.value.staffMembers.any { it.fullName == "Tariq Tech" }
    }
    composeTestRule.waitForIdle()

    val techId = vm.uiState.value.staffMembers.first { it.fullName == "Tariq Tech" }.id
    composeTestRule.onNodeWithTag("switch_operator_$techId").performClick()
    composeTestRule.waitUntil(timeoutMillis = 10_000) {
      ShadowLooper.idleMainLooper()
      vm.uiState.value.activeSession.actorUserId == techId
    }
    composeTestRule.waitForIdle()

    // 2. Navigate to Reports -> profit margins restricted notice must be displayed
    composeTestRule.onNodeWithTag("nav_reports").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("profit_margins_restricted_notice").assertIsDisplayed()

    // 3. Return to Settings -> Switch back to Owner -> Open Audit Log Viewer
    composeTestRule.onNodeWithTag("nav_settings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_screen").performScrollToNode(hasTestTag("staff_roles_card"))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("switch_operator_owner").performClick()
    composeTestRule.waitUntil(timeoutMillis = 10_000) {
      ShadowLooper.idleMainLooper()
      vm.uiState.value.activeSession.role == StaffRole.OWNER
    }
    composeTestRule.onNodeWithTag("settings_screen").performScrollToNode(hasTestTag("open_audit_logs_button"))
    composeTestRule.onNodeWithTag("open_audit_logs_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("audit_log_dialog").assertIsDisplayed()
    composeTestRule.onAllNodesWithTag("audit_log_dialog").fetchSemanticsNodes().let {
      assertFalse(it.isEmpty())
    }
    composeTestRule.onNodeWithText("Close").performClick()
    composeTestRule.waitForIdle()

    // 4. Open Inventory -> Suppliers Directory -> Add Supplier
    composeTestRule.onNodeWithTag("nav_inventory").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("manage_suppliers_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("suppliers_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("add_supplier_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("supplier_name_input").performTextInput("Alexandria Parts")
    composeTestRule.onNodeWithTag("save_supplier_button").performScrollTo().performClick()
    composeTestRule.waitUntil(timeoutMillis = 10_000) {
      ShadowLooper.idleMainLooper()
      vm.uiState.value.suppliers.any { it.name == "Alexandria Parts" }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Alexandria Parts").assertIsDisplayed()

    // 5. Clean up session & singleton DB cleanly
    runBlocking {
      vm.repository.switchActiveOperator(null)
    }
    FixFlowDatabase.getInstance(app).close()
    app.deleteDatabase("fixflow_workshop.db")
  }
}
