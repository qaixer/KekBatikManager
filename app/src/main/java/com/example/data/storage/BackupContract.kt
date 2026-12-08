package com.example.data.storage

import android.content.Context
import android.net.Uri
import com.example.BuildConfig
import com.example.data.local.DatabaseMigrations
import com.example.data.local.KekBatikDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class BackupManifest(
  val formatVersion: Int = 1,
  val schemaVersion: Int,
  val appVersionCode: Int,
  val exportedAtEpochMs: Long,
  val databaseFileName: String = KekBatikDatabase.DATABASE_NAME,
  val databaseSha256: String,
  val rowCounts: Map<String, Int>,
  val imageChecksums: Map<String, String>,
)

sealed interface BackupOperationResult {
  data class ExportSuccess(val manifest: BackupManifest, val archiveSizeBytes: Long) :
    BackupOperationResult

  data class RestoreValidated(val manifest: BackupManifest, val stagedDir: File) :
    BackupOperationResult

  data class RestoreCompleted(val manifest: BackupManifest) : BackupOperationResult

  data class Failure(val reason: String, val cause: Throwable? = null) : BackupOperationResult
}

interface BackupContract {
  suspend fun exportBackup(destinationUri: Uri): BackupOperationResult
  suspend fun validateBackupArchive(sourceUri: Uri): BackupOperationResult
  suspend fun restoreBackup(sourceUri: Uri, onReopenDatabase: () -> KekBatikDatabase): BackupOperationResult
  suspend fun verifyDatabaseIntegrity(): Boolean
}

class LocalBackupManager(
  private val context: Context,
  private val databaseProvider: () -> KekBatikDatabase,
  private val closeDatabase: () -> Unit,
  private val imageStorageManager: LocalImageStorageManager,
) : BackupContract {

  private val mutex = Mutex()
  private val json = Json {
    prettyPrint = true
    ignoreUnknownKeys = false
  }

  override suspend fun exportBackup(destinationUri: Uri): BackupOperationResult =
    mutex.withLock {
      withContext(Dispatchers.IO) {
        val stagingDir = File(context.cacheDir, "kb_export_${System.currentTimeMillis()}").apply {
          mkdirs()
        }
        try {
          val db = databaseProvider()
          val writableDb = db.openHelper.writableDatabase
          writableDb.query("PRAGMA wal_checkpoint(TRUNCATE)").close()

          val snapshotDbFile = File(stagingDir, KekBatikDatabase.DATABASE_NAME)
          writableDb.execSQL("VACUUM INTO '${snapshotDbFile.absolutePath.replace("'", "''")}'")

          val dbSha = computeSha256(snapshotDbFile)
          val rowCounts = collectRowCounts(db)

          val imageChecksums = linkedMapOf<String, String>()
          val imagesRoot = File(context.filesDir, LocalImageStorageManager.IMAGE_ROOT_DIR)
          val referencedPaths = db.productDao().getAllReferencedImagePaths().toSet()

          referencedPaths.forEach { relPath ->
            val sourceFile = imageStorageManager.resolveSafeRelativeFile(relPath)
            if (sourceFile.exists() && sourceFile.isFile) {
              val destFile = resolveZipTarget(relPath, stagingDir)
              destFile.parentFile?.mkdirs()
              sourceFile.copyTo(destFile, overwrite = true)
              imageChecksums[relPath] = computeSha256(destFile)
            }
          }

          // Ensure directory exists even if empty
          imagesRoot.mkdirs()

          val manifest =
            BackupManifest(
              schemaVersion = DatabaseMigrations.CURRENT_VERSION,
              appVersionCode = BuildConfig.VERSION_CODE,
              exportedAtEpochMs = System.currentTimeMillis(),
              databaseSha256 = dbSha,
              rowCounts = rowCounts,
              imageChecksums = imageChecksums,
            )

          val manifestFile = File(stagingDir, MANIFEST_FILE)
          manifestFile.writeText(json.encodeToString(manifest))

          val tempArchive = File(stagingDir, "archive.kbbackup")
          ZipOutputStream(BufferedOutputStream(FileOutputStream(tempArchive))).use { zos ->
            addFileToZip(zos, manifestFile, MANIFEST_FILE)
            addFileToZip(zos, snapshotDbFile, KekBatikDatabase.DATABASE_NAME)
            imageChecksums.keys.sorted().forEach { relPath ->
              val imgFile = resolveZipTarget(relPath, stagingDir)
              if (imgFile.exists()) {
                addFileToZip(zos, imgFile, relPath)
              }
            }
          }

          context.contentResolver.openOutputStream(destinationUri)?.use { out ->
            FileInputStream(tempArchive).use { input -> input.copyTo(out) }
          } ?: return@withContext BackupOperationResult.Failure("Cannot open backup destination URI")

          BackupOperationResult.ExportSuccess(manifest, tempArchive.length())
        } catch (e: Exception) {
          BackupOperationResult.Failure("Backup export failed: ${e.message}", e)
        } finally {
          stagingDir.deleteRecursively()
        }
      }
    }

  override suspend fun validateBackupArchive(sourceUri: Uri): BackupOperationResult =
    withContext(Dispatchers.IO) {
      val stagingDir = File(context.cacheDir, "kb_restore_${System.currentTimeMillis()}").apply {
        mkdirs()
      }
      try {
        context.contentResolver.openInputStream(sourceUri)?.use { rawStream ->
          extractArchiveSafely(rawStream, stagingDir)
        } ?: return@withContext BackupOperationResult.Failure("Unable to open backup archive")

        val manifestFile = File(stagingDir, MANIFEST_FILE)
        if (!manifestFile.exists()) {
          stagingDir.deleteRecursively()
          return@withContext BackupOperationResult.Failure("Missing manifest.json in archive")
        }

        val manifest = json.decodeFromString<BackupManifest>(manifestFile.readText())
        if (manifest.schemaVersion < 1 || manifest.schemaVersion > DatabaseMigrations.CURRENT_VERSION) {
          stagingDir.deleteRecursively()
          return@withContext BackupOperationResult.Failure(
            "Incompatible database schema version ${manifest.schemaVersion} (app supports up to ${DatabaseMigrations.CURRENT_VERSION})"
          )
        }

        val dbFile = File(stagingDir, manifest.databaseFileName)
        if (!dbFile.exists() || computeSha256(dbFile) != manifest.databaseSha256) {
          stagingDir.deleteRecursively()
          return@withContext BackupOperationResult.Failure("Database checksum mismatch")
        }

        manifest.imageChecksums.forEach { (relPath, expectedSha) ->
          val imgFile = resolveZipTarget(relPath, stagingDir)
          if (!imgFile.exists() || computeSha256(imgFile) != expectedSha) {
            stagingDir.deleteRecursively()
            return@withContext BackupOperationResult.Failure("Image checksum mismatch for $relPath")
          }
        }

        BackupOperationResult.RestoreValidated(manifest, stagingDir)
      } catch (e: Exception) {
        stagingDir.deleteRecursively()
        BackupOperationResult.Failure("Archive validation failed: ${e.message}", e)
      }
    }

  override suspend fun restoreBackup(
    sourceUri: Uri,
    onReopenDatabase: () -> KekBatikDatabase,
  ): BackupOperationResult =
    mutex.withLock {
      withContext(Dispatchers.IO) {
        val validation = validateBackupArchive(sourceUri)
        if (validation !is BackupOperationResult.RestoreValidated) {
          return@withContext validation
        }

        val stagingDir = validation.stagedDir
        val manifest = validation.manifest
        val rollbackDir = File(context.cacheDir, "kb_rollback_${System.currentTimeMillis()}").apply {
          mkdirs()
        }

        val liveDbFile = context.getDatabasePath(KekBatikDatabase.DATABASE_NAME)
        val liveImagesDir = File(context.filesDir, LocalImageStorageManager.IMAGE_ROOT_DIR)

        try {
          // Stage live rollback snapshot before modifying live storage
          if (liveDbFile.exists()) {
            liveDbFile.copyTo(File(rollbackDir, KekBatikDatabase.DATABASE_NAME), overwrite = true)
          }
          if (liveImagesDir.exists()) {
            liveImagesDir.copyRecursively(File(rollbackDir, LocalImageStorageManager.IMAGE_ROOT_DIR), overwrite = true)
          }

          closeDatabase()

          // Remove existing database and sidecars
          liveDbFile.parentFile?.mkdirs()
          listOf("", "-wal", "-shm").forEach { suffix ->
            File(liveDbFile.path + suffix).delete()
          }
          liveImagesDir.deleteRecursively()

          // Move verified staged database and images into live locations
          val stagedDbFile = File(stagingDir, manifest.databaseFileName)
          stagedDbFile.copyTo(liveDbFile, overwrite = true)

          val stagedImages = File(stagingDir, LocalImageStorageManager.IMAGE_ROOT_DIR)
          if (stagedImages.exists()) {
            stagedImages.copyRecursively(liveImagesDir, overwrite = true)
          } else {
            liveImagesDir.mkdirs()
          }

          val reopened = onReopenDatabase()
          val writable = reopened.openHelper.writableDatabase
          val integrityOk = checkSqliteIntegrity(writable)
          if (!integrityOk) {
            throw IllegalStateException("Restored database failed PRAGMA integrity_check or foreign_key_check")
          }

          BackupOperationResult.RestoreCompleted(manifest)
        } catch (e: Exception) {
          // Automatic rollback
          runCatching { closeDatabase() }
          runCatching {
            listOf("", "-wal", "-shm").forEach { suffix -> File(liveDbFile.path + suffix).delete() }
            val rollbackDb = File(rollbackDir, KekBatikDatabase.DATABASE_NAME)
            if (rollbackDb.exists()) {
              rollbackDb.copyTo(liveDbFile, overwrite = true)
            }
            liveImagesDir.deleteRecursively()
            val rollbackImages = File(rollbackDir, LocalImageStorageManager.IMAGE_ROOT_DIR)
            if (rollbackImages.exists()) {
              rollbackImages.copyRecursively(liveImagesDir, overwrite = true)
            }
            onReopenDatabase()
          }
          BackupOperationResult.Failure("Restore failed and rolled back cleanly: ${e.message}", e)
        } finally {
          stagingDir.deleteRecursively()
          rollbackDir.deleteRecursively()
        }
      }
    }

  override suspend fun verifyDatabaseIntegrity(): Boolean =
    withContext(Dispatchers.IO) {
      val db = databaseProvider()
      checkSqliteIntegrity(db.openHelper.writableDatabase)
    }

  fun extractArchiveSafely(inputStream: java.io.InputStream, stagingDir: File) {
    var totalBytes = 0L
    var entryCount = 0
    ZipInputStream(BufferedInputStream(inputStream)).use { zis ->
      var entry: ZipEntry? = zis.nextEntry
      while (entry != null) {
        entryCount++
        require(entryCount <= MAX_ZIP_ENTRIES) { "Archive exceeds maximum entry count" }

        val entryName = entry.name
        require(isAllowedArchiveEntry(entryName)) { "Unexpected archive entry: $entryName" }

        val target = resolveZipTarget(entryName, stagingDir)
        if (entry.isDirectory) {
          target.mkdirs()
        } else {
          target.parentFile?.mkdirs()
          FileOutputStream(target).use { out ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var read = zis.read(buffer)
            while (read > 0) {
              totalBytes += read
              require(totalBytes <= MAX_UNCOMPRESSED_BYTES) {
                "Archive exceeds maximum uncompressed size limit"
              }
              out.write(buffer, 0, read)
              read = zis.read(buffer)
            }
          }
        }
        zis.closeEntry()
        entry = zis.nextEntry
      }
    }
  }

  fun resolveZipTarget(entryName: String, stagingRoot: File): File {
    require(!entryName.startsWith("/") && !entryName.contains("..")) {
      "Unsafe ZIP entry path rejected: $entryName"
    }
    val rootCanonical = stagingRoot.canonicalFile
    val target = File(rootCanonical, entryName).canonicalFile
    val rootPrefix = rootCanonical.path + File.separator
    require(target.path.startsWith(rootPrefix)) {
      "Zip Slip path traversal rejected: $entryName"
    }
    return target
  }

  private fun isAllowedArchiveEntry(name: String): Boolean {
    if (name == MANIFEST_FILE || name == KekBatikDatabase.DATABASE_NAME) return true
    return name.startsWith("${LocalImageStorageManager.IMAGE_ROOT_DIR}/")
  }

  private fun checkSqliteIntegrity(db: androidx.sqlite.db.SupportSQLiteDatabase): Boolean {
    val integrityOk =
      db.query("PRAGMA integrity_check").use { cursor ->
        cursor.moveToFirst() && cursor.getString(0).equals("ok", ignoreCase = true)
      }
    val fkClean =
      db.query("PRAGMA foreign_key_check").use { cursor ->
        !cursor.moveToFirst()
      }
    return integrityOk && fkClean
  }

  private suspend fun collectRowCounts(db: KekBatikDatabase): Map<String, Int> {
    val m = db.maintenanceDao()
    return linkedMapOf(
      "customers" to m.countCustomers(),
      "products" to m.countProducts(),
      "product_variants" to m.countProductVariants(),
      "product_images" to m.countProductImages(),
      "orders" to m.countOrders(),
      "order_items" to m.countOrderItems(),
      "payments" to m.countPayments(),
      "suppliers" to m.countSuppliers(),
      "raw_materials" to m.countRawMaterials(),
      "stock_movements" to m.countStockMovements(),
      "recipes" to m.countRecipes(),
      "recipe_versions" to m.countRecipeVersions(),
      "recipe_items" to m.countRecipeItems(),
      "production_batches" to m.countProductionBatches(),
      "production_material_usage" to m.countProductionMaterialUsages(),
      "finished_goods_movements" to m.countFinishedGoodsMovements(),
      "stock_reservations" to m.countStockReservations(),
      "wastage_records" to m.countWastageRecords(),
    )
  }

  private fun addFileToZip(zos: ZipOutputStream, file: File, entryName: String) {
    zos.putNextEntry(ZipEntry(entryName))
    FileInputStream(file).use { input -> input.copyTo(zos) }
    zos.closeEntry()
  }

  fun computeSha256(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    FileInputStream(file).use { input ->
      val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
      var read = input.read(buffer)
      while (read > 0) {
        digest.update(buffer, 0, read)
        read = input.read(buffer)
      }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
  }

  companion object {
    const val MANIFEST_FILE = "manifest.json"
    private const val MAX_ZIP_ENTRIES = 2_500
    private const val MAX_UNCOMPRESSED_BYTES = 250L * 1024L * 1024L
  }
}
