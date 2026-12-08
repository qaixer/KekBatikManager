package com.example

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.domain.util.WhatsAppLinkBuilder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CustomerModuleUiRobolectricTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

  @OptIn(ExperimentalTestApi::class)
  @Test
  fun fullCustomerManagementNavigationCrudWhatsAppAndDuplicateUiJourney() {
    val app = composeTestRule.activity.application as KekBatikApplication
    val container = app.appContainer

    // 1. Verify bottom navigation remains at 5 tabs (no 6th bottom tab for Customers)
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("nav_tab_more"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("nav_tab_dashboard").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_orders").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_products").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_inventory").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_more").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_customers").assertDoesNotExist()

    // Navigate More -> Customers
    composeTestRule.onNodeWithTag("nav_tab_more").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("more_nav_customers"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("more_nav_customers").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("customers_screen_list"), timeoutMillis = 5_000)
    composeTestRule
      .onNodeWithTag("customers_screen_list")
      .performScrollToNode(hasTestTag("customers_empty_state"))
    composeTestRule.onNodeWithTag("customers_empty_state").assertIsDisplayed()

    // 2. Open New Customer form and verify format-only disclaimer & primary-to-WhatsApp auto-copy
    composeTestRule.onNodeWithTag("add_customer_fab").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("customer_name_input"), timeoutMillis = 5_000)
    composeTestRule
      .onNodeWithTag("customer_form_list")
      .performScrollToNode(hasTestTag("phone_format_disclaimer"))
    composeTestRule.onNodeWithTag("phone_format_disclaimer").assertIsDisplayed()

    composeTestRule
      .onNodeWithTag("customer_form_list")
      .performScrollToNode(hasTestTag("customer_name_input"))
    composeTestRule.onNodeWithTag("customer_name_input").performTextInput("Aisyah Rahman")
    composeTestRule.onNodeWithTag("customer_primary_phone_input").performTextInput("012-345 6789")
    composeTestRule.waitForIdle()

    // WhatsApp auto-copied from primary
    composeTestRule
      .onNodeWithTag("customer_form_list")
      .performScrollToNode(hasTestTag("customer_whatsapp_phone_input"))
    composeTestRule.onNodeWithTag("customer_whatsapp_phone_input").assertTextContains("012-345 6789")

    // Manually edit WhatsApp number -> stays independent when primary phone changes
    composeTestRule
      .onNodeWithTag("customer_form_list")
      .performScrollToNode(hasTestTag("customer_whatsapp_phone_input"))
    composeTestRule.onNodeWithTag("customer_whatsapp_phone_input").performTextClearance()
    composeTestRule.onNodeWithTag("customer_whatsapp_phone_input").performTextInput("019-888 7777")
    composeTestRule.waitForIdle()

    composeTestRule
      .onNodeWithTag("customer_form_list")
      .performScrollToNode(hasTestTag("customer_primary_phone_input"))
    composeTestRule.onNodeWithTag("customer_primary_phone_input").performTextClearance()
    composeTestRule.onNodeWithTag("customer_primary_phone_input").performTextInput("012-111 2222")
    composeTestRule.waitForIdle()

    // Confirm manually edited WhatsApp number was NOT overwritten
    composeTestRule
      .onNodeWithTag("customer_form_list")
      .performScrollToNode(hasTestTag("customer_whatsapp_phone_input"))
    composeTestRule.onNodeWithTag("customer_whatsapp_phone_input").assertTextContains("019-888 7777")

    // Save customer -> navigates to Customer Detail
    composeTestRule
      .onNodeWithTag("customer_form_list")
      .performScrollToNode(hasTestTag("customer_form_save_button"))
    composeTestRule.onNodeWithTag("customer_form_save_button").performClick()

    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("customer_detail_name"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("customer_detail_name").assertTextContains("Aisyah Rahman")
    composeTestRule.onNodeWithTag("customer_detail_primary_phone").assertTextContains("+60 12-111 2222")
    composeTestRule.onNodeWithTag("customer_detail_whatsapp_phone").assertTextContains("+60 19-888 7777")

    // 3. Open WhatsApp Message Bottom Sheet -> verify Malay default template & unavailable fallback
    composeTestRule.onNodeWithTag("customer_detail_whatsapp_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("whatsapp_message_input"), timeoutMillis = 5_000)
    val expectedGreeting =
      WhatsAppLinkBuilder.renderMessage(WhatsAppLinkBuilder.DEFAULT_MESSAGE_TEMPLATE, "Aisyah Rahman")
    composeTestRule.onNodeWithTag("whatsapp_message_input").assertTextContains(expectedGreeting)

    // Tap Open in WhatsApp (uninstalled in Robolectric) -> graceful unavailable fallback with Copy buttons
    composeTestRule.onNodeWithTag("whatsapp_open_button").performScrollTo().performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("whatsapp_copy_number_button"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("whatsapp_copy_number_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("whatsapp_copy_message_button").performScrollTo().assertIsDisplayed()

    // Edit & save custom default template, then reset to approved Malay default
    composeTestRule.onNodeWithTag("whatsapp_toggle_template_editor").performScrollTo().performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("whatsapp_template_input"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("whatsapp_template_input").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("whatsapp_template_input").performTextInput("Salam {name}, kek batik anda siap!")
    composeTestRule.onNodeWithTag("whatsapp_save_template_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(
      "Salam {name}, kek batik anda siap!",
      container.whatsAppTemplatePreferences.getDefaultTemplate(),
    )

    // Reset default template back
    composeTestRule.onNodeWithTag("whatsapp_reset_template_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    assertEquals(
      WhatsAppLinkBuilder.DEFAULT_MESSAGE_TEMPLATE,
      container.whatsAppTemplatePreferences.getDefaultTemplate(),
    )

    // Close modal bottom sheet cleanly
    composeTestRule.onNodeWithTag("whatsapp_sheet_close_button").performScrollTo().performClick()
    composeTestRule.waitUntilDoesNotExist(hasTestTag("whatsapp_message_sheet"), timeoutMillis = 5_000)

    // 4. Archive and Restore customer from Detail screen
    composeTestRule
      .onNodeWithTag("customer_detail_list")
      .performScrollToNode(hasTestTag("customer_detail_archive_button"))
    composeTestRule.onNodeWithTag("customer_detail_archive_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("archive_customer_confirm_button"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("archive_customer_confirm_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("customer_detail_restore_button"), timeoutMillis = 5_000)

    val archivedRecord = runBlocking { container.customerRepository.getById(1L)!! }
    assertFalse(archivedRecord.isActive)

    composeTestRule
      .onNodeWithTag("customer_detail_list")
      .performScrollToNode(hasTestTag("customer_detail_bottom_spacer"))
    composeTestRule.onNodeWithTag("customer_detail_restore_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("customer_detail_archive_button"), timeoutMillis = 5_000)

    val restoredRecord = runBlocking { container.customerRepository.getById(1L)!! }
    assertTrue(restoredRecord.isActive)

    // 5. Navigate back to Customers list and trigger Duplicate Warning Dialog
    composeTestRule.onNodeWithTag("top_bar_back_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("customers_screen_list"), timeoutMillis = 5_000)
    composeTestRule
      .onNodeWithTag("customers_screen_list")
      .performScrollToNode(hasTestTag("customer_card_1"))
    composeTestRule.onNodeWithTag("customer_card_1").assertIsDisplayed()

    // Verify search by local phone digits finds Aisyah
    composeTestRule
      .onNodeWithTag("customers_screen_list")
      .performScrollToNode(hasTestTag("customers_search_input"))
    composeTestRule.onNodeWithTag("customers_search_input").performTextInput("012111")
    composeTestRule.waitForIdle()
    composeTestRule
      .onNodeWithTag("customers_screen_list")
      .performScrollToNode(hasTestTag("customer_card_1"))
    composeTestRule.onNodeWithTag("customer_card_1").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("customers_screen_list")
      .performScrollToNode(hasTestTag("customers_search_clear_button"))
    composeTestRule.onNodeWithTag("customers_search_clear_button").performClick()
    composeTestRule.waitForIdle()

    // Create customer with duplicate phone -> Duplicate Warning Dialog appears
    composeTestRule.onNodeWithTag("add_customer_fab").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("customer_name_input"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("customer_name_input").performTextInput("Aisyah Second")
    composeTestRule.onNodeWithTag("customer_primary_phone_input").performTextInput("012-111 2222")
    composeTestRule
      .onNodeWithTag("customer_form_list")
      .performScrollToNode(hasTestTag("customer_form_save_button"))
    composeTestRule.onNodeWithTag("customer_form_save_button").performClick()

    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("duplicate_save_anyway_button"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("duplicate_keep_editing_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("duplicate_view_existing_1").assertIsDisplayed()

    // Save Anyway creates second separate customer record (no silent merge)
    composeTestRule.onNodeWithTag("duplicate_save_anyway_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("customer_detail_name"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithText("Aisyah Second").assertIsDisplayed()

    val totalCustomers = runBlocking { container.database.customerDao().getAllSnapshot().size }
    assertEquals(2, totalCustomers)
  }
}
