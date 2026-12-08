package com.example

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.data.storage.LocalImageStorageManager
import com.example.domain.validation.ProductValidator
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProductModuleUiRobolectricTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

  @After
  fun cleanUpImages() {
    val app = composeTestRule.activity.application as KekBatikApplication
    File(app.filesDir, LocalImageStorageManager.IMAGE_ROOT_DIR).deleteRecursively()
  }

  @OptIn(ExperimentalTestApi::class)
  @Test
  fun fullProductVariantCrudValidationArchiveRestoreAndMissingImageUiJourney() {
    val app = composeTestRule.activity.application as KekBatikApplication
    val container = app.appContainer

    // Navigate to Products tab
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("nav_tab_products"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("nav_tab_products").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("products_empty_state"), timeoutMillis = 5_000)

    // Tap FAB to create a new product
    composeTestRule.onNodeWithTag("add_product_fab").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("product_name_input"), timeoutMillis = 5_000)

    // Submit blank name -> inline error shown
    composeTestRule.onNodeWithTag("save_product_button").performScrollTo().performClick()
    composeTestRule.waitUntilAtLeastOneExists(
      hasText(ProductValidator.ERROR_PRODUCT_NAME_REQUIRED),
      timeoutMillis = 5_000,
    )

    // Fill name & description (leave optional category blank) and save
    composeTestRule.onNodeWithTag("product_name_input").performScrollTo().performTextInput("Kek Batik Classic")
    composeTestRule
      .onNodeWithTag("product_description_input")
      .performScrollTo()
      .performTextInput("Rich cocoa layers")
    composeTestRule.onNodeWithTag("save_product_button").performScrollTo().performClick()

    // Navigates straight to Product Detail
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("product_detail_name"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("product_detail_name").assertTextContains("Kek Batik Classic")

    // Open Add Variant dialog (SKU is optional and hidden inside collapsed Advanced Details)
    composeTestRule
      .onNodeWithTag("product_detail_screen_list")
      .performScrollToNode(hasTestTag("add_variant_button"))
    composeTestRule.onNodeWithTag("add_variant_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("variant_editor_dialog"), timeoutMillis = 5_000)

    // Enter RM 0.00 -> rejected with clear inline price error
    composeTestRule.onNodeWithTag("variant_name_input").performScrollTo().performTextInput("Medium 500g")
    composeTestRule.onNodeWithTag("variant_price_input").performScrollTo().performTextInput("0.00")
    composeTestRule.onNodeWithTag("variant_save_button").performScrollTo().performClick()
    composeTestRule.waitUntilAtLeastOneExists(
      hasText(ProductValidator.ERROR_PRICE_MUST_BE_POSITIVE),
      timeoutMillis = 5_000,
    )

    // Fix price to 28.50 (without touching optional SKU) -> saves cleanly
    composeTestRule.onNodeWithTag("variant_price_input").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("variant_price_input").performTextInput("28.50")
    composeTestRule.onNodeWithTag("variant_save_button").performScrollTo().performClick()
    composeTestRule.waitUntilDoesNotExist(hasTestTag("variant_editor_dialog"), timeoutMillis = 5_000)

    val savedProduct =
      runBlocking { container.database.productDao().getProductWithDetails(1L)!! }
    assertEquals(1, savedProduct.variants.size)
    assertEquals(2_850L, savedProduct.variants.first().sellingPriceSen)
    assertNull(savedProduct.variants.first().sku)

    // Attempt duplicate variant name (case-insensitive + whitespace) -> inline error
    composeTestRule.onNodeWithTag("add_variant_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("variant_editor_dialog"), timeoutMillis = 5_000)
    composeTestRule
      .onNodeWithTag("variant_name_input")
      .performScrollTo()
      .performTextInput("  medium 500g  ")
    composeTestRule.onNodeWithTag("variant_price_input").performScrollTo().performTextInput("30.00")
    composeTestRule.onNodeWithTag("variant_save_button").performScrollTo().performClick()
    composeTestRule.waitUntilAtLeastOneExists(
      hasText(ProductValidator.ERROR_VARIANT_NAME_DUPLICATE),
      timeoutMillis = 5_000,
    )

    // Enter distinct variant name + expand Advanced Details to add optional SKU
    composeTestRule.onNodeWithTag("variant_name_input").performScrollTo().performTextClearance()
    composeTestRule.onNodeWithTag("variant_name_input").performTextInput("Whole 1kg")
    composeTestRule.onNodeWithTag("variant_advanced_toggle").performScrollTo().performClick()
    composeTestRule.waitUntilAtLeastOneExists(hasTestTag("variant_sku_input"), timeoutMillis = 5_000)
    composeTestRule.onNodeWithTag("variant_sku_input").performScrollTo().performTextInput("KB-CLS-1KG")
    composeTestRule.onNodeWithTag("variant_save_button").performScrollTo().performClick()
    composeTestRule.waitUntilDoesNotExist(hasTestTag("variant_editor_dialog"), timeoutMillis = 5_000)

    // Attach a local photo and then simulate deleting its files to verify graceful missing-file UI
    runBlocking {
      val bitmap =
        Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.MAGENTA) }
      val out =
        ByteArrayOutputStream().apply { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, this) }
      bitmap.recycle()
      val stored = container.imageStorageManager.saveImageBytes(out.toByteArray())
      container.productImageRepository.replacePrimaryProductImageFromStored(
        savedProduct.product.id,
        stored,
      )
      container.imageStorageManager.deleteImageFiles(
        stored.relativePath,
        stored.thumbnailRelativePath,
      )
    }

    // Archive product -> confirm dialog -> cascades to active variants
    composeTestRule
      .onNodeWithTag("product_detail_screen_list")
      .performScrollToNode(hasTestTag("archive_product_button"))
    composeTestRule.onNodeWithTag("archive_product_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(
      hasTestTag("archive_product_confirm_dialog"),
      timeoutMillis = 5_000,
    )
    composeTestRule.onNodeWithTag("confirm_archive_product_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(
      hasTestTag("restore_product_button"),
      timeoutMillis = 5_000,
    )

    val afterArchive =
      runBlocking { container.database.productDao().getProductWithDetails(savedProduct.product.id)!! }
    assertFalse(afterArchive.product.isActive)
    assertTrue(afterArchive.variants.all { !it.isActive })

    // Verify missing image banner renders cleanly without crash
    composeTestRule
      .onNodeWithTag("product_detail_screen_list")
      .performScrollToNode(hasTestTag("product_hero_image_card"))
    composeTestRule.onNodeWithTag("product_image_missing_banner").assertIsDisplayed()

    // Restore product -> variants remain archived until manually restored
    composeTestRule
      .onNodeWithTag("product_detail_screen_list")
      .performScrollToNode(hasTestTag("add_variant_button"))
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("restore_product_button").performClick()
    composeTestRule.waitUntilAtLeastOneExists(
      hasTestTag("archive_product_button"),
      timeoutMillis = 5_000,
    )

    val afterRestore =
      runBlocking { container.database.productDao().getProductWithDetails(savedProduct.product.id)!! }
    assertTrue(afterRestore.product.isActive)
    assertTrue(afterRestore.variants.all { !it.isActive })
  }
}
