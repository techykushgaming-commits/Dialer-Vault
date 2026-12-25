package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.LruCache
import androidx.core.content.FileProvider
import com.example.data.db.DialHistoryEntity
import com.example.data.db.VaultAlbumEntity
import com.example.data.db.VaultDatabase
import com.example.data.db.VaultMediaEntity
import com.example.data.db.VaultNoteEntity
import com.example.data.db.VaultSuperCategoryEntity
import com.example.security.EncryptedVideoDataSource
import com.example.security.VaultCrypto
import com.example.security.VaultPreferences
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

/**
 * Coordinates encrypted on-device media storage (AES-256-GCM inside app-private filesDir),
 * in-memory bitmap caching, ephemeral playback/share files, and Room metadata persistence.
 */
sealed interface VideoPlaybackSource {
  data class StreamingSource(val dataSource: EncryptedVideoDataSource) : VideoPlaybackSource

  data class LegacyTempFile(val file: File) : VideoPlaybackSource
}

class VaultRepository(private val context: Context) {
  private val db = VaultDatabase.getInstance(context)
  private val superCategoryDao = db.superCategoryDao()
  private val albumDao = db.albumDao()
  private val mediaDao = db.mediaDao()
  private val noteDao = db.noteDao()
  private val dialHistoryDao = db.dialHistoryDao()

  init {
    VaultCrypto.attachPreferences(VaultPreferences(context.applicationContext))
  }

  private val mediaDir: File =
    File(context.filesDir, "vault_media").apply {
      mkdirs()
      File(this, ".nomedia").apply { if (!exists()) createNewFile() }
    }
  private val thumbsDir: File = File(context.filesDir, "vault_thumbs").apply { mkdirs() }
  private val streamCacheDir: File = File(context.cacheDir, "stream").apply { mkdirs() }
  private val shareCacheDir: File = File(context.cacheDir, "shared").apply { mkdirs() }

  private val thumbCache =
    object : LruCache<String, Bitmap>(16 * 1024 * 1024) {
      override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

  private val fullImageCache =
    object : LruCache<String, Bitmap>(32 * 1024 * 1024) {
      override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

  fun observeSuperCategories(scope: String): Flow<List<VaultSuperCategoryEntity>> =
    superCategoryDao.observeSuperCategories(scope)

  fun observeAlbums(scope: String): Flow<List<VaultAlbumEntity>> = albumDao.observeAlbums(scope)

  fun observeActiveMedia(scope: String): Flow<List<VaultMediaEntity>> =
    mediaDao.observeActiveMedia(scope)

  fun observeTrashedMedia(scope: String): Flow<List<VaultMediaEntity>> =
    mediaDao.observeTrashedMedia(scope)

  fun observeNotes(scope: String): Flow<List<VaultNoteEntity>> = noteDao.observeNotes(scope)

  fun observeDialHistory(): Flow<List<DialHistoryEntity>> = dialHistoryDao.observeHistory()

  suspend fun recordDialedNumber(number: String) =
    withContext(Dispatchers.IO) {
      val trimmed = number.trim()
      if (trimmed.isNotEmpty()) {
        dialHistoryDao.insertEntry(DialHistoryEntity(phoneNumber = trimmed))
      }
    }

  suspend fun clearDialHistory() = withContext(Dispatchers.IO) { dialHistoryDao.clearAll() }

  suspend fun createSuperCategory(name: String, scope: String, accentIndex: Int = 0): Long =
    withContext(Dispatchers.IO) {
      superCategoryDao.insertSuperCategory(
        VaultSuperCategoryEntity(name = name.trim(), vaultScope = scope, accentIndex = accentIndex)
      )
    }

  suspend fun renameSuperCategory(id: Long, name: String) =
    withContext(Dispatchers.IO) { superCategoryDao.renameSuperCategory(id, name.trim()) }

  suspend fun deleteSuperCategory(superCategoryId: Long) =
    withContext(Dispatchers.IO) {
      albumDao.clearSuperCategoryReference(superCategoryId)
      superCategoryDao.deleteSuperCategoryById(superCategoryId)
    }

  suspend fun createAlbum(
    name: String,
    scope: String,
    superCategoryId: Long? = null,
    accentIndex: Int = 0,
  ): Long =
    withContext(Dispatchers.IO) {
      albumDao.insertAlbum(
        VaultAlbumEntity(
          name = name.trim(),
          vaultScope = scope,
          superCategoryId = superCategoryId,
          accentIndex = accentIndex,
        )
      )
    }

  suspend fun renameAlbum(albumId: Long, name: String) =
    withContext(Dispatchers.IO) { albumDao.renameAlbum(albumId, name.trim()) }

  suspend fun moveAlbumToSuperCategory(albumId: Long, superCategoryId: Long?) =
    withContext(Dispatchers.IO) { albumDao.moveAlbumToSuperCategory(albumId, superCategoryId) }

  suspend fun deleteAlbum(albumId: Long) =
    withContext(Dispatchers.IO) {
      mediaDao.clearAlbumReference(albumId)
      albumDao.deleteAlbumById(albumId)
    }

  suspend fun importMediaUris(uris: List<Uri>, scope: String, targetAlbumId: Long?): Int =
    withContext(Dispatchers.IO) {
      var importedCount = 0
      val resolver = context.contentResolver
      for (uri in uris) {
        try {
          val mimeType = resolver.getType(uri) ?: "image/jpeg"
          val isVideo = mimeType.startsWith("video/")
          val displayName = resolveDisplayName(uri, isVideo)
          val idToken = UUID.randomUUID().toString()
          val encryptedFile = File(mediaDir, "$idToken.vlt")
          val encryptedThumbFile = File(thumbsDir, "$idToken.tmb")

          val sizeBytes =
            resolver.openInputStream(uri)?.use { stream ->
              VaultCrypto.encryptStreamToFile(stream, encryptedFile)
            } ?: continue

          var thumbPath: String? = null
          var durationMs = 0L
          var width = 0
          var height = 0

          if (isVideo) {
            val meta = VaultCrypto.extractVideoMeta(context, uri)
            durationMs = meta.durationMs
            width = meta.width
            height = meta.height
            meta.thumbnailBytes?.let { bytes ->
              VaultCrypto.encryptBytesToFile(bytes, encryptedThumbFile)
              thumbPath = encryptedThumbFile.absolutePath
            }
          } else {
            val (thumbBytes, origW, origH) = VaultCrypto.generateImageThumbnail(context, uri)
            width = origW
            height = origH
            thumbBytes?.let { bytes ->
              VaultCrypto.encryptBytesToFile(bytes, encryptedThumbFile)
              thumbPath = encryptedThumbFile.absolutePath
            }
          }

          mediaDao.insertMedia(
            VaultMediaEntity(
              albumId = targetAlbumId,
              vaultScope = scope,
              displayName = displayName,
              mimeType = mimeType,
              isVideo = isVideo,
              encryptedFilePath = encryptedFile.absolutePath,
              encryptedThumbPath = thumbPath,
              fileSizeBytes = sizeBytes,
              durationMs = durationMs,
              width = width,
              height = height,
            )
          )
          importedCount++
        } catch (_: Exception) {
          // Skip unreadable item and continue with remaining selections
        }
      }
      importedCount
    }

  suspend fun loadThumbnail(item: VaultMediaEntity): Bitmap? =
    withContext(Dispatchers.IO) {
      val path = item.encryptedThumbPath ?: return@withContext null
      thumbCache.get(path)?.let { return@withContext it }
      val bytes = VaultCrypto.decryptFileToBytes(File(path)) ?: return@withContext null
      val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
      thumbCache.put(path, bitmap)
      bitmap
    }

  suspend fun loadFullImage(item: VaultMediaEntity): Bitmap? =
    withContext(Dispatchers.IO) {
      val path = item.encryptedFilePath
      fullImageCache.get(path)?.let { return@withContext it }
      val bytes = VaultCrypto.decryptFileToBytes(File(path)) ?: return@withContext null
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
      var sample = 1
      val maxDim = 2048
      while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
        sample *= 2
      }
      val opts = BitmapFactory.Options().apply { inSampleSize = sample }
      val bitmap =
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return@withContext null
      fullImageCache.put(path, bitmap)
      bitmap
    }

  suspend fun prepareVideoPlayback(item: VaultMediaEntity): VideoPlaybackSource? =
    withContext(Dispatchers.IO) {
      clearStreamCache()
      val encryptedFile = File(item.encryptedFilePath)
      if (!encryptedFile.exists()) return@withContext null
      if (VaultCrypto.isVlt2File(encryptedFile)) {
        EncryptedVideoDataSource.open(encryptedFile)?.let {
          return@withContext VideoPlaybackSource.StreamingSource(it)
        }
        return@withContext null
      }
      val ext = extensionFromMime(item.mimeType, item.isVideo)
      val tempFile = File(streamCacheDir, "play_${item.id}.$ext")
      val ok = VaultCrypto.decryptFileToFile(encryptedFile, tempFile)
      if (ok) VideoPlaybackSource.LegacyTempFile(tempFile) else null
    }

  suspend fun createShareUri(item: VaultMediaEntity): Uri? =
    withContext(Dispatchers.IO) {
      clearShareCache()
      val ext = extensionFromMime(item.mimeType, item.isVideo)
      val safeBase =
        item.displayName
          .substringBeforeLast('.')
          .replace(Regex("[^a-zA-Z0-9_-]"), "_")
          .take(36)
          .ifBlank { "media_${item.id}" }
      val shareFile = File(shareCacheDir, "$safeBase.$ext")
      val ok = VaultCrypto.decryptFileToFile(File(item.encryptedFilePath), shareFile)
      if (!ok) return@withContext null
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", shareFile)
    }

  suspend fun exportCopyToGallery(item: VaultMediaEntity): Boolean =
    withContext(Dispatchers.IO) {
      try {
        val resolver = context.contentResolver
        val ext = extensionFromMime(item.mimeType, item.isVideo)
        val fileName =
          if (item.displayName.contains('.')) item.displayName else "${item.displayName}.$ext"
        val encryptedFile = File(item.encryptedFilePath)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          val collection =
            if (item.isVideo) {
              MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
              MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
          val relPath =
            if (item.isVideo) "${Environment.DIRECTORY_MOVIES}/Restored"
            else "${Environment.DIRECTORY_PICTURES}/Restored"
          val values =
            ContentValues().apply {
              put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
              put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType)
              put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
              put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
          val outUri = resolver.insert(collection, values) ?: return@withContext false
          val decrypted =
            resolver.openOutputStream(outUri)?.use { out ->
              VaultCrypto.decryptFileToStream(encryptedFile, out)
            } ?: false
          if (!decrypted) {
            resolver.delete(outUri, null, null)
            return@withContext false
          }
          values.clear()
          values.put(MediaStore.MediaColumns.IS_PENDING, 0)
          resolver.update(outUri, values, null, null)
          true
        } else {
          val dir =
            context.getExternalFilesDir(
              if (item.isVideo) Environment.DIRECTORY_MOVIES else Environment.DIRECTORY_PICTURES
            ) ?: return@withContext false
          dir.mkdirs()
          val dest = File(dir, fileName)
          VaultCrypto.decryptFileToFile(encryptedFile, dest)
        }
      } catch (_: Exception) {
        false
      }
    }

  suspend fun moveMediaToAlbum(ids: List<Long>, albumId: Long?) =
    withContext(Dispatchers.IO) { mediaDao.moveToAlbum(ids, albumId) }

  suspend fun trashMedia(ids: List<Long>) =
    withContext(Dispatchers.IO) { mediaDao.trashByIds(ids, System.currentTimeMillis()) }

  suspend fun restoreMedia(ids: List<Long>) =
    withContext(Dispatchers.IO) { mediaDao.restoreByIds(ids) }

  suspend fun restoreAllTrashed(scope: String) =
    withContext(Dispatchers.IO) { mediaDao.restoreAllInScope(scope) }

  suspend fun permanentlyDeleteMedia(items: List<VaultMediaEntity>) =
    withContext(Dispatchers.IO) {
      if (items.isEmpty()) return@withContext
      items.forEach { item ->
        File(item.encryptedFilePath).delete()
        item.encryptedThumbPath?.let { path ->
          thumbCache.remove(path)
          File(path).delete()
        }
        fullImageCache.remove(item.encryptedFilePath)
      }
      mediaDao.deleteByIds(items.map { it.id })
    }

  suspend fun emptyTrash(scope: String) =
    withContext(Dispatchers.IO) {
      val trashed = mediaDao.getTrashedMediaSnapshot(scope)
      permanentlyDeleteMedia(trashed)
    }

  suspend fun saveNote(
    scope: String,
    existingId: Long?,
    title: String,
    content: String,
    isPinned: Boolean,
  ) =
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      if (existingId == null || existingId == 0L) {
        noteDao.insertNote(
          VaultNoteEntity(
            vaultScope = scope,
            title = title.trim(),
            content = content,
            isPinned = isPinned,
            updatedAt = now,
          )
        )
      } else {
        noteDao.updateNote(
          VaultNoteEntity(
            id = existingId,
            vaultScope = scope,
            title = title.trim(),
            content = content,
            isPinned = isPinned,
            updatedAt = now,
          )
        )
      }
    }

  suspend fun deleteNote(id: Long) = withContext(Dispatchers.IO) { noteDao.deleteNoteById(id) }

  fun clearSensitiveCaches() {
    thumbCache.evictAll()
    fullImageCache.evictAll()
    clearStreamCache()
    clearShareCache()
    VaultCrypto.clearSessionKey()
  }

  fun clearStreamCache() {
    streamCacheDir.listFiles()?.forEach { it.delete() }
  }

  private fun clearShareCache() {
    shareCacheDir.listFiles()?.forEach { it.delete() }
  }

  private fun resolveDisplayName(uri: Uri, isVideo: Boolean): String {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
      cursor ->
      if (cursor.moveToFirst()) {
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0) {
          val name = cursor.getString(idx)
          if (!name.isNullOrBlank()) return name
        }
      }
    }
    val stamp = System.currentTimeMillis()
    return if (isVideo) "VID_$stamp.mp4" else "IMG_$stamp.jpg"
  }

  private fun extensionFromMime(mimeType: String, isVideo: Boolean): String {
    val sub = mimeType.substringAfter('/', "").lowercase()
    return when (sub) {
      "jpeg",
      "jpg" -> "jpg"
      "png" -> "png"
      "webp" -> "webp"
      "gif" -> "gif"
      "heic" -> "heic"
      "mp4" -> "mp4"
      "webm" -> "webm"
      "3gpp" -> "3gp"
      "quicktime" -> "mov"
      "x-matroska" -> "mkv"
      else -> if (isVideo) "mp4" else "jpg"
    }
  }
}
