package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.assistant.AtlasCommandEngine
import com.example.assistant.AtlasSearchHitType
import com.example.data.local.RepairOrderEntity
import com.example.data.local.ShopSettingsEntity
import com.example.domain.ApprovalTier
import com.example.domain.ContractTier
import com.example.domain.EnterpriseOperationsEngine
import com.example.domain.RepairStatus
import com.example.domain.RmaDisposition
import com.example.domain.ServicePriority
import com.example.domain.SlaHealthState
import com.example.knowledge.EconomicVerdict
import com.example.knowledge.ExternalDatasetsRepository
import com.example.ui.FixFlowUiState
import com.example.ui.screens.EnterpriseOperationsScreen
import com.example.ui.theme.FixFlowTheme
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EnterpriseAndDatasetsTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun bundledExternalDatasetsLoadAndResolveHardwareIdsAndRefurbMarket() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val repo = ExternalDatasetsRepository(ctx)
    val snapshot = runBlocking { repo.ensureLoaded() }

    assertTrue("Expected >= 1500 USB/PCI hardware IDs", snapshot.hardwareDevicesCount >= 1500)
    assertTrue("Expected >= 200 vendor entries", snapshot.hardwareVendorsCount >= 200)
    assertTrue("Expected >= 200 refurbished models", snapshot.refurbModelsCount >= 200)
    assertTrue("Expected >= 5 provenance records", snapshot.provenance.size >= 5)

    val dfuHits = repo.searchHardwareIds("05ac:1227")
    assertTrue("Expected Apple DFU 05ac:1227 match", dfuHits.any { it.vid == "05ac" && it.did == "1227" })

    val edlHits = repo.searchHardwareIds("05c6:9008")
    assertTrue("Expected Qualcomm EDL 05c6:9008 match", edlHits.any { it.vid == "05c6" && it.did == "9008" })

    val refurbHits = repo.searchRefurbMarket("iPhone 15")
    assertTrue("Expected iPhone 15 valuation hit", refurbHits.isNotEmpty())

    val topMedianEur = refurbHits.first().medianEur
    val lowRepairCents = (topMedianEur * 0.25 * 100.0).toLong()
    val midRepairCents = (topMedianEur * 0.58 * 100.0).toLong()
    val highRepairCents = (topMedianEur * 0.90 * 100.0).toLong()

    assertEquals(
      EconomicVerdict.REPAIR_APPROVED,
      repo.assessRepairEconomics("", "iPhone 15", lowRepairCents, currencyCode = "EUR")?.verdict,
    )
    assertEquals(
      EconomicVerdict.ECONOMIC_BORDERLINE,
      repo.assessRepairEconomics("", "iPhone 15", midRepairCents, currencyCode = "EUR")?.verdict,
    )
    assertEquals(
      EconomicVerdict.REPLACE_RECOMMENDED,
      repo.assessRepairEconomics("", "iPhone 15", highRepairCents, currencyCode = "EUR")?.verdict,
    )
  }

  @Test
  fun enterpriseOperationsEngineTracksSlaRepeatAssetsBomCapsAndFormulaSafeCsv() {
    val now = 1_780_000_000_000L
    val serverOrder = RepairOrderEntity(
      id = "ord-p1",
      orderNumber = "=FF-2026-0901",
      customerId = "cust-ent-1",
      customerNameSnapshot = "Acme Corp",
      deviceCategory = "SERVER",
      deviceManufacturer = "Dell",
      deviceModel = "PowerEdge R740",
      serialOrImei = "SN-R740-0099",
      reportedProblem = "P1 production outage BMC ECC",
      dateReceived = now - (300L * 60_000L),
      status = RepairStatus.DIAGNOSING,
    )
    val repeat1 = RepairOrderEntity(
      id = "ord-r1",
      orderNumber = "FF-2026-0902",
      customerId = "cust-ent-1",
      customerNameSnapshot = "Acme Corp",
      deviceCategory = "LAPTOP",
      deviceManufacturer = "Lenovo",
      deviceModel = "ThinkPad X1",
      serialOrImei = "SN-R740-0099",
      reportedProblem = "Fan noise",
      dateReceived = now - (20L * 60_000L),
      status = RepairStatus.DELIVERED,
      actualDeliveryDate = now - (10L * 60_000L),
    )
    val repeat2 = repeat1.copy(
      id = "ord-r2",
      orderNumber = "FF-2026-0903",
      status = RepairStatus.IN_PROGRESS,
      reportedProblem = "Warranty RMA fan return",
      dateReceived = now - (500L * 60_000L),
    )

    assertEquals(ServicePriority.P1_CRITICAL, EnterpriseOperationsEngine.inferPriority(serverOrder))
    val sla = EnterpriseOperationsEngine.evaluateOrderSla(serverOrder, now, ContractTier.PLATINUM_MSA)
    assertEquals(SlaHealthState.BREACHED, sla.state)

    val fleet = EnterpriseOperationsEngine.evaluateFleet(listOf(serverOrder, repeat1, repeat2), now, ContractTier.GOLD_MSA)
    assertEquals(2, fleet.openOrders)
    assertTrue(fleet.breachedCount >= 1)
    assertEquals(1, fleet.repeatAssetAlerts.size)
    assertEquals(RmaDisposition.DEPOT_SWAP_POOL, fleet.repeatAssetAlerts.first().recommendedAction)

    assertEquals(ApprovalTier.AUTO_APPROVED, EnterpriseOperationsEngine.evaluateBomApproval(45_000L, ContractTier.GOLD_MSA).approvalTier)
    assertEquals(ApprovalTier.WORKSHOP_MANAGER_REQUIRED, EnterpriseOperationsEngine.evaluateBomApproval(120_000L, ContractTier.GOLD_MSA).approvalTier)
    assertEquals(ApprovalTier.FINANCE_VP_REQUIRED, EnterpriseOperationsEngine.evaluateBomApproval(250_000L, ContractTier.GOLD_MSA).approvalTier)

    val csv = EnterpriseOperationsEngine.exportEnterpriseTelemetryCsv(fleet, ContractTier.GOLD_MSA)
    assertTrue(csv.contains("'=FF-2026-0901"))
    assertFalse(csv.lines().any { it.startsWith("=FF") })

    val hwCmd = AtlasCommandEngine.parseLocalCommand(
      raw = "05ac:1227",
      state = FixFlowUiState(orders = listOf(serverOrder)),
      isArabic = false,
      hardwareIds = ExternalDatasetsRepository().apply {
        runBlocking {
          val realRepo = ExternalDatasetsRepository(ApplicationProvider.getApplicationContext<Context>())
          realRepo.ensureLoaded()
          val items = realRepo.searchHardwareIds("05ac:1227")
          seedForTesting(emptyMap(), items, emptyList())
        }
      }.searchHardwareIds("05ac:1227"),
    )
    assertNotNull(hwCmd)
    assertEquals(AtlasSearchHitType.HARDWARE_ID, hwCmd?.searchHits?.firstOrNull()?.type)
  }

  @Test
  fun enterpriseOperationsScreenRendersAllThreeTabsCleanly() {
    val ctx = ApplicationProvider.getApplicationContext<Context>()
    val repo = ExternalDatasetsRepository(ctx)
    val snapshot = runBlocking { repo.ensureLoaded() }
    val uiState = FixFlowUiState(
      settings = ShopSettingsEntity(shopName = "FixFlow Enterprise", currencyCode = "EUR", languageCode = "en"),
      orders = listOf(
        RepairOrderEntity(
          id = "o1",
          orderNumber = "FF-ENT-01",
          customerId = "c1",
          customerNameSnapshot = "Northwind Logistics",
          deviceCategory = "SERVER",
          deviceManufacturer = "Dell",
          deviceModel = "PowerEdge R750",
          serialOrImei = "ENT-SN-7788",
          reportedProblem = "P1 Redundant PSU failure",
          status = RepairStatus.DIAGNOSING,
        ),
      ),
    )

    composeTestRule.setContent {
      FixFlowTheme {
        EnterpriseOperationsScreen(
          state = uiState,
          datasetsSnapshot = snapshot,
          externalDatasetsRepository = repo,
          fxRatesFromUsd = mapOf("EUR" to 0.92),
          isArabic = false,
          onBack = {},
          onOpenOrder = {},
          onExportSlaCsv = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("enterprise_operations_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("bom_approval_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("enterprise_tab_1").performClick()
    composeTestRule.onNodeWithTag("hardware_id_search_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("enterprise_tab_2").performClick()
    composeTestRule.onNodeWithTag("export_enterprise_sla_csv_button").assertIsDisplayed()
  }
}
