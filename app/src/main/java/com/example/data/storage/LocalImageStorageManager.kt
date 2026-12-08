package com.example.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID

data class StoredProductImage(
  val relativePath: String,
  val thumbnailRelativePath: String,
  val fileSizeBytes: Long,
  val checksumSha256: String,
)

class LocalImageStorageManager(private val context: Context) {

  private val rootDir: File
    get() = File(context.filesDir, IMAGE_ROOT_DIR).apply { mkdirs() }

  private val fullDir: File
    get() = File(rootDir, FULL_DIR).apply { mkdirs() }

  private val thumbsDir: File
    get() = File(rootDir, THUMBS_DIR).apply { mkdirs() }

  suspend fun saveImageFromUri(uri: Uri): StoredProductImage =
    withContext(Dispatchers.IO) {
      val orientation =
        context.contentResolver.openInputStream(uri)?.use { stream ->
          val exif = ExifInterface(stream)
          exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

      val rawBytes =
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
          ?: throw IllegalStateException("Unable to open image stream from URI")

      saveImageBytes(rawBytes = rawBytes, exifOrientation = orientation)
    }

  suspend fun saveImageBytes(
    rawBytes: ByteArray,
    exifOrientation: Int = ExifInterface.ORIENTATION_NORMAL,
  ): StoredProductImage =
    withContext(Dispatchers.IO) {
      val decoded =
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
          ?: throw IllegalArgumentException("Unable to decode image bytes")

      val rotated = applyExifOrientation(decoded, exifOrientation)
      if (rotated !== decoded) decoded.recycle()

      val displayBitmap = scaleDownToMaxEdge(rotated, MAX_DISPLAY_EDGE_PX)
      val thumbBitmap = scaleDownToMaxEdge(displayBitmap, MAX_THUMB_EDGE_PX)

      val fileId = UUID.randomUUID().toString()
      val displayRel = "$IMAGE_ROOT_DIR/$FULL_DIR/$fileId.jpg"
      val thumbRel = "$IMAGE_ROOT_DIR/$THUMBS_DIR/$fileId.jpg"

      val displayBytes = compressJpeg(displayBitmap, DISPLAY_QUALITY)
      val thumbBytes = compressJpeg(thumbBitmap, THUMB_QUALITY)

      if (displayBitmap !== rotated) displayBitmap.recycle()
      thumbBitmap.recycle()
      rotated.recycle()

      val displayFile = resolveSafeRelativeFile(displayRel)
      val thumbFile = resolveSafeRelativeFile(thumbRel)
      displayFile.parentFile?.mkdirs()
      thumbFile.parentFile?.mkdirs()

      displayFile.writeBytes(displayBytes)
      thumbFile.writeBytes(thumbBytes)

      val sha256 = sha256Hex(displayBytes)

      StoredProductImage(
        relativePath = displayRel,
        thumbnailRelativePath = thumbRel,
        fileSizeBytes = displayBytes.size.toLong(),
        checksumSha256 = sha256,
      )
    }

  fun resolveSafeRelativeFile(relativePath: String): File {
    require(relativePath.isNotBlank() && !relativePath.startsWith("/")) {
      "Relative path must not be blank or absolute: $relativePath"
    }
    val baseCanonical = context.filesDir.canonicalFile
    val target = File(baseCanonical, relativePath).canonicalFile
    val basePrefix = baseCanonical.path + File.separator
    require(target.path.startsWith(basePrefix)) {
      "Path traversal rejected for $relativePath"
    }
    return target
  }

  fun resolveExistingFileOrNull(relativePath: String): File? {
    val file = runCatching { resolveSafeRelativeFile(relativePath) }.getOrNull() ?: return null
    return if (file.exists() && file.isFile && file.length() > 0L) file else null
  }

  suspend fun deleteImageFiles(relativePath: String, thumbnailRelativePath: String) =
    withContext(Dispatchers.IO) {
      runCatching { resolveSafeRelativeFile(relativePath).delete() }
      runCatching { resolveSafeRelativeFile(thumbnailRelativePath).delete() }
      Unit
    }

  suspend fun pruneOrphanedFiles(referencedRelativePaths: Set<String>): Int =
    withContext(Dispatchers.IO) {
      var deleted = 0
      val basePath = context.filesDir.canonicalFile.path + File.separator
      listOf(fullDir, thumbsDir).forEach { dir ->
        dir.listFiles()?.forEach { file ->
          val canonical = file.canonicalFile
          val rel = canonical.path.removePrefix(basePath).replace(File.separatorChar, '/')
          if (rel !in referencedRelativePaths && file.delete()) {
            deleted++
          }
        }
      }
      deleted
    }

  fun computeFileSha256(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
      val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
      var read = input.read(buffer)
      while (read > 0) {
        digest.update(buffer, 0, read)
        read = input.read(buffer)
      }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
  }

  private fun scaleDownToMaxEdge(bitmap: Bitmap, maxEdge: Int): Bitmap {
    val width = bitmap.width
    val height = bitmap.height
    val longest = maxOf(width, height)
    if (longest <= maxEdge) return bitmap
    val ratio = maxEdge.toFloat() / longest.toFloat()
    val targetW = (width * ratio).toInt().coerceAtLeast(1)
    val targetH = (height * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
  }

  private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
    val matrix = Matrix()
    when (orientation) {
      ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
      ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
      ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
      ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
      ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
      else -> return bitmap
    }
    return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
  }

  private fun compressJpeg(bitmap: Bitmap, quality: Int): ByteArray {
    val output = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
    return output.toByteArray()
  }

  private fun sha256Hex(bytes: ByteArray): String {
    val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
    return digest.joinToString("") { "%02x".format(it) }
  }

  companion object {
    const val IMAGE_ROOT_DIR = "product_images"
    const val FULL_DIR = "full"
    const val THUMBS_DIR = "thumbs"
    private const val MAX_DISPLAY_EDGE_PX = 1280
    private const val MAX_THUMB_EDGE_PX = 320
    private const val DISPLAY_QUALITY = 82
    private const val THUMB_QUALITY = 75
  }
}
