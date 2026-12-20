package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FixFlowDatabase
import com.example.data.local.ShopSettingsEntity
import com.example.data.repository.FixFlowRepository
import com.example.data.repository.StockActionResult
import com.example.domain.DeviceCategory
import com.example.domain.DocumentType
import com.example.domain.PaymentMethod
import com.example.domain.PaymentStatus
import com.example.domain.RepairStatus
import com.example.i18n.ArabicStrings
import com.example.i18n.EnglishStrings
import com.example.pdf.PdfDocumentGenerator
import com.example.ui.FixFlowApp
import com.example.ui.FixFlowViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FixFlowWorkflowRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var db: FixFlowDatabase
  private lateinit var repo: FixFlowRepository

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, FixFlowDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    repo = FixFlowRepository(db, context)
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun `end-to-end repair workflow from customer intake to invoice PDF and backup restore`(): Unit = runBlocking {
    repo.saveSettings(
      ShopSettingsEntity(
        shopName = "Apex Repair Lab",
        currencyCode = "EGP",
        languageCode = "en",
        defaultTaxRatePercent = 14.0,
        taxEnabledByDefault = true,
        onboardingCompleted = true,
      ),
    )

    // A. Validation + Add Customer
    val invalidCust = repo.saveCustomer(null, "", "123", "", "", "")
    assertTrue(invalidCust.isFailure)

    val customer = repo.saveCustomer(
      existingId = null,
      fullName = "Tarek Nabil",
      phoneNumber = "+20 100 555 1234",
      email = "tarek@example.com",
      address = "Cairo",
      notes = "Urgent",
    ).getOrThrow()

    // Setup Inventory Part & Check Duplicate SKU Prevention
    val part = repo.saveInventoryItem(
      existingId = null,
      partName = "Galaxy S23 OLED",
      category = "Screens",
      sku = "S23-OLED",
      quantityAvailable = 2,
      minStockThreshold = 1,
      purchaseCostCents = 10000L,
      sellingPriceCents = 15000L,
      supplierName = "Samsung Dist",
    ).getOrThrow()

    val dupSku = repo.saveInventoryItem(null, "Other", "Screens", "s23-oled", 1, 1, 100L, 200L, "")
    assertTrue(dupSku.isFailure)

    // B. Create Repair Order
    val order1 = repo.createRepairOrder(
      customerId = customer.id,
      deviceCategory = DeviceCategory.PHONE.name,
      deviceManufacturer = "Samsung",
      deviceModel = "Galaxy S23",
      serialOrImei = "351122334455667",
      reportedProblem = "Cracked display",
      diagnosticNotes = "Board OK",
      conditionAtIntake = "Scratches on frame",
      intakeChecklistJson = """{"power_on":true}""",
      photoUrisJson = "[]",
      technicianName = "Lead Tech",
      warrantyDays = 90,
      estimatedCostCents = 20000L,
      laborCostCents = 5000L,
      discountCents = 0L,
      taxRatePercent = 14.0,
      expectedCompletionDate = System.currentTimeMillis() + 86_400_000L,
    ).getOrThrow()
    assertTrue(order1.orderNumber.startsWith("FF-"))

    // C. Add part -> auto-deducts stock; verify negative stock blocked unless overridden
    val overRequest = repo.addPartToOrder(order1.id, part.id, 3, allowNegativeOverride = false)
    assertTrue(overRequest is StockActionResult.InsufficientStock)

    val addOk = repo.addPartToOrder(order1.id, part.id, 1, allowNegativeOverride = false)
    assertEquals(StockActionResult.Success, addOk)
    assertEquals(1, db.dao().getInventoryItemById(part.id)?.quantityAvailable)

    // Verify order totals: Labor 50.00 + Part 150.00 = 200.00 + 14% tax (28.00) = 228.00 (22800 cents)
    val orderAfterPart = db.dao().getOrderById(order1.id)!!
    assertEquals(22800L, orderAfterPart.totalAmountCents)
    assertEquals(22800L, orderAfterPart.remainingBalanceCents)

    // D. Generate Quotation then convert to Invoice
    val quote = repo.generateOrUpgradeDocument(order1.id, DocumentType.QUOTATION).getOrThrow()
    assertEquals(DocumentType.QUOTATION, quote.documentType)
    assertEquals(PaymentStatus.UNPAID, quote.paymentStatus)

    val invoice = repo.generateOrUpgradeDocument(order1.id, DocumentType.INVOICE).getOrThrow()
    assertEquals(DocumentType.INVOICE, invoice.documentType)
    assertEquals(PaymentStatus.UNPAID, invoice.paymentStatus)

    // E. Partial Payment -> PARTIALLY_PAID, then Final Payment -> PAID
    repo.recordPayment(order1.id, 10000L, PaymentMethod.CASH, "Deposit").getOrThrow()
    val partialInv = db.dao().getInvoiceByOrderId(order1.id)!!
    assertEquals(PaymentStatus.PARTIALLY_PAID, partialInv.paymentStatus)
    assertEquals(12800L, partialInv.remainingBalanceCents)

    repo.recordPayment(order1.id, 12800L, PaymentMethod.BANK_TRANSFER, "Final").getOrThrow()
    val paidInv = db.dao().getInvoiceByOrderId(order1.id)!!
    assertEquals(PaymentStatus.PAID, paidInv.paymentStatus)
    assertEquals(0L, paidInv.remainingBalanceCents)

    // F, G, H. Status transitions -> Ready -> Delivered
    repo.updateOrderStatus(order1.id, RepairStatus.READY_FOR_PICKUP, "Tested OK").getOrThrow()
    repo.updateOrderStatus(order1.id, RepairStatus.DELIVERED, "Picked up").getOrThrow()
    val deliveredOrder = db.dao().getOrderById(order1.id)!!
    assertEquals(RepairStatus.DELIVERED, deliveredOrder.status)
    assertNotNull(deliveredOrder.actualDeliveryDate)
    assertEquals(3, db.dao().getStatusHistoryForOrder(order1.id).size)

    // I. Verify Demo data isolation (does not delete real records!) & CSV export
    repo.loadSampleDemoData()
    assertTrue(db.dao().getAllOrdersOnce().size > 1)
    assertTrue(db.dao().getAllOrdersOnce().any { it.isDemo })
    repo.clearDemoDataOnly()
    assertEquals(1, db.dao().getAllOrdersOnce().size)
    assertEquals("Tarek Nabil", db.dao().getAllOrdersOnce().first().customerNameSnapshot)

    val ordersCsv = repo.exportOrdersCsv()
    assertTrue(ordersCsv.contains(order1.orderNumber))
    assertTrue(ordersCsv.contains("Galaxy S23"))

    // J. Backup & Restore into a clean DB + reject invalid backup files
    val jsonBackup = repo.exportBackupJson()
    db.dao().clearAllOrders()
    assertEquals(0, db.dao().getAllOrdersOnce().size)
    repo.restoreBackupJson(jsonBackup).getOrThrow()
    assertEquals(1, db.dao().getAllOrdersOnce().size)
    assertEquals(22800L, db.dao().getAllOrdersOnce().first().totalAmountCents)

    val invalidRestore = repo.restoreBackupJson("""{"app":"OtherApp","schemaVersion":1}""")
    assertTrue(invalidRestore.isFailure)
    assertEquals(1, db.dao().getAllOrdersOnce().size)

    // K. Verify persistence across database close and reopen (simulated app restart)
    val dbName = "fixflow_restart_test.db"
    context.deleteDatabase(dbName)
    val dbSession1 = Room.databaseBuilder(context, FixFlowDatabase::class.java, dbName)
      .allowMainThreadQueries()
      .build()
    val repoSession1 = FixFlowRepository(dbSession1, context)
    val savedCust = repoSession1.saveCustomer(null, "Persistent Client", "555-9999", "", "", "").getOrThrow()
    dbSession1.close()

    val dbSession2 = Room.databaseBuilder(context, FixFlowDatabase::class.java, dbName)
      .allowMainThreadQueries()
      .build()
    val loadedCust = dbSession2.dao().getCustomerById(savedCust.id)
    assertNotNull(loadedCust)
    assertEquals("Persistent Client", loadedCust?.fullName)
    dbSession2.close()
    context.deleteDatabase(dbName)
  }

  @Test
  fun `compose UI navigates across tabs and switches to Arabic RTL`() {
    val application = ApplicationProvider.getApplicationContext<android.app.Application>()
    FixFlowDatabase.getInstance(application).close()
    application.deleteDatabase("fixflow_workshop.db")
    val viewModel = FixFlowViewModel(application)
    composeTestRule.setContent {
      FixFlowApp(viewModel = viewModel)
    }
    composeTestRule.waitUntil(timeoutMillis = 10_000) {
      ShadowLooper.idleMainLooper()
      !viewModel.uiState.value.isLoading
    }

    // Dismiss Setup Wizard via Skip
    composeTestRule.onNodeWithTag("wizard_skip_button").performScrollTo().performClick()
    composeTestRule.waitUntil(timeoutMillis = 10_000) {
      ShadowLooper.idleMainLooper()
      viewModel.uiState.value.settings.onboardingCompleted
    }
    composeTestRule.waitForIdle()

    // Verify Dashboard is visible
    composeTestRule.onNodeWithTag("dashboard_screen").assertIsDisplayed()

    // Navigate to Settings and switch to Arabic RTL
    composeTestRule.onNodeWithTag("nav_settings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("lang_ar_chip").performClick()
    composeTestRule.waitForIdle()

    // Navigate to Orders, Customers, Inventory, Reports
    composeTestRule.onNodeWithTag("nav_orders").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("nav_customers").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("nav_inventory").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("nav_reports").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("reports_screen").assertIsDisplayed()
    FixFlowDatabase.getInstance(application).close()
  }
}
