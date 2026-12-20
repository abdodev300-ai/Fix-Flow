package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.cloud.FieldMergePolicy
import com.example.cloud.HlcTimestamp
import com.example.cloud.HybridLogicalClock
import com.example.data.local.AuditLogEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.PaymentEntity
import com.example.data.local.RefundEntity
import com.example.data.local.RepairOrderEntity
import com.example.data.local.RepairPartUsageEntity
import com.example.data.local.ShopSettingsEntity
import com.example.domain.DamagePin
import com.example.domain.DamagePinCodec
import com.example.domain.DeviceFace
import com.example.domain.DoubleEntryLedger
import com.example.domain.LiabilityShieldCodec
import com.example.domain.LiabilityShieldRecord
import com.example.domain.OrderStateMachine
import com.example.domain.PartOriginTier
import com.example.domain.PartsPairingCodec
import com.example.domain.PartsPairingRecord
import com.example.domain.PaymentMethod
import com.example.domain.PinSeverity
import com.example.domain.PreRepairRiskLevel
import com.example.domain.RepairStatus
import com.example.domain.TransitionDecision
import com.example.passport.RepairPassportGenerator
import com.example.security.AuditHashChain
import com.example.security.ChainVerificationResult
import com.example.security.PassportSigner
import com.example.security.StaffRole
import com.example.ui.FixFlowUiState
import com.example.ui.screens.EngineeringConsoleScreen
import com.example.ui.screens.HardwareDiagnosticBenchScreen
import com.example.ui.theme.FixFlowTheme
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class EngineeringSystemsTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun auditHashChainDetectsTamperingAndComputesStableMerkleRoot() {
    val entries = (1..25).map { idx ->
      AuditLogEntity(
        id = "aud-$idx",
        tenantId = "ws-1",
        branchId = "br-1",
        actorUserId = "owner",
        actorRole = "OWNER",
        action = "ORDER_UPDATED",
        targetType = "RepairOrder",
        targetId = "ord-$idx",
        severity = "INFO",
        summary = "Updated order #$idx",
        metadataJson = """{"step":$idx}""",
        timestampMillis = 1_700_000_000_000L + idx * 1_000L,
      )
    }

    val chain = AuditHashChain.seal(entries)
    val verified = AuditHashChain.verifyChain(chain)
    assertTrue(verified is ChainVerificationResult.Valid)
    val valid = verified as ChainVerificationResult.Valid
    assertEquals(25, valid.checkedCount)
    assertEquals(valid.merkleRoot, AuditHashChain.verifyChain(AuditHashChain.seal(entries.shuffled())).let {
      (it as ChainVerificationResult.Valid).merkleRoot
    })

    val tamperedPayload = chain.toMutableList().apply {
      this[12] = this[12].copy(canonicalPayload = this[12].canonicalPayload + "x")
    }
    val resPayload = AuditHashChain.verifyChain(tamperedPayload)
    assertTrue(resPayload is ChainVerificationResult.Tampered)
    assertEquals(12, (resPayload as ChainVerificationResult.Tampered).brokenIndex)

    val tamperedLink = chain.toMutableList().apply {
      this[7] = this[7].copy(prevHash = AuditHashChain.GENESIS_HASH)
    }
    val resLink = AuditHashChain.verifyChain(tamperedLink)
    assertTrue(resLink is ChainVerificationResult.Tampered)
    assertEquals(7, (resLink as ChainVerificationResult.Tampered).brokenIndex)

    assertEquals(AuditHashChain.GENESIS_HASH, com.example.security.DeterministicMerkleDigest.computeMerkleRoot(emptyList()))
    val frameTag = AuditHashChain.dualFrameTag(valid.merkleRoot)
    assertTrue(frameTag.matches(Regex("^[0-9a-f]{8}-[0-9a-f]{8}$")))
    assertEquals(8, AuditHashChain.crc32Hex(valid.merkleRoot).length)
    assertTrue(com.example.security.DeterministicMerkleDigest.constantTimeEquals(valid.merkleRoot, valid.merkleRoot))
    assertFalse(com.example.security.DeterministicMerkleDigest.constantTimeEquals(valid.merkleRoot, AuditHashChain.GENESIS_HASH))
  }

  @Test
  fun ecdsaPassportSignerVerifiesAuthenticAndRejectsModifiedPayload() {
    val payload = "FFP-2026-0001|ord-1|IMEI1234567890|DELIVERED|25000|90|FixFlow"
    val sig = PassportSigner.sign(payload)
    assertTrue(PassportSigner.verify(payload, sig))
    assertFalse(PassportSigner.verify(payload.replace("25000", "25001"), sig))
  }

  @Test
  fun gs1CheckDigitAndPartsPairingCoexistWithShieldAndPins() {
    assertEquals(8, PartsPairingCodec.computeGs1CheckDigit("0541234567890"))
    assertEquals(2, PartsPairingCodec.computeGs1CheckDigit("0950600013435"))

    val link = PartsPairingCodec.buildGs1DigitalLink(gtin14 = "0541234567890", serialNumber = "SN-ABC 123")
    assertEquals("https://passport.fixflow.app/01/05412345678908/21/SN-ABC123", link)

    var json = "{}"
    val shield = LiabilityShieldRecord(riskLevel = PreRepairRiskLevel.HIGH, preExistingCosmeticNotes = "Hairline bezel mark")
    json = LiabilityShieldCodec.mergeIntoIntakeChecklistJson(json, shield)
    val pairing = PartsPairingRecord(
      componentType = "Battery",
      originalPartSerial = "OLD-BAT-01",
      replacementPartSerial = "NEW-BAT-09",
      originTier = PartOriginTier.OEM_ORIGINAL,
      pairingWarningExpected = true,
      batteryHealthBeforePercent = 71,
      batteryHealthAfterPercent = 100,
      batteryCycleCount = 0,
      gtin14 = "05412345678902",
    )
    json = PartsPairingCodec.mergeIntoIntakeChecklistJson(json, pairing)
    val pins = listOf(
      DamagePin(id = "p1", face = DeviceFace.FRONT, xFraction = 0.25f, yFraction = 0.6f, severity = PinSeverity.CRACK, note = "Bottom corner"),
      DamagePin(id = "p2", face = DeviceFace.BOARD, xFraction = 0.5f, yFraction = 0.4f, severity = PinSeverity.LIQUID, note = "PMIC shield"),
    )
    json = DamagePinCodec.mergeIntoIntakeChecklistJson(json, pins)

    assertEquals(PreRepairRiskLevel.HIGH, LiabilityShieldCodec.decodeFromIntakeChecklistJson(json).riskLevel)
    assertEquals(71, PartsPairingCodec.decodeFromIntakeChecklistJson(json).batteryHealthBeforePercent)
    assertEquals(100, PartsPairingCodec.decodeFromIntakeChecklistJson(json).batteryHealthAfterPercent)
    assertEquals(2, DamagePinCodec.decodeFromIntakeChecklistJson(json).size)
    assertTrue(DamagePinCodec.decodeFromIntakeChecklistJson("corrupt-json").isEmpty())
    assertTrue(DamagePinCodec.decodeFromIntakeChecklistJson("").isEmpty())
  }

  @Test
  fun hlcRemainsMonotonicUnderNegativeClockSkewAndMergesDeterministically() {
    var fakeClockA = 10_000L
    var fakeClockB = 4_000L
    val hlcA = HybridLogicalClock("node-a") { fakeClockA }
    val hlcB = HybridLogicalClock("node-b") { fakeClockB }

    val t1 = hlcA.tick()
    val t2 = hlcA.tick()
    assertTrue(t2 > t1)

    // Simulate clock rolling backwards on node A
    fakeClockA = 5_000L
    val t3 = hlcA.tick()
    assertTrue(t3 > t2)

    // Node B lags 6s behind A yet must causally follow t3 upon receipt
    val tB = hlcB.receive(t3)
    assertTrue(tB > t3)

    val parsed = HlcTimestamp.parse(tB.serialize())
    assertEquals(tB, parsed)

    val (winner, _) = FieldMergePolicy.mergeLww("old", t1, "new", tB)
    assertEquals("new", winner)
  }

  @Test
  fun orderStateMachineGuardsTransitionsAndProducesJsonDiff() {
    assertTrue(OrderStateMachine.validateTransition(RepairStatus.RECEIVED, RepairStatus.DIAGNOSING, StaffRole.TECHNICIAN) is TransitionDecision.Allowed)
    assertTrue(OrderStateMachine.validateTransition(RepairStatus.RECEIVED, RepairStatus.DELIVERED, StaffRole.OWNER) is TransitionDecision.Rejected)
    assertTrue(OrderStateMachine.validateTransition(RepairStatus.DELIVERED, RepairStatus.DIAGNOSING, StaffRole.TECHNICIAN, "Warranty return") is TransitionDecision.Rejected)
    assertTrue(OrderStateMachine.validateTransition(RepairStatus.DELIVERED, RepairStatus.DIAGNOSING, StaffRole.MANAGER, "") is TransitionDecision.Rejected)
    assertTrue(OrderStateMachine.validateTransition(RepairStatus.DELIVERED, RepairStatus.DIAGNOSING, StaffRole.MANAGER, "Warranty return") is TransitionDecision.Allowed)

    val before = sampleOrder("o1", "FF-2026-0001", total = 10_000L, tax = 1_000L, status = RepairStatus.RECEIVED)
    val after = before.copy(status = RepairStatus.IN_PROGRESS, laborCostCents = 8_000L, totalAmountCents = 12_000L)
    val diff = JSONObject(OrderStateMachine.computeJsonDiff(before, after))
    assertEquals("IN_PROGRESS", diff.getJSONObject("status").getString("to"))
    assertEquals("12000", diff.getJSONObject("totalAmountCents").getString("to"))
  }

  @Test
  fun chaosFuzzerMaintainsZeroLedgerDiscrepancyAndValidHashChain() {
    val rng = Random(20261218L)
    val orders = mutableListOf<RepairOrderEntity>()
    val usages = mutableListOf<RepairPartUsageEntity>()
    val payments = mutableListOf<PaymentEntity>()
    val refunds = mutableListOf<RefundEntity>()
    val expenses = mutableListOf<ExpenseEntity>()
    val audits = mutableListOf<AuditLogEntity>()
    val paidByOrder = mutableMapOf<String, Long>()

    for (step in 1..1_200) {
      val op = rng.nextInt(5)
      when {
        op == 0 || orders.isEmpty() -> {
          val id = "o-$step"
          val total = rng.nextLong(500L, 150_000L)
          val tax = rng.nextLong(0L, total / 4)
          val status = if (rng.nextInt(10) == 0) RepairStatus.CANCELLED else RepairStatus.RECEIVED
          orders.add(sampleOrder(id, "FF-$step", total = total, tax = tax, status = status))
          paidByOrder[id] = 0L
        }
        op == 1 -> {
          val ord = orders[rng.nextInt(orders.size)]
          usages.add(
            RepairPartUsageEntity(
              id = "u-$step",
              orderId = ord.id,
              partId = "part-$step",
              partNameSnapshot = "=FORMULA_TEST",
              skuSnapshot = "SKU-$step",
              quantity = rng.nextInt(1, 5),
              unitPurchaseCostCents = rng.nextLong(100L, 20_000L),
              unitSellingPriceCents = rng.nextLong(200L, 40_000L),
            ),
          )
        }
        op == 2 -> {
          val ord = orders[rng.nextInt(orders.size)]
          val amt = rng.nextLong(100L, 30_000L)
          payments.add(PaymentEntity(id = "p-$step", orderId = ord.id, amountCents = amt, method = PaymentMethod.CASH, paidAt = step.toLong()))
          paidByOrder[ord.id] = (paidByOrder[ord.id] ?: 0L) + amt
        }
        op == 3 -> {
          val ord = orders[rng.nextInt(orders.size)]
          val available = paidByOrder[ord.id] ?: 0L
          if (available > 0L) {
            val amt = rng.nextLong(1L, available + 1L)
            refunds.add(RefundEntity(id = "r-$step", orderId = ord.id, amountCents = amt, method = PaymentMethod.CASH, reason = "test", refundedAt = step.toLong()))
            paidByOrder[ord.id] = available - amt
          }
        }
        else -> {
          expenses.add(ExpenseEntity(id = "e-$step", title = "Bench supplies $step", category = "Ops", amountCents = rng.nextLong(100L, 15_000L), date = step.toLong()))
        }
      }
      audits.add(
        AuditLogEntity(
          id = "a-$step",
          tenantId = "local",
          branchId = "main",
          actorUserId = "owner",
          actorRole = "OWNER",
          action = "ORDER_UPDATED",
          targetType = "RepairOrder",
          targetId = "step-$step",
          severity = "INFO",
          summary = "Chaos op $step",
          timestampMillis = 1_700_000_000_000L + step,
        ),
      )

      if (step % 200 == 0) {
        val journal = DoubleEntryLedger.buildJournal(orders, usages, payments, refunds, expenses)
        val tb = DoubleEntryLedger.computeTrialBalance(journal)
        assertTrue("Discrepancy must be 0 at step $step", tb.isBalanced)
        assertEquals(0L, tb.discrepancyCents)
      }
    }

    val finalJournal = DoubleEntryLedger.buildJournal(orders, usages, payments, refunds, expenses)
    val csv = DoubleEntryLedger.exportJournalCsv(finalJournal, "USD")
    assertTrue(csv.contains("'=FORMULA_TEST"))

    val chain = AuditHashChain.seal(audits)
    assertTrue(AuditHashChain.verifyChain(chain) is ChainVerificationResult.Valid)
  }

  @Test
  fun passportGeneratorIncludesGs1LinkAndValidEcdsaSignature() {
    val pairingJson = PartsPairingCodec.mergeIntoIntakeChecklistJson(
      "{}",
      PartsPairingRecord(
        componentType = "Battery",
        batteryHealthBeforePercent = 68,
        batteryHealthAfterPercent = 100,
        pairingWarningExpected = true,
        gtin14 = "05412345678902",
      ),
    )
    val order = sampleOrder("ord-pp", "FF-2026-0099", total = 15_000L, tax = 1_500L, status = RepairStatus.DELIVERED)
      .copy(serialOrImei = "356938035643809", intakeChecklistJson = pairingJson)
    val settings = ShopSettingsEntity(shopName = "FixFlow Lab", currencyCode = "USD")
    val passport = RepairPassportGenerator.generate(
      order = order,
      customer = CustomerEntity(id = "c1", fullName = "Tariq", phoneNumber = "555"),
      settings = settings,
      partUsages = emptyList(),
    )
    assertTrue(passport.gs1DigitalLink.contains("/01/05412345678902/21/356938035643809"))
    assertEquals("68% -> 100%", passport.batteryHealthDelta)
    assertTrue(passport.pairingWarningExpected)
    assertNotNull(passport.signature)
    val payload = RepairPassportGenerator.canonicalSigningPayload(passport.passportCode, order, "FixFlow Lab", passport.gs1DigitalLink)
    assertTrue(PassportSigner.verify(payload, passport.signature!!))
  }

  @Test
  fun engineeringConsoleAndHardwareBenchRenderCleanly() {
    val sampleState = FixFlowUiState(
      isLoading = false,
      orders = listOf(sampleOrder("o1", "FF-2026-0001", total = 20_000L, tax = 2_000L, status = RepairStatus.READY_FOR_PICKUP)),
      payments = listOf(PaymentEntity(id = "p1", orderId = "o1", amountCents = 10_000L, method = PaymentMethod.CASH)),
      auditLogs = listOf(
        AuditLogEntity(
          id = "a1",
          tenantId = "local",
          branchId = "main",
          actorUserId = "owner",
          actorRole = "OWNER",
          action = "PAYMENT_RECORDED",
          targetType = "Payment",
          targetId = "p1",
          severity = "INFO",
          summary = "Recorded deposit",
        ),
      ),
    )

    composeTestRule.setContent {
      FixFlowTheme(darkTheme = true, isArabic = false) {
        EngineeringConsoleScreen(
          state = sampleState,
          isArabic = false,
          onBack = {},
          onOpenHardwareBench = {},
          onExportLedgerCsv = {},
        )
      }
    }
    composeTestRule.onNodeWithTag("hash_chain_status_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("run_signer_self_test_button").performClick()
    composeTestRule.onNodeWithText("Sign/verify + tamper rejection PASSED").assertIsDisplayed()
    composeTestRule.onNodeWithTag("eng_tab_1").performClick()
    composeTestRule.onNodeWithText("0.00 DIFF").assertIsDisplayed()
  }

  @Test
  fun hardwareDiagnosticBenchDisplaysRealBatteryAndDigitizerGrid() {
    composeTestRule.setContent {
      FixFlowTheme(darkTheme = true, isArabic = false) {
        HardwareDiagnosticBenchScreen(isArabic = false, onBack = {})
      }
    }
    composeTestRule.onNodeWithTag("hardware_diagnostic_bench_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("diag_battery_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hardware_diagnostic_bench_screen").performScrollToNode(hasTestTag("diag_nfc_card"))
    composeTestRule.onNodeWithTag("diag_nfc_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hardware_diagnostic_bench_screen").performScrollToNode(hasTestTag("diag_sensors_card"))
    composeTestRule.onNodeWithTag("diag_sensors_card").assertIsDisplayed()
  }

  private fun sampleOrder(
    id: String,
    number: String,
    total: Long,
    tax: Long,
    status: RepairStatus,
  ) = RepairOrderEntity(
    id = id,
    orderNumber = number,
    customerId = "c1",
    customerNameSnapshot = "Customer",
    customerPhoneSnapshot = "000",
    deviceCategory = "PHONE",
    deviceManufacturer = "Apple",
    deviceModel = "iPhone 15",
    reportedProblem = "Screen replacement",
    status = status,
    totalAmountCents = total,
    taxAmountCents = tax,
    remainingBalanceCents = total,
  )
}
