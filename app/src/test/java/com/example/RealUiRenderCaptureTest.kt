package com.example

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ShopSettingsEntity
import com.example.ui.FixFlowApp
import com.example.ui.FixFlowViewModel
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class RealUiRenderCaptureTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private val application: Application = ApplicationProvider.getApplicationContext()

  private fun captureViewToFile(view: View, fileName: String) {
    val w = view.width.coerceAtLeast(1)
    val h = view.height.coerceAtLeast(1)
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    view.draw(canvas)
    val outDirPath = System.getProperty("fixflow.screenshot.dir") ?: "../docs/sales-assets/screenshots"
    val outDir = File(outDirPath).apply { mkdirs() }
    val file = File(outDir, fileName)
    FileOutputStream(file).use { out ->
      bitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)
    }
    bitmap.recycle()
  }

  private fun waitUntilMain(timeoutMs: Long = 10_000L, condition: () -> Boolean) {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (System.currentTimeMillis() < deadline) {
      composeTestRule.waitForIdle()
      if (condition()) return
      Thread.sleep(60)
    }
    throw AssertionError("Condition timed out after ${timeoutMs}ms")
  }

  @Test
  fun captureRealPhoneDashboardAndReportsScreenshots() {
    val viewModel = FixFlowViewModel(application)
    runBlocking {
      viewModel.repository.saveSettings(
        ShopSettingsEntity(
          shopName = "FixFlow Enterprise Lab",
          currencyCode = "USD",
          languageCode = "en",
          defaultTaxRatePercent = 8.1,
          taxEnabledByDefault = true,
          onboardingCompleted = true,
          darkModeEnabled = true,
        ),
      )
      viewModel.repository.loadSampleDemoData()
    }

    var rootView: View? = null
    composeTestRule.setContent {
      rootView = LocalView.current
      FixFlowApp(viewModel = viewModel)
    }
    viewModel.toggleDarkMode(true)
    waitUntilMain {
      !viewModel.uiState.value.isLoading && viewModel.uiState.value.orders.isNotEmpty() && viewModel.uiState.value.settings.darkModeEnabled
    }
    viewModel.dismissGoogleAuthNotice()
    composeTestRule.waitForIdle()
    captureViewToFile(requireNotNull(rootView), "dashboard.jpg")

    composeTestRule.onNodeWithTag("nav_reports").performClick()
    composeTestRule.waitForIdle()
    captureViewToFile(requireNotNull(rootView), "reports.jpg")
  }

  @Test
  @Config(sdk = [36], qualifiers = "w960dp-h680dp-xhdpi")
  fun captureRealTabletKanbanScreenshot() {
    val viewModel = FixFlowViewModel(application)
    runBlocking {
      viewModel.repository.saveSettings(
        ShopSettingsEntity(
          shopName = "FixFlow Enterprise Lab",
          currencyCode = "USD",
          languageCode = "en",
          defaultTaxRatePercent = 8.1,
          taxEnabledByDefault = true,
          onboardingCompleted = true,
          darkModeEnabled = true,
        ),
      )
      viewModel.repository.loadSampleDemoData()
    }

    var rootView: View? = null
    composeTestRule.setContent {
      rootView = LocalView.current
      FixFlowApp(viewModel = viewModel)
    }
    waitUntilMain {
      !viewModel.uiState.value.isLoading && viewModel.uiState.value.orders.isNotEmpty()
    }
    viewModel.dismissGoogleAuthNotice()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("nav_orders").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("orders_view_board_chip").performClick()
    composeTestRule.waitForIdle()
    captureViewToFile(requireNotNull(rootView), "kanban.jpg")
  }
}
