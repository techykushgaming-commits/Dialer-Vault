package com.example.backup

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import com.example.data.db.VaultAlbumEntity
import com.example.data.db.VaultDatabase
import com.example.data.db.VaultMediaEntity
import com.example.data.db.VaultNoteEntity
import com.example.data.db.VaultSuperCategoryEntity
import com.example.security.VaultCrypto
import com.example.security.VaultPreferences
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

enum class BackupDestination {
  PHONE,
  SD_CARD,
  GOOGLE_DRIVE,
}

data class DestinationStatus(
  val destination: BackupDestination,
  val isAvailable: Boolean,
  val subtitle: String,
)

data class VaultBackupSummary(
  val groupsCount: Int,
  val categoriesCount: Int,
  val mediaCount: Int,
  val notesCount: Int,
  val totalBytes: Long,
)

data class RestoreResult(
  val groupsRestored: Int,
  val categoriesRestored: Int,
  val mediaRestored: Int,
  val mediaSkippedDuplicates: Int,
  val notesRestored: Int,
)

data class BackupProgress(
  val current: Int,
  val total: Int,
  val stage: String,
)

sealed interface BackupOutcome {
  data class Success(val summary: VaultBackupSummary) : BackupOutcome

  data class Failure(val message: String) : BackupOutcome
}

sealed interface RestoreOutcome {
  data class Success(val result: RestoreResult) : RestoreOutcome

  data class Failure(val message: String) : RestoreOutcome
}

/**
 * Portable encrypted vault backup & restore engine (`VLTBKP01` format).
 *
 * File layout:
 * - 8B ASCII magic: "VLTBKP01"
 * - 16B random PBKDF2 salt
 * - 4B big-endian PBKDF2 iteration count (120,000)
 * - 8B random base nonce prefix
 * - Repeated AEAD chunk frames:
 *     - 1B isFinal flag (0 = intermediate, 1 = final chunk)
 *     - 4B big-endian ciphertext length (including 16B GCM tag)
 *     - N bytes AES-256-GCM ciphertext with 12B nonce = baseNonce(8) + chunkIndex(4)
 *       and AAD = magic(8) + salt(16) + iterations(4) + chunkIndex(4) + isFinal(1).
 *
 * Chunk 0 authenticates immediately on restore, so wrong passphrases fail in milliseconds
 * without decrypting the rest of the archive.
 *
 * Inside the encrypted stream is a ZIP archive containing:
 * - `manifest.json` (groups, categories, media metadata + links, notes, trash flags, vault scopes)
 * - `media/<idx>.bin` (decrypted media stream; re-encrypted with this device's VaultCrypto on restore)
 * - `thumbs/<idx>.bin` (optional decrypted thumbnail bytes; re-encrypted on restore)
 *
 * Works across Phone storage, removable SD card, and Google Drive via Android's Storage Access Framework.
 */
class VaultBackupManager(private val context: Context) {
  private val db = VaultDatabase.getInstance(context)
  private val superCategoryDao = db.superCategoryDao()
  private val albumDao = db.albumDao()
  private val mediaDao = db.mediaDao()
  private val noteDao = db.noteDao()
  private val mediaDir: File = File(context.filesDir, "vault_media").apply { mkdirs() }
  private val thumbsDir: File = File(context.filesDir, "vault_thumbs").apply { mkdirs() }
  private val backupCacheDir: File = File(context.cacheDir, "backup_work").apply { mkdirs() }
  private val prefs = VaultPreferences(context.applicationContext)
  private val secureRandom = SecureRandom()

  init {
    VaultCrypto.attachPreferences(prefs)
  }

  suspend fun loadCurrentSummary(): VaultBackupSummary =
    withContext(Dispatchers.IO) {
      val groups = superCategoryDao.getAllSnapshot()
      val categories = albumDao.getAllSnapshot()
      val media = mediaDao.getAllSnapshot()
      val notes = noteDao.getAllSnapshot()
      VaultBackupSummary(
        groupsCount = groups.size,
        categoriesCount = categories.size,
        mediaCount = media.size,
        notesCount = notes.size,
        totalBytes = media.sumOf { it.fileSizeBytes.coerceAtLeast(0L) },
      )
    }

  fun getDestinationStatuses(driveConnectedEmail: String? = null): List<DestinationStatus> {
    val sdCardFound = findRemovableSdCardVolume() != null
    val driveInstalled = isGoogleDriveInstalled()
    val driveSubtitle =
      when {
        !driveConnectedEmail.isNullOrBlank() -> "Connected: $driveConnectedEmail"
        driveInstalled -> "Sign in for direct backup or use picker"
        else -> "Sign in for direct backup"
      }
    return listOf(
      DestinationStatus(
        destination = BackupDestination.PHONE,
        isAvailable = true,
        subtitle = "Internal Documents / Downloads",
      ),
      DestinationStatus(
        destination = BackupDestination.SD_CARD,
        isAvailable = sdCardFound,
        subtitle = if (sdCardFound) "SD card detected" else "Choose SD card in picker",
      ),
      DestinationStatus(
        destination = BackupDestination.GOOGLE_DRIVE,
        isAvailable = true,
        subtitle = driveSubtitle,
      ),
    )
  }

  fun allocateWorkFile(prefix: String): File {
    if (!backupCacheDir.exists()) backupCacheDir.mkdirs()
    return File(backupCacheDir, "${prefix}_${UUID.randomUUID()}.$BACKUP_EXTENSION")
  }

  fun deleteWorkFile(file: File?) {
    if (file == null) return
    try {
      if (file.canonicalPath.startsWith(backupCacheDir.canonicalPath + File.separator)) {
        file.delete()
      }
    } catch (_: Exception) {
      // Ignore cleanup errors
    }
  }

  fun buildSuggestedFileName(): String {
    val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
    return "dialer_vault_backup_$stamp.$BACKUP_EXTENSION"
  }

  fun buildCreateBackupIntent(destination: BackupDestination): Intent {
    return Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
      addCategory(Intent.CATEGORY_OPENABLE)
      type = "application/octet-stream"
      putExtra(Intent.EXTRA_TITLE, buildSuggestedFileName())
      applyInitialUriHint(this, destination)
    }
  }

  fun buildOpenBackupIntent(destination: BackupDestination): Intent {
    return Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
      addCategory(Intent.CATEGORY_OPENABLE)
      type = "*/*"
      applyInitialUriHint(this, destination)
    }
  }

  private fun applyInitialUriHint(intent: Intent, destination: BackupDestination) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val initialUri: Uri? =
      when (destination) {
        BackupDestination.PHONE ->
          DocumentsContract.buildDocumentUri(EXTERNAL_STORAGE_AUTHORITY, "primary:Documents")
        BackupDestination.SD_CARD -> {
          val vol = findRemovableSdCardVolume()
          val uuid = vol?.uuid
          if (!uuid.isNullOrBlank()) {
            DocumentsContract.buildDocumentUri(EXTERNAL_STORAGE_AUTHORITY, "$uuid:")
          } else {
            null
          }
        }
        // Google Drive appears as a top-level provider inside the system picker drawer
        BackupDestination.GOOGLE_DRIVE -> null
      }
    if (initialUri != null) {
      intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI, initialUri)
    }
  }

  private fun findRemovableSdCardVolume(): android.os.storage.StorageVolume? {
    val sm = context.getSystemService(StorageManager::class.java) ?: return null
    return sm.storageVolumes.firstOrNull { vol ->
      vol.isRemovable && vol.state == Environment.MEDIA_MOUNTED && !vol.uuid.isNullOrBlank()
    }
  }

  private fun isGoogleDriveInstalled(): Boolean {
    return try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.getPackageInfo(
          GOOGLE_DRIVE_PACKAGE,
          PackageManager.PackageInfoFlags.of(0),
        )
      } else {
        @Suppress("DEPRECATION")
        context.packageManager.getPackageInfo(GOOGLE_DRIVE_PACKAGE, 0)
      }
      true
    } catch (_: Exception) {
      false
    }
  }

  suspend fun createEncryptedBackup(
    destinationUri: Uri,
    passphrase: String,
    onProgress: (BackupProgress) -> Unit = {},
  ): BackupOutcome =
    createEncryptedBackupInternal(
      passphrase = passphrase,
      onProgress = onProgress,
      openOutput = { context.contentResolver.openOutputStream(destinationUri, "w") },
      clearBefore = true,
    )

  suspend fun createEncryptedBackupToFile(
    outputFile: File,
    passphrase: String,
    onProgress: (BackupProgress) -> Unit = {},
  ): BackupOutcome =
    createEncryptedBackupInternal(
      passphrase = passphrase,
      onProgress = onProgress,
      openOutput = { FileOutputStream(outputFile) },
      clearBefore = false,
    )

  private suspend fun createEncryptedBackupInternal(
    passphrase: String,
    onProgress: (BackupProgress) -> Unit,
    openOutput: () -> java.io.OutputStream?,
    clearBefore: Boolean,
  ): BackupOutcome =
    withContext(Dispatchers.IO) {
      if (passphrase.length < MIN_PASSPHRASE_LENGTH) {
        return@withContext BackupOutcome.Failure(
          "Use a backup passphrase of at least $MIN_PASSPHRASE_LENGTH characters."
        )
      }

      if (clearBefore) clearWorkDir()
      val tempZipFile = File(backupCacheDir, "export_${UUID.randomUUID()}.zip")
      try {
        VaultCrypto.warmSessionKey()
        onProgress(BackupProgress(0, 1, "Reading vault layout…"))

        val groups = superCategoryDao.getAllSnapshot()
        val categories = albumDao.getAllSnapshot()
        val media = mediaDao.getAllSnapshot()
        val notes = noteDao.getAllSnapshot()

        val totalSteps = (media.size + 2).coerceAtLeast(1)
        val manifest = JSONObject()
        manifest.put("version", MANIFEST_VERSION)
        manifest.put("createdAt", System.currentTimeMillis())

        val groupsJson = JSONArray()
        groups.forEach { g ->
          groupsJson.put(
            JSONObject()
              .put("origId", g.id)
              .put("name", g.name)
              .put("vaultScope", g.vaultScope)
              .put("accentIndex", g.accentIndex)
              .put("createdAt", g.createdAt)
          )
        }
        manifest.put("superCategories", groupsJson)

        val albumCovers = prefs.getAlbumCovers()
        val albumsJson = JSONArray()
        categories.forEach { a ->
          val obj =
            JSONObject()
              .put("origId", a.id)
              .put("name", a.name)
              .put("vaultScope", a.vaultScope)
              .put("accentIndex", a.accentIndex)
              .put("createdAt", a.createdAt)
          if (a.superCategoryId != null) {
            obj.put("origSuperCategoryId", a.superCategoryId)
          }
          albumCovers[a.id]?.let { coverKey -> obj.put("coverKey", coverKey) }
          albumsJson.put(obj)
        }
        manifest.put("albums", albumsJson)

        val notesJson = JSONArray()
        notes.forEach { n ->
          notesJson.put(
            JSONObject()
              .put("origId", n.id)
              .put("vaultScope", n.vaultScope)
              .put("title", n.title)
              .put("content", n.content)
              .put("isPinned", n.isPinned)
              .put("updatedAt", n.updatedAt)
          )
        }
        manifest.put("notes", notesJson)

        val mediaJson = JSONArray()
        var exportedMediaCount = 0
        var exportedBytes = 0L

        ZipOutputStream(BufferedOutputStream(FileOutputStream(tempZipFile), IO_BUFFER_SIZE)).use {
          zos ->
          // Media bytes are already high-entropy/compressed, so store without re-compressing
          zos.setLevel(0)

          media.forEachIndexed { index, item ->
            onProgress(
              BackupProgress(index + 1, totalSteps, "Packing ${index + 1} of ${media.size} items…")
            )
            val encryptedFile = File(item.encryptedFilePath)
            if (!encryptedFile.exists()) return@forEachIndexed

            val mediaEntryName = "media/$index.bin"
            zos.putNextEntry(ZipEntry(mediaEntryName))
            val decrypted = VaultCrypto.decryptFileToStream(encryptedFile, zos)
            zos.closeEntry()
            if (!decrypted) return@forEachIndexed

            var thumbEntryName: String? = null
            val thumbPath = item.encryptedThumbPath
            if (!thumbPath.isNullOrBlank()) {
              val thumbFile = File(thumbPath)
              if (thumbFile.exists()) {
                val entryName = "thumbs/$index.bin"
                zos.putNextEntry(ZipEntry(entryName))
                val thumbOk = VaultCrypto.decryptFileToStream(thumbFile, zos)
                zos.closeEntry()
                if (thumbOk) thumbEntryName = entryName
              }
            }

            val obj =
              JSONObject()
                .put("origId", item.id)
                .put("vaultScope", item.vaultScope)
                .put("displayName", item.displayName)
                .put("mimeType", item.mimeType)
                .put("isVideo", item.isVideo)
                .put("fileSizeBytes", item.fileSizeBytes)
                .put("durationMs", item.durationMs)
                .put("width", item.width)
                .put("height", item.height)
                .put("createdAt", item.createdAt)
                .put("isTrashed", item.isTrashed)
                .put("entryName", mediaEntryName)
            if (item.albumId != null) obj.put("origAlbumId", item.albumId)
            if (item.trashedAt != null) obj.put("trashedAt", item.trashedAt)
            if (thumbEntryName != null) obj.put("thumbEntryName", thumbEntryName)
            mediaJson.put(obj)
            exportedMediaCount++
            exportedBytes += item.fileSizeBytes.coerceAtLeast(0L)
          }

          manifest.put("media", mediaJson)
          zos.putNextEntry(ZipEntry(MANIFEST_ENTRY_NAME))
          zos.write(manifest.toString().toByteArray(StandardCharsets.UTF_8))
          zos.closeEntry()
          zos.flush()
        }

        onProgress(BackupProgress(totalSteps - 1, totalSteps, "Encrypting backup archive…"))
        val outStream =
          openOutput()
            ?: return@withContext BackupOutcome.Failure("Could not open selected destination.")

        outStream.use { rawOut ->
          BufferedInputStream(FileInputStream(tempZipFile), IO_BUFFER_SIZE).use { zipIn ->
            encryptStreamChunked(zipIn, rawOut, passphrase)
          }
        }

        onProgress(BackupProgress(totalSteps, totalSteps, "Backup complete"))
        BackupOutcome.Success(
          VaultBackupSummary(
            groupsCount = groups.size,
            categoriesCount = categories.size,
            mediaCount = exportedMediaCount,
            notesCount = notes.size,
            totalBytes = exportedBytes,
          )
        )
      } catch (e: Exception) {
        BackupOutcome.Failure(e.message ?: "Backup failed. Check available space and try again.")
      } finally {
        tempZipFile.delete()
        if (clearBefore) clearWorkDir()
      }
    }

  suspend fun restoreEncryptedBackup(
    sourceUri: Uri,
    passphrase: String,
    onProgress: (BackupProgress) -> Unit = {},
  ): RestoreOutcome =
    restoreEncryptedBackupInternal(
      passphrase = passphrase,
      onProgress = onProgress,
      openInput = { context.contentResolver.openInputStream(sourceUri) },
      clearBefore = true,
    )

  suspend fun restoreEncryptedBackupFromFile(
    sourceFile: File,
    passphrase: String,
    onProgress: (BackupProgress) -> Unit = {},
  ): RestoreOutcome =
    restoreEncryptedBackupInternal(
      passphrase = passphrase,
      onProgress = onProgress,
      openInput = { FileInputStream(sourceFile) },
      clearBefore = false,
    )

  private suspend fun restoreEncryptedBackupInternal(
    passphrase: String,
    onProgress: (BackupProgress) -> Unit,
    openInput: () -> InputStream?,
    clearBefore: Boolean,
  ): RestoreOutcome =
    withContext(Dispatchers.IO) {
      if (passphrase.isEmpty()) {
        return@withContext RestoreOutcome.Failure("Enter your backup passphrase.")
      }

      if (clearBefore) clearWorkDir()
      val tempZipFile = File(backupCacheDir, "import_${UUID.randomUUID()}.zip")
      try {
        VaultCrypto.warmSessionKey()
        onProgress(BackupProgress(0, 1, "Verifying passphrase & decrypting…"))

        val inStream =
          openInput()
            ?: return@withContext RestoreOutcome.Failure("Could not open selected backup file.")

        inStream.use { rawIn ->
          BufferedOutputStream(FileOutputStream(tempZipFile), IO_BUFFER_SIZE).use { zipOut ->
            decryptStreamChunked(rawIn, zipOut, passphrase)
          }
        }

        onProgress(BackupProgress(1, 3, "Reading groups and categories…"))

        ZipFile(tempZipFile).use { zip ->
          val manifestEntry =
            zip.getEntry(MANIFEST_ENTRY_NAME)
              ?: return@withContext RestoreOutcome.Failure(
                "Invalid backup file (missing manifest)."
              )

          val manifestText =
            zip.getInputStream(manifestEntry).bufferedReader(StandardCharsets.UTF_8).use {
              it.readText()
            }
          val manifest = JSONObject(manifestText)
          val version = manifest.optInt("version", 0)
          if (version != MANIFEST_VERSION) {
            return@withContext RestoreOutcome.Failure("Unsupported backup version ($version).")
          }

          // Load existing records so repeated restores merge cleanly without duplicates
          val existingGroups = superCategoryDao.getAllSnapshot()
          val existingGroupKeyToId =
            existingGroups.associateBy(
              keySelector = { scopeNameKey(it.vaultScope, it.name) },
              valueTransform = { it.id },
            ).toMutableMap()

          val groupIdMap = HashMap<Long, Long>() // origId -> restoredId
          var groupsRestored = 0
          val groupsArr = manifest.optJSONArray("superCategories") ?: JSONArray()
          for (i in 0 until groupsArr.length()) {
            val obj = groupsArr.getJSONObject(i)
            val origId = obj.getLong("origId")
            val name = obj.getString("name").trim()
            val scope = normalizeScope(obj.optString("vaultScope"))
            val accent = obj.optInt("accentIndex", 0)
            val createdAt = obj.optLong("createdAt", System.currentTimeMillis())

            val key = scopeNameKey(scope, name)
            val existingId = existingGroupKeyToId[key]
            if (existingId != null) {
              groupIdMap[origId] = existingId
            } else {
              val newId =
                superCategoryDao.insertSuperCategory(
                  VaultSuperCategoryEntity(
                    name = name,
                    vaultScope = scope,
                    accentIndex = accent,
                    createdAt = createdAt,
                  )
                )
              existingGroupKeyToId[key] = newId
              groupIdMap[origId] = newId
              groupsRestored++
            }
          }

          val existingAlbums = albumDao.getAllSnapshot()
          val existingAlbumKeyToId =
            existingAlbums.associateBy(
              keySelector = { albumMergeKey(it.vaultScope, it.superCategoryId, it.name) },
              valueTransform = { it.id },
            ).toMutableMap()

          val albumIdMap = HashMap<Long, Long>() // origId -> restoredId
          var categoriesRestored = 0
          val albumsArr = manifest.optJSONArray("albums") ?: JSONArray()
          for (i in 0 until albumsArr.length()) {
            val obj = albumsArr.getJSONObject(i)
            val origId = obj.getLong("origId")
            val name = obj.getString("name").trim()
            val scope = normalizeScope(obj.optString("vaultScope"))
            val accent = obj.optInt("accentIndex", 0)
            val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
            val mappedSuperId =
              if (obj.has("origSuperCategoryId") && !obj.isNull("origSuperCategoryId")) {
                groupIdMap[obj.getLong("origSuperCategoryId")]
              } else {
                null
              }

            val key = albumMergeKey(scope, mappedSuperId, name)
            val existingId = existingAlbumKeyToId[key]
            val targetAlbumId: Long
            if (existingId != null) {
              targetAlbumId = existingId
              albumIdMap[origId] = existingId
            } else {
              val newId =
                albumDao.insertAlbum(
                  VaultAlbumEntity(
                    superCategoryId = mappedSuperId,
                    name = name,
                    vaultScope = scope,
                    accentIndex = accent,
                    createdAt = createdAt,
                  )
                )
              existingAlbumKeyToId[key] = newId
              albumIdMap[origId] = newId
              targetAlbumId = newId
              categoriesRestored++
            }
            val coverKey = obj.optString("coverKey", "")
            if (coverKey.isNotBlank()) {
              prefs.setAlbumCover(targetAlbumId, coverKey)
            }
          }

          // Deduplicate media by (scope, displayName, fileSizeBytes, createdAt)
          val existingMediaKeys =
            mediaDao.getAllSnapshot()
              .map { mediaMergeKey(it.vaultScope, it.displayName, it.fileSizeBytes, it.createdAt) }
              .toMutableSet()

          val mediaArr = manifest.optJSONArray("media") ?: JSONArray()
          var mediaRestored = 0
          var mediaSkippedDuplicates = 0

          for (i in 0 until mediaArr.length()) {
            onProgress(
              BackupProgress(
                i + 1,
                mediaArr.length().coerceAtLeast(1),
                "Restoring ${i + 1} of ${mediaArr.length()} items…",
              )
            )
            val obj = mediaArr.getJSONObject(i)
            val scope = normalizeScope(obj.optString("vaultScope"))
            val displayName = obj.getString("displayName")
            val mimeType = obj.optString("mimeType", "image/jpeg")
            val isVideo = obj.optBoolean("isVideo", mimeType.startsWith("video/"))
            val fileSize = obj.optLong("fileSizeBytes", 0L)
            val durationMs = obj.optLong("durationMs", 0L)
            val width = obj.optInt("width", 0)
            val height = obj.optInt("height", 0)
            val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
            val isTrashed = obj.optBoolean("isTrashed", false)
            val trashedAt =
              if (obj.has("trashedAt") && !obj.isNull("trashedAt")) obj.getLong("trashedAt")
              else null
            val entryName = obj.optString("entryName")
            if (!isSafeZipEntryPath(entryName)) continue

            val mergeKey = mediaMergeKey(scope, displayName, fileSize, createdAt)
            if (mergeKey in existingMediaKeys) {
              mediaSkippedDuplicates++
              continue
            }

            val mediaEntry = zip.getEntry(entryName) ?: continue
            val mappedAlbumId =
              if (obj.has("origAlbumId") && !obj.isNull("origAlbumId")) {
                albumIdMap[obj.getLong("origAlbumId")]
              } else {
                null
              }

            val idToken = UUID.randomUUID().toString()
            val destEncrypted = File(mediaDir, "$idToken.vlt")
            val actualSize =
              zip.getInputStream(mediaEntry).use { entryStream ->
                VaultCrypto.encryptStreamToFile(entryStream, destEncrypted)
              }

            var destThumbPath: String? = null
            val thumbEntryName =
              if (obj.has("thumbEntryName") && !obj.isNull("thumbEntryName")) {
                obj.getString("thumbEntryName")
              } else {
                null
              }
            if (thumbEntryName != null && isSafeZipEntryPath(thumbEntryName)) {
              val thumbEntry = zip.getEntry(thumbEntryName)
              if (thumbEntry != null) {
                val destThumb = File(thumbsDir, "$idToken.tmb")
                zip.getInputStream(thumbEntry).use { thumbStream ->
                  VaultCrypto.encryptStreamToFile(thumbStream, destThumb)
                }
                destThumbPath = destThumb.absolutePath
              }
            }

            mediaDao.insertMedia(
              VaultMediaEntity(
                albumId = mappedAlbumId,
                vaultScope = scope,
                displayName = displayName,
                mimeType = mimeType,
                isVideo = isVideo,
                encryptedFilePath = destEncrypted.absolutePath,
                encryptedThumbPath = destThumbPath,
                fileSizeBytes = if (fileSize > 0L) fileSize else actualSize,
                durationMs = durationMs,
                width = width,
                height = height,
                createdAt = createdAt,
                isTrashed = isTrashed,
                trashedAt = trashedAt,
              )
            )
            existingMediaKeys.add(mergeKey)
            mediaRestored++
          }

          val existingNoteKeys =
            noteDao.getAllSnapshot()
              .map { noteMergeKey(it.vaultScope, it.title, it.updatedAt) }
              .toMutableSet()

          var notesRestored = 0
          val notesArr = manifest.optJSONArray("notes") ?: JSONArray()
          for (i in 0 until notesArr.length()) {
            val obj = notesArr.getJSONObject(i)
            val scope = normalizeScope(obj.optString("vaultScope"))
            val title = obj.optString("title")
            val content = obj.optString("content")
            val isPinned = obj.optBoolean("isPinned", false)
            val updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())

            val key = noteMergeKey(scope, title, updatedAt)
            if (key in existingNoteKeys) continue

            noteDao.insertNote(
              VaultNoteEntity(
                vaultScope = scope,
                title = title,
                content = content,
                isPinned = isPinned,
                updatedAt = updatedAt,
              )
            )
            existingNoteKeys.add(key)
            notesRestored++
          }

          RestoreOutcome.Success(
            RestoreResult(
              groupsRestored = groupsRestored,
              categoriesRestored = categoriesRestored,
              mediaRestored = mediaRestored,
              mediaSkippedDuplicates = mediaSkippedDuplicates,
              notesRestored = notesRestored,
            )
          )
        }
      } catch (_: AEADBadTagException) {
        RestoreOutcome.Failure("Wrong passphrase or corrupted backup file.")
      } catch (e: Exception) {
        RestoreOutcome.Failure(
          e.message ?: "Restore failed. Make sure you selected a valid vault backup file."
        )
      } finally {
        tempZipFile.delete()
        if (clearBefore) clearWorkDir()
      }
    }

  private fun encryptStreamChunked(
    plainIn: InputStream,
    rawOut: OutputStream,
    passphrase: String,
  ) {
    val salt = ByteArray(SALT_LENGTH).also { secureRandom.nextBytes(it) }
    val baseNonce = ByteArray(BASE_NONCE_LENGTH).also { secureRandom.nextBytes(it) }
    val key = deriveBackupKey(passphrase, salt, PBKDF2_ITERATIONS)

    val out = DataOutputStream(BufferedOutputStream(rawOut, IO_BUFFER_SIZE))
    out.write(BACKUP_MAGIC)
    out.write(salt)
    out.writeInt(PBKDF2_ITERATIONS)
    out.write(baseNonce)

    val buffer = ByteArray(CHUNK_SIZE)
    var chunkIndex = 0
    var pendingChunk = readUpTo(plainIn, buffer)

    while (true) {
      val nextChunk =
        if (pendingChunk.isEmpty()) ByteArray(0) else readUpTo(plainIn, buffer)
      val isFinal = nextChunk.isEmpty()

      val nonce = buildChunkNonce(baseNonce, chunkIndex)
      val aad = buildChunkAad(salt, PBKDF2_ITERATIONS, chunkIndex, isFinal)
      val cipher = Cipher.getInstance(AES_GCM_MODE)
      cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, nonce))
      cipher.updateAAD(aad)
      val ciphertext = cipher.doFinal(pendingChunk)

      out.writeByte(if (isFinal) 1 else 0)
      out.writeInt(ciphertext.size)
      out.write(ciphertext)

      if (isFinal) break
      pendingChunk = nextChunk
      chunkIndex++
    }
    out.flush()
  }

  private fun decryptStreamChunked(
    rawIn: InputStream,
    plainOut: OutputStream,
    passphrase: String,
  ) {
    val input = DataInputStream(BufferedInputStream(rawIn, IO_BUFFER_SIZE))
    val magic = ByteArray(BACKUP_MAGIC.size)
    input.readFully(magic)
    if (!magic.contentEquals(BACKUP_MAGIC)) {
      throw IllegalArgumentException("Not a valid vault backup file.")
    }

    val salt = ByteArray(SALT_LENGTH)
    input.readFully(salt)
    val iterations = input.readInt()
    if (iterations !in 10_000..1_000_000) {
      throw IllegalArgumentException("Invalid backup header parameters.")
    }
    val baseNonce = ByteArray(BASE_NONCE_LENGTH)
    input.readFully(baseNonce)

    val key = deriveBackupKey(passphrase, salt, iterations)
    var chunkIndex = 0
    var sawFinal = false

    while (!sawFinal) {
      val isFinalByte = input.readUnsignedByte()
      val isFinal = isFinalByte == 1
      val cipherLen = input.readInt()
      if (cipherLen < GCM_TAG_BYTES || cipherLen > CHUNK_SIZE + GCM_TAG_BYTES + 1024) {
        throw IllegalArgumentException("Invalid backup chunk size.")
      }
      val ciphertext = ByteArray(cipherLen)
      input.readFully(ciphertext)

      val nonce = buildChunkNonce(baseNonce, chunkIndex)
      val aad = buildChunkAad(salt, iterations, chunkIndex, isFinal)
      val cipher = Cipher.getInstance(AES_GCM_MODE)
      cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, nonce))
      cipher.updateAAD(aad)
      val plaintext = cipher.doFinal(ciphertext)
      if (plaintext.isNotEmpty()) {
        plainOut.write(plaintext)
      }
      sawFinal = isFinal
      chunkIndex++
    }
    plainOut.flush()
  }

  private fun deriveBackupKey(passphrase: String, salt: ByteArray, iterations: Int): SecretKeySpec {
    val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, 256)
    val encoded = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    return SecretKeySpec(encoded, "AES")
  }

  private fun buildChunkNonce(baseNonce: ByteArray, chunkIndex: Int): ByteArray {
    return ByteBuffer.allocate(BASE_NONCE_LENGTH + 4)
      .put(baseNonce)
      .putInt(chunkIndex)
      .array()
  }

  private fun buildChunkAad(
    salt: ByteArray,
    iterations: Int,
    chunkIndex: Int,
    isFinal: Boolean,
  ): ByteArray {
    return ByteBuffer.allocate(BACKUP_MAGIC.size + salt.size + 4 + 4 + 1)
      .put(BACKUP_MAGIC)
      .put(salt)
      .putInt(iterations)
      .putInt(chunkIndex)
      .put(if (isFinal) 1.toByte() else 0.toByte())
      .array()
  }

  private fun readUpTo(stream: InputStream, scratch: ByteArray): ByteArray {
    var total = 0
    while (total < scratch.size) {
      val read = stream.read(scratch, total, scratch.size - total)
      if (read < 0) break
      total += read
    }
    return if (total == scratch.size) scratch.copyOf() else scratch.copyOf(total)
  }

  private fun isSafeZipEntryPath(name: String): Boolean {
    if (name.isBlank() || name.startsWith("/") || name.contains("..")) return false
    return name.startsWith("media/") || name.startsWith("thumbs/")
  }

  private fun normalizeScope(raw: String): String =
    if (raw == "decoy" || raw.startsWith("decoy_")) "decoy" else "main"

  private fun scopeNameKey(scope: String, name: String): String =
    "$scope|${name.trim().lowercase(Locale.ROOT)}"

  private fun albumMergeKey(scope: String, superCategoryId: Long?, name: String): String =
    "$scope|${superCategoryId ?: -1L}|${name.trim().lowercase(Locale.ROOT)}"

  private fun mediaMergeKey(
    scope: String,
    displayName: String,
    fileSizeBytes: Long,
    createdAt: Long,
  ): String = "$scope|$displayName|$fileSizeBytes|$createdAt"

  private fun noteMergeKey(scope: String, title: String, updatedAt: Long): String =
    "$scope|${title.trim()}|$updatedAt"

  private fun clearWorkDir() {
    backupCacheDir.listFiles()?.forEach { it.delete() }
  }

  companion object {
    const val MIN_PASSPHRASE_LENGTH = 6
    const val BACKUP_EXTENSION = "vlbk"
    private const val MANIFEST_VERSION = 1
    private const val MANIFEST_ENTRY_NAME = "manifest.json"
    private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"
    private const val GOOGLE_DRIVE_PACKAGE = "com.google.android.apps.docs"
    private const val AES_GCM_MODE = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128
    private const val GCM_TAG_BYTES = 16
    private const val SALT_LENGTH = 16
    private const val BASE_NONCE_LENGTH = 8
    private const val PBKDF2_ITERATIONS = 120_000
    private const val CHUNK_SIZE = 256 * 1024
    private const val IO_BUFFER_SIZE = 128 * 1024
    private val BACKUP_MAGIC = "VLTBKP01".toByteArray(StandardCharsets.US_ASCII)
  }
}
