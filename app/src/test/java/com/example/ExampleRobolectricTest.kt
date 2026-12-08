package com.example

import android.content.Context
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun readAppNameFromContext() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Kek Batik Manager", appName)
  }

  @OptIn(ExperimentalTestApi::class)
  @Test
  fun dashboardStartsWithZeroLiveMetricsAndNavigatesAcrossTabs() {
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("kpi_total_orders"), timeoutMillis = 5_000)
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("dashboard_hero_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("kpi_total_orders").assertIsDisplayed().assertTextContains("0")
    composeTestRule
      .onNodeWithTag("dashboard_scroll_list")
      .performScrollToNode(hasTestTag("kpi_outstanding_payments"))
    composeTestRule
      .onNodeWithTag("kpi_outstanding_payments")
      .assertIsDisplayed()
      .assertTextContains("RM 0.00")

    composeTestRule.onNodeWithTag("nav_tab_more").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("more_hub_list"), timeoutMillis = 5_000)
    composeTestRule
      .onNodeWithTag("more_hub_list")
      .performScrollToNode(hasTestTag("more_nav_settings"))

    composeTestRule.onNodeWithTag("more_nav_settings").assertIsDisplayed().performClick()
    composeTestRule.waitUntilAtLeastOneExists(
      hasTestTag("settings_screen_list"),
      timeoutMillis = 5_000,
    )
    composeTestRule
      .onNodeWithTag("settings_screen_list")
      .performScrollToNode(hasTestTag("verify_integrity_button"))

    composeTestRule.onNodeWithTag("verify_integrity_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
  }
}
