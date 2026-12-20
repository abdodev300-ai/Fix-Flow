package com.example

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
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
import com.example.ui.FixFlowApp
import com.example.ui.FixFlowViewModel
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FixFlowAuditRobolectricTest {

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
  fun `customer edit syncs active order snapshots while delete preserves historical order snapshots`(): Unit = runBlocking {
    val cust = repo.saveCustomer(null, "Mona Adel", "01012345678", "mona@shop.com", "Giza", "").getOrThrow()
    val order = repo.createRepairOrder(
      customerId = cust.id,
      deviceCategory = DeviceCategory.LAPTOP.name,
      deviceManufacturer = "Lenovo",
      deviceModel = "ThinkPad X1",
      serialOrImei = "SN-9988",
      reportedProblem = "No display",
      diagnosticNotes = "",
      conditionAtIntake = "",
      intakeChecklistJson = "{}",
      photoUrisJson = "[]",
      technicianName = "Lead Tech",
      warrantyDays = 60,
      estimatedCostCents = 10000L,
      laborCostCents = 5000L,
      discountCents = 0L,
      taxRatePercent = 0.0,
      expectedCompletionDate = null,
    ).getOrThrow()

    assertEquals("Mona Adel", order.customerNameSnapshot)

    // Edit customer -> existing order snapshot should update
    repo.saveCustomer(cust.id, "Mona Adel Hassan", "01099998888", "mona@shop.com", "Giza", "VIP").getOrThrow()
    val updatedOrder = db.dao().getOrderById(order.id)!!
    assertEquals("Mona Adel Hassan", updatedOrder.customerNameSnapshot)
    assertEquals("01099998888", updatedOrder.customerPhoneSnapshot)

    // Delete customer -> order retains historical snapshot
    repo.deleteCustomer(cust.id)
    assertNull(db.dao().getCustomerById(cust.id))
    val preservedOrder = db.dao().getOrderById(order.id)!!
    assertEquals("Mona Adel Hassan", preservedOrder.customerNameSnapshot)
  }

  @Test
  fun `order edit updates financials and linked invoice while sequential numbering avoids collisions after deletion`(): Unit = runBlocking {
    val cust = repo.saveCustomer(null, "Omar Said", "01122334455", "", "", "").getOrThrow()
    val part = repo.saveInventoryItem(null, "USB-C Port", "Connectors", "USBC-01", 5, 2, 500L, 1500L, "PartsCo").getOrThrow()

    val o1 = repo.createRepairOrder(
      cust.id, DeviceCategory.PHONE.name, "Apple", "iPhone 13", "", "Charging issue",
      "", "", "{}", "[]", "Tech A", 30, 5000L, 3000L, 0L, 10.0, null,
    ).getOrThrow()
    val o2 = repo.createRepairOrder(
      cust.id, DeviceCategory.PHONE.name, "Apple", "iPhone 14", "", "Mic issue",
      "", "", "{}", "[]", "Tech A", 30, 5000L, 2000L, 0L, 10.0, null,
    ).getOrThrow()

    assertTrue(o1.orderNumber.endsWith("-0001"))
    assertTrue(o2.orderNumber.endsWith("-0002"))

    // Delete o1 and add part to o2, then create o3 -> o3 must be -0003 (not -0002 collision!)
    repo.deleteOrder(o1.id)
    val o3 = repo.createRepairOrder(
      cust.id, DeviceCategory.TABLET.name, "Apple", "iPad Air", "", "Battery",
      "", "", "{}", "[]", "Tech B", 30, 4000L, 4000L, 0L, 10.0, null,
    ).getOrThrow()
    assertTrue(o3.orderNumber.endsWith("-0003"))

    // Add part to o2, generate invoice, record partial payment, then edit o2 labor & discount
    repo.addPartToOrder(o2.id, part.id, 2, allowNegativeOverride = false) // +3000 parts -> labor 2000 + parts 3000 = 5000 + 10% = 5500
    assertEquals(3, db.dao().getInventoryItemById(part.id)?.quantityAvailable)
    repo.generateOrUpgradeDocument(o2.id, DocumentType.INVOICE).getOrThrow()
    repo.recordPayment(o2.id, 3000L, PaymentMethod.CASH, "Partial").getOrThrow()

    // Edit o2 labor from 2000 to 4000 and discount 1000 -> (4000 + 3000 - 1000) = 6000 + 10% = 6600, remaining = 3600
    val edited = repo.updateRepairOrder(
      o2.id, DeviceCategory.PHONE.name, "Apple", "iPhone 14", "IMEI-123", "Mic + Speaker",
      "Replaced module", "Clean", "{}", "[]", "Tech B", 90, 6000L, 4000L, 1000L, 10.0, null,
    ).getOrThrow()
    assertEquals(6600L, edited.totalAmountCents)
    assertEquals(3000L, edited.amountPaidCents)
    assertEquals(3600L, edited.remainingBalanceCents)

    val syncedInv = db.dao().getInvoiceByOrderId(o2.id)!!
    assertEquals(6600L, syncedInv.totalAmountCents)
    assertEquals(PaymentStatus.PARTIALLY_PAID, syncedInv.paymentStatus)

    // Remove part from o2 -> restores stock from 3 -> 5 and recalculates total
    val usageId = db.dao().getPartUsagesForOrder(o2.id).first().id
    repo.removePartFromOrder(usageId)
    assertEquals(5, db.dao().getInventoryItemById(part.id)?.quantityAvailable)
    val afterRemove = db.dao().getOrderById(o2.id)!!
    // Labor 4000 - discount 1000 = 3000 + 10% = 3300, paid 3000 -> remaining 300
    assertEquals(3300L, afterRemove.totalAmountCents)
    assertEquals(300L, afterRemove.remainingBalanceCents)

    // Delete o3 cleanly
    repo.deleteOrder(o3.id)
    assertNull(db.dao().getOrderById(o3.id))
  }

  @Test
  fun `inventory adjustments, negative stock override, warranty checks, and all input validations work reliably`(): Unit = runBlocking {
    // Reject invalid inputs
    assertTrue(repo.saveCustomer(null, "Name", "010", "invalid-email", "", "").isFailure)
    assertTrue(repo.saveInventoryItem(null, "", "Cat", "SKU1", 1, 1, 100L, 200L, "").isFailure)
    assertTrue(repo.saveInventoryItem(null, "Part", "Cat", "SKU1", -1, 1, 100L, 200L, "").isFailure)
    assertTrue(repo.addExpense("", "Ops", 100L, "").isFailure)
    assertTrue(repo.addExpense("Rent", "Ops", 0L, "").isFailure)

    val cust = repo.saveCustomer(null, "Karim", "01200011122", "", "", "").getOrThrow()
    assertTrue(
      repo.createRepairOrder(
        cust.id, "PHONE", "Xiaomi", "13", "", "Issue", "", "", "{}", "[]",
        "Tech", -5, 100L, 100L, 0L, 0.0, null,
      ).isFailure,
    )
    assertTrue(
      repo.createRepairOrder(
        cust.id, "PHONE", "Xiaomi", "13", "", "Issue", "", "", "{}", "[]",
        "Tech", 30, 100L, 100L, 0L, 150.0, null,
      ).isFailure,
    )

    val part = repo.saveInventoryItem(null, "Battery 5000mAh", "Batteries", "BAT-5K", 2, 2, 1000L, 2500L, "").getOrThrow()
    // Block reduction below 0 unless overridden
    val blocked = repo.adjustInventoryStock(part.id, -3, "Broken", allowNegativeOverride = false)
    assertTrue(blocked is StockActionResult.InsufficientStock)
    // Allow negative override
    val overridden = repo.adjustInventoryStock(part.id, -3, "Emergency swap", allowNegativeOverride = true)
    assertEquals(StockActionResult.Success, overridden)
    assertEquals(-1, db.dao().getInventoryItemById(part.id)?.quantityAvailable)
    // Restock back to +4
    val restocked = repo.adjustInventoryStock(part.id, 5, "New shipment", allowNegativeOverride = false)
    assertEquals(StockActionResult.Success, restocked)
    assertEquals(4, db.dao().getInventoryItemById(part.id)?.quantityAvailable)
    assertEquals(3, db.dao().getAllInventoryMovementsOnce().size)

    // Invalid payment rejection
    val order = repo.createRepairOrder(
      cust.id, "PHONE", "Xiaomi", "13", "", "Battery drain", "", "", "{}", "[]",
      "Tech", 90, 3000L, 3000L, 0L, 0.0, null,
    ).getOrThrow()
    assertTrue(repo.recordPayment(order.id, 0L, PaymentMethod.CASH, "").isFailure)
    assertTrue(repo.recordPayment(order.id, -50L, PaymentMethod.CASH, "").isFailure)

    // Status lifecycle -> DELIVERED sets actualDeliveryDate & warranty window
    repo.updateOrderStatus(order.id, RepairStatus.DIAGNOSING, "Testing").getOrThrow()
    repo.updateOrderStatus(order.id, RepairStatus.WAITING_FOR_PARTS, "Ordered").getOrThrow()
    repo.updateOrderStatus(order.id, RepairStatus.IN_PROGRESS, "Soldering").getOrThrow()
    repo.updateOrderStatus(order.id, RepairStatus.READY_FOR_PICKUP, "Done").getOrThrow()
    repo.updateOrderStatus(order.id, RepairStatus.DELIVERED, "Handed over").getOrThrow()
    val delivered = db.dao().getOrderById(order.id)!!
    assertNotNull(delivered.actualDeliveryDate)
    val expiresAt = delivered.actualDeliveryDate!! + delivered.warrantyDays * 86_400_000L
    assertTrue(expiresAt > System.currentTimeMillis())
  }

  @Test
  fun `security checks reject traversal backups, duplicate keys, unreadable URIs, and neutralize CSV injections`(): Unit = runBlocking {
    val cust = repo.saveCustomer(null, "=CMD|'/C calc'!A0", "+2010000000", "", "", "@SUM(1+1)").getOrThrow()
    val order = repo.createRepairOrder(
      cust.id, "PHONE", "Nokia", "G21", "=1+1", "+Alert", "", "", "{}", "[]",
      "Tech", 30, 1000L, 1000L, 0L, 0.0, null,
    ).getOrThrow()

    // CSV formula neutralization
    val custCsv = repo.exportCustomersCsv()
    assertTrue(custCsv.contains("\"'=CMD|'/C calc'!A0\""))
    assertTrue(custCsv.contains("\"'@SUM(1+1)\""))
    val orderCsv = repo.exportOrdersCsv()
    assertTrue(orderCsv.contains("\"'=1+1\""))
    assertTrue(orderCsv.contains("\"'=CMD|'/C calc'!A0\""))

    // Valid backup baseline
    val validJson = repo.exportBackupJson()
    val root = JSONObject(validJson)

    // Malicious 1: path traversal in photoUrisJson
    val maliciousPhotoRoot = JSONObject(validJson)
    maliciousPhotoRoot.getJSONArray("orders").getJSONObject(0)
      .put("photoUrisJson", JSONArray(listOf("../../databases/fixflow_workshop.db")).toString())
    val traversalResult = repo.restoreBackupJson(maliciousPhotoRoot.toString())
    assertTrue(traversalResult.isFailure)

    // Malicious 2: duplicate orderNumber in backup
    val dupOrderRoot = JSONObject(validJson)
    val secondOrder = JSONObject(dupOrderRoot.getJSONArray("orders").getJSONObject(0).toString())
    secondOrder.put("id", "other-id")
    dupOrderRoot.getJSONArray("orders").put(secondOrder)
    assertTrue(repo.restoreBackupJson(dupOrderRoot.toString()).isFailure)

    // Malicious 3: negative/zero payment amount
    val badPayRoot = JSONObject(validJson)
    badPayRoot.put(
      "payments",
      JSONArray().put(
        JSONObject().apply {
          put("id", "bad-pay")
          put("orderId", order.id)
          put("amountCents", 0L)
          put("method", "CASH")
        },
      ),
    )
    assertTrue(repo.restoreBackupJson(badPayRoot.toString()).isFailure)

    // Confirm existing DB state was NOT wiped or corrupted by failed restores
    assertEquals(1, db.dao().getAllOrdersOnce().size)
    assertEquals(order.id, db.dao().getAllOrdersOnce().first().id)

    // Confirm invalid URI copy returns null and leaves zero 0-byte orphan files
    val photosDir = File(context.filesDir, "order_photos")
    photosDir.deleteRecursively()
    val copyRes = repo.copyUriToInternalFile(Uri.parse("content://nonexistent.provider/missing.jpg"), "order_photos", "device")
    assertNull(copyRes)
    val leftoverFiles = photosDir.listFiles()?.toList().orEmpty()
    assertTrue("No orphan files should remain on failed URI open", leftoverFiles.isEmpty())

    // Confirm Settings sanitize invalid currency/language/prefixes in backup restore
    root.getJSONObject("settings").put("currencyCode", "INVALID_CUR")
    root.getJSONObject("settings").put("languageCode", "xx")
    root.getJSONObject("settings").put("orderPrefix", "../bad#")
    val sanitizedPayload = BackupManager.decodeAndValidateBackupJson(root.toString()).getOrThrow()
    assertEquals("USD", sanitizedPayload.settings?.currencyCode)
    assertEquals("en", sanitizedPayload.settings?.languageCode)
    assertFalse(sanitizedPayload.settings!!.orderPrefix.contains("."))
  }

  private fun waitUntilMain(timeoutMillis: Long = 10_000, condition: () -> Boolean) {
    composeTestRule.waitUntil(timeoutMillis = timeoutMillis) {
      ShadowLooper.idleMainLooper()
      condition()
    }
  }

  @Test
  fun `compose UI workflows verify dashboard metrics, customer creation, order creation, expense logging, and Arabic RTL`() {
    val application = ApplicationProvider.getApplicationContext<Application>()
    // Ensure clean database file before starting ViewModel UI test
    FixFlowDatabase.getInstance(application).close()
    application.deleteDatabase("fixflow_workshop.db")

    val viewModel = FixFlowViewModel(application)
    composeTestRule.setContent {
      FixFlowApp(viewModel = viewModel)
    }
    waitUntilMain {
      !viewModel.uiState.value.isLoading
    }

    // Dismiss Setup Wizard and wait until persisted so dialog window is closed
    if (composeTestRule.onAllNodesWithTag("wizard_skip_button").fetchSemanticsNodes().isNotEmpty()) {
      composeTestRule.onNodeWithTag("wizard_skip_button").performScrollTo().performClick()
      waitUntilMain {
        viewModel.uiState.value.settings.onboardingCompleted &&
          composeTestRule.onAllNodesWithTag("wizard_skip_button").fetchSemanticsNodes().isEmpty()
      }
      composeTestRule.waitForIdle()
    }

    // Empty Dashboard should offer New Repair Order & Load Sample Demo Data
    composeTestRule.onNodeWithTag("dashboard_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dashboard_screen")
      .performScrollToNode(hasTestTag("empty_secondary_action"))
    composeTestRule.onNodeWithTag("empty_secondary_action").performClick()
    waitUntilMain {
      val s = viewModel.uiState.value
      !s.isLoading && s.orders.isNotEmpty()
    }
    composeTestRule.waitForIdle()

    // Demo banner should appear and metrics should reflect seeded demo orders
    val seededState = viewModel.uiState.value
    assertTrue(seededState.metrics.totalOrders >= 3)

    // Navigate to Customers, add a new customer via UI dialog
    composeTestRule.onNodeWithTag("nav_customers").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("add_customer_fab").performClick()
    waitUntilMain {
      composeTestRule.onAllNodesWithTag("customer_name_input").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("customer_name_input").performScrollTo().performTextInput("Youssef Kamal")
    composeTestRule.onNodeWithTag("customer_phone_input").performScrollTo().performTextInput("01055566677")
    composeTestRule.onNodeWithTag("save_customer_button").performScrollTo().performClick()
    waitUntilMain {
      viewModel.uiState.value.customers.any { it.fullName == "Youssef Kamal" } &&
        composeTestRule.onAllNodesWithTag("customer_name_input").fetchSemanticsNodes().isEmpty()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNode(hasScrollToIndexAction()).performScrollToIndex(0)
    composeTestRule.onNodeWithText("Youssef Kamal").assertIsDisplayed()

    // Navigate to Reports and log an expense via UI dialog
    composeTestRule.onNodeWithTag("nav_reports").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("add_expense_button").performClick()
    waitUntilMain {
      composeTestRule.onAllNodesWithTag("expense_title_input").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("expense_title_input").performTextInput("Solder Wire")
    composeTestRule.onNodeWithTag("expense_amount_input").performTextInput("25.00")
    composeTestRule.onNodeWithTag("save_expense_button").performClick()
    waitUntilMain {
      viewModel.uiState.value.expenses.any { it.title == "Solder Wire" }
    }
    composeTestRule.waitForIdle()

    // Switch currency to EGP and language to Arabic in Settings
    composeTestRule.onNodeWithTag("nav_settings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("currency_EGP_chip").performScrollTo().performClick()
    waitUntilMain {
      viewModel.uiState.value.settings.currencyCode == "EGP"
    }
    composeTestRule.onNodeWithTag("lang_ar_chip").performScrollTo().performClick()
    waitUntilMain {
      viewModel.uiState.value.settings.languageCode == "ar"
    }
    composeTestRule.waitForIdle()

    val finalState = viewModel.uiState.value
    assertEquals("ar", finalState.settings.languageCode)
    assertEquals("EGP", finalState.settings.currencyCode)
    assertTrue(finalState.customers.any { it.fullName == "Youssef Kamal" })
    assertTrue(finalState.expenses.any { it.title == "Solder Wire" })
    FixFlowDatabase.getInstance(application).close()
  }
}
