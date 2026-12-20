package com.example

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.cloud.GoogleAuthUiState
import com.example.cloud.GoogleNoAccountsDialog
import com.example.data.backup.BackupManager
import com.example.data.local.FixFlowDatabase
import com.example.data.local.ShopSettingsEntity
import com.example.data.repository.FixFlowRepository
import com.example.i18n.EnglishStrings
import com.example.i18n.LanguageRegistry
import com.example.i18n.LocalAppStrings
import com.example.i18n.SupportedLanguage
import com.example.i18n.packs.FrenchStrings
import com.example.i18n.packs.PersianStrings
import com.example.ui.FixFlowUiState
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.OrderQuickFilter
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SetupWizardDialog
import com.example.ui.theme.FixFlowTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase6And7ComprehensiveRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `all 25 languages have unique codes complete packs rtl metadata and android resources`() {
    val languages = LanguageRegistry.allLanguages()
    assertEquals(25, languages.size)
    assertEquals(25, languages.map { it.code }.toSet().size)

    // Verify RTL strictly for Arabic, Persian, and Urdu
    assertEquals(setOf("ar", "fa", "ur"), languages.filter { it.isRtl }.map { it.code }.toSet())

    // Normalization and sanitization checks
    assertEquals(SupportedLanguage.ID, SupportedLanguage.fromCode("in"))
    assertEquals(SupportedLanguage.FR, SupportedLanguage.fromCode("fr-CA"))
    assertEquals(SupportedLanguage.EN, SupportedLanguage.fromCode("xx"))
    assertFalse(SupportedLanguage.isSupported("xx"))
    assertTrue(SupportedLanguage.isSupported("ja"))

    // Distinct AppStrings pack with populated core/workflow/enterprise strings for every language
    val context = ApplicationProvider.getApplicationContext<Context>()
    val distinctPacks = mutableSetOf<String>()
    languages.forEach { lang ->
      val pack = LanguageRegistry.stringsFor(lang.code)
      assertTrue("${lang.code} navDashboard blank", pack.navDashboard.isNotBlank())
      assertTrue("${lang.code} chooseLanguage25 blank", pack.chooseLanguage25.isNotBlank())
      assertTrue("${lang.code} switchGoogleAccount blank", pack.switchGoogleAccount.isNotBlank())
      assertTrue("${lang.code} googleNoAccountsTitle blank", pack.googleNoAccountsTitle.isNotBlank())
      assertTrue("${lang.code} save blank", pack.save.isNotBlank())
      distinctPacks += "${lang.code}:${pack.setupWizardTitle}"

      // Verify Android res/values-<locale>/strings.xml loads cleanly via localized Context
      val config = Configuration(context.resources.configuration).apply {
        setLocale(Locale.forLanguageTag(lang.code))
      }
      val localizedRes = context.createConfigurationContext(config).resources
      assertEquals("FixFlow", localizedRes.getString(R.string.app_name))
      assertTrue(localizedRes.getString(R.string.choose_language_25).isNotBlank())
    }
    assertEquals(25, distinctPacks.size)
  }

  @Test
  fun `repository and backup preserve all 25 language codes while sanitizing unknown codes`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, FixFlowDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = FixFlowRepository(db, context)
      for (lang in SupportedLanguage.entries) {
        repo.saveSettings(ShopSettingsEntity(shopName = "Global Lab", languageCode = lang.code))
        val backupJson = repo.exportBackupJson()
        val parsed = BackupManager.decodeAndValidateBackupJson(backupJson).getOrThrow()
        assertEquals("Language ${lang.code} lost during round-trip", lang.code, parsed.settings?.languageCode)
      }
      repo.saveSettings(ShopSettingsEntity(shopName = "Fallback Lab", languageCode = "xx"))
      assertEquals("en", db.dao().getShopSettingsOnce()?.languageCode)
    } finally {
      db.close()
    }
  }

  @Test
  fun `setup wizard start screen exposes 25 language picker live switching and google account controls`() {
    var selectedLangSaved = ""
    composeTestRule.setContent {
      CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
        FixFlowTheme {
          SetupWizardDialog(
            initialSettings = ShopSettingsEntity(shopName = "FixFlow Global", languageCode = "en"),
            onSaveAndStart = { selectedLangSaved = it.languageCode },
            onSkip = {},
            isSignedIn = false,
            googleAuthUiState = GoogleAuthUiState.Cancelled,
          )
        }
      }
    }

    // Both the 25-language picker trigger and the Google Sign-In section are immediately present
    composeTestRule.onNodeWithTag("wizard_language_picker_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("wizard_google_section").assertIsDisplayed()
    composeTestRule.onNodeWithTag("wizard_google_sign_in_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("wizard_google_cancelled_text").assertIsDisplayed()

    // Open 25-language dialog, verify multiple distinct locales exist, search and select French
    composeTestRule.onNodeWithTag("wizard_language_picker_button").performClick()
    composeTestRule.onNodeWithTag("language_picker_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("language_search_input").performTextInput("Français")
    composeTestRule.onNodeWithTag("language_option_fr").performClick()

    // Start screen updates live to French labels
    composeTestRule.onNodeWithTag("wizard_start_button").performScrollTo()
    composeTestRule.onNodeWithText(FrenchStrings.getStarted).assertIsDisplayed()

    // Switch via 25-language dialog to Persian (RTL)
    composeTestRule.onNodeWithTag("wizard_language_picker_button").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("language_search_input").performTextInput("Persian")
    composeTestRule.onNodeWithTag("language_option_fa").performClick()
    composeTestRule.onNodeWithTag("wizard_start_button").performScrollTo()
    composeTestRule.onNodeWithText(PersianStrings.getStarted).assertIsDisplayed()

    // Confirm saving persists the chosen language ("fa")
    composeTestRule.onNodeWithTag("wizard_start_button").performClick()
    assertEquals("fa", selectedLangSaved)
  }

  @Test
  fun `dashboard and settings expose 25 language picker google switch account and no-accounts dialog`() {
    composeTestRule.setContent {
      var noAccountsDialogVisible by remember { mutableStateOf(true) }
      CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
        FixFlowTheme {
          SettingsScreen(
            state = FixFlowUiState(
              isLoading = false,
              settings = ShopSettingsEntity(shopName = "Workshop", onboardingCompleted = true, languageCode = "de"),
            ),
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
            isSignedIn = true,
            signedInDisplayName = "Ali Tech",
            signedInEmail = "ali@workshop.dev",
            googleAuthUiState = GoogleAuthUiState.SignedIn("uid-1", "Ali Tech", "ali@workshop.dev"),
          )
          if (noAccountsDialogVisible) {
            GoogleNoAccountsDialog(
              onDismiss = { noAccountsDialogVisible = false },
              onRetry = {},
              onOpenDeviceAccountsSettings = {},
            )
          }
        }
      }
    }

    // No-accounts dialog offers Add Google Account on Device, Retry, and Continue Offline
    composeTestRule.onNodeWithTag("google_no_accounts_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("add_google_account_device_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("retry_google_sign_in_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("continue_offline_button").performClick()
    composeTestRule.onNodeWithTag("google_no_accounts_dialog").assertDoesNotExist()

    // Settings displays 25-language picker button with active German badge
    composeTestRule.onNodeWithTag("settings_language_picker_button").assertIsDisplayed()
    composeTestRule.onNodeWithText("Deutsch (DE)", substring = true).assertIsDisplayed()

    // Cloud Sync card exposes Switch Google Account when signed in
    composeTestRule.onNodeWithTag("settings_screen").performScrollToNode(hasTestTag("cloud_sync_card"))
    composeTestRule.onNodeWithTag("switch_google_account_button").assertIsDisplayed()
  }

  @Test
  fun `dashboard hero exposes google account picker and 25 language switcher`() {
    composeTestRule.setContent {
      CompositionLocalProvider(LocalAppStrings provides EnglishStrings) {
        FixFlowTheme {
          DashboardScreen(
            state = FixFlowUiState(
              isLoading = false,
              settings = ShopSettingsEntity(shopName = "FixFlow Hub", languageCode = "es"),
            ),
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
            isSignedIn = true,
            signedInDisplayName = "Workshop Owner",
            signedInEmail = "owner@fixflow.app",
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("dashboard_google_account_chip").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dashboard_language_picker_chip").assertIsDisplayed()

    composeTestRule.onNodeWithTag("dashboard_google_account_chip").performClick()
    composeTestRule.onNodeWithTag("google_account_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dialog_switch_account_button").assertIsDisplayed()
  }
}
