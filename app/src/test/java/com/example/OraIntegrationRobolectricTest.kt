package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FixFlowDatabase
import com.example.data.local.ShopSettingsEntity
import com.example.data.ora.OraAiAssistantRepository
import com.example.data.ora.OraDatabaseHelper
import com.example.data.ora.OraKnowledgeRepository
import com.example.data.ora.OraScope
import com.example.data.ora.OraSearchFilter
import com.example.i18n.ArabicStrings
import com.example.ui.FixFlowApp
import com.example.ui.FixFlowViewModel
import com.example.ui.OraKnowledgeViewModel
import com.example.ui.screens.OpenRepairScreen
import com.example.ui.theme.FixFlowTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OraIntegrationRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private lateinit var application: Application
  private lateinit var context: Context

  @Before
  fun setUp() {
    application = ApplicationProvider.getApplicationContext()
    context = application.applicationContext
    context.deleteDatabase(OraDatabaseHelper.DB_NAME)
    FixFlowDatabase.getInstance(application).close()
    application.deleteDatabase("fixflow_workshop.db")
  }

  @After
  fun tearDown() {
    context.deleteDatabase(OraDatabaseHelper.DB_NAME)
    FixFlowDatabase.getInstance(application).close()
    application.deleteDatabase("fixflow_workshop.db")
  }

  private fun buildSampleOraZipBytes(): ByteArray {
    val baos = ByteArrayOutputStream()
    ZipOutputStream(baos).use { zos ->
      val header = "id,data_provider,country,partner_product_category,product_category,product_category_id,brand,year_of_manufacture,product_age,repair_status,repair_barrier_if_end_of_life,group_identifier,event_date,problem"
      val eeeCsv = buildString {
        appendLine(header)
        appendLine("anstiftung_1001,anstiftung,DEU,Mobile,Mobile,22,Apple,2021,3,Fixed,,grp_1,2025-10-01,\"Battery drains fast and USB-C charging loose\"")
        appendLine("restarters_1002,The Restart Project,GBR,Laptop,Laptop,18,Unknown,1800,-2,End of life,Spare parts not available,grp_2,2025-11-12,\"\"")
        appendLine("repaircafe_1003,Repair Cafe,NLD,Flat screen,Flat screen,11,Samsung,2026,1.5,Repairable,,grp_3,2026-01-15,\"No backlight on HDMI port\"")
      }
      val nonEeeCsv = buildString {
        appendLine(header)
        appendLine("non_eee_2001,Repair Cafe,NLD,Textile,Unpowered - Textile,90,Singer,1985,40,Fixed,,grp_9,2025-09-20,\"Broken zipper tooth\"")
        appendLine("non_eee_2002,anstiftung,DEU,Furniture,Unpowered - Furniture,91,,2035,,Repairable,,grp_10,2025-10-10,\"Loose wooden chair leg\"")
      }

      zos.putNextEntry(ZipEntry("OpenRepairData_v0.3_aggregate_202607_eee.csv"))
      zos.write(eeeCsv.toByteArray(Charsets.UTF_8))
      zos.closeEntry()

      zos.putNextEntry(ZipEntry("OpenRepairData_v0.3_aggregate_202607_non-eee.csv"))
      zos.write(nonEeeCsv.toByteArray(Charsets.UTF_8))
      zos.closeEntry()
    }
    return baos.toByteArray()
  }

  @Test
  fun `asset repository enforces exact ORA v0_3 counts and strict EEE vs Non-EEE isolation`() = runBlocking {
    val repo = OraKnowledgeRepository(context)
    val eeeAnalytics = repo.getAnalytics(OraScope.EEE)
    val nonEeeAnalytics = repo.getAnalytics(OraScope.NON_EEE)

    assertEquals(416282, eeeAnalytics.overall.totalCount)
    assertEquals(203591, nonEeeAnalytics.overall.totalCount)
    assertEquals("CC-BY-SA-4.0", eeeAnalytics.attribution.licenseCode)
    assertEquals(40, eeeAnalytics.categories.size)
    assertEquals(6, nonEeeAnalytics.categories.size)
    assertTrue(nonEeeAnalytics.categories.all { it.productCategory.startsWith("Unpowered") })
    assertFalse(eeeAnalytics.categories.any { it.productCategory.startsWith("Unpowered") })

    val eeeMobileSearch = repo.search(OraSearchFilter(scope = OraScope.EEE, productCategory = "Mobile"))
    assertFalse(eeeMobileSearch.usingFullLocalSqlite)
    assertEquals(6290, eeeMobileSearch.matchedCount)
    assertTrue(eeeMobileSearch.records.isNotEmpty())
    assertTrue(eeeMobileSearch.records.all { it.productCategory == "Mobile" })

    // Strict isolation: searching an EEE category inside Non-EEE must return 0 matches
    val crossLeakCheck = repo.search(OraSearchFilter(scope = OraScope.NON_EEE, productCategory = "Mobile"))
    assertEquals(0, crossLeakCheck.matchedCount)
    assertTrue(crossLeakCheck.records.isEmpty())
  }

  @Test
  fun `local ZIP importer preserves anomalies, enforces idempotency, isolates scopes, and supports rollback`() = runBlocking {
    val repo = OraKnowledgeRepository(context)
    val zipBytes = buildSampleOraZipBytes()

    val firstImport = repo.importZipFromStream(ByteArrayInputStream(zipBytes)).getOrThrow()
    assertEquals(3, firstImport.eeeProcessed)
    assertEquals(3, firstImport.eeeInserted)
    assertEquals(0, firstImport.eeeSkippedDuplicate)
    assertEquals(2, firstImport.nonEeeProcessed)
    assertEquals(2, firstImport.nonEeeInserted)
    assertEquals(0, firstImport.nonEeeSkippedDuplicate)
    // restarters_1002 (year=1800, age=-2) + non_eee_2002 (year=2035)
    assertEquals(2, firstImport.anomaliesFlagged)

    val status = repo.getLocalDbStatus()
    assertTrue(status.localDbExists)
    assertEquals(3, status.localEeeCount)
    assertEquals(2, status.localNonEeeCount)

    // Idempotent re-import must skip all duplicates
    val secondImport = repo.importZipFromStream(ByteArrayInputStream(zipBytes)).getOrThrow()
    assertEquals(0, secondImport.eeeInserted)
    assertEquals(3, secondImport.eeeSkippedDuplicate)
    assertEquals(0, secondImport.nonEeeInserted)
    assertEquals(2, secondImport.nonEeeSkippedDuplicate)

    // Local FTS search on EEE finds Apple Mobile & anomaly record without dropping it
    val appleSearch = repo.search(OraSearchFilter(scope = OraScope.EEE, query = "charging", brand = "Apple"))
    assertTrue(appleSearch.usingFullLocalSqlite)
    assertEquals(1, appleSearch.matchedCount)
    assertEquals("anstiftung_1001", appleSearch.records.first().id)

    val anomalySearch = repo.search(OraSearchFilter(scope = OraScope.EEE, productCategory = "Laptop"))
    assertEquals(1, anomalySearch.matchedCount)
    val laptopRec = anomalySearch.records.first()
    assertTrue(laptopRec.yearAnomalyFlag)
    assertTrue(laptopRec.ageAnomalyFlag)
    assertTrue(laptopRec.brandIsUnknown)
    assertEquals("Spare parts not available", laptopRec.repairBarrier)

    // Non-EEE search stays strictly isolated
    val nonEeeSearch = repo.search(OraSearchFilter(scope = OraScope.NON_EEE, query = "zipper"))
    assertTrue(nonEeeSearch.usingFullLocalSqlite)
    assertEquals(1, nonEeeSearch.matchedCount)
    assertEquals("non_eee_2001", nonEeeSearch.records.first().id)

    // Rollback clears local ORA tables cleanly
    repo.rollbackClearLocalDb()
    val afterRollback = repo.getLocalDbStatus()
    assertEquals(0, afterRollback.localEeeCount)
    assertEquals(0, afterRollback.localNonEeeCount)
  }

  @Test
  fun `grounded AI repository builds strict prompt and deterministic Arabic and English fallbacks`() = runBlocking {
    val repo = OraKnowledgeRepository(context)
    val evidence = repo.buildAiEvidenceContext(
      productCategory = "Mobile",
      brand = "Apple",
      symptomQuery = "battery",
    )
    assertNotNull(evidence)
    assertTrue(evidence.matchedRecordsCount > 0)

    val aiRepo = OraAiAssistantRepository()
    val prompt = aiRepo.buildGroundedPrompt("Check battery repair success", evidence, isArabic = false)
    assertTrue(prompt.contains("Open Repair Data v0.3"))
    assertTrue(prompt.contains("CC-BY-SA-4.0"))
    assertTrue(prompt.contains("EEE Electronics ONLY"))

    val arFallback = aiRepo.buildDeterministicFallback(evidence, isArabic = true, reason = "offline")
    assertTrue(arFallback.summary.contains("Open Repair Alliance"))
    assertTrue(arFallback.summary.contains("CC BY-SA 4.0"))
    assertTrue(arFallback.summary.contains("Fixed"))

    val enFallback = aiRepo.buildDeterministicFallback(evidence, isArabic = false, reason = "offline")
    assertTrue(enFallback.summary.contains("not guaranteed OEM repair instructions"))
    assertTrue(enFallback.summary.contains("CC BY-SA 4.0"))
  }

  @Test
  fun `OpenRepairScreen renders EEE and Non-EEE isolation, Analytics tab, and CC BY-SA 4_0 license card`() {
    val oraVm = OraKnowledgeViewModel(application)
    composeTestRule.setContent {
      FixFlowTheme(darkTheme = false, isArabic = false) {
        OpenRepairScreen(
          viewModel = oraVm,
          isArabic = false,
          onBack = {},
        )
      }
    }
    composeTestRule.waitUntil(10_000) {
      ShadowLooper.idleMainLooper()
      !oraVm.uiState.value.isLoading
    }

    composeTestRule.onNodeWithTag("ora_knowledge_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("ora_scope_eee_chip").assertIsDisplayed()
    composeTestRule.onNodeWithTag("ora_scope_noneee_chip").assertIsDisplayed()
    composeTestRule.onNodeWithTag("ora_search_summary_card").assertIsDisplayed()

    // Switch to Analytics tab
    composeTestRule.onNodeWithTag("ora_tab_analytics").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("ora_analytics_tab").assertIsDisplayed()
    composeTestRule.onNodeWithTag("ora_analytics_tab")
      .performScrollToNode(hasText("Data Quality Limits & Caveats"))
    composeTestRule.onNodeWithText("Data Quality Limits & Caveats").assertIsDisplayed()

    // Switch to AI & License tab
    composeTestRule.onNodeWithTag("ora_tab_ai").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("ora_ai_license_tab").assertIsDisplayed()
    composeTestRule.onNodeWithTag("ora_ai_ask_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("ora_ai_license_tab")
      .performScrollToNode(hasTestTag("ora_license_card"))
    composeTestRule.onNodeWithTag("ora_license_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("Data source: Open Repair Alliance.").assertIsDisplayed()
  }

  @Test
  fun `Dashboard opens ORA Knowledge Base cleanly without modifying FixFlow workshop database`() {
    val db = FixFlowDatabase.getInstance(application)
    val repo = com.example.data.repository.FixFlowRepository(db, application.applicationContext)
    runBlocking {
      repo.saveSettings(ShopSettingsEntity(onboardingCompleted = true, languageCode = "ar"))
      repo.loadSampleDemoData()
    }
    val mainVm = FixFlowViewModel(application)

    composeTestRule.setContent {
      FixFlowApp(viewModel = mainVm)
    }
    composeTestRule.waitUntil(10_000) {
      ShadowLooper.idleMainLooper()
      !mainVm.uiState.value.isLoading &&
        mainVm.uiState.value.orders.isNotEmpty() &&
        mainVm.uiState.value.settings.languageCode == "ar"
    }
    composeTestRule.waitForIdle()
    val ordersBefore = mainVm.uiState.value.orders.size

    composeTestRule.onNodeWithTag("dashboard_screen")
      .performScrollToNode(hasText(ArabicStrings.quickActions))
    composeTestRule.waitForIdle()
    composeTestRule.onAllNodes(hasScrollToIndexAction())[1]
      .performScrollToNode(hasTestTag("open_ora_kb_button"))
    composeTestRule.onNodeWithTag("open_ora_kb_button").performClick()
    composeTestRule.waitUntil(10_000) {
      ShadowLooper.idleMainLooper()
      composeTestRule.onAllNodesWithTag("ora_knowledge_screen").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("ora_knowledge_screen").assertIsDisplayed()

    composeTestRule.onNodeWithTag("ora_back_button").performClick()
    composeTestRule.waitUntil(10_000) {
      ShadowLooper.idleMainLooper()
      composeTestRule.onAllNodesWithTag("dashboard_screen").fetchSemanticsNodes().isNotEmpty()
    }
    assertEquals(ordersBefore, mainVm.uiState.value.orders.size)
    FixFlowDatabase.getInstance(application).close()
  }
}
