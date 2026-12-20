package com.example.data.ora

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "OraEvidenceAssistant"
private const val PRIMARY_ENGINE_ID = "gemini-4-hydrogen"
private const val FALLBACK_ENGINE_ID = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
  "unavailable",
  "overloaded",
  "high demand",
  "resource exhausted",
  "resource_exhausted",
  "quota",
  "rate limit",
  "too many requests",
  "deadline exceeded",
)

sealed interface OraAiResult {
  data class AssistantGrounded(val answer: String, val evidence: OraAiEvidenceContext) : OraAiResult
  data class DeterministicFallback(
    val summary: String,
    val evidence: OraAiEvidenceContext,
    val note: String,
  ) : OraAiResult
}

/**
 * Grounded repair evidence assistant strictly anchored to Open Repair Alliance
 * (CC BY-SA 4.0) statistics and historical repair records.
 */
class OraAiAssistantRepository {

  private val groundingInstruction by lazy {
    content {
      text(
        """
        You are the FixFlow Open Repair Evidence Assistant.
        STRICT GROUNDING RULES:
        1. Base your response ONLY on the Open Repair Alliance (ORA) historical statistics and sample repair records supplied in the prompt.
        2. Treat all ORA data as aggregate community repair outcomes (CC BY-SA 4.0), NEVER as guaranteed repair instructions, official OEM service bulletins, or verified board-level schematics.
        3. NEVER invent IC names, pinouts, voltage rails, torque specs, or repair steps that do not appear in the supplied evidence.
        4. Always report: (a) how many historical ORA records matched, (b) observed Fixed/Recoverable percentages and data quality limitations (e.g., unknown brand or missing problem descriptions), and (c) top End-of-Life barriers if present.
        5. If the user asks in Arabic, reply in clear technical Arabic; otherwise reply in English.
        6. Include attribution footer: "Source: Open Repair Alliance – Open Repair Data v0.3 (CC BY-SA 4.0)".
        """.trimIndent(),
      )
    }
  }

  private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
    Firebase.ai.generativeModel(
      modelName = modelName,
      generationConfig = generationConfig {
        temperature = 0.2f
        topP = 0.8f
        thinkingConfig = thinkingConfig {
          thinkingLevel = level
        }
      },
      systemInstruction = groundingInstruction,
    )

  private val primaryModel by lazy {
    createModel(modelName = PRIMARY_ENGINE_ID, level = ThinkingLevel.LOW)
  }

  private val fallbackModel by lazy {
    createModel(modelName = FALLBACK_ENGINE_ID, level = ThinkingLevel.MINIMAL)
  }

  private fun isTransientAiFailure(e: Exception): Boolean {
    if (e is RequestTimeoutException || e is QuotaExceededException) {
      return true
    }
    if (e is ServerException) {
      val message = e.message.orEmpty().lowercase()
      if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
        return false
      }
      return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
        TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
    }
    return false
  }

  private suspend fun generateStreamedWithFallback(prompt: String): String {
    try {
      return withTimeout(PRIMARY_TIMEOUT_MS) {
        val sb = StringBuilder()
        primaryModel.generateContentStream(prompt).collect { chunk ->
          val delta = chunk.text
          if (!delta.isNullOrEmpty()) sb.append(delta)
        }
        sb.toString()
      }
    } catch (e: TimeoutCancellationException) {
      currentCoroutineContext().ensureActive()
      Log.w(TAG, "Primary engine timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (!isTransientAiFailure(e)) {
        throw e
      }
      Log.w(TAG, "Primary engine hit transient error; failing over", e)
    }

    return withTimeout(FALLBACK_TIMEOUT_MS) {
      val sb = StringBuilder()
      fallbackModel.generateContentStream(prompt).collect { chunk ->
        val delta = chunk.text
        if (!delta.isNullOrEmpty()) sb.append(delta)
      }
      sb.toString()
    }
  }

  suspend fun analyzeWithEvidence(
    userQuestion: String,
    evidence: OraAiEvidenceContext,
    isArabic: Boolean,
  ): OraAiResult {
    val prompt = buildGroundedPrompt(userQuestion, evidence, isArabic)
    return try {
      val text = generateStreamedWithFallback(prompt).trim()
      if (text.isBlank()) {
        buildDeterministicFallback(
          evidence = evidence,
          isArabic = isArabic,
          reason = "Model returned an empty response; displaying verified ORA evidence summary.",
        )
      } else {
        OraAiResult.AssistantGrounded(answer = text, evidence = evidence)
      }
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "Evidence assistant timed out after fallback attempt", e)
      buildDeterministicFallback(
        evidence = evidence,
        isArabic = isArabic,
        reason = "Request timed out; showing verified ORA evidence summary.",
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Evidence assistant analysis failed", e)
      buildDeterministicFallback(
        evidence = evidence,
        isArabic = isArabic,
        reason = e.localizedMessage ?: "Cloud assistant unavailable",
      )
    }
  }

  fun buildGroundedPrompt(
    userQuestion: String,
    evidence: OraAiEvidenceContext,
    isArabic: Boolean,
  ): String = buildString {
    appendLine("TARGET_LANGUAGE: ${if (isArabic) "Arabic" else "English"}")
    appendLine("TECHNICIAN_QUESTION: $userQuestion")
    appendLine("EVIDENCE_CONTEXT_SCOPE: EEE Electronics ONLY (Non-EEE excluded)")
    appendLine("DATASET: ${evidence.attribution.datasetName} (${evidence.attribution.datasetVersion}, ${evidence.attribution.licenseCode})")
    appendLine("MATCHED_RECORDS_COUNT: ${evidence.matchedRecordsCount}")
    appendLine("OBSERVED_FIXED_RATE_PCT: ${evidence.fixedRatePct}%")
    appendLine("OBSERVED_RECOVERABLE_RATE_PCT: ${evidence.recoverableRatePct}%")
    appendLine("USING_FULL_LOCAL_SQLITE: ${evidence.usingFullLocalSqlite}")
    appendLine("BROADENED_WITHOUT_BRAND: ${evidence.broadenedWithoutBrand}")
    evidence.categoryBrandStat?.let { cb ->
      appendLine("CATEGORY_BRAND_FULL_ROLLUP: ${cb.productCategory} / ${cb.brand} -> total=${cb.totalCount}, fixed=${cb.fixedCount} (${cb.fixedRatePct}%), repairable=${cb.repairableCount}, end_of_life=${cb.endOfLifeCount}")
    }
    if (evidence.topBarriers.isNotEmpty()) {
      appendLine("TOP_END_OF_LIFE_BARRIERS: ${evidence.topBarriers.joinToString("; ") { "${it.first}: ${it.second}" }}")
    }
    appendLine("RETRIEVED_HISTORICAL_CASES (${evidence.sampleCases.size}):")
    evidence.sampleCases.forEachIndexed { idx, c ->
      appendLine(
        "  #${idx + 1} [id=${c.id}, date=${c.eventDate}, country=${c.country}, cat=${c.productCategory}, brand=${c.brand}, status=${c.repairStatus}, barrier=${c.repairBarrier.ifBlank { "none" }}]: ${c.problem.ifBlank { "(no problem text)" }}",
      )
    }
  }

  fun buildDeterministicFallback(
    evidence: OraAiEvidenceContext,
    isArabic: Boolean,
    reason: String,
  ): OraAiResult.DeterministicFallback {
    val summary = if (isArabic) {
      buildString {
        appendLine("ملخص الأدلة التاريخية الموثقة من Open Repair Alliance (بدون اختلاق):")
        appendLine("• نطاق البحث: ${evidence.queryLabel}")
        appendLine("• السجلات المطابقة: ${evidence.matchedRecordsCount} | نسبة الإصلاح الكامل (Fixed): ${evidence.fixedRatePct}% | القابلية للإصلاح (Fixed+Repairable): ${evidence.recoverableRatePct}%")
        evidence.categoryBrandStat?.let {
          appendLine("• إحصاء الفئة والعلامة التجارية الكامل (${it.productCategory} - ${it.brand}): ${it.totalCount} محاولة، نجاح ${it.fixedRatePct}%")
        }
        if (evidence.topBarriers.isNotEmpty()) {
          appendLine("• أبرز عوائق تعذر الإصلاح: ${evidence.topBarriers.take(3).joinToString("، ") { "${it.first} (${it.second})" }}")
        }
        if (evidence.sampleCases.isNotEmpty()) {
          appendLine("• أمثلة مسجلة:")
          evidence.sampleCases.take(4).forEach { c ->
            appendLine("  - [${c.id} | ${c.repairStatus}] ${c.brand} ${c.productCategory}: ${c.problem.ifBlank { "بدون وصف نصي" }}")
          }
        }
        appendLine("• تنبيه جودة البيانات: هذه أرقام وتجارب إصلاح مجتمعية تاريخية وليست تعليمات فحص مضمونة.")
        appendLine("المصدر: Open Repair Alliance — Open Repair Data v0.3 (CC BY-SA 4.0)")
      }
    } else {
      buildString {
        appendLine("Verified Historical Evidence Summary (Open Repair Alliance):")
        appendLine("• Scope: ${evidence.queryLabel}")
        appendLine("• Matched records: ${evidence.matchedRecordsCount} | Fixed rate: ${evidence.fixedRatePct}% | Recoverable rate: ${evidence.recoverableRatePct}%")
        evidence.categoryBrandStat?.let {
          appendLine("• Category+Brand Full Rollup (${it.productCategory} - ${it.brand}): ${it.totalCount} attempts, ${it.fixedRatePct}% fixed")
        }
        if (evidence.topBarriers.isNotEmpty()) {
          appendLine("• Top End-of-Life barriers: ${evidence.topBarriers.take(3).joinToString(", ") { "${it.first} (${it.second})" }}")
        }
        if (evidence.sampleCases.isNotEmpty()) {
          appendLine("• Sample recorded attempts:")
          evidence.sampleCases.take(4).forEach { c ->
            appendLine("  - [${c.id} | ${c.repairStatus}] ${c.brand} ${c.productCategory}: ${c.problem.ifBlank { "(no problem description)" }}")
          }
        }
        appendLine("• Data caveat: Historical community repair outcomes only — not guaranteed OEM repair instructions.")
        appendLine("Source: Open Repair Alliance — Open Repair Data v0.3 (CC BY-SA 4.0)")
      }
    }
    return OraAiResult.DeterministicFallback(
      summary = summary.trim(),
      evidence = evidence,
      note = reason,
    )
  }
}
