package com.example.data.repository

import android.net.Uri
import com.example.data.local.KekBatikDatabase
import com.example.data.local.dao.ProductDao
import com.example.data.storage.BackupContract
import com.example.data.storage.BackupOperationResult
import com.example.data.storage.LocalImageStorageManager

class BackupRepository(
  private val backupContract: BackupContract,
  private val productDao: ProductDao,
  private val imageStorageManager: LocalImageStorageManager,
) {
  suspend fun exportBackup(destinationUri: Uri): BackupOperationResult =
    backupContract.exportBackup(destinationUri)

  suspend fun validateBackupArchive(sourceUri: Uri): BackupOperationResult =
    backupContract.validateBackupArchive(sourceUri)

  suspend fun restoreBackup(
    sourceUri: Uri,
    onReopenDatabase: () -> KekBatikDatabase,
  ): BackupOperationResult = backupContract.restoreBackup(sourceUri, onReopenDatabase)

  suspend fun verifyDatabaseIntegrity(): Boolean = backupContract.verifyDatabaseIntegrity()

  suspend fun pruneOrphanedImages(): Int {
    val referenced = productDao.getAllReferencedImagePaths().toSet()
    return imageStorageManager.pruneOrphanedFiles(referenced)
  }
}
