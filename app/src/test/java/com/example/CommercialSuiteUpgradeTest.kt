package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import org.robolectric.RobolectricTestRunner
import com.example.data.local.RepairOrderEntity
import com.example.data.local.ShopSettingsEntity
import com.example.domain.CurrencyFormatter
import com.example.domain.RepairStatus
import com.example.domain.ReportCalculator
import com.example.domain.ReportSummary
import com.example.domain.SupportedCurrency
import com.example.domain.TaxCompliancePreset
import com.example.i18n.LanguageRegistry
import com.example.i18n.LocalAppStrings
import com.example.security.StaffRole
import com.example.security.TenantSession
import com.example.ui.FixFlowUiState
import com.example.ui.screens.OrderQuickFilter
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.theme.FixFlowTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CommercialSuiteUpgradeTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun internationalCurrencies_and_regionalTaxPresets_formatAndResolveCleanly() {
    assertEquals(SupportedCurrency.CHF, SupportedCurrency.fromCode("CHF"))
    assertEquals("CHF 150.00", CurrencyFormatter.format(15000L, "CHF", isArabic = false))
    assertEquals("CA$245.50", CurrencyFormatter.format(24550L, "CAD", isArabic = false))
    assertEquals("A$99.00", CurrencyFormatter.format(9900L, "AUD", isArabic = false))
    assertEquals("120.00 ر.س", CurrencyFormatter.format(12000L, "SAR", isArabic = true))
    assertEquals(8.1, TaxCompliancePreset.CH_VAT.ratePercent, 0.001)
    assertEquals("CHF", TaxCompliancePreset.CH_VAT.defaultCurrencyCode)
    assertEquals(8.25, TaxCompliancePreset.US_TAX.ratePercent, 0.001)
    assertEquals(19.0, TaxCompliancePreset.EU_VAT.ratePercent, 0.001)
  }

  @Test
  fun reportCalculator_computesAccurateSlaTurnaroundAndGrossMargin() {
    val now = 1_700_000_000_000L
    val hour = 3_600_000L
    val orders = listOf(
      RepairOrderEntity(
        id = "ord-1",
        orderNumber = "FF-2001",
        customerId = "c-1",
        customerNameSnapshot = "Lukas Meyer",
        customerPhoneSnapshot = "+41 44 500 1122",
        deviceCategory = "PHONE",
        deviceManufacturer = "Apple",
        deviceModel = "iPhone 15 Pro",
        reportedProblem = "OLED cracked",
        status = RepairStatus.DELIVERED,
        dateReceived = now - 10 * hour,
        expectedCompletionDate = now - 4 * hour,
        actualDeliveryDate = now - 6 * hour, // 4 hrs turnaround, on time
        totalAmountCents = 30000L,
      ),
      RepairOrderEntity(
        id = "ord-2",
        orderNumber = "FF-2002",
        customerId = "c-2",
        customerNameSnapshot = "Claire Dubois",
        customerPhoneSnapshot = "+41 22 810 4400",
        deviceCategory = "LAPTOP",
        deviceManufacturer = "Apple",
        deviceModel = "MacBook Air M2",
        reportedProblem = "Battery swell",
        status = RepairStatus.DELIVERED,
        dateReceived = now - 20 * hour,
        expectedCompletionDate = now - 15 * hour,
        actualDeliveryDate = now - 12 * hour, // 8 hrs turnaround, missed SLA
        totalAmountCents = 20000L,
      ),
      RepairOrderEntity(
        id = "ord-3",
        orderNumber = "FF-2003",
        customerId = "c-3",
        customerNameSnapshot = "Noah Miller",
        customerPhoneSnapshot = "+1 415-555-0199",
        deviceCategory = "PHONE",
        deviceManufacturer = "Samsung",
        deviceModel = "Galaxy S24",
        reportedProblem = "Charging port",
        status = RepairStatus.IN_PROGRESS,
        dateReceived = now - 30 * hour,
        expectedCompletionDate = now - 2 * hour, // overdue active job
        totalAmountCents = 12000L,
      ),
    )
    val summary = ReportSummary(
      billedRevenueCents = 50000L,
      paymentsReceivedCents = 50000L,
      outstandingBalancesCents = 0L,
      completedRepairsCount = 2,
      partsPurchaseCostCents = 20000L,
      estimatedGrossProfitCents = 30000L,
      totalExpensesCents = 5000L,
      netOperatingEstimateCents = 25000L,
      inventoryCostValueCents = 100000L,
      inventoryRetailValueCents = 180000L,
    )

    val sla = ReportCalculator.calculateOperationsMetrics(orders, summary, nowMillis = now)
    assertNotNull(sla.averageTurnaroundHours)
    assertEquals(6.0, sla.averageTurnaroundHours!!, 0.01)
    assertEquals(50.0, sla.slaOnTimePercent!!, 0.01)
    assertEquals(1, sla.activeBenchCount)
    assertEquals(1, sla.overdueCount)
    assertEquals(60.0, sla.grossMarginPercent, 0.01)
  }

  @Test
  fun ordersScreen_togglesToKanbanBoardAndAdvancesStage() {
    var advancedStatus: RepairStatus? = null
    val orders = listOf(
      RepairOrderEntity(
        id = "o1",
        orderNumber = "FF-301",
        customerId = "c1",
        customerNameSnapshot = "Elena Keller",
        customerPhoneSnapshot = "+41 44 123 4567",
        deviceCategory = "PHONE",
        deviceManufacturer = "Apple",
        deviceModel = "iPhone 14",
        reportedProblem = "Battery health degraded",
        status = RepairStatus.RECEIVED,
        totalAmountCents = 9500L,
      ),
    )
    val state = FixFlowUiState(
      settings = ShopSettingsEntity(shopName = "Zurich Precision Repair", currencyCode = "CHF"),
      orders = orders,
    )

    composeTestRule.setContent {
      FixFlowTheme(darkTheme = false, isArabic = false) {
        androidx.compose.runtime.CompositionLocalProvider(LocalAppStrings provides LanguageRegistry.stringsFor("en")) {
          OrdersScreen(
            state = state,
            initialStatusFilter = null,
            initialQuickFilter = OrderQuickFilter.NONE,
            onNewOrder = {},
            onOpenOrder = {},
            onAdvanceStatus = { _, next -> advancedStatus = next },
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("orders_view_board_chip").performClick()
    composeTestRule.onNodeWithTag("orders_kanban_board").assertIsDisplayed()
    composeTestRule.onNodeWithTag("kanban_card_FF-301").assertIsDisplayed()
    composeTestRule.onNodeWithTag("kanban_list_RECEIVED").performScrollToNode(hasTestTag("kanban_advance_FF-301"))
    composeTestRule.onNodeWithTag("kanban_advance_FF-301").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    assertTrue(advancedStatus == RepairStatus.DIAGNOSING)
  }

  @Test
  fun reportsScreen_displaysSlaTelemetryAndMarginSimulatorInChf() {
    val state = FixFlowUiState(
      settings = ShopSettingsEntity(
        shopName = "Alpine Tech Service",
        currencyCode = "CHF",
        defaultTaxRatePercent = 8.1,
        taxEnabledByDefault = true,
      ),
      activeSession = TenantSession(
        actorUserId = "owner",
        actorDisplayName = "Owner",
        role = StaffRole.OWNER,
      ),
    )

    composeTestRule.setContent {
      FixFlowTheme(darkTheme = false, isArabic = false) {
        androidx.compose.runtime.CompositionLocalProvider(LocalAppStrings provides LanguageRegistry.stringsFor("en")) {
          ReportsScreen(
            state = state,
            isWideLayout = false,
            onAddExpense = { _, _, _, _, _ -> },
            onDeleteExpense = {},
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("reports_screen").performScrollToNode(hasTestTag("reports_sla_card"))
    composeTestRule.onNodeWithTag("reports_sla_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("reports_screen").performScrollToNode(hasTestTag("reports_margin_simulator_card"))
    composeTestRule.onNodeWithTag("reports_margin_simulator_card").assertIsDisplayed()
  }
}
