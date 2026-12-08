package com.example

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.domain.model.MeasurementUnit
import com.example.domain.util.WhatsAppLinkBuilder
import com.example.domain.validation.SupplierValidator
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
class SupplierModuleUiRobolectricTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

  @OptIn(ExperimentalTestApi::class)
  @Test
  fun fullSupplierNavigationCrudWhatsAppRawMaterialsDuplicateAndArchiveUiJourney() {
    val app = composeTestRule.activity.application as KekBatikApplication
    val container = app.appContainer

    // 1. Mobile bottom navigation retains exact 5 tabs (Suppliers stays under More Hub)
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("nav_tab_more"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("nav_tab_dashboard").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_orders").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_products").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_inventory").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_more").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_tab_suppliers").assertDoesNotExist()

    // Navigate More -> Suppliers
    composeTestRule.onNodeWithTag("nav_tab_more").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("more_nav_suppliers"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("more_nav_suppliers").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("suppliers_screen_list"), timeoutMillis = 5_000)
    composeTestRule.waitUntil(timeoutMillis = 5_000) {
      runCatching {
        composeTestRule
          .onNodeWithTag("suppliers_screen_list")
          .performScrollToNode(hasTestTag("suppliers_empty_state"))
        true
      }.getOrDefault(false)
    }
    composeTestRule.onNodeWithTag("suppliers_empty_state").assertIsDisplayed()

    // 2. Open New Supplier form, check invalid phone validation (+60ABC123, +600123456789)
    composeTestRule.onNodeWithTag("add_supplier_fab").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("supplier_name_input"), timeoutMillis = 5_000)

    composeTestRule.onNodeWithTag("supplier_name_input").performTextInput("Pembekal Harmoni")
    composeTestRule.onNodeWithTag("supplier_contact_person_input").performTextInput("Encik Hafiz")

    // Invalid +60ABC123 blocks save and shows inline error
    composeTestRule.onNodeWithTag("supplier_primary_phone_input").performTextInput("+60ABC123")
    composeTestRule
      .onNodeWithTag("supplier_form_list")
      .performScrollToNode(hasTestTag("supplier_form_save_button"))
    composeTestRule.onNodeWithTag("supplier_form_save_button").performClick()
    composeTestRule
      .onNodeWithTag("supplier_form_list")
      .performScrollToNode(hasTestTag("supplier_primary_phone_input"))
    composeTestRule.onNodeWithText(SupplierValidator.ERROR_PHONE_INVALID_CHARS).assertIsDisplayed()

    // Invalid +600123456789 blocks save and shows inline error
    composeTestRule.onNodeWithTag("supplier_primary_phone_input").performTextClearance()
    composeTestRule.onNodeWithTag("supplier_primary_phone_input").performTextInput("+600123456789")
    composeTestRule
      .onNodeWithTag("supplier_form_list")
      .performScrollToNode(hasTestTag("supplier_form_save_button"))
    composeTestRule.onNodeWithTag("supplier_form_save_button").performClick()
    composeTestRule
      .onNodeWithTag("supplier_form_list")
      .performScrollToNode(hasTestTag("supplier_primary_phone_input"))
    composeTestRule.onNodeWithText(SupplierValidator.ERROR_PHONE_INVALID_E164).assertIsDisplayed()

    // 3. Enter valid primary phone -> auto-copies to WhatsApp
    composeTestRule
      .onNodeWithTag("supplier_form_list")
      .performScrollToNode(hasTestTag("supplier_primary_phone_input"))
    composeTestRule.onNodeWithTag("supplier_primary_phone_input").performTextClearance()
    composeTestRule.onNodeWithTag("supplier_primary_phone_input").performTextInput("012-345 6789")
    composeTestRule.waitForIdle()

    composeTestRule
      .onNodeWithTag("supplier_form_list")
      .performScrollToNode(hasTestTag("supplier_whatsapp_phone_input"))
    composeTestRule.onNodeWithTag("supplier_whatsapp_phone_input").assertTextContains("012-345 6789")

    // Manually edit WhatsApp -> remains independent when primary phone changes
    composeTestRule.onNodeWithTag("supplier_whatsapp_phone_input").performTextClearance()
    composeTestRule.onNodeWithTag("supplier_whatsapp_phone_input").performTextInput("019-888 7777")
    composeTestRule
      .onNodeWithTag("supplier_form_list")
      .performScrollToNode(hasTestTag("supplier_primary_phone_input"))
    composeTestRule.onNodeWithTag("supplier_primary_phone_input").performTextClearance()
    composeTestRule.onNodeWithTag("supplier_primary_phone_input").performTextInput("012-111 2222")
    composeTestRule
      .onNodeWithTag("supplier_form_list")
      .performScrollToNode(hasTestTag("supplier_whatsapp_phone_input"))
    composeTestRule.onNodeWithTag("supplier_whatsapp_phone_input").assertTextContains("019-888 7777")

    // Enter Email, Address, Notes and save -> navigates to Supplier Detail
    composeTestRule
      .onNodeWithTag("supplier_form_list")
      .performScrollToNode(hasTestTag("supplier_email_input"))
    composeTestRule.onNodeWithTag("supplier_email_input").performTextInput("sales@harmoni.my")
    composeTestRule
      .onNodeWithTag("supplier_form_list")
      .performScrollToNode(hasTestTag("supplier_address_input"))
    composeTestRule.onNodeWithTag("supplier_address_input").performTextInput("Shah Alam")
    composeTestRule
      .onNodeWithTag("supplier_form_list")
      .performScrollToNode(hasTestTag("supplier_notes_input"))
    composeTestRule.onNodeWithTag("supplier_notes_input").performTextInput("Delivers Tuesdays")
    composeTestRule
      .onNodeWithTag("supplier_form_list")
      .performScrollToNode(hasTestTag("supplier_form_save_button"))
    composeTestRule.onNodeWithTag("supplier_form_save_button").performClick()

    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("supplier_detail_name"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("supplier_detail_name").assertTextContains("Pembekal Harmoni")
    composeTestRule.onNodeWithTag("supplier_detail_contact_person").assertTextContains("Encik Hafiz")
    composeTestRule.onNodeWithTag("supplier_detail_primary_phone").assertTextContains("+60 12-111 2222")
    composeTestRule.onNodeWithTag("supplier_detail_whatsapp_phone").assertTextContains("+60 19-888 7777")
    composeTestRule.onNodeWithTag("supplier_detail_email").assertTextContains("sales@harmoni.my")

    // Raw Materials Supplied empty state shown initially
    composeTestRule
      .onNodeWithTag("supplier_detail_list")
      .performScrollToNode(hasTestTag("supplier_raw_materials_empty"))
    composeTestRule.onNodeWithTag("supplier_raw_materials_empty").assertIsDisplayed()

    // 4. Open WhatsApp Message Bottom Sheet -> verify Malay supplier template & unavailable fallback
    composeTestRule
      .onNodeWithTag("supplier_detail_list")
      .performScrollToNode(hasTestTag("supplier_detail_whatsapp_button"))
    composeTestRule.onNodeWithTag("supplier_detail_whatsapp_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("whatsapp_message_input"), timeoutMillis = 5_000)
    val expectedGreeting =
      WhatsAppLinkBuilder.renderMessage(
        WhatsAppLinkBuilder.DEFAULT_SUPPLIER_MESSAGE_TEMPLATE,
        "Pembekal Harmoni",
      )
    composeTestRule.onNodeWithTag("whatsapp_message_input").assertTextContains(expectedGreeting)

    composeTestRule.onNodeWithTag("whatsapp_open_button").performScrollTo().performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("whatsapp_copy_number_button"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("whatsapp_copy_number_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("whatsapp_copy_message_button").performScrollTo().assertIsDisplayed()

    composeTestRule.onNodeWithTag("whatsapp_sheet_close_button").performScrollTo().performClick()
    composeTestRule.waitUntilDoesNotExist(hasTestTag("whatsapp_message_sheet"), timeoutMillis = 5_000)

    // 5. Link a raw material via default_supplier_id and verify read-only Raw Materials Supplied section updates
    val materialId = runBlocking {
      container.inventoryRepository.createRawMaterial(
        name = "Belgian Cocoa",
        displayUnit = MeasurementUnit.KG,
        reorderThresholdBase = 2_000L,
        referenceCostSen = 3_500L,
        referenceQtyBase = 1_000L,
        category = "Baking",
        defaultSupplierId = 1L,
      )
    }
    composeTestRule
      .onNodeWithTag("supplier_detail_list")
      .performScrollToNode(hasTestTag("supplier_detail_raw_materials_card"))
    composeTestRule.waitUntilAtLeastOneExists(
      hasTestTag("supplier_raw_material_item_$materialId"),
      timeoutMillis = 5_000,
    )
    composeTestRule
      .onNodeWithTag("supplier_detail_list")
      .performScrollToNode(hasTestTag("supplier_raw_material_item_$materialId"))
    composeTestRule.onNodeWithText("Belgian Cocoa").assertIsDisplayed()
    composeTestRule.onNodeWithText("Baking").assertIsDisplayed()
    composeTestRule.onNodeWithText("kg").assertIsDisplayed()

    // 6. Archive & Restore supplier from Detail screen
    composeTestRule
      .onNodeWithTag("supplier_detail_list")
      .performScrollToNode(hasTestTag("supplier_detail_archive_button"))
    composeTestRule.onNodeWithTag("supplier_detail_archive_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("archive_supplier_confirm_button"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("archive_supplier_confirm_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("supplier_detail_restore_button"), timeoutMillis = 5_000)

    assertFalse(runBlocking { container.supplierRepository.getById(1L)!!.isActive })

    composeTestRule
      .onNodeWithTag("supplier_detail_list")
      .performScrollToNode(hasTestTag("supplier_detail_bottom_spacer"))
    composeTestRule.onNodeWithTag("supplier_detail_restore_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("supplier_detail_archive_button"), timeoutMillis = 5_000)
    assertTrue(runBlocking { container.supplierRepository.getById(1L)!!.isActive })

    // 7. Back to Suppliers list: search by contact person & test supplier without WhatsApp/email
    composeTestRule.onNodeWithTag("top_bar_back_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("suppliers_screen_list"), timeoutMillis = 5_000)

    composeTestRule
      .onNodeWithTag("suppliers_screen_list")
      .performScrollToNode(hasTestTag("suppliers_search_input"))
    composeTestRule.onNodeWithTag("suppliers_search_input").performTextInput("Hafiz")
    composeTestRule.waitForIdle()
    composeTestRule
      .onNodeWithTag("suppliers_screen_list")
      .performScrollToNode(hasTestTag("supplier_card_1"))
    composeTestRule.onNodeWithTag("supplier_card_1").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("suppliers_screen_list")
      .performScrollToNode(hasTestTag("suppliers_search_clear_button"))
    composeTestRule.onNodeWithTag("suppliers_search_clear_button").performClick()

    // Create a supplier with duplicate phone & NO WhatsApp/email -> verify duplicate warning + unavailable WhatsApp notice
    composeTestRule.onNodeWithTag("add_supplier_fab").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("supplier_name_input"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("supplier_name_input").performTextInput("Harmoni Second")
    composeTestRule.onNodeWithTag("supplier_primary_phone_input").performTextInput("012-111 2222")
    composeTestRule
      .onNodeWithTag("supplier_form_list")
      .performScrollToNode(hasTestTag("supplier_whatsapp_phone_input"))
    composeTestRule.onNodeWithTag("supplier_whatsapp_phone_input").performTextClearance()
    composeTestRule
      .onNodeWithTag("supplier_form_list")
      .performScrollToNode(hasTestTag("supplier_form_save_button"))
    composeTestRule.onNodeWithTag("supplier_form_save_button").performClick()

    composeTestRule.waitUntilAtLeastOneExists(
      hasTestTag("supplier_duplicate_save_anyway_button"),
      timeoutMillis = 5_000,
    )
    composeTestRule.onNodeWithTag("supplier_duplicate_save_anyway_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("supplier_detail_name"), timeoutMillis = 5_000)

    assertEquals(2, runBlocking { container.database.supplierDao().getAllSnapshot().size })
    composeTestRule
      .onNodeWithTag("supplier_detail_list")
      .performScrollToNode(hasTestTag("supplier_detail_email_button"))
    composeTestRule.onNodeWithTag("supplier_detail_email_button").assertIsNotEnabled()
    composeTestRule
      .onNodeWithTag("supplier_detail_list")
      .performScrollToNode(hasTestTag("supplier_whatsapp_unavailable_banner"))
    composeTestRule.onNodeWithTag("supplier_whatsapp_unavailable_banner").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("supplier_detail_list")
      .performScrollToNode(hasTestTag("supplier_detail_whatsapp_button"))
    composeTestRule.onNodeWithTag("supplier_detail_whatsapp_button").performClick()
    composeTestRule.onNodeWithTag("whatsapp_message_sheet").assertDoesNotExist()
  }

  @OptIn(ExperimentalTestApi::class)
  @Config(qualifiers = "w800dp-h900dp")
  @Test
  fun tabletNavigationAccessesSuppliersViaMoreHubWithoutDirectRailDestination() {
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("nav_rail_more"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("nav_rail_more").assertIsDisplayed()
    composeTestRule.onNodeWithTag("nav_rail_suppliers").assertDoesNotExist()

    composeTestRule.onNodeWithTag("nav_rail_more").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("more_nav_suppliers"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("more_nav_suppliers").performClick()

    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("suppliers_screen_list"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("top_bar_back_button").assertIsDisplayed().performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("more_hub_list"), timeoutMillis = 5_000)
  }
}
