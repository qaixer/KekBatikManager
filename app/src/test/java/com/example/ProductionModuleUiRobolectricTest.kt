package com.example

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.data.repository.OrderLineDraft
import com.example.domain.model.MeasurementUnit
import com.example.domain.model.ProductionBatchStatus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProductionModuleUiRobolectricTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

  @OptIn(ExperimentalTestApi::class)
  @Test
  fun fullProductionRecipesTwoStageCompletionTotalLossAndManualMtoUiJourney() {
    val app = composeTestRule.activity.application as KekBatikApplication
    val container = app.appContainer

    // Seed Product + Variant + Active Raw Materials (Butter stocked 1kg, Biscuits at 0 packs -> shortage!)
    val (productId, variantId, butterId, biscuitId) =
      runBlocking {
        val pId = container.productRepository.createProduct("Kek Batik Artisan")
        val vId = container.productRepository.createVariant(pId, "Medium 500g", sellingPriceSen = 3_200L)
        val bId =
          container.inventoryRepository.createRawMaterial(
            name = "Pure Butter",
            displayUnit = MeasurementUnit.G,
            reorderThresholdBase = 200_000L,
            referenceCostSen = 2_000L,
            referenceQtyBase = 1_000_000L,
          )
        val mId =
          container.inventoryRepository.createRawMaterial(
            name = "Marie Biscuits",
            displayUnit = MeasurementUnit.PACK,
            reorderThresholdBase = 2L,
            referenceCostSen = 400L,
            referenceQtyBase = 1L,
          )
        container.inventoryRepository.recordStockIn(bId, "1000", MeasurementUnit.G, totalCostSen = 2_000L)
        listOf(pId, vId, bId, mId)
      }

    // 1. Navigate to Production Hub via More -> Production
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("nav_tab_more"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("nav_tab_more").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("more_hub_list"), timeoutMillis = 5_000)
    composeTestRule
      .onNodeWithTag("more_hub_list")
      .performScrollToNode(hasTestTag("more_nav_production"))
    composeTestRule.onNodeWithTag("more_nav_production").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("production_screen_list"), timeoutMillis = 5_000)

    // 2. Switch to Recipes tab & create a new variant recipe (v1)
    composeTestRule.onNodeWithTag("production_tab_recipes").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("production_fab_new_recipe"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("production_fab_new_recipe").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("recipe_form_list"), timeoutMillis = 5_000)

    composeTestRule.onNodeWithTag("recipe_variant_picker_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("variant_picker_item_$variantId"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("variant_picker_item_$variantId").performClick()

    composeTestRule.onNodeWithTag("recipe_name_input").performTextInput("Artisan Classic")
    composeTestRule.onNodeWithTag("recipe_yield_units_input").performTextClearance()
    composeTestRule.onNodeWithTag("recipe_yield_units_input").performTextInput("2")

    // Add Pure Butter (250g) & Marie Biscuits (2 pack)
    composeTestRule
      .onNodeWithTag("recipe_form_list")
      .performScrollToNode(hasTestTag("recipe_add_ingredient_button"))
    composeTestRule.onNodeWithTag("recipe_add_ingredient_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("raw_material_picker_item_$butterId"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("raw_material_picker_item_$butterId").performClick()

    composeTestRule
      .onNodeWithTag("recipe_form_list")
      .performScrollToNode(hasTestTag("recipe_ingredient_qty_$butterId"))
    composeTestRule.onNodeWithTag("recipe_ingredient_qty_$butterId").performTextInput("250")

    composeTestRule
      .onNodeWithTag("recipe_form_list")
      .performScrollToNode(hasTestTag("recipe_add_ingredient_button"))
    composeTestRule.onNodeWithTag("recipe_add_ingredient_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("raw_material_picker_item_$biscuitId"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("raw_material_picker_item_$biscuitId").performClick()

    composeTestRule
      .onNodeWithTag("recipe_form_list")
      .performScrollToNode(hasTestTag("recipe_ingredient_qty_$biscuitId"))
    composeTestRule.onNodeWithTag("recipe_ingredient_qty_$biscuitId").performTextInput("2")

    composeTestRule
      .onNodeWithTag("recipe_form_list")
      .performScrollToNode(hasTestTag("recipe_save_button"))
    composeTestRule.onNodeWithTag("recipe_save_button").performClick()

    // Lands on RecipeDetailScreen -> verify v1 and click Plan Batch!
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("recipe_header_card"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("recipe_detail_plan_batch_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("batch_form_list"), timeoutMillis = 5_000)

    // 3. Verify MADE_TO_ORDER is disabled with explanation when no open orders exist
    composeTestRule.onNodeWithTag("batch_method_made_to_order").assertIsNotEnabled()
    composeTestRule.onNodeWithTag("batch_mto_disabled_notice").assertIsDisplayed()

    // Enter planned quantity 2 -> Stage A shortage banner visible for Marie Biscuits, draft save allowed!
    composeTestRule
      .onNodeWithTag("batch_form_list")
      .performScrollToNode(hasTestTag("batch_planned_units_input"))
    composeTestRule.onNodeWithTag("batch_planned_units_input").performTextClearance()
    composeTestRule.onNodeWithTag("batch_planned_units_input").performTextInput("2")

    composeTestRule
      .onNodeWithTag("batch_form_list")
      .performScrollToNode(hasTestTag("batch_shortage_warning_banner"))
    composeTestRule.onNodeWithTag("batch_shortage_warning_banner").assertIsDisplayed()

    composeTestRule
      .onNodeWithTag("batch_form_list")
      .performScrollToNode(hasTestTag("batch_save_draft_button"))
    composeTestRule.onNodeWithTag("batch_save_draft_button").performClick()

    // Lands on BatchDetailScreen (PLANNED)
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("batch_detail_list"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("batch_detail_status_badge").assertTextContains("Planned")

    // 4. Start Production -> IN_PROGRESS, verify Stage B blocks completion while biscuits are short
    composeTestRule
      .onNodeWithTag("batch_detail_list")
      .performScrollToNode(hasTestTag("batch_start_button"))
    composeTestRule.onNodeWithTag("batch_start_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("batch_record_wastage_button"), timeoutMillis = 5_000)
    composeTestRule
      .onNodeWithTag("batch_detail_list")
      .performScrollToNode(hasTestTag("batch_header_card"))
    composeTestRule.onNodeWithTag("batch_detail_status_badge").assertTextContains("In Progress")

    // Verify Finished Goods wastage tab is disabled during IN_PROGRESS
    composeTestRule
      .onNodeWithTag("batch_detail_list")
      .performScrollToNode(hasTestTag("batch_record_wastage_button"))
    composeTestRule.onNodeWithTag("batch_record_wastage_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("wastage_tab_finished"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("wastage_tab_finished").assertIsNotEnabled()
    composeTestRule.onNodeWithTag("wastage_finished_disabled_hint").assertIsDisplayed()
    // Dismiss wastage dialog by clicking Cancel
    composeTestRule.onNodeWithTag("wastage_dismiss_button").performClick()
    composeTestRule.waitUntilDoesNotExist(hasTestTag("wastage_tab_finished"), timeoutMillis = 5_000)

    // Attempt Complete Batch while biscuits short -> error banner shown in Stage B dialog
    composeTestRule
      .onNodeWithTag("batch_detail_list")
      .performScrollToNode(hasTestTag("batch_complete_button"))
    composeTestRule.onNodeWithTag("batch_complete_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("complete_confirm_button"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("complete_confirm_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("complete_error_banner"), timeoutMillis = 5_000)

    // Enter 0 sellable units -> zero-output guidance & switch-to-total-loss button appears!
    composeTestRule.onNodeWithTag("complete_actual_units_input").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("complete_actual_units_input").performTextInput("0")
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("complete_switch_to_total_loss_button"), timeoutMillis = 5_000)

    // Restock biscuits, set actual units = 3 and actual butter = 300g, then complete!
    runBlocking {
      container.inventoryRepository.recordStockIn(biscuitId, "5", MeasurementUnit.PACK, totalCostSen = 2_000L)
    }
    composeTestRule.onNodeWithTag("complete_actual_units_input").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("complete_actual_units_input").performTextInput("3")
    composeTestRule.onNodeWithTag("complete_material_qty_$butterId").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("complete_material_qty_$butterId").performTextInput("300")
    composeTestRule.onNodeWithTag("complete_confirm_button").performClick()

    composeTestRule.waitUntilDoesNotExist(hasTestTag("complete_confirm_button"), timeoutMillis = 5_000)
    composeTestRule
      .onNodeWithTag("batch_detail_list")
      .performScrollToNode(hasTestTag("batch_header_card"))
    composeTestRule.onNodeWithTag("batch_detail_status_badge").assertTextContains("Completed")

    // 5. After COMPLETED, Finished Goods Wastage tab is enabled & enforces unreserved stock
    composeTestRule
      .onNodeWithTag("batch_detail_list")
      .performScrollToNode(hasTestTag("batch_record_wastage_button"))
    composeTestRule.onNodeWithTag("batch_record_wastage_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("wastage_tab_finished"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("wastage_tab_finished").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("wastage_finished_stock_info"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("wastage_qty_input").performScrollTo().performTextInput("1")
    composeTestRule.onNodeWithTag("wastage_confirm_button").performClick()
    composeTestRule.waitUntilDoesNotExist(hasTestTag("wastage_confirm_button"), timeoutMillis = 5_000)

    val remainingFg = runBlocking { container.database.inventoryDao().getFinishedGoodsPhysicalUnits(variantId) }
    assertEquals(2, remainingFg)

    // 6. Verify Recipe Immutability Banner when editing the batch-referenced recipe -> publishes v2!
    composeTestRule.onNodeWithTag("top_bar_back_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("recipe_detail_list"), timeoutMillis = 5_000)
    composeTestRule
      .onNodeWithTag("recipe_detail_list")
      .performScrollToNode(hasTestTag("recipe_detail_edit_button"))
    composeTestRule.onNodeWithTag("recipe_detail_edit_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("recipe_immutability_banner"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("recipe_immutability_banner").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("recipe_form_list")
      .performScrollToNode(hasTestTag("recipe_save_button"))
    composeTestRule.onNodeWithTag("recipe_save_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("recipe_detail_list"), timeoutMillis = 5_000)
    composeTestRule
      .onNodeWithTag("recipe_detail_list")
      .performScrollToNode(hasTestTag("recipe_version_card_2"))
    composeTestRule.onNodeWithTag("recipe_version_card_2").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("recipe_detail_list")
      .performScrollToNode(hasTestTag("recipe_version_card_1"))
    composeTestRule.onNodeWithTag("recipe_version_card_1").assertIsDisplayed()

    // 7. Create an open order, archive the product, and run Recipe-less MADE_TO_ORDER with Manual Material Inputs -> Total-Loss Cancel!
    val orderId =
      runBlocking {
        val oId =
          container.orderRepository.createOrder(
            orderNumber = "ORD-UI-900",
            customerId = null,
            customerName = "Zara",
            customerPhone = "+60123334444",
            deliveryDate = null,
            lines = listOf(OrderLineDraft(productVariantId = variantId, quantity = 2)),
          )
        container.productRepository.archiveProduct(productId)
        oId
      }

    // Back to Production Hub -> New Batch
    composeTestRule.onNodeWithTag("top_bar_back_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("production_tab_batches"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("production_tab_batches").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("production_fab_new_batch"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("production_fab_new_batch").performClick()
    composeTestRule.waitUntilAtLeastOneExists(
      hasTestTag("batch_method_made_to_order") and androidx.compose.ui.test.isEnabled(),
      timeoutMillis = 5_000,
    )

    // Switch to MADE_TO_ORDER (now enabled because ORD-UI-900 exists!)
    composeTestRule.onNodeWithTag("batch_method_made_to_order").performClick()
    composeTestRule
      .onNodeWithTag("batch_form_list")
      .performScrollToNode(hasTestTag("batch_order_picker_button"))
    composeTestRule.onNodeWithTag("batch_order_picker_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("order_picker_item_$orderId"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("order_picker_item_$orderId").performClick()

    composeTestRule
      .onNodeWithTag("batch_form_list")
      .performScrollToNode(hasTestTag("batch_recipe_picker_button"))

    // Choose "No Recipe (Manual Material Inputs)"
    composeTestRule.onNodeWithTag("batch_recipe_picker_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("recipe_picker_no_recipe_option"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("recipe_picker_no_recipe_option").performClick()

    composeTestRule
      .onNodeWithTag("batch_form_list")
      .performScrollToNode(hasTestTag("batch_add_manual_material_button"))
    composeTestRule.onNodeWithTag("batch_add_manual_material_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("raw_material_picker_item_$butterId"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("raw_material_picker_item_$butterId").performClick()

    composeTestRule
      .onNodeWithTag("batch_form_list")
      .performScrollToNode(hasTestTag("batch_manual_qty_$butterId"))
    composeTestRule.onNodeWithTag("batch_manual_qty_$butterId").performTextInput("100")

    composeTestRule
      .onNodeWithTag("batch_form_list")
      .performScrollToNode(hasTestTag("batch_save_draft_button"))
    composeTestRule.onNodeWithTag("batch_save_draft_button").performClick()

    // On Manual MTO Batch Detail -> Record Total Loss & Cancel!
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("batch_detail_list"), timeoutMillis = 5_000)
    composeTestRule
      .onNodeWithTag("batch_detail_list")
      .performScrollToNode(hasTestTag("batch_total_loss_button"))
    composeTestRule.onNodeWithTag("batch_total_loss_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("total_loss_confirm_button"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("total_loss_confirm_button").performClick()
    composeTestRule.waitUntilDoesNotExist(hasTestTag("total_loss_confirm_button"), timeoutMillis = 5_000)

    composeTestRule
      .onNodeWithTag("batch_detail_list")
      .performScrollToNode(hasTestTag("batch_header_card"))
    composeTestRule.onNodeWithTag("batch_detail_status_badge").assertTextContains("Cancelled • Total Loss")

    // Verify DB state: MTO batch cancelled with linked raw wastage and zero finished output
    runBlocking {
      val batches = container.productionRepository.observeAllBatches().first()
      val mtoBatch = batches.first { it.batch.orderId == orderId }
      assertEquals(ProductionBatchStatus.CANCELLED, mtoBatch.batch.status)
      assertEquals(0, mtoBatch.batch.actualUnitsProduced)
      assertTrue(container.productionRepository.observeBatchWastageRecords(mtoBatch.batch.id).first().isNotEmpty())
    }
  }
}
