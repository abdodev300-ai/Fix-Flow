package com.example.i18n

import com.example.i18n.packs.ChineseStrings
import com.example.i18n.packs.DutchStrings
import com.example.i18n.packs.FrenchStrings
import com.example.i18n.packs.GermanStrings
import com.example.i18n.packs.GreekStrings
import com.example.i18n.packs.HindiStrings
import com.example.i18n.packs.IndonesianStrings
import com.example.i18n.packs.ItalianStrings
import com.example.i18n.packs.JapaneseStrings
import com.example.i18n.packs.KoreanStrings
import com.example.i18n.packs.MalayStrings
import com.example.i18n.packs.PersianStrings
import com.example.i18n.packs.PolishStrings
import com.example.i18n.packs.PortugueseStrings
import com.example.i18n.packs.RomanianStrings
import com.example.i18n.packs.RussianStrings
import com.example.i18n.packs.SpanishStrings
import com.example.i18n.packs.SwedishStrings
import com.example.i18n.packs.ThaiStrings
import com.example.i18n.packs.TurkishStrings
import com.example.i18n.packs.UkrainianStrings
import com.example.i18n.packs.UrduStrings
import com.example.i18n.packs.VietnameseStrings

object LanguageRegistry {
  private val packs: Map<SupportedLanguage, AppStrings> = mapOf(
    SupportedLanguage.EN to EnglishStrings,
    SupportedLanguage.AR to ArabicStrings,
    SupportedLanguage.FR to FrenchStrings,
    SupportedLanguage.ES to SpanishStrings,
    SupportedLanguage.DE to GermanStrings,
    SupportedLanguage.IT to ItalianStrings,
    SupportedLanguage.PT to PortugueseStrings,
    SupportedLanguage.TR to TurkishStrings,
    SupportedLanguage.RU to RussianStrings,
    SupportedLanguage.ZH to ChineseStrings,
    SupportedLanguage.JA to JapaneseStrings,
    SupportedLanguage.KO to KoreanStrings,
    SupportedLanguage.HI to HindiStrings,
    SupportedLanguage.ID to IndonesianStrings,
    SupportedLanguage.MS to MalayStrings,
    SupportedLanguage.NL to DutchStrings,
    SupportedLanguage.PL to PolishStrings,
    SupportedLanguage.UK to UkrainianStrings,
    SupportedLanguage.RO to RomanianStrings,
    SupportedLanguage.VI to VietnameseStrings,
    SupportedLanguage.TH to ThaiStrings,
    SupportedLanguage.FA to PersianStrings,
    SupportedLanguage.UR to UrduStrings,
    SupportedLanguage.EL to GreekStrings,
    SupportedLanguage.SV to SwedishStrings,
  )

  fun stringsFor(languageCode: String): AppStrings {
    val lang = SupportedLanguage.fromCode(languageCode)
    return packs[lang] ?: EnglishStrings
  }

  fun allLanguages(): List<SupportedLanguage> = SupportedLanguage.entries
}
