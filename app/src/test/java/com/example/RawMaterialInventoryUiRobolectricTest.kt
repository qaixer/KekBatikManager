package com.example

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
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
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RawMaterialInventoryUiRobolectricTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

  @OptIn(ExperimentalTestApi::class)
  @Test
  fun fullRawMaterialInventoryMovementFilterArchiveAndCrossModuleUiJourney() {
    val app = composeTestRule.activity.application as KekBatikApplication
    val container = app.appContainer

    val supplierId = runBlocking {
      container.supplierRepository.createSupplier(name = "Harmoni Dairy", phone = "012-345 6789")
    }

    // 1. Navigate to Inventory tab & verify empty raw materials state + separate read-only previews
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("nav_tab_inventory"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("nav_tab_inventory").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("inventory_screen_list"), timeoutMillis = 5_000)
    composeTestRule.waitUntilDoesNotExist(hasTestTag("inventory_loading_indicator"), timeoutMillis = 5_000)

    composeTestRule
      .onNodeWithTag("inventory_screen_list")
      .performScrollToNode(hasTestTag("inventory_empty_state"))
    composeTestRule.onNodeWithTag("inventory_empty_state").assertIsDisplayed()

    composeTestRule
      .onNodeWithTag("inventory_screen_list")
      .performScrollToNode(hasTestTag("inventory_finished_goods_preview_card"))
    composeTestRule.onNodeWithTag("inventory_finished_goods_preview_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("inventory_fg_preview_empty_text").assertIsDisplayed()

    composeTestRule
      .onNodeWithTag("inventory_screen_list")
      .performScrollToNode(hasTestTag("inventory_wastage_preview_card"))
    composeTestRule.onNodeWithTag("inventory_wastage_preview_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("inventory_wastage_preview_empty_text").assertIsDisplayed()

    // 2. Create a new raw material linked to Harmoni Dairy -> lands on RawMaterialDetailScreen
    composeTestRule.onNodeWithTag("add_raw_material_fab").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("raw_material_name_input"), timeoutMillis = 5_000)

    composeTestRule.onNodeWithTag("raw_material_name_input").performTextInput("Pure Butter")
    composeTestRule.onNodeWithTag("raw_material_category_input").performTextInput("Dairy")

    composeTestRule
      .onNodeWithTag("raw_material_form_list")
      .performScrollToNode(hasTestTag("raw_material_threshold_input"))
    composeTestRule.onNodeWithTag("raw_material_threshold_input").performTextClearance()
    composeTestRule.onNodeWithTag("raw_material_threshold_input").performTextInput("2")

    composeTestRule
      .onNodeWithTag("raw_material_form_list")
      .performScrollToNode(hasTestTag("raw_material_cost_input"))
    composeTestRule.onNodeWithTag("raw_material_cost_input").performTextInput("35.00")

    composeTestRule
      .onNodeWithTag("raw_material_form_list")
      .performScrollToNode(hasTestTag("raw_material_supplier_selector"))
    composeTestRule.onNodeWithTag("raw_material_supplier_selector").performClick()
    composeTestRule.waitUntilAtLeastOneExists(
      hasTestTag("supplier_picker_option_$supplierId"),
      timeoutMillis = 5_000,
    )
    composeTestRule.onNodeWithTag("supplier_picker_option_$supplierId").performClick()

    composeTestRule
      .onNodeWithTag("raw_material_form_list")
      .performScrollToNode(hasTestTag("raw_material_form_save_button"))
    composeTestRule.onNodeWithTag("raw_material_form_save_button").performClick()

    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("raw_material_detail_name"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("raw_material_detail_name").assertTextContains("Pure Butter")
    composeTestRule.onNodeWithTag("raw_material_detail_on_hand").assertTextContains("0 kg")
    composeTestRule.onNodeWithTag("raw_material_detail_status_badge").assertTextContains("Out of Stock")

    // 3. Record Stock In (5 kg, RM 175.00) -> balance becomes 5 kg & badge In Stock
    composeTestRule
      .onNodeWithTag("raw_material_detail_list")
      .performScrollToNode(hasTestTag("raw_material_action_stock_in"))
    composeTestRule.onNodeWithTag("raw_material_action_stock_in").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("movement_quantity_input"), timeoutMillis = 5_000)

    composeTestRule.onNodeWithTag("movement_quantity_input").performScrollTo().performTextInput("5")
    composeTestRule.onNodeWithTag("movement_cost_input").performScrollTo().performTextInput("175.00")
    composeTestRule.onNodeWithTag("movement_notes_input").performScrollTo().performTextInput("Morning delivery")
    composeTestRule.onNodeWithTag("movement_submit_button").performScrollTo().performClick()

    composeTestRule.waitUntilDoesNotExist(hasTestTag("stock_movement_bottom_sheet"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("raw_material_detail_on_hand").assertTextContains("5 kg")
    composeTestRule.onNodeWithTag("raw_material_detail_status_badge").assertTextContains("In Stock")

    // 4. Attempt Supplier Return exceeding available stock (7 kg > 5 kg) -> rejected inline!
    composeTestRule
      .onNodeWithTag("raw_material_detail_list")
      .performScrollToNode(hasTestTag("raw_material_action_supplier_return"))
    composeTestRule.onNodeWithTag("raw_material_action_supplier_return").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("movement_quantity_input"), timeoutMillis = 5_000)

    composeTestRule.onNodeWithTag("movement_quantity_input").performScrollTo().performTextInput("7")
    composeTestRule.onNodeWithTag("movement_submit_button").performScrollTo().performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("movement_error_banner"), timeoutMillis = 5_000)
    composeTestRule
      .onNodeWithTag("movement_error_banner")
      .performScrollTo()
      .assertTextContains("only 5 kg is available", substring = true)

    // Record valid 2 kg Supplier Return -> balance 3 kg & history displays "Supplier Return" (never "Purchase")
    composeTestRule.onNodeWithTag("movement_quantity_input").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("movement_quantity_input").performTextInput("2")
    composeTestRule.onNodeWithTag("movement_notes_input").performScrollTo().performTextInput("Damaged foil")
    composeTestRule.onNodeWithTag("movement_submit_button").performScrollTo().performClick()

    composeTestRule.waitUntilDoesNotExist(hasTestTag("stock_movement_bottom_sheet"), timeoutMillis = 5_000)
    composeTestRule
      .onNodeWithTag("raw_material_detail_list")
      .performScrollToNode(hasTestTag("raw_material_detail_on_hand"))
    composeTestRule.onNodeWithTag("raw_material_detail_on_hand").assertTextContains("3 kg")

    // 5. Record Manual Adjustments (+500 g and -250 g) using unit chips -> balance 3.25 kg
    composeTestRule
      .onNodeWithTag("raw_material_detail_list")
      .performScrollToNode(hasTestTag("raw_material_action_adjust"))
    composeTestRule.onNodeWithTag("raw_material_action_adjust").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("movement_quantity_input"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("movement_unit_chip_G").performClick()
    composeTestRule.onNodeWithTag("movement_quantity_input").performTextInput("500")
    composeTestRule.onNodeWithTag("movement_notes_input").performTextInput("Found pack")
    composeTestRule.onNodeWithTag("movement_submit_button").performScrollTo().performClick()
    composeTestRule.waitUntilDoesNotExist(hasTestTag("stock_movement_bottom_sheet"), timeoutMillis = 5_000)
    composeTestRule
      .onNodeWithTag("raw_material_detail_list")
      .performScrollToNode(hasTestTag("raw_material_detail_on_hand"))
    composeTestRule.onNodeWithTag("raw_material_detail_on_hand").assertTextContains("3.5 kg")

    composeTestRule
      .onNodeWithTag("raw_material_detail_list")
      .performScrollToNode(hasTestTag("raw_material_action_adjust"))
    composeTestRule.onNodeWithTag("raw_material_action_adjust").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("movement_adjustment_decrease_chip"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("movement_adjustment_decrease_chip").performClick()
    composeTestRule.onNodeWithTag("movement_unit_chip_G").performClick()
    composeTestRule.onNodeWithTag("movement_quantity_input").performTextInput("250")
    composeTestRule.onNodeWithTag("movement_notes_input").performTextInput("Count correction")
    composeTestRule.onNodeWithTag("movement_submit_button").performScrollTo().performClick()
    composeTestRule.waitUntilDoesNotExist(hasTestTag("stock_movement_bottom_sheet"), timeoutMillis = 5_000)
    composeTestRule
      .onNodeWithTag("raw_material_detail_list")
      .performScrollToNode(hasTestTag("raw_material_detail_on_hand"))
    composeTestRule.onNodeWithTag("raw_material_detail_on_hand").assertTextContains("3.25 kg")

    // Verify movement history badges show Supplier Return and Adjustments
    composeTestRule
      .onNodeWithTag("raw_material_detail_list")
      .performScrollToNode(hasText("Supplier Return"))
    composeTestRule.onNodeWithText("Supplier Return").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("raw_material_detail_list")
      .performScrollToNode(hasText("Returned to Harmoni Dairy"))
    composeTestRule.onNodeWithText("Returned to Harmoni Dairy").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("raw_material_detail_list")
      .performScrollToNode(hasText("Adjustment (+)"))
    composeTestRule.onNodeWithText("Adjustment (+)").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("raw_material_detail_list")
      .performScrollToNode(hasText("Adjustment (-)"))
    composeTestRule.onNodeWithText("Adjustment (-)").assertIsDisplayed()

    // 6. Edit material -> verify dimension is locked, raise threshold to 4 kg so it flags Low Stock
    composeTestRule
      .onNodeWithTag("raw_material_detail_list")
      .performScrollToNode(hasTestTag("raw_material_detail_edit_button"))
    composeTestRule.onNodeWithTag("raw_material_detail_edit_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(
      hasTestTag("raw_material_dimension_locked_banner"),
      timeoutMillis = 5_000,
    )
    composeTestRule.onNodeWithTag("raw_material_dimension_locked_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("raw_material_unit_chip_L").assertIsNotEnabled()

    composeTestRule
      .onNodeWithTag("raw_material_form_list")
      .performScrollToNode(hasTestTag("raw_material_threshold_input"))
    composeTestRule.onNodeWithTag("raw_material_threshold_input").performTextClearance()
    composeTestRule.onNodeWithTag("raw_material_threshold_input").performTextInput("4")
    composeTestRule
      .onNodeWithTag("raw_material_form_list")
      .performScrollToNode(hasTestTag("raw_material_form_save_button"))
    composeTestRule.onNodeWithTag("raw_material_form_save_button").performClick()

    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("raw_material_detail_status_badge"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("raw_material_detail_status_badge").assertTextContains("Low Stock")

    // 7. Archive & Restore directly from Detail screen
    composeTestRule
      .onNodeWithTag("raw_material_detail_list")
      .performScrollToNode(hasTestTag("raw_material_detail_archive_button"))
    composeTestRule.onNodeWithTag("raw_material_detail_archive_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(
      hasTestTag("archive_raw_material_confirm_button"),
      timeoutMillis = 5_000,
    )
    composeTestRule.onNodeWithTag("archive_raw_material_confirm_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(
      hasTestTag("raw_material_detail_restore_button"),
      timeoutMillis = 5_000,
    )
    assertFalse(runBlocking { container.inventoryRepository.getRawMaterialById(1L)!!.isActive })

    composeTestRule
      .onNodeWithTag("raw_material_detail_list")
      .performScrollToNode(hasTestTag("raw_material_detail_bottom_spacer"))
    composeTestRule.onNodeWithTag("raw_material_detail_restore_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(
      hasTestTag("raw_material_detail_archive_button"),
      timeoutMillis = 5_000,
    )
    assertTrue(runBlocking { container.inventoryRepository.getRawMaterialById(1L)!!.isActive })

    // 8. Back to Inventory directory -> search & low-stock filter
    composeTestRule.onNodeWithTag("top_bar_back_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("inventory_screen_list"), timeoutMillis = 5_000)
    composeTestRule
      .onNodeWithTag("inventory_screen_list")
      .performScrollToNode(hasTestTag("inventory_summary_card"))
    composeTestRule.onNodeWithTag("inventory_active_count").assertTextContains("1")
    composeTestRule.onNodeWithTag("inventory_low_stock_count").assertTextContains("1")
    composeTestRule
      .onNodeWithTag("inventory_screen_list")
      .performScrollToNode(hasTestTag("inventory_filter_low_stock"))
    composeTestRule.onNodeWithTag("inventory_filter_low_stock").performClick()
    composeTestRule
      .onNodeWithTag("inventory_screen_list")
      .performScrollToNode(hasTestTag("raw_material_card_1"))
    composeTestRule.onNodeWithTag("raw_material_card_1").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("inventory_screen_list")
      .performScrollToNode(hasTestTag("inventory_search_input"))
    composeTestRule.onNodeWithTag("inventory_search_input").performTextInput("Harmoni")
    composeTestRule
      .onNodeWithTag("inventory_screen_list")
      .performScrollToNode(hasTestTag("raw_material_card_1"))
    composeTestRule.onNodeWithTag("raw_material_card_1").assertIsDisplayed()
  }

  @OptIn(ExperimentalTestApi::class)
  @Config(qualifiers = "w800dp-h900dp")
  @Test
  fun tabletNavigationRailOpensInventoryAndSubScreensCleanly() {
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("nav_tab_inventory"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("nav_tab_inventory").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("inventory_screen_list"), timeoutMillis = 5_000)

    composeTestRule.onNodeWithTag("add_raw_material_fab").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("raw_material_name_input"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("top_bar_back_button").assertIsDisplayed().performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("inventory_screen_list"), timeoutMillis = 5_000)
  }
}
