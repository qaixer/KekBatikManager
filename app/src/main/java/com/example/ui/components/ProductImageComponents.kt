package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.KekBatikThemeTokens
import java.io.File

@Composable
fun ProductThumbnail(
  imageFile: File?,
  isMissingFile: Boolean,
  productName: String,
  modifier: Modifier = Modifier,
) {
  val extended = KekBatikThemeTokens.extended
  val shape = MaterialTheme.shapes.medium

  Box(
    modifier =
      modifier
        .size(68.dp)
        .clip(shape)
        .background(
          if (isMissingFile) extended.warningContainer
          else MaterialTheme.colorScheme.secondaryContainer
        )
        .border(1.dp, extended.cardBorder, shape),
    contentAlignment = Alignment.Center,
  ) {
    when {
      imageFile != null -> {
        AsyncImage(
          model = imageFile,
          contentDescription = stringResource(R.string.product_photo_content_desc, productName),
          modifier = Modifier.fillMaxSize(),
          contentScale = ContentScale.Crop,
        )
      }
      isMissingFile -> {
        Icon(
          imageVector = Icons.Outlined.BrokenImage,
          contentDescription = stringResource(R.string.product_photo_missing_content_desc),
          tint = extended.warning,
          modifier = Modifier.size(28.dp).testTag("product_thumbnail_missing_icon"),
        )
      }
      else -> {
        Icon(
          imageVector = Icons.Filled.Cake,
          contentDescription = stringResource(R.string.product_photo_placeholder_content_desc),
          tint = MaterialTheme.colorScheme.onSecondaryContainer,
          modifier = Modifier.size(28.dp),
        )
      }
    }
  }
}

@Composable
fun ProductHeroImageCard(
  imageFile: File?,
  previewUri: Uri?,
  isMissingFile: Boolean,
  hasImageOrPreview: Boolean,
  isBusy: Boolean,
  productName: String,
  onPickImage: () -> Unit,
  onRemoveImage: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val extended = KekBatikThemeTokens.extended
  val displayModel: Any? = previewUri ?: imageFile

  Card(
    modifier = modifier.fillMaxWidth().testTag("product_hero_image_card"),
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, extended.cardBorder),
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .height(210.dp)
            .background(
              if (displayModel == null && isMissingFile) extended.warningContainer
              else MaterialTheme.colorScheme.surfaceVariant
            ),
        contentAlignment = Alignment.Center,
      ) {
        when {
          displayModel != null -> {
            AsyncImage(
              model = displayModel,
              contentDescription = stringResource(R.string.product_photo_content_desc, productName),
              modifier = Modifier.fillMaxSize().testTag("product_hero_async_image"),
              contentScale = ContentScale.Crop,
            )
          }
          isMissingFile -> {
            Column(
              modifier = Modifier.padding(20.dp).testTag("product_image_missing_banner"),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Icon(
                imageVector = Icons.Outlined.BrokenImage,
                contentDescription = stringResource(R.string.product_photo_missing_content_desc),
                tint = extended.warning,
                modifier = Modifier.size(40.dp),
              )
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = stringResource(R.string.product_image_missing_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = stringResource(R.string.product_image_missing_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          }
          else -> {
            Column(
              modifier = Modifier.padding(20.dp).testTag("product_image_empty_placeholder"),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center,
            ) {
              Icon(
                imageVector = Icons.Filled.AddPhotoAlternate,
                contentDescription = stringResource(R.string.product_photo_placeholder_content_desc),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp),
              )
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = stringResource(R.string.product_image_empty_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = stringResource(R.string.product_image_empty_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
              )
            }
          }
        }
      }

      if (isBusy) {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
      }

      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Button(
          onClick = onPickImage,
          enabled = !isBusy,
          modifier =
            Modifier.weight(1f).minimumInteractiveComponentSize().testTag("product_image_pick_button"),
        ) {
          Icon(
            imageVector =
              if (hasImageOrPreview) Icons.Filled.PhotoLibrary else Icons.Filled.AddPhotoAlternate,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text =
              stringResource(
                if (hasImageOrPreview) R.string.product_action_replace_photo
                else R.string.product_action_add_photo
              )
          )
        }

        if (hasImageOrPreview || isMissingFile) {
          OutlinedButton(
            onClick = onRemoveImage,
            enabled = !isBusy,
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("product_image_remove_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.DeleteOutline,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(text = stringResource(R.string.product_action_remove_photo))
          }
        }
      }
    }
  }
}
