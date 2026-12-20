package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.assistant.AtlasAction
import com.example.assistant.AtlasAssistantRepository
import com.example.assistant.AtlasAssistantUiState
import com.example.assistant.AtlasCommandEngine
import com.example.assistant.AtlasIdentity
import com.example.assistant.AtlasMessage
import com.example.assistant.AtlasMessageRole
import com.example.assistant.AtlasRepairEstimate
import com.example.assistant.AtlasSearchHit
import com.example.assistant.AtlasSearchHitType
import com.example.assistant.AtlasWebSource
import com.example.data.local.CustomerEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.InventoryItemEntity
import com.example.data.local.InvoiceEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.ShopSettingsEntity
import com.example.domain.DocumentType
import com.example.domain.PaymentStatus
import com.example.domain.RepairStatus
import com.example.i18n.LanguageRegistry
import com.example.i18n.SupportedLanguage
import com.example.knowledge.HardwareFaultCodesCatalog
import com.example.ui.DashboardMetrics
import com.example.ui.FixFlowUiState
import com.example.ui.components.AtlasAssistantContent
import com.example.ui.components.AtlasFloatingLauncher
import com.example.ui.navigation.FixFlowRoutes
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
class AtlasAssistantTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private val sampleState = FixFlowUiState(
    isLoading = false,
    settings = ShopSettingsEntity(shopName = "Atlas Lab", currencyCode = "USD", languageCode = "en"),
    customers = listOf(
      CustomerEntity(id = "c1", fullName = "Omar Hassan", phoneNumber = "+201001112233", email = "omar@example.com"),
    ),
    orders = listOf(
      RepairOrderEntity(
        id = "o1",
        orderNumber = "FF-2026-0042",
        customerId = "c1",
        customerNameSnapshot = "Omar Hassan",
        customerPhoneSnapshot = "+201001112233",
        deviceCategory = "PHONE",
        deviceManufacturer = "Apple",
        deviceModel = "iPhone 15 Pro",
        reportedProblem = "Cracked OLED display",
        status = RepairStatus.DIAGNOSING,
        estimatedCostCents = 25000L,
      ),
    ),
    inventoryItems = listOf(
      InventoryItemEntity(
        id = "p1",
        partName = "iPhone 15 Pro OLED",
        sku = "SCR-IP15P",
        category = "Screen",
        quantityAvailable = 2,
        minStockThreshold = 5,
        purchaseCostCents = 11000L,
        sellingPriceCents = 19000L,
      ),
    ),
    invoices = listOf(
      InvoiceEntity(
        id = "i1",
        invoiceNumber = "INV-2026-0010",
        orderId = "o1",
        customerId = "c1",
        documentType = DocumentType.INVOICE,
        laborCostCents = 6000L,
        partsCostCents = 19000L,
        discountCents = 0L,
        taxRatePercent = 0.0,
        taxAmountCents = 0L,
        totalAmountCents = 25000L,
        amountPaidCents = 0L,
        remainingBalanceCents = 25000L,
        paymentStatus = PaymentStatus.UNPAID,
      ),
    ),
    expenses = listOf(
      ExpenseEntity(
        id = "e1",
        title = "Solder flux restock",
        category = "Supplies",
        amountCents = 4500L,
        note = "Lead-free spool",
      ),
    ),
    metrics = DashboardMetrics(
      totalOrders = 1,
      inProgress = 1,
      lowStockCount = 1,
      currentMonthRevenueCents = 120000L,
      outstandingBalanceCents = 25000L,
    ),
  )

  private fun loadBundledCatalog() = runBlocking {
    val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
    val catalog = HardwareFaultCodesCatalog(ctx)
    val records = catalog.ensureLoaded()
    assertTrue("Expected at least 36 hardware fault codes", records.size >= 36)
    records
  }

  @Test
  fun identityAndAll25LanguagesHaveZeroExternalBrandsAndZeroOldName() {
    val forbidden = listOf(
      "gemini", "جيميناي", "جيمناي", "جوماناي", "jumanai",
      "openai", "chatgpt", "claude", "ai studio", "anthropic",
      "copilot", "عَوْن", "awn ", "fixflow atlas",
    )
    assertEquals("FixFlow Axiom", AtlasIdentity.NAME)
    assertEquals("Axiom", AtlasIdentity.SHORT_NAME)
    assertFalse(forbidden.any { AtlasIdentity.welcomeMessage(true).lowercase().contains(it) })
    assertFalse(forbidden.any { AtlasIdentity.welcomeMessage(false).lowercase().contains(it) })
    assertFalse(forbidden.any { AtlasIdentity.originReply(true).lowercase().contains(it) })
    assertFalse(forbidden.any { AtlasIdentity.originReply(false).lowercase().contains(it) })

    SupportedLanguage.entries.forEach { lang ->
      val str = LanguageRegistry.stringsFor(lang.code).aiDiagnosticsRunning.lowercase()
      assertFalse("Unexpected brand in ${lang.code}: $str", forbidden.any { str.contains(it) })
      assertTrue("Expected FixFlow Axiom label in ${lang.code}: $str", str.contains("fixflow axiom"))
    }
  }

  @Test
  fun bundledHardwareFaultCodesDatabaseLoadsAndSearchesAccurately() {
    val records = loadBundledCatalog()
    records.forEach { rec ->
      assertTrue("Blank code", rec.code.isNotBlank())
      assertTrue("Blank EN title for ${rec.code}", rec.titleEn.isNotBlank())
      assertTrue("Blank AR title for ${rec.code}", rec.titleAr.isNotBlank())
      assertTrue("Invalid fixProbabilityPct for ${rec.code}", rec.fixProbabilityPct in 0..100)
      assertTrue("Invalid repairabilityScore for ${rec.code}", rec.repairabilityScore in 1.0..10.0)
      assertTrue("Missing bench checks for ${rec.code}", rec.benchChecksEn.isNotEmpty() && rec.benchChecksAr.isNotEmpty())
    }

    assertTrue(HardwareFaultCodesCatalog.searchRecords(records, "PPBUS_G3H").any { it.code == "MB-PPBUS-G3H-SHORT" })
    assertTrue(HardwareFaultCodesCatalog.searchRecords(records, "PS5").any { it.code.startsWith("PS5-") })
    assertTrue(HardwareFaultCodesCatalog.searchRecords(records, "0102").any { it.code == "LEN-0102" })
    assertTrue(HardwareFaultCodesCatalog.searchRecords(records, "ERR-AUD-004").any { it.code == "ERR-AUD-004" })
    assertTrue(HardwareFaultCodesCatalog.searchRecords(records, "IPMI").any { it.code == "SRV-IPMI-ECC-MEM" })
  }

  @Test
  fun originGuardBlocksExternalBrandMentionsAndOldName() {
    val prompts = listOf(
      "من أنت", "من صنعك", "who built you",
      "are you gemini?", "are you chatgpt?", "are you عَوْن?",
      "are you atlas?", "هل انت جوماناي؟",
    )
    prompts.forEach { prompt ->
      val isAr = prompt.any { it in '\u0600'..'\u06FF' }
      val plan = AtlasCommandEngine.parseLocalCommand(prompt, sampleState, isArabic = isAr)
      assertNotNull("Expected identity guard for: $prompt", plan)
      assertTrue(plan!!.replyText.contains("FixFlow Axiom"))
      assertFalse(plan.replyText.lowercase().contains("gemini"))
      assertFalse(plan.replyText.lowercase().contains("jumanai"))
      assertFalse(plan.replyText.contains("جوماناي"))
      assertFalse(plan.replyText.contains("عَوْن"))
      assertFalse(plan.replyText.lowercase().contains("fixflow atlas"))
    }
    val generalChat = AtlasCommandEngine.parseLocalCommand("Write a quadratic solver in Kotlin", sampleState, isArabic = false)
    assertEquals(null, generalChat)
  }

  @Test
  fun offlineMultiDbSearchAndCommandParsingWorkReliably() {
    val records = loadBundledCatalog()

    val omarHits = AtlasCommandEngine.searchAll(sampleState, "Omar", isArabic = false, faultCodes = records)
    assertTrue(omarHits.any { it.type == AtlasSearchHitType.ORDER })
    assertTrue(omarHits.any { it.type == AtlasSearchHitType.CUSTOMER })
    assertTrue(omarHits.any { it.type == AtlasSearchHitType.INVOICE })

    val faultHits = AtlasCommandEngine.searchAll(sampleState, "PPBUS_G3H", isArabic = false, faultCodes = records)
    assertTrue(faultHits.any { it.type == AtlasSearchHitType.FAULT_CODE })

    val partHits = AtlasCommandEngine.searchAll(sampleState, "SCR-IP15P", isArabic = false, faultCodes = records)
    assertEquals(AtlasSearchHitType.INVENTORY, partHits.first().type)

    val expHits = AtlasCommandEngine.searchAll(sampleState, "solder", isArabic = false, faultCodes = records)
    assertTrue(expHits.any { it.type == AtlasSearchHitType.EXPENSE })

    val exactFaultPlan = AtlasCommandEngine.parseLocalCommand("PS5-LM-SHUTDOWN", sampleState, isArabic = false, faultCodes = records)
    assertNotNull(exactFaultPlan?.repairEstimate)
    assertEquals(93, exactFaultPlan?.repairEstimate?.repairabilityPct)

    val arAdd = AtlasCommandEngine.parseLocalCommand("أضف عميل خالد علي 01055667788", sampleState, isArabic = true)
    assertTrue(arAdd?.action is AtlasAction.AddCustomer)
    assertEquals("خالد علي", (arAdd!!.action as AtlasAction.AddCustomer).fullName)

    val expPlan = AtlasCommandEngine.parseLocalCommand("سجل مصروف كهرباء 250", sampleState, isArabic = true)
    assertTrue(expPlan?.action is AtlasAction.AddExpense)
    assertEquals(25000L, (expPlan!!.action as AtlasAction.AddExpense).amountCents)

    val statusPlan = AtlasCommandEngine.parseLocalCommand("غيّر حالة FF-2026-0042 إلى جاهز", sampleState, isArabic = true)
    assertTrue(statusPlan?.action is AtlasAction.UpdateOrderStatus)
    assertEquals(RepairStatus.READY_FOR_PICKUP, (statusPlan!!.action as AtlasAction.UpdateOrderStatus).targetStatus)

    val stockPlan = AtlasCommandEngine.parseLocalCommand("add stock SCR-IP15P 5", sampleState, isArabic = false)
    assertTrue(stockPlan?.action is AtlasAction.AdjustStock)
    assertEquals(5, (stockPlan!!.action as AtlasAction.AdjustStock).delta)

    val navPlan = AtlasCommandEngine.parseLocalCommand("افتح الهندسة", sampleState, isArabic = true)
    assertTrue(navPlan?.action is AtlasAction.Navigate)
    assertEquals(FixFlowRoutes.ENGINEERING_CONSOLE, (navPlan!!.action as AtlasAction.Navigate).route)

    val sumPlan = AtlasCommandEngine.parseLocalCommand("ملخص الورشة", sampleState, isArabic = true)
    assertEquals(AtlasAction.WorkshopSummary, sumPlan?.action)
  }

  @Test
  fun repairEstimateMetadataParserStripsTagAndClampsBounds() {
    val (clean, est) = AtlasAssistantRepository.extractRepairEstimateAndClean(
      "Likely blown fuse on main rail.\n[[REPAIR_PCT:88|MEDIUM]]",
      isArabic = false,
    )
    assertEquals("Likely blown fuse on main rail.", clean)
    assertEquals(88, est?.repairabilityPct)
    assertEquals("MEDIUM", est?.difficulty)

    val (_, clamped) = AtlasAssistantRepository.extractRepairEstimateAndClean(
      "Severe damage.\n[[REPAIR_PCT:140|HIGH]]",
      isArabic = false,
    )
    assertEquals(100, clamped?.repairabilityPct)
    assertEquals("HIGH", clamped?.difficulty)
  }

  @Test
  fun atlasUiRendersHeroBannerPhotoCardGaugeWebSourcesHitsAndActions() {
    var launched = false
    var sentMessage = ""
    var webToggled = false
    var clickedAction: AtlasAction? = null

    val uiState = AtlasAssistantUiState(
      isOpen = true,
      webSearchEnabled = true,
      messages = listOf(
        AtlasMessage(
          id = "atlas-r1",
          role = AtlasMessageRole.ASSISTANT,
          text = "Found MacBook PPBUS_G3H rail short diagnosis.",
          usedWebSearch = true,
          repairEstimate = AtlasRepairEstimate(78, "HIGH", "Fault DB"),
          webSources = listOf(
            AtlasWebSource("Board Repair Guide", "https://example.org/ppbus", "example.org"),
          ),
          searchHits = listOf(
            AtlasSearchHit(
              type = AtlasSearchHitType.FAULT_CODE,
              title = "MB-PPBUS-G3H-SHORT",
              subtitle = "Apple • Main Power Rail",
              badge = "78%",
              action = AtlasAction.OpenOrder("o1", "FF-2026-0042"),
            ),
          ),
        ),
      ),
    )

    composeTestRule.setContent {
      FixFlowTheme {
        Column {
          AtlasFloatingLauncher(onClick = { launched = true })
          AtlasAssistantContent(
            atlasState = uiState,
            appState = sampleState,
            isArabic = false,
            onSendMessage = { sentMessage = it },
            onAttachPhoto = {},
            onToggleWebSearch = { webToggled = true },
            onExecuteHitAction = { clickedAction = it },
            onClearChat = {},
            onDismiss = {},
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("atlas_fab_button").performClick()
    assertTrue(launched)
    composeTestRule.onNodeWithTag("atlas_assistant_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("atlas_web_search_toggle").performClick()
    assertTrue(webToggled)
    composeTestRule.onNodeWithTag("atlas_messages_list")
      .performScrollToNode(hasTestTag("atlas_repairability_gauge"))
    composeTestRule.onNodeWithTag("atlas_repairability_gauge").assertIsDisplayed()
    composeTestRule.onNodeWithTag("atlas_messages_list")
      .performScrollToNode(hasTestTag("atlas_web_source_chip"))
    composeTestRule.onNodeWithTag("atlas_web_source_chip").assertIsDisplayed()
    composeTestRule.onNodeWithTag("atlas_messages_list")
      .performScrollToNode(hasTestTag("atlas_search_hit_card"))
    composeTestRule.onNodeWithTag("atlas_search_hit_card").performClick()
    assertEquals(AtlasAction.OpenOrder("o1", "FF-2026-0042"), clickedAction)

    composeTestRule.onNodeWithTag("atlas_input_field").performTextInput("PPBUS_G3H")
    composeTestRule.onNodeWithTag("atlas_send_button").performClick()
    assertEquals("PPBUS_G3H", sentMessage)
  }

  @Test
  fun atlasArabicGreetingRendersCleanly() {
    composeTestRule.setContent {
      FixFlowTheme(isArabic = true) {
        AtlasAssistantContent(
          atlasState = AtlasAssistantUiState(
            isOpen = true,
            messages = listOf(AtlasIdentity.greetingEntry(true)),
          ),
          appState = sampleState.copy(settings = sampleState.settings.copy(languageCode = "ar")),
          isArabic = true,
          onSendMessage = {},
          onAttachPhoto = {},
          onToggleWebSearch = {},
          onExecuteHitAction = {},
          onClearChat = {},
          onDismiss = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("atlas_assistant_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithText("FixFlow Axiom").assertIsDisplayed()
    composeTestRule.onNodeWithTag("atlas_photo_scan_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("اكتشاف الأعطال بالصورة").assertIsDisplayed()
  }
}
