package com.example.domain

import org.json.JSONObject

enum class PreRepairRiskLevel(
    val labelEn: String,
    val labelAr: String,
    val summaryEn: String,
    val summaryAr: String,
    val requiresExplicitRiskAck: Boolean
) {
    LOW(
        labelEn = "Low Risk",
        labelAr = "مخاطرة منخفضة",
        summaryEn = "Standard disassembly and service with intact enclosure.",
        summaryAr = "فك وصيانة قياسية مع سلامة الهيكل الخارجي.",
        requiresExplicitRiskAck = false
    ),
    MEDIUM(
        labelEn = "Moderate Risk",
        labelAr = "مخاطرة متوسطة",
        summaryEn = "Minor cosmetic wear, swollen battery, or adhesive-sealed frame.",
        summaryAr = "تآكل ظاهري بسيط أو انتفاخ بطارية أو إغلاق لاصق محكم.",
        requiresExplicitRiskAck = false
    ),
    HIGH(
        labelEn = "High Risk",
        labelAr = "مخاطرة عالية",
        summaryEn = "Cracked OLED/glass, bent chassis, or prior third-party solder work.",
        summaryAr = "شاشة أو زجاج متصدع أو التواء بالهيكل أو لحام سابق من ورشة أخرى.",
        requiresExplicitRiskAck = true
    ),
    CRITICAL(
        labelEn = "Critical Risk",
        labelAr = "مخاطرة حرجة",
        summaryEn = "Severe liquid ingress, dead board short, or fragile display flex.",
        summaryAr = "تلف سوائل حاد أو قصر باللوحة الأم أو فلاتة شاشة شديدة الحساسية.",
        requiresExplicitRiskAck = true
    );

    fun localizedLabel(isArabic: Boolean): String = if (isArabic) labelAr else labelEn
    fun localizedSummary(isArabic: Boolean): String = if (isArabic) summaryAr else summaryEn

    companion object {
        fun fromStorage(raw: String?): PreRepairRiskLevel {
            if (raw.isNullOrBlank()) return LOW
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: LOW
        }
    }
}

enum class HandoverVerificationStatus(
    val labelEn: String,
    val labelAr: String
) {
    PENDING(
        labelEn = "Pending Verification",
        labelAr = "بانتظار فحص التسليم"
    ),
    PASSED(
        labelEn = "All Checks Passed",
        labelAr = "تم التحقق بنجاح"
    ),
    ISSUES_NOTED(
        labelEn = "Pre-Existing / Noted Issues",
        labelAr = "ملاحظات مسجلة عند التسليم"
    ),
    CUSTOMER_WAIVED(
        labelEn = "Customer Waived Post-Check",
        labelAr = "تنازل العميل عن الفحص"
    );

    fun localizedLabel(isArabic: Boolean): String = if (isArabic) labelAr else labelEn

    companion object {
        fun fromStorage(raw: String?): HandoverVerificationStatus {
            if (raw.isNullOrBlank()) return PENDING
            return entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: PENDING
        }
    }
}

data class LiabilityShieldRecord(
    val riskLevel: PreRepairRiskLevel = PreRepairRiskLevel.LOW,
    val preExistingCosmeticNotes: String = "",
    val dataBackupAcknowledged: Boolean = false,
    val highRiskAcknowledged: Boolean = false,
    val handoverStatus: HandoverVerificationStatus = HandoverVerificationStatus.PENDING,
    val postCheckMap: Map<String, Boolean> = emptyMap(),
    val handoverNotes: String = "",
    val verifiedAtMillis: Long? = null
) {
    fun requiresHighRiskConsent(): Boolean = riskLevel.requiresExplicitRiskAck

    fun hasRequiredConsent(): Boolean {
        return dataBackupAcknowledged && (!requiresHighRiskConsent() || highRiskAcknowledged)
    }

    fun passedPostCheckCount(): Int = postCheckMap.values.count { it }

    fun hasConfiguredData(): Boolean {
        return riskLevel != PreRepairRiskLevel.LOW ||
            preExistingCosmeticNotes.isNotBlank() ||
            dataBackupAcknowledged ||
            highRiskAcknowledged ||
            handoverStatus != HandoverVerificationStatus.PENDING ||
            postCheckMap.values.any { it } ||
            handoverNotes.isNotBlank()
    }
}

object LiabilityShieldCodec {
    const val SHIELD_JSON_KEY = "_shield"

    private const val FIELD_RISK_LEVEL = "riskLevel"
    private const val FIELD_COSMETIC_NOTES = "cosmeticNotes"
    private const val FIELD_BACKUP_ACK = "backupAck"
    private const val FIELD_HIGH_RISK_ACK = "highRiskAck"
    private const val FIELD_HANDOVER_STATUS = "handoverStatus"
    private const val FIELD_POST_CHECKS = "postChecks"
    private const val FIELD_HANDOVER_NOTES = "handoverNotes"
    private const val FIELD_VERIFIED_AT = "verifiedAtMillis"

    fun decodeFromIntakeChecklistJson(jsonString: String?): LiabilityShieldRecord {
        if (jsonString.isNullOrBlank()) return LiabilityShieldRecord()
        return runCatching {
            val root = JSONObject(jsonString)
            val shieldObj = root.optJSONObject(SHIELD_JSON_KEY) ?: return LiabilityShieldRecord()
            val postObj = shieldObj.optJSONObject(FIELD_POST_CHECKS)
            val postChecks = buildMap {
                if (postObj != null) {
                    val keys = postObj.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        if (key.isNotBlank()) {
                            put(key, postObj.optBoolean(key, false))
                        }
                    }
                }
            }
            val verifiedRaw = if (shieldObj.has(FIELD_VERIFIED_AT) && !shieldObj.isNull(FIELD_VERIFIED_AT)) {
                shieldObj.optLong(FIELD_VERIFIED_AT, 0L).takeIf { it > 0L }
            } else {
                null
            }
            LiabilityShieldRecord(
                riskLevel = PreRepairRiskLevel.fromStorage(shieldObj.optString(FIELD_RISK_LEVEL, "")),
                preExistingCosmeticNotes = shieldObj.optString(FIELD_COSMETIC_NOTES, "").trim(),
                dataBackupAcknowledged = shieldObj.optBoolean(FIELD_BACKUP_ACK, false),
                highRiskAcknowledged = shieldObj.optBoolean(FIELD_HIGH_RISK_ACK, false),
                handoverStatus = HandoverVerificationStatus.fromStorage(
                    shieldObj.optString(FIELD_HANDOVER_STATUS, "")
                ),
                postCheckMap = postChecks,
                handoverNotes = shieldObj.optString(FIELD_HANDOVER_NOTES, "").trim(),
                verifiedAtMillis = verifiedRaw
            )
        }.getOrDefault(LiabilityShieldRecord())
    }

    fun extractChecklistBooleans(jsonString: String?): Map<String, Boolean> {
        if (jsonString.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(jsonString)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    if (key == SHIELD_JSON_KEY) continue
                    val value = root.opt(key)
                    if (value is Boolean) {
                        put(key, value)
                    }
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun mergeIntoIntakeChecklistJson(
        existingJson: String?,
        shield: LiabilityShieldRecord
    ): String {
        val root = runCatching {
            if (existingJson.isNullOrBlank()) JSONObject() else JSONObject(existingJson)
        }.getOrElse { JSONObject() }

        val postChecksObj = JSONObject()
        shield.postCheckMap.forEach { (key, value) ->
            if (key.isNotBlank()) {
                postChecksObj.put(key, value)
            }
        }

        val shieldObj = JSONObject().apply {
            put(FIELD_RISK_LEVEL, shield.riskLevel.name)
            put(FIELD_COSMETIC_NOTES, shield.preExistingCosmeticNotes.trim())
            put(FIELD_BACKUP_ACK, shield.dataBackupAcknowledged)
            put(FIELD_HIGH_RISK_ACK, shield.highRiskAcknowledged)
            put(FIELD_HANDOVER_STATUS, shield.handoverStatus.name)
            put(FIELD_POST_CHECKS, postChecksObj)
            put(FIELD_HANDOVER_NOTES, shield.handoverNotes.trim())
            if (shield.verifiedAtMillis != null && shield.verifiedAtMillis > 0L) {
                put(FIELD_VERIFIED_AT, shield.verifiedAtMillis)
            }
        }

        root.put(SHIELD_JSON_KEY, shieldObj)
        return root.toString()
    }

    fun buildIntakeAndPostCheckPairs(
        intakeChecklistJson: String?,
        shield: LiabilityShieldRecord
    ): List<Triple<IntakeCheckItem, Boolean, Boolean>> {
        val intakeBooleans = extractChecklistBooleans(intakeChecklistJson)
        return IntakeCheckItem.entries.map { item ->
            val preOk = intakeBooleans[item.key] == true
            val postOk = shield.postCheckMap[item.key] == true
            Triple(item, preOk, postOk)
        }
    }

    fun buildTechnicalShareSummary(
        orderCode: String,
        deviceLabel: String,
        shield: LiabilityShieldRecord,
        isArabic: Boolean
    ): String {
        val safeCode = orderCode.ifBlank { "-" }
        val safeDevice = deviceLabel.ifBlank { if (isArabic) "الجهاز" else "Device" }
        val notes = shield.preExistingCosmeticNotes.ifBlank {
            if (isArabic) "لا توجد ملاحظات إضافية" else "None recorded"
        }
        val handoverNote = shield.handoverNotes.ifBlank {
            if (isArabic) "لا توجد ملاحظات تسليم" else "None recorded"
        }
        return if (isArabic) {
            buildString {
                appendLine("ملخص فحص الضمان والأضرار المسبقة — FixFlow")
                appendLine("أمر الصيانة: $safeCode")
                appendLine("الجهاز: $safeDevice")
                appendLine("مستوى المخاطرة المسبق: ${shield.riskLevel.localizedLabel(true)}")
                appendLine("الملاحظات الظاهرية المسبقة: $notes")
                appendLine("إقرار النسخ الاحتياطي للبيانات: ${if (shield.dataBackupAcknowledged) "مؤكد" else "غير مؤكد"}")
                if (shield.requiresHighRiskConsent()) {
                    appendLine("إقرار المخاطر العالية: ${if (shield.highRiskAcknowledged) "مؤكد" else "غير مؤكد"}")
                }
                appendLine("حالة فحص التسليم النهائي: ${shield.handoverStatus.localizedLabel(true)}")
                appendLine("نقاط الفحص المجتازة بعد الصيانة: ${shield.passedPostCheckCount()}/${IntakeCheckItem.entries.size}")
                append("ملاحظات التسليم: $handoverNote")
            }
        } else {
            buildString {
                appendLine("FixFlow Liability & Pre-Repair Inspection Summary")
                appendLine("Order: $safeCode")
                appendLine("Device: $safeDevice")
                appendLine("Pre-Repair Risk: ${shield.riskLevel.localizedLabel(false)}")
                appendLine("Pre-Existing Cosmetic Notes: $notes")
                appendLine("Data Backup Acknowledged: ${if (shield.dataBackupAcknowledged) "Confirmed" else "Pending"}")
                if (shield.requiresHighRiskConsent()) {
                    appendLine("High-Risk Disclosure Acknowledged: ${if (shield.highRiskAcknowledged) "Confirmed" else "Pending"}")
                }
                appendLine("Handover Verification: ${shield.handoverStatus.localizedLabel(false)}")
                appendLine("Post-Repair Checks Passed: ${shield.passedPostCheckCount()}/${IntakeCheckItem.entries.size}")
                append("Handover Notes: $handoverNote")
            }
        }
    }
}
