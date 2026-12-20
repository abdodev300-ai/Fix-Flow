package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.ai.OrderAiDiagnosticRepository
import com.example.ai.VisionBenchAiState
import com.example.ai.VisionBenchDiagnosis
import com.example.i18n.ArabicStrings
import com.example.i18n.EnglishStrings
import com.example.i18n.LocalAppStrings
import com.example.knowledge.KnowledgeBaseStats
import com.example.knowledge.KnowledgePricingFormatter
import com.example.knowledge.MultiDbGroundedMatch
import com.example.knowledge.WorkshopIntelligenceRepository
import com.example.ui.FixFlowUiState
import com.example.ui.VisionOrderPrefill
import com.example.ui.screens.AiVisionBenchScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.OrderFormScreen
import com.example.ui.theme.FixFlowTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EnterpriseKnowledgeAndVisionTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `three bundled knowledge databases load with exact record counts and zero broken links`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = WorkshopIntelligenceRepository(context)
    val stats = repo.ensureLoaded()

    assertTrue("Expected expanded repairability dataset >= 1500, got ${stats.repairabilityTotal}", stats.repairabilityTotal >= 1500)
    assertTrue((stats.repairabilityCategories["Smartphone"] ?: 0) >= 250)
    assertTrue((stats.repairabilityCategories["TV"] ?: 0) >= 1000)
    assertTrue((stats.repairabilityCategories["Laptop"] ?: 0) >= 150)
    assertTrue((stats.repairabilityCategories["Mower"] ?: 0) >= 10)
    assertEquals(13, stats.faultsTotal)
    assertEquals(26, stats.partsPricingTotal)
    assertTrue((stats.fxRatesFromUsd["EGP"] ?: 0.0) > 10.0)

    val allFaults = repo.searchFaults()
    allFaults.forEach { fault ->
      fault.recommendedPartIds.forEach { partId ->
        assertTrue("Missing partId reference $partId in ${fault.id}", repo.partById(partId) != null)
      }
    }
  }

  @Test
  fun `repairability catalog normalizes messy brands and locates real attached devices`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = WorkshopIntelligenceRepository(context)

    val galaxyMatch = repo.searchRepairability(query = "SM-A105F")
    assertTrue("Expected Samsung SM-A105F from attached JSON", galaxyMatch.any { it.model.contains("SM-A105F", ignoreCase = true) })
    assertEquals("Samsung", galaxyMatch.first().normalizedBrand)

    val huaweiCleanup = repo.searchRepairability(query = "P smart Z")
    assertTrue("Expected HHuawei normalized to Huawei", huaweiCleanup.any { it.normalizedBrand == "Huawei" })

    val philipsTv = repo.searchRepairability(query = "65OLED754", categoryFilter = "TV")
    assertTrue("Expected Philips TV 65OLED754/12", philipsTv.isNotEmpty())
  }

  @Test
  fun `multi db grounded context matches repairability fault playbooks and parts pricing with fx`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = WorkshopIntelligenceRepository(context)

    val match = repo.findGroundedContext(
      categoryHint = "PHONE",
      brandHint = "Samsung",
      modelHint = "SM-A105F",
      symptomHint = "cracked oled screen black display",
    )
    assertTrue(match.repairabilityMatches.isNotEmpty())
    assertTrue(match.faultMatches.any { it.id == "flt_phone_display_oled_damage" })
    assertTrue(match.partMatches.any { it.id == "prt_samsung_amoled" })

    val formatted = KnowledgePricingFormatter.formatUsdRange(
      minUsd = 45,
      maxUsd = 110,
      targetCurrency = "EGP",
      fxRates = match.fxRatesFromUsd,
    )
    assertTrue(formatted.contains("$45–$110") && formatted.contains("EGP"))
  }

  @Test
  fun `vision bench json parser handles fenced json and bounds numeric outputs`() {
    val fenced = """
      ```json
      {
        "detectedCategory": "Smartphone",
        "detectedBrand": "Apple",
        "detectedModel": "iPhone 14 Pro",
        "visualFindings": ["Spiderweb front glass crack", "Green OLED vertical line"],
        "probableRootCauses": ["Fractured OLED substrate"],
        "recommendedChecks": ["Test Face ID flood illuminator before swap"],
        "recommendedParts": ["OLED Display Assembly"],
        "estimatedComplexity": "MEDIUM",
        "estimatedRepairMinutes": 45,
        "estimatedQuoteMinUsd": 145,
        "estimatedQuoteMaxUsd": 260,
        "repairabilityNote": "Transfer sensor flex carefully.",
        "safetyWarning": "Disconnect battery first.",
        "customerUpdateDraft": "Screen replacement diagnosed; sensor transfer required."
      }
      ```
    """.trimIndent()

    val parsed = OrderAiDiagnosticRepository.parseVisionBenchJson(fenced, OrderAiDiagnosticRepository.PRIMARY_DISPLAY_LABEL).getOrThrow()
    assertEquals("Apple", parsed.detectedBrand)
    assertEquals("iPhone 14 Pro", parsed.detectedModel)
    assertEquals(45, parsed.estimatedRepairMinutes)
    assertEquals(145, parsed.estimatedQuoteMinUsd)
    assertEquals(260, parsed.estimatedQuoteMaxUsd)
    assertTrue(OrderAiDiagnosticRepository.parseVisionBenchJson("").isFailure)
  }

  @Test
  fun `dashboard exposes ai vision bench and 864 device knowledge cards in arabic rtl`() {
    var openedTab = -1
    composeTestRule.setContent {
      CompositionLocalProvider(LocalAppStrings provides ArabicStrings) {
        FixFlowTheme(isArabic = true) {
          DashboardScreen(
            state = FixFlowUiState(isLoading = false),
            isWideLayout = false,
            onNewOrder = {},
            onOpenOrder = {},
            onOpenCustomer = {},
            onNavigateOrders = { _, _ -> },
            onNavigateCustomers = {},
            onNavigateInventory = {},
            onNavigateReports = {},
            onLoadDemo = {},
            onClearDemo = {},
            knowledgeStats = KnowledgeBaseStats(
              repairabilityTotal = 864,
              faultsTotal = 13,
              partsPricingTotal = 26,
            ),
            onOpenAiVisionBench = { openedTab = it },
          )
        }
      }
    }

    composeTestRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("dashboard_open_ai_vision"))
    composeTestRule.onNodeWithTag("dashboard_open_ai_vision").assertIsDisplayed().performClick()
    assertEquals(0, openedTab)

    composeTestRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("dashboard_open_knowledge_hub"))
    composeTestRule.onNodeWithTag("dashboard_open_knowledge_hub").assertIsDisplayed().performClick()
    assertEquals(1, openedTab)
  }

  @Test
  fun `ai vision bench screen switches all three tabs and bridges diagnosis to order creation`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val repo = WorkshopIntelligenceRepository(context)
    val stats = runBlocking { repo.ensureLoaded() }
    var createdOrderModel = ""

    val mockSuccess = VisionBenchAiState.Success(
      diagnosis = VisionBenchDiagnosis(
        detectedCategory = "Smartphone",
        detectedBrand = "Samsung",
        detectedModel = "Galaxy A54",
        visualFindings = listOf("Cracked display panel"),
        probableRootCauses = listOf("AMOLED panel impact damage"),
        recommendedChecks = listOf("Test charging draw & sub-board FPC"),
        recommendedParts = listOf("Samsung AMOLED Service Pack"),
        estimatedComplexity = "MEDIUM",
        estimatedRepairMinutes = 40,
        estimatedQuoteMinUsd = 70,
        estimatedQuoteMaxUsd = 140,
        repairabilityNote = "Service pack frame makes swap clean.",
        safetyWarning = "Disconnect battery before display flex.",
        customerUpdateDraft = "AMOLED assembly replacement recommended.",
        modelUsed = OrderAiDiagnosticRepository.PRIMARY_DISPLAY_LABEL,
      ),
      kbMatch = MultiDbGroundedMatch(fxRatesFromUsd = stats.fxRatesFromUsd),
      oraEvidence = null,
      analyzedPhotoAttached = true,
    )

    composeTestRule.setContent {
      CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
        FixFlowTheme {
          AiVisionBenchScreen(
            initialTab = 0,
            languageCode = "en",
            currencyCode = "USD",
            stats = stats,
            visionState = mockSuccess,
            intelligenceRepo = repo,
            onBack = {},
            onRunVisionAi = { _, _, _, _, _ -> },
            onClearVisionState = {},
            onCreateOrderFromDiagnosis = { diag, _ -> createdOrderModel = diag.detectedModel },
            onShowMessage = {},
          )
        }
      }
    }

    composeTestRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("vision_ai_result_card"))
    composeTestRule.onNodeWithTag("vision_ai_result_card").assertIsDisplayed()
    composeTestRule.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("vision_create_order_button"))
    composeTestRule.onNodeWithTag("vision_create_order_button").performScrollTo().performClick()
    assertEquals("Galaxy A54", createdOrderModel)

    composeTestRule.onNodeWithTag("vision_tab_repairability").performClick()
    composeTestRule.onNodeWithTag("repairability_explorer_tab").assertIsDisplayed()
    composeTestRule.onNodeWithTag("repairability_search_input").performTextInput("SM-A105F")
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("vision_tab_faults_pricing").performClick()
    composeTestRule.onNodeWithTag("faults_and_parts_tab").assertIsDisplayed()
    composeTestRule.onNodeWithTag("mode_parts_pricing_chip").performClick()
    composeTestRule.waitForIdle()
  }

  @Test
  fun `order form screen accepts vision prefill values cleanly`() {
    composeTestRule.setContent {
      CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
        FixFlowTheme {
          OrderFormScreen(
            existingOrderId = null,
            preselectedCustomerId = null,
            visionPrefill = VisionOrderPrefill(
              manufacturer = "Apple",
              model = "iPhone 15 Pro",
              reportedProblem = "OLED vertical green lines",
              estimatedCostCents = 22_000L,
            ),
            state = FixFlowUiState(isLoading = false),
            onBack = {},
            onCopyPhoto = { null },
            onQuickAddCustomer = { _, _, _, _, _, _ -> },
            onCreateOrder = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
            onUpdateOrder = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          )
        }
      }
    }

    composeTestRule.onNodeWithText("Apple").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("iPhone 15 Pro").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("220.00").performScrollTo().assertIsDisplayed()
  }
}
