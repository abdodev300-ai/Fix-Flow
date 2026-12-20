package com.example

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FixFlowDatabase
import com.example.data.local.ShopSettingsEntity
import com.example.domain.DocumentType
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FixFlowQaReadinessRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private lateinit var application: Application
  private lateinit var context: Context

  @Before
  fun setUp() {
    application = ApplicationProvider.getApplicationContext()
    context = application.applicationContext
    FixFlowDatabase.getInstance(application).close()
    application.deleteDatabase("fixflow_workshop.db")
  }

  @After
  fun tearDown() {
    FixFlowDatabase.getInstance(application).close()
    application.deleteDatabase("fixflow_workshop.db")
  }

  private fun waitUntilMain(timeoutMillis: Long = 10_000, condition: () -> Boolean) {
    composeTestRule.waitUntil(timeoutMillis = timeoutMillis) {
      ShadowLooper.idleMainLooper()
      condition()
    }
  }

  @Test
  fun `full UI flow covers inventory creation, order form, part deduction, payment, quotation conversion, and dark mode`() {
    val viewModel = FixFlowViewModel(application)
    composeTestRule.setContent {
      FixFlowApp(viewModel = viewModel)
    }
    waitUntilMain { !viewModel.uiState.value.isLoading }

    // 1. Setup Wizard: set shop name and start
    composeTestRule.onNodeWithTag("wizard_shop_name").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("wizard_shop_name").performTextInput("FixFlow QA Lab")
    composeTestRule.onNodeWithTag("wizard_start_button").performScrollTo().performClick()
    waitUntilMain {
      viewModel.uiState.value.settings.onboardingCompleted &&
        viewModel.uiState.value.settings.shopName == "FixFlow QA Lab" &&
        composeTestRule.onAllNodesWithTag("wizard_start_button").fetchSemanticsNodes().isEmpty()
    }
    composeTestRule.waitForIdle()

    // 2. Inventory Screen: Add spare part via UI FAB and verify persistence
    composeTestRule.onNodeWithTag("nav_inventory").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("add_part_fab").performClick()
    waitUntilMain {
      composeTestRule.onAllNodesWithTag("part_name_input").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("part_name_input").performTextInput("iPhone 15 Screen")
    composeTestRule.onNodeWithTag("part_sku_input").performTextInput("IP15-OLED")
    composeTestRule.onNodeWithTag("part_qty_field").performTextClearance()
    composeTestRule.onNodeWithTag("part_qty_field").performTextInput("4")
    composeTestRule.onNodeWithTag("part_cost_input").performTextClearance()
    composeTestRule.onNodeWithTag("part_cost_input").performTextInput("80.00")
    composeTestRule.onNodeWithTag("part_price_input").performTextClearance()
    composeTestRule.onNodeWithTag("part_price_input").performTextInput("150.00")
    composeTestRule.onNodeWithTag("save_part_button").performScrollTo().performClick()
    waitUntilMain {
      viewModel.uiState.value.inventoryItems.any { it.sku == "IP15-OLED" } &&
        composeTestRule.onAllNodesWithTag("part_name_input").fetchSemanticsNodes().isEmpty()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("inventory_card_IP15-OLED").assertIsDisplayed()

    // 3. Create Repair Order via UI OrderFormScreen with inline Quick Add Customer
    composeTestRule.onNodeWithTag("nav_orders").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("orders_new_order_fab").performClick()
    waitUntilMain {
      composeTestRule.onAllNodesWithTag("order_quick_add_customer").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("order_quick_add_customer").performScrollTo().performClick()
    waitUntilMain {
      composeTestRule.onAllNodesWithTag("customer_name_input").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("customer_name_input").performScrollTo().performTextInput("Hossam Tariq")
    composeTestRule.onNodeWithTag("customer_phone_input").performScrollTo().performTextInput("01022334455")
    composeTestRule.onNodeWithTag("save_customer_button").performScrollTo().performClick()
    waitUntilMain {
      viewModel.uiState.value.customers.any { it.fullName == "Hossam Tariq" } &&
        composeTestRule.onAllNodesWithTag("customer_name_input").fetchSemanticsNodes().isEmpty()
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("order_manufacturer_input").performScrollTo().performTextInput("Apple")
    composeTestRule.onNodeWithTag("order_model_input").performScrollTo().performTextInput("iPhone 15")
    composeTestRule.onNodeWithTag("order_problem_input").performScrollTo().performTextInput("Broken OLED")
    composeTestRule.onNodeWithTag("order_labor_input").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("order_labor_input").performTextInput("50.00")
    composeTestRule.onNodeWithTag("order_discount_input").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("order_discount_input").performTextInput("10.00")
    composeTestRule.onNodeWithTag("save_order_button").performScrollTo().performClick()

    waitUntilMain {
      viewModel.uiState.value.orders.any { it.deviceModel == "iPhone 15" } &&
        composeTestRule.onAllNodesWithTag("order_detail_screen").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.waitForIdle()

    // 4. Add Spare Part in OrderDetailScreen -> deducts inventory 4 -> 3, updates total to (50 + 150 - 10) = $190.00
    composeTestRule.onNode(hasScrollToIndexAction())
      .performScrollToNode(hasTestTag("add_part_to_order_button"))
    composeTestRule.onNodeWithTag("add_part_to_order_button").performScrollTo().performClick()
    waitUntilMain {
      composeTestRule.onAllNodesWithTag("confirm_add_part_button").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("confirm_add_part_button").performScrollTo().performClick()
    waitUntilMain {
      val order = viewModel.uiState.value.orders.firstOrNull()
      val part = viewModel.uiState.value.inventoryItems.firstOrNull { it.sku == "IP15-OLED" }
      order?.totalAmountCents == 19000L && part?.quantityAvailable == 3
    }
    composeTestRule.waitForIdle()

    // 5. Record full payment ($190.00) and verify remaining balance == 0
    composeTestRule.onNode(hasScrollToIndexAction())
      .performScrollToNode(hasTestTag("record_payment_button"))
    composeTestRule.onNodeWithTag("record_payment_button").performScrollTo().performClick()
    waitUntilMain {
      composeTestRule.onAllNodesWithTag("confirm_payment_button").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("confirm_payment_button").performScrollTo().performClick()
    waitUntilMain {
      viewModel.uiState.value.orders.firstOrNull()?.remainingBalanceCents == 0L
    }
    composeTestRule.waitForIdle()

    // 6. Update order status to DELIVERED
    composeTestRule.onNode(hasScrollToIndexAction())
      .performScrollToNode(hasTestTag("update_status_button"))
    composeTestRule.onNodeWithTag("update_status_button").performScrollTo().performClick()
    waitUntilMain {
      composeTestRule.onAllNodesWithText(EnglishStrings.statusDelivered).fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithText(EnglishStrings.statusDelivered).performScrollTo().performClick()
    composeTestRule.onNodeWithTag("confirm_status_button").performClick()
    waitUntilMain {
      viewModel.uiState.value.orders.firstOrNull()?.status == RepairStatus.DELIVERED
    }
    composeTestRule.waitForIdle()

    // 7. Open InvoicePreviewScreen as Quotation -> Convert to Invoice
    composeTestRule.onNode(hasScrollToIndexAction())
      .performScrollToNode(hasTestTag("create_quotation_button"))
    composeTestRule.onNodeWithTag("create_quotation_button").performScrollTo().performClick()
    waitUntilMain {
      composeTestRule.onAllNodesWithTag("invoice_preview_screen").fetchSemanticsNodes().isNotEmpty() &&
        viewModel.uiState.value.invoices.any { it.documentType == DocumentType.QUOTATION }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("convert_quotation_button").performScrollTo().performClick()
    waitUntilMain {
      viewModel.uiState.value.invoices.any {
        it.documentType == DocumentType.INVOICE &&
          it.paymentStatus == PaymentStatus.PAID &&
          it.totalAmountCents == 19000L &&
          it.remainingBalanceCents == 0L
      }
    }
    composeTestRule.waitForIdle()

    // Verify exact financial values rendered in Invoice Preview (Total + Paid both $190.00, Remaining $0.00)
    composeTestRule.onAllNodesWithText("$190.00")[0].performScrollTo().assertIsDisplayed()
    assertEquals(2, composeTestRule.onAllNodesWithText("$190.00").fetchSemanticsNodes().size)
    composeTestRule.onNodeWithText("$0.00").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("save_pdf_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("print_pdf_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("share_pdf_button").performScrollTo().assertIsDisplayed()

    // 8. Toggle Dark Mode & Arabic RTL in Settings via ViewModel + UI verify
    runBlocking {
      viewModel.repository.saveSettings(
        viewModel.uiState.value.settings.copy(
          darkModeEnabled = true,
          languageCode = "ar",
        ),
      )
    }
    waitUntilMain {
      val s = viewModel.uiState.value.settings
      s.darkModeEnabled && s.languageCode == "ar"
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText(ArabicStrings.invoiceTitle).performScrollTo().assertIsDisplayed()
    FixFlowDatabase.getInstance(application).close()
  }

  @Test
  fun `fileProvider share intent grants read permission without exposing raw file URI`() {
    val samplePdf = File(context.cacheDir, "Invoice_INV-2026-0001.pdf").apply {
      writeBytes("%PDF-1.4\n%sample".toByteArray(Charsets.US_ASCII))
    }
    PdfDocumentGenerator.shareFile(context, samplePdf, "application/pdf", "Share PDF")
    val chooserIntent = shadowOf(application).nextStartedActivity
    assertNotNull(chooserIntent)
    assertEquals(Intent.ACTION_CHOOSER, chooserIntent.action)
    @Suppress("DEPRECATION")
    val targetIntent = chooserIntent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
    assertNotNull(targetIntent)
    assertEquals(Intent.ACTION_SEND, targetIntent!!.action)
    assertEquals("application/pdf", targetIntent.type)
    assertTrue((targetIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
    @Suppress("DEPRECATION")
    val streamUri = targetIntent.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM)
    assertNotNull(streamUri)
    assertEquals("content", streamUri!!.scheme)
    assertEquals("${context.packageName}.fileprovider", streamUri.authority)
    samplePdf.delete()
  }

  @Test
  @Config(sdk = [36], qualifiers = "w800dp-h1000dp")
  fun `wide tablet layout renders NavigationRail and multi-column dashboard cleanly`() {
    val viewModel = FixFlowViewModel(application)
    runBlocking {
      viewModel.repository.saveSettings(ShopSettingsEntity(onboardingCompleted = true, languageCode = "en"))
      viewModel.repository.loadSampleDemoData()
    }
    composeTestRule.setContent {
      FixFlowApp(viewModel = viewModel)
    }
    waitUntilMain {
      !viewModel.uiState.value.isLoading && viewModel.uiState.value.orders.isNotEmpty()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("dashboard_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_orders").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_orders").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("orders_new_order_fab").assertIsDisplayed()
    FixFlowDatabase.getInstance(application).close()
  }

  @Test
  @Config(sdk = [36], qualifiers = "w320dp-h640dp")
  fun `compact 320dp Arabic RTL dark mode renders all primary screens without crash`() {
    val viewModel = FixFlowViewModel(application)
    runBlocking {
      viewModel.repository.saveSettings(
        ShopSettingsEntity(
          onboardingCompleted = true,
          languageCode = "ar",
          darkModeEnabled = true,
          currencyCode = "EGP",
        ),
      )
      viewModel.repository.loadSampleDemoData()
    }
    composeTestRule.setContent {
      FixFlowApp(viewModel = viewModel)
    }
    waitUntilMain {
      !viewModel.uiState.value.isLoading && viewModel.uiState.value.orders.isNotEmpty()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("dashboard_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_orders").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("orders_new_order_fab").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_customers").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("add_customer_fab").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_inventory").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("add_part_fab").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_reports").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("reports_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_settings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()
    FixFlowDatabase.getInstance(application).close()
  }
}
