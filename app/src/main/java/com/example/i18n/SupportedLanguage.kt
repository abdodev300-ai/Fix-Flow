package com.example.i18n

enum class SupportedLanguage(
  val code: String,
  val nativeName: String,
  val englishName: String,
  val isRtl: Boolean = false,
) {
  EN("en", "English", "English"),
  AR("ar", "العربية", "Arabic", isRtl = true),
  FR("fr", "Français", "French"),
  ES("es", "Español", "Spanish"),
  DE("de", "Deutsch", "German"),
  IT("it", "Italiano", "Italian"),
  PT("pt", "Português", "Portuguese"),
  TR("tr", "Türkçe", "Turkish"),
  RU("ru", "Русский", "Russian"),
  ZH("zh", "中文", "Chinese"),
  JA("ja", "日本語", "Japanese"),
  KO("ko", "한국어", "Korean"),
  HI("hi", "हिन्दी", "Hindi"),
  ID("id", "Bahasa Indonesia", "Indonesian"),
  MS("ms", "Bahasa Melayu", "Malay"),
  NL("nl", "Nederlands", "Dutch"),
  PL("pl", "Polski", "Polish"),
  UK("uk", "Українська", "Ukrainian"),
  RO("ro", "Română", "Romanian"),
  VI("vi", "Tiếng Việt", "Vietnamese"),
  TH("th", "ไทย", "Thai"),
  FA("fa", "فارسی", "Persian", isRtl = true),
  UR("ur", "اردو", "Urdu", isRtl = true),
  EL("el", "Ελληνικά", "Greek"),
  SV("sv", "Svenska", "Swedish");

  companion object {
    fun fromCode(raw: String): SupportedLanguage {
      val normalized = raw.trim().lowercase().substringBefore('-').substringBefore('_')
      val mapped = if (normalized == "in") "id" else normalized
      return entries.firstOrNull { it.code == mapped } ?: EN
    }

    fun isSupported(raw: String): Boolean {
      val normalized = raw.trim().lowercase().substringBefore('-').substringBefore('_')
      val mapped = if (normalized == "in") "id" else normalized
      return entries.any { it.code == mapped }
    }
  }
}
