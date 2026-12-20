package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.ai.OrderAiDiagnosis
import com.example.ai.OrderAiDiagnosticRepository
import com.example.ai.OrderAiState
import com.example.cloud.CloudCustomerDoc
import com.example.cloud.CloudInventoryPartDoc
import com.example.cloud.CloudRepairOrderDoc
import com.example.cloud.CloudRepairPassportDoc
import com.example.cloud.WorkshopAccountDoc
import com.example.cloud.sanitizeFirestoreDocId
import com.example.data.local.CustomerEntity
import com.example.data.local.InventoryItemEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.ShopSettingsEntity
import com.example.data.ora.OraKnowledgeRepository
import com.example.domain.RepairStatus
import com.example.i18n.EnglishStrings
import com.example.i18n.LocalAppStrings
import com.example.passport.RepairPassportGenerator
import com.example.security.AuditAction
import com.example.security.StaffRole
import com.example.ui.FixFlowUiState
import com.example.ui.FixFlowViewModel
import com.example.ui.screens.OrderDetailScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.FixFlowTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase3UpgradeRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `firestore cloud models enforce schema parity omit id and preserve immutable update keys`() {
    val uid = "uid_owner_01"
    val customer = CustomerEntity(
      id = "cust.with spaces/1",
      fullName = "Karim Mansour",
      phoneNumber = "+201001112233",
      email = "",
      notes = "VIP client",
    )
    val order = RepairOrderEntity(
      id = "ord-001",
      orderNumber = "FF-2026-0042",
      customerId = customer.id,
      customerNameSnapshot = customer.fullName,
      customerPhoneSnapshot = customer.phoneNumber,
      deviceCategory = "SMARTPHONE",
      deviceManufacturer = "Samsung",
      deviceModel = "Galaxy S24",
      serialOrImei = "",
      reportedProblem = "Charging port loose",
      warrantyDays = 90,
      totalAmountCents = 8500L,
      amountPaidCents = 4000L,
      remainingBalanceCents = 4500L,
      dateReceived = 1_760_000_000_000L,
      status = RepairStatus.IN_PROGRESS,
    )
    val part = InventoryItemEntity(
      id = "part-1",
      partName = "USB-C Sub Board",
      category = "Ports",
      sku = "USBC-S24",
      quantityAvailable = 8,
      minStockThreshold = 2,
      purchaseCostCents = 1500L,
      sellingPriceCents = 3500L,
      supplierName = "",
    )

    val customerDoc = CloudCustomerDoc.fromEntity(uid, customer)
    val orderDoc = CloudRepairOrderDoc.fromEntity(uid, order, "USD")
    val partDoc = CloudInventoryPartDoc.fromEntity(uid, part)
    val passport = RepairPassportGenerator.generate(order, customer, ShopSettingsEntity(shopName = "FixFlow Pro"), emptyList())
    val passportDoc = CloudRepairPassportDoc.fromPassport(uid, passport)
    val accountDoc = WorkshopAccountDoc(
      id = uid,
      userId = uid,
      displayName = "Owner",
      email = null,
      workshopName = "FixFlow Pro",
      ordersSyncedCount = 1,
      customersSyncedCount = 1,
      partsSyncedCount = 1,
      passportsSyncedCount = 1,
    )

    // Verify sanitized document ID
    assertTrue(Regex("^[a-zA-Z0-9_\\-]+$").matches(sanitizeFirestoreDocId(customer.id)))

    // Create maps must omit @DocumentId "id" and optional blank fields, and include userId + createdAt + updatedAt
    val cCreate = customerDoc.toCreateMap()
    assertFalse("id" in cCreate)
    assertFalse("email" in cCreate)
    assertEquals("VIP client", cCreate["notes"])
    assertTrue("createdAt" in cCreate && "updatedAt" in cCreate && "userId" in cCreate)

    val cUpdate = customerDoc.toUpdateMap()
    assertFalse("id" in cUpdate)
    assertFalse("userId" in cUpdate)
    assertFalse("createdAt" in cUpdate)

    val oCreate = orderDoc.toCreateMap()
    assertFalse("id" in oCreate)
    assertFalse("serialOrImei" in oCreate)
    assertTrue(oCreate["passportCode"].toString().startsWith("FFP-FF20260042-"))

    val oUpdate = orderDoc.toUpdateMap()
    assertFalse("id" in oUpdate || "userId" in oUpdate || "createdAt" in oUpdate)

    val pCreate = partDoc.toCreateMap()
    assertFalse("id" in pCreate || "supplierName" in pCreate)
    assertFalse("userId" in partDoc.toUpdateMap() || "createdAt" in partDoc.toUpdateMap())

    val passCreate = passportDoc.toCreateMap()
    assertFalse("id" in passCreate)
    assertEquals("ord-001", passCreate["orderId"])
    val passUpdate = passportDoc.toUpdateMap()
    assertFalse("id" in passUpdate || "userId" in passUpdate || "orderId" in passUpdate || "createdAt" in passUpdate)

    val accCreate = accountDoc.toCreateMap()
    assertFalse("id" in accCreate || "email" in accCreate)
    assertFalse("userId" in accountDoc.toUpdateMap() || "createdAt" in accountDoc.toUpdateMap())

    // Safe enum fallback prevents unknown status crash
    assertEquals(RepairStatus.RECEIVED, CloudRepairOrderDoc(status = "LEGACY_UNKNOWN").statusEnum())
    assertEquals(RepairStatus.RECEIVED, CloudRepairPassportDoc(status = "LEGACY_UNKNOWN").statusEnum())
  }

  @Test
  fun `digital repair passport generates deterministic seal matrix and warranty calculations`() {
    val order = RepairOrderEntity(
      id = "ord-pass-1",
      orderNumber = "FF-9001",
      customerId = "cust-1",
      customerNameSnapshot = "Mona Adel",
      customerPhoneSnapshot = "+201222333444",
      deviceCategory = "LAPTOP",
      deviceManufacturer = "Lenovo",
      deviceModel = "ThinkPad X1",
      serialOrImei = "SN-TPX1-889",
      reportedProblem = "No display backlight",
      warrantyDays = 60,
      totalAmountCents = 25000L,
      amountPaidCents = 25000L,
      remainingBalanceCents = 0L,
      dateReceived = 1_750_000_000_000L,
      actualDeliveryDate = 1_750_100_000_000L,
      status = RepairStatus.DELIVERED,
    )
    val settings = ShopSettingsEntity(shopName = "FixFlow Cairo Lab", currencyCode = "EGP")

    val p1 = RepairPassportGenerator.generate(order, null, settings, emptyList(), nowMillis = 1_750_200_000_000L)
    val p2 = RepairPassportGenerator.generate(order, null, settings, emptyList(), nowMillis = 1_750_200_000_000L)

    assertEquals(p1.passportCode, p2.passportCode)
    assertEquals(p1.verificationDigest, p2.verificationDigest)
    assertTrue(p1.passportCode.startsWith("FFP-FF9001-"))
    assertTrue(p1.warrantyActive)
    assertEquals(11, p1.verificationMatrix.size)
    assertTrue(p1.verificationMatrix.all { it.size == 11 })
    assertTrue(p1.verificationMatrix[0][0] && !p1.verificationMatrix[1][1]) // top-left finder
    assertTrue(p1.shareText(EnglishStrings, isArabic = false).contains(p1.passportCode))
    assertTrue(p1.shareText(EnglishStrings, isArabic = true).contains(p1.passportCode))

    val expired = RepairPassportGenerator.generate(
      order = order,
      customer = null,
      settings = settings,
      partUsages = emptyList(),
      nowMillis = 1_750_100_000_000L + 65L * 86_400_000L,
    )
    assertFalse(expired.warrantyActive)
  }

  @Test
  fun `order ai diagnostics repository parses structured json and embeds ora eee evidence`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val oraRepo = OraKnowledgeRepository(context)
    val order = RepairOrderEntity(
      id = "ord-ai-1",
      orderNumber = "FF-AI-101",
      customerId = "cust-1",
      customerNameSnapshot = "Nour",
      deviceCategory = "Laptop",
      deviceManufacturer = "Apple",
      deviceModel = "MacBook Air M2",
      reportedProblem = "Battery not charging",
      status = RepairStatus.DIAGNOSING,
    )
    val evidence = oraRepo.buildAiEvidenceContext(
      productCategory = oraRepo.suggestOraEeeCategory(order.deviceCategory),
      brand = order.deviceManufacturer,
      symptomQuery = order.reportedProblem,
    )
    val diagRepo = OrderAiDiagnosticRepository()
    val prompt = diagRepo.buildPrompt(order, emptyList(), evidence, "FixFlow Lab", isArabic = false)
    assertTrue(prompt.contains("ORA_EEE_EVIDENCE"))
    assertTrue(prompt.contains("FF-AI-101"))

    val sampleJson = """
      ```json
      {
        "probableRootCauses": ["Faulty USB-C charge controller", "Degraded battery pack"],
        "recommendedChecks": ["Inspect USB-C port pins", "Test known-good PD charger"],
        "suggestedPartsKeywords": ["USB-C port", "Battery A2681"],
        "estimatedComplexity": "MEDIUM",
        "customerUpdateDraft": "Hello Nour, our bench inspection for MacBook Air M2 is underway.",
        "safetyWarning": "Disconnect battery connector before probing charging rail."
      }
      ```
    """.trimIndent()
    val parsed = OrderAiDiagnosticRepository.parseDiagnosticJson(sampleJson, OrderAiDiagnosticRepository.PRIMARY_DISPLAY_LABEL)
    assertTrue(parsed.isSuccess)
    val diag = parsed.getOrThrow()
    assertEquals(2, diag.probableRootCauses.size)
    assertEquals("MEDIUM", diag.estimatedComplexity)
    assertTrue(diag.customerUpdateDraft.contains("MacBook Air M2"))

    val invalid = OrderAiDiagnosticRepository.parseDiagnosticJson("{}")
    assertTrue(invalid.isFailure)
  }

  @Test
  fun `viewmodel safely initializes offline and enforces rbac on ai diagnostics and cloud sync`() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val vm = FixFlowViewModel(app)
    delay(250)
    Shadows.shadowOf(Looper.getMainLooper()).idle()

    // Cashier lacks USE_AI_DIAGNOSTICS and MANAGE_CLOUD_SYNC
    val cashier = vm.repository.saveStaffMember(
      existingId = null,
      fullName = "Omar Cashier",
      role = StaffRole.CASHIER,
      phoneNumber = "+2015555",
      specialties = "Desk",
      isActive = true,
    ).getOrThrow()
    vm.repository.switchActiveOperator(cashier.id).getOrThrow()

    vm.runOrderAiDiagnostics("ord-missing")
    delay(250)
    Shadows.shadowOf(Looper.getMainLooper()).idle()
    val aiAfterCashier = vm.orderAiState.value
    assertTrue(aiAfterCashier is OrderAiState.Error)

    vm.syncWorkshopToCloud("Synced")
    delay(250)
    Shadows.shadowOf(Looper.getMainLooper()).idle()
    assertNotNull(vm.repository)
    val recentAudit = vm.repository.auditLogger.recentEntries(20)
    assertTrue(recentAudit.any { it.action == AuditAction.RBAC_ACCESS_DENIED })

    // Switch back to Owner -> can generate & log passport
    vm.repository.switchActiveOperator(null).getOrThrow()
    vm.logPassportGenerated("ord-1", "FFP-TEST-ABCD")
    delay(250)
    Shadows.shadowOf(Looper.getMainLooper()).idle()
    val ownerAudit = vm.repository.auditLogger.recentEntries(20)
    assertTrue(ownerAudit.any { it.action == AuditAction.PASSPORT_GENERATED })
  }

  @Test
  fun `settings cloud card renders google sign in button cleanly`() {
    val uiState = FixFlowUiState(
      isLoading = false,
      settings = ShopSettingsEntity(shopName = "FixFlow Executive", onboardingCompleted = true),
    )

    composeTestRule.setContent {
      CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
        FixFlowTheme {
          SettingsScreen(
            state = uiState,
            onSaveSettings = { _, _ -> },
            onPickLogo = {},
            onToggleLanguage = {},
            onToggleDarkMode = {},
            onLoadDemoData = {},
            onClearDemoData = {},
            onExportBackupJson = { "{}" },
            onRestoreBackupJson = {},
            onExportOrdersCsv = { "" },
            onExportCustomersCsv = { "" },
            onExportInventoryCsv = { "" },
            onShowMessage = {},
            isSignedIn = false,
          )
        }
      }
    }
    composeTestRule.onNodeWithTag("settings_screen").performScrollToNode(hasTestTag("cloud_sync_card"))
    composeTestRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
  }

  @Test
  fun `order detail ai diagnostics and digital repair passport dialog render cleanly`() {
    val order = RepairOrderEntity(
      id = "ord-ui-3",
      orderNumber = "FF-UI-303",
      customerId = "cust-ui-3",
      customerNameSnapshot = "Salma Tarek",
      customerPhoneSnapshot = "+201999888",
      deviceCategory = "Mobile",
      deviceManufacturer = "Apple",
      deviceModel = "iPhone 15",
      reportedProblem = "Touchscreen unresponsive",
      warrantyDays = 30,
      totalAmountCents = 15000L,
      amountPaidCents = 5000L,
      remainingBalanceCents = 10000L,
      status = RepairStatus.IN_PROGRESS,
    )
    val uiState = FixFlowUiState(
      isLoading = false,
      settings = ShopSettingsEntity(shopName = "FixFlow Executive", onboardingCompleted = true),
      orders = listOf(order),
    )

    composeTestRule.setContent {
      CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
        FixFlowTheme {
          OrderDetailScreen(
            orderId = order.id,
            state = uiState,
            onBack = {},
            onEditOrder = {},
            onDeleteOrder = {},
            onUpdateStatus = { _, _, _ -> },
            onAddPartToOrder = { _, _, _, _, _ -> },
            onRemovePartFromOrder = {},
            onRecordPayment = { _, _, _, _, _ -> },
            onOpenDocumentPreview = { _, _ -> },
            onShowMessage = {},
            orderAiState = OrderAiState.Success(
              orderId = order.id,
              diagnosis = OrderAiDiagnosis(
                probableRootCauses = listOf("Digitizer flex reseat needed"),
                recommendedChecks = listOf("Check display connector seating"),
                suggestedPartsKeywords = listOf("iPhone 15 OLED Assembly"),
                estimatedComplexity = "LOW",
                customerUpdateDraft = "Your iPhone 15 screen inspection is complete.",
                safetyWarning = "Power off device before opening chassis.",
                modelUsed = OrderAiDiagnosticRepository.PRIMARY_DISPLAY_LABEL,
              ),
              evidence = null,
            ),
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("order_detail_screen").performScrollToNode(hasTestTag("order_ai_diagnostics_button"))
    composeTestRule.onNodeWithTag("order_ai_diagnostics_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("order_detail_screen").performScrollToNode(hasTestTag("order_ai_diagnostics_card"))
    composeTestRule.onNodeWithTag("order_ai_diagnostics_card").assertIsDisplayed()
    composeTestRule.onNodeWithText("Digitizer flex reseat needed", substring = true).assertIsDisplayed()

    composeTestRule.onNodeWithTag("order_detail_screen").performScrollToNode(hasTestTag("open_repair_passport_button"))
    composeTestRule.onNodeWithTag("open_repair_passport_button").performClick()
    composeTestRule.onNodeWithTag("repair_passport_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("passport_code_value").assertIsDisplayed()
  }
}
