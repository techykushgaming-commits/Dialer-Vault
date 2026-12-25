package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.LruCache
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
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

enum class VaultMediaKind {
  VIDEO,
  IMAGE,
  AUDIO,
  FILE,
}

fun VaultMediaEntity.mediaKind(): VaultMediaKind =
  when {
    isVideo || mimeType.startsWith("video/", ignoreCase = true) -> VaultMediaKind.VIDEO
    mimeType.startsWith("image/", ignoreCase = true) -> VaultMediaKind.IMAGE
    mimeType.startsWith("audio/", ignoreCase = true) -> VaultMediaKind.AUDIO
    else -> VaultMediaKind.FILE
  }

data class ImportResult(
  val importedCount: Int,
  val importedUris: List<Uri>,
)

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
  private val editCacheDir: File = File(context.cacheDir, "edit").apply { mkdirs() }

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

  suspend fun importMediaUris(uris: List<Uri>, scope: String, targetAlbumId: Long?): ImportResult =
    withContext(Dispatchers.IO) {
      val importedUris = mutableListOf<Uri>()
      val resolver = context.contentResolver
      for (uri in uris) {
        var encryptedFile: File? = null
        var encryptedThumbFile: File? = null
        try {
          val rawName = queryOpenableDisplayName(uri)
          val guessedExt = rawName?.substringAfterLast('.', "")?.lowercase().orEmpty()
          val mimeFromExt =
            if (guessedExt.isNotEmpty()) {
              MimeTypeMap.getSingleton().getMimeTypeFromExtension(guessedExt)
            } else {
              null
            }
          val resolvedMime =
            resolver.getType(uri)?.takeIf { it.isNotBlank() && it != "*/*" }
              ?: mimeFromExt
              ?: "application/octet-stream"
          val kind = classifyMime(resolvedMime)
          val isVideo = kind == VaultMediaKind.VIDEO
          val displayName = rawName?.takeIf { it.isNotBlank() } ?: fallbackDisplayName(kind, resolvedMime)
          val idToken = UUID.randomUUID().toString()
          val mediaFile = File(mediaDir, "$idToken.vlt")
          val thumbFile = File(thumbsDir, "$idToken.tmb")
          encryptedFile = mediaFile
          encryptedThumbFile = thumbFile

          val sizeBytes =
            resolver.openInputStream(uri)?.use { stream ->
              VaultCrypto.encryptStreamToFile(stream, mediaFile)
            } ?: continue

          var thumbPath: String? = null
          var durationMs = 0L
          var width = 0
          var height = 0

          when (kind) {
            VaultMediaKind.VIDEO -> {
              val meta = VaultCrypto.extractVideoMeta(context, uri)
              durationMs = meta.durationMs
              width = meta.width
              height = meta.height
              meta.thumbnailBytes?.let { bytes ->
                VaultCrypto.encryptBytesToFile(bytes, thumbFile)
                thumbPath = thumbFile.absolutePath
              }
            }
            VaultMediaKind.IMAGE -> {
              val (thumbBytes, origW, origH) = VaultCrypto.generateImageThumbnail(context, uri)
              width = origW
              height = origH
              thumbBytes?.let { bytes ->
                VaultCrypto.encryptBytesToFile(bytes, thumbFile)
                thumbPath = thumbFile.absolutePath
              }
            }
            VaultMediaKind.AUDIO -> {
              durationMs = extractAudioDurationMs(uri)
            }
            VaultMediaKind.FILE -> Unit
          }

          mediaDao.insertMedia(
            VaultMediaEntity(
              albumId = targetAlbumId,
              vaultScope = scope,
              displayName = displayName,
              mimeType = resolvedMime,
              isVideo = isVideo,
              encryptedFilePath = mediaFile.absolutePath,
              encryptedThumbPath = thumbPath,
              fileSizeBytes = sizeBytes,
              durationMs = durationMs,
              width = width,
              height = height,
            )
          )
          importedUris.add(uri)
        } catch (_: Exception) {
          // Clean up any partial encrypted files so originals are never deleted for failed items
          encryptedFile?.delete()
          encryptedThumbFile?.delete()
        }
      }
      ImportResult(importedCount = importedUris.size, importedUris = importedUris)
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
      val ext = resolveExtension(item)
      val tempFile = File(streamCacheDir, "play_${item.id}.$ext")
      val ok = VaultCrypto.decryptFileToFile(encryptedFile, tempFile)
      if (ok) VideoPlaybackSource.LegacyTempFile(tempFile) else null
    }

  suspend fun createShareUri(item: VaultMediaEntity): Uri? =
    withContext(Dispatchers.IO) {
      clearShareCache()
      val ext = resolveExtension(item)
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
        val kind = item.mediaKind()
        val ext = resolveExtension(item)
        val fileName =
          if (item.displayName.contains('.')) item.displayName else "${item.displayName}.$ext"
        val encryptedFile = File(item.encryptedFilePath)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          val (collection, relPath) =
            when (kind) {
              VaultMediaKind.VIDEO ->
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
                  "${Environment.DIRECTORY_MOVIES}/Restored"
              VaultMediaKind.IMAGE ->
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
                  "${Environment.DIRECTORY_PICTURES}/Restored"
              VaultMediaKind.AUDIO ->
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
                  "${Environment.DIRECTORY_MUSIC}/Restored"
              VaultMediaKind.FILE ->
                MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
                  "${Environment.DIRECTORY_DOWNLOADS}/Restored"
            }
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
          val dirType =
            when (kind) {
              VaultMediaKind.VIDEO -> Environment.DIRECTORY_MOVIES
              VaultMediaKind.IMAGE -> Environment.DIRECTORY_PICTURES
              VaultMediaKind.AUDIO -> Environment.DIRECTORY_MUSIC
              VaultMediaKind.FILE -> Environment.DIRECTORY_DOWNLOADS
            }
          val dir = context.getExternalFilesDir(dirType) ?: return@withContext false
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

  suspend fun saveEditedPhoto(
    original: VaultMediaEntity,
    editedBitmap: Bitmap,
    replaceOriginal: Boolean,
  ): VaultMediaEntity? =
    withContext(Dispatchers.IO) {
      val idToken = UUID.randomUUID().toString()
      val newMediaFile = File(mediaDir, "$idToken.vlt")
      val newThumbFile = File(thumbsDir, "$idToken.tmb")
      try {
        val fullStream = ByteArrayOutputStream()
        editedBitmap.compress(Bitmap.CompressFormat.JPEG, 92, fullStream)
        val fullBytes = fullStream.toByteArray()
        VaultCrypto.encryptBytesToFile(fullBytes, newMediaFile)

        val thumbBitmap = scaleDownBitmap(editedBitmap, 384)
        val thumbStream = ByteArrayOutputStream()
        thumbBitmap.compress(Bitmap.CompressFormat.JPEG, 82, thumbStream)
        VaultCrypto.encryptBytesToFile(thumbStream.toByteArray(), newThumbFile)
        if (thumbBitmap !== editedBitmap) thumbBitmap.recycle()

        val resultEntity =
          if (replaceOriginal) {
            val updated =
              original.copy(
                mimeType = "image/jpeg",
                isVideo = false,
                encryptedFilePath = newMediaFile.absolutePath,
                encryptedThumbPath = newThumbFile.absolutePath,
                fileSizeBytes = fullBytes.size.toLong(),
                width = editedBitmap.width,
                height = editedBitmap.height,
              )
            mediaDao.updateMedia(updated)
            fullImageCache.remove(original.encryptedFilePath)
            File(original.encryptedFilePath).delete()
            original.encryptedThumbPath?.let { path ->
              thumbCache.remove(path)
              File(path).delete()
            }
            updated
          } else {
            val baseName = original.displayName.substringBeforeLast('.').ifBlank { "photo" }
            val copyEntity =
              VaultMediaEntity(
                albumId = original.albumId,
                vaultScope = original.vaultScope,
                displayName = "${baseName}_edited.jpg",
                mimeType = "image/jpeg",
                isVideo = false,
                encryptedFilePath = newMediaFile.absolutePath,
                encryptedThumbPath = newThumbFile.absolutePath,
                fileSizeBytes = fullBytes.size.toLong(),
                width = editedBitmap.width,
                height = editedBitmap.height,
              )
            val newId = mediaDao.insertMedia(copyEntity)
            copyEntity.copy(id = newId)
          }
        resultEntity
      } catch (_: Exception) {
        newMediaFile.delete()
        newThumbFile.delete()
        null
      }
    }

  suspend fun saveTrimmedVideo(
    original: VaultMediaEntity,
    startMs: Long,
    endMs: Long,
    muteAudio: Boolean,
    replaceOriginal: Boolean,
  ): VaultMediaEntity? =
    withContext(Dispatchers.IO) {
      val idToken = UUID.randomUUID().toString()
      val ext = resolveExtension(original)
      val tempInput = File(editCacheDir, "in_$idToken.$ext")
      val tempOutput = File(editCacheDir, "out_$idToken.mp4")
      val newMediaFile = File(mediaDir, "$idToken.vlt")
      val newThumbFile = File(thumbsDir, "$idToken.tmb")
      try {
        val decrypted = VaultCrypto.decryptFileToFile(File(original.encryptedFilePath), tempInput)
        if (!decrypted) return@withContext null

        val trimmedOk =
          trimVideoFile(
            inputFile = tempInput,
            outputFile = tempOutput,
            startUs = startMs.coerceAtLeast(0L) * 1000L,
            endUs = endMs.coerceAtLeast(startMs + 500L) * 1000L,
            muteAudio = muteAudio,
          )
        if (!trimmedOk || !tempOutput.exists() || tempOutput.length() <= 0L) {
          return@withContext null
        }

        val sizeBytes = tempOutput.inputStream().use { VaultCrypto.encryptStreamToFile(it, newMediaFile) }
        val (durationMs, width, height, thumbBytes) = extractVideoFileMeta(tempOutput)
        var thumbPath: String? = null
        thumbBytes?.let { bytes ->
          VaultCrypto.encryptBytesToFile(bytes, newThumbFile)
          thumbPath = newThumbFile.absolutePath
        }

        val resultEntity =
          if (replaceOriginal) {
            val updated =
              original.copy(
                mimeType = "video/mp4",
                isVideo = true,
                encryptedFilePath = newMediaFile.absolutePath,
                encryptedThumbPath = thumbPath,
                fileSizeBytes = sizeBytes,
                durationMs = durationMs.coerceAtLeast(endMs - startMs),
                width = width,
                height = height,
              )
            mediaDao.updateMedia(updated)
            File(original.encryptedFilePath).delete()
            original.encryptedThumbPath?.let { path ->
              thumbCache.remove(path)
              File(path).delete()
            }
            updated
          } else {
            val baseName = original.displayName.substringBeforeLast('.').ifBlank { "video" }
            val copyEntity =
              VaultMediaEntity(
                albumId = original.albumId,
                vaultScope = original.vaultScope,
                displayName = "${baseName}_trimmed.mp4",
                mimeType = "video/mp4",
                isVideo = true,
                encryptedFilePath = newMediaFile.absolutePath,
                encryptedThumbPath = thumbPath,
                fileSizeBytes = sizeBytes,
                durationMs = durationMs.coerceAtLeast(endMs - startMs),
                width = width,
                height = height,
              )
            val newId = mediaDao.insertMedia(copyEntity)
            copyEntity.copy(id = newId)
          }
        resultEntity
      } catch (_: Exception) {
        newMediaFile.delete()
        newThumbFile.delete()
        null
      } finally {
        tempInput.delete()
        tempOutput.delete()
      }
    }

  private fun scaleDownBitmap(source: Bitmap, maxDim: Int): Bitmap {
    val largest = maxOf(source.width, source.height)
    if (largest <= maxDim || largest <= 0) return source
    val ratio = maxDim.toFloat() / largest.toFloat()
    val w = (source.width * ratio).toInt().coerceAtLeast(1)
    val h = (source.height * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(source, w, h, true)
  }

  private fun trimVideoFile(
    inputFile: File,
    outputFile: File,
    startUs: Long,
    endUs: Long,
    muteAudio: Boolean,
  ): Boolean {
    val extractor = MediaExtractor()
    var muxer: MediaMuxer? = null
    return try {
      extractor.setDataSource(inputFile.absolutePath)
      val trackCount = extractor.trackCount
      val indexMap = HashMap<Int, Int>()
      var maxBufferSize = 1024 * 1024
      var videoTrackIndex = -1

      muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

      for (i in 0 until trackCount) {
        val format = extractor.getTrackFormat(i)
        val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
        val isVideoTrack = mime.startsWith("video/")
        val isAudioTrack = mime.startsWith("audio/") && !muteAudio
        if (isVideoTrack || isAudioTrack) {
          extractor.selectTrack(i)
          val dstIndex = muxer.addTrack(format)
          indexMap[i] = dstIndex
          if (isVideoTrack) videoTrackIndex = i
          if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
            maxBufferSize = maxOf(maxBufferSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
          }
        }
      }

      if (indexMap.isEmpty()) return false

      // Preserve rotation metadata from original video
      val retriever = MediaMetadataRetriever()
      try {
        retriever.setDataSource(inputFile.absolutePath)
        val rotation =
          retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
            ?.toIntOrNull() ?: 0
        if (rotation != 0) muxer.setOrientationHint(rotation)
      } catch (_: Exception) {
        // Ignore missing rotation metadata
      } finally {
        try {
          retriever.release()
        } catch (_: Exception) {
          // Ignore
        }
      }

      muxer.start()
      extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
      val buffer = ByteBuffer.allocate(maxBufferSize)
      val bufferInfo = MediaCodec.BufferInfo()
      val basePtsByTrack = HashMap<Int, Long>()
      var wroteAnySample = false

      while (true) {
        bufferInfo.offset = 0
        bufferInfo.size = extractor.readSampleData(buffer, 0)
        if (bufferInfo.size < 0) break

        val sampleTimeUs = extractor.sampleTime
        val trackIndex = extractor.sampleTrackIndex
        if (sampleTimeUs > endUs && (trackIndex == videoTrackIndex || videoTrackIndex == -1)) {
          break
        }
        val dstIndex = indexMap[trackIndex]
        if (dstIndex != null && sampleTimeUs <= endUs) {
          val basePts = basePtsByTrack.getOrPut(trackIndex) { sampleTimeUs }
          val relPts = (sampleTimeUs - basePts).coerceAtLeast(0L)
          bufferInfo.presentationTimeUs = relPts
          bufferInfo.flags =
            if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
              MediaCodec.BUFFER_FLAG_KEY_FRAME
            } else {
              0
            }
          muxer.writeSampleData(dstIndex, buffer, bufferInfo)
          wroteAnySample = true
        }
        extractor.advance()
      }
      wroteAnySample
    } catch (_: Exception) {
      false
    } finally {
      try {
        muxer?.stop()
      } catch (_: Exception) {
        // Ignore stop error on aborted mux
      }
      try {
        muxer?.release()
      } catch (_: Exception) {
        // Ignore
      }
      try {
        extractor.release()
      } catch (_: Exception) {
        // Ignore
      }
    }
  }

  private data class LocalVideoMeta(
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val thumbnailBytes: ByteArray?,
  )

  private fun extractVideoFileMeta(file: File): LocalVideoMeta {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(file.absolutePath)
      val durationMs =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
      val width =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
      val height =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
      val frame = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
      val thumbBytes =
        frame?.let { bmp ->
          val scaled = scaleDownBitmap(bmp, 384)
          val out = ByteArrayOutputStream()
          scaled.compress(Bitmap.CompressFormat.JPEG, 80, out)
          if (scaled !== bmp) scaled.recycle()
          bmp.recycle()
          out.toByteArray()
        }
      LocalVideoMeta(durationMs, width, height, thumbBytes)
    } catch (_: Exception) {
      LocalVideoMeta(0L, 0, 0, null)
    } finally {
      try {
        retriever.release()
      } catch (_: Exception) {
        // Ignore
      }
    }
  }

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
    clearEditCache()
    VaultCrypto.clearSessionKey()
  }

  fun clearStreamCache() {
    streamCacheDir.listFiles()?.forEach { it.delete() }
  }

  private fun clearShareCache() {
    shareCacheDir.listFiles()?.forEach { it.delete() }
  }

  private fun clearEditCache() {
    editCacheDir.listFiles()?.forEach { it.delete() }
  }

  suspend fun consolidateLegacyDecoyScopes() =
    withContext(Dispatchers.IO) {
      superCategoryDao.mergeLegacyDecoyScopes()
      albumDao.mergeLegacyDecoyScopes()
      mediaDao.mergeLegacyDecoyScopes()
      noteDao.mergeLegacyDecoyScopes()
    }

  private fun classifyMime(mimeType: String): VaultMediaKind =
    when {
      mimeType.startsWith("video/", ignoreCase = true) -> VaultMediaKind.VIDEO
      mimeType.startsWith("image/", ignoreCase = true) -> VaultMediaKind.IMAGE
      mimeType.startsWith("audio/", ignoreCase = true) -> VaultMediaKind.AUDIO
      else -> VaultMediaKind.FILE
    }

  private fun extractAudioDurationMs(uri: Uri): Long {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(context, uri)
      retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    } catch (_: Exception) {
      0L
    } finally {
      try {
        retriever.release()
      } catch (_: Exception) {
        // Ignore release errors
      }
    }
  }

  private fun queryOpenableDisplayName(uri: Uri): String? {
    return try {
      context.contentResolver
        .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
          if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) cursor.getString(idx)?.takeIf { it.isNotBlank() } else null
          } else {
            null
          }
        }
    } catch (_: Exception) {
      null
    }
  }

  private fun fallbackDisplayName(kind: VaultMediaKind, mimeType: String): String {
    val stamp = System.currentTimeMillis()
    val ext = extensionFromMime(mimeType, kind)
    return when (kind) {
      VaultMediaKind.VIDEO -> "VID_$stamp.$ext"
      VaultMediaKind.IMAGE -> "IMG_$stamp.$ext"
      VaultMediaKind.AUDIO -> "AUD_$stamp.$ext"
      VaultMediaKind.FILE -> "FILE_$stamp.$ext"
    }
  }

  private fun resolveExtension(item: VaultMediaEntity): String {
    val fromName =
      item.displayName
        .substringAfterLast('.', "")
        .lowercase()
        .filter { it.isLetterOrDigit() }
    if (fromName.isNotEmpty() && fromName.length <= 8) return fromName
    return extensionFromMime(item.mimeType, item.mediaKind())
  }

  private fun extensionFromMime(mimeType: String, kind: VaultMediaKind): String {
    val sub = mimeType.substringAfter('/', "").lowercase()
    return when (sub) {
      "jpeg",
      "jpg" -> "jpg"
      "png" -> "png"
      "webp" -> "webp"
      "gif" -> "gif"
      "heic" -> "heic"
      "mp4" -> if (kind == VaultMediaKind.AUDIO) "m4a" else "mp4"
      "webm" -> "webm"
      "3gpp" -> "3gp"
      "quicktime" -> "mov"
      "x-matroska" -> "mkv"
      "mpeg" -> "mp3"
      "m4a",
      "x-m4a" -> "m4a"
      "ogg" -> "ogg"
      "wav",
      "x-wav" -> "wav"
      "flac" -> "flac"
      "aac" -> "aac"
      "opus" -> "opus"
      "amr" -> "amr"
      "pdf" -> "pdf"
      "zip" -> "zip"
      "plain" -> "txt"
      "json" -> "json"
      "csv" -> "csv"
      "xml" -> "xml"
      "msword" -> "doc"
      "vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx"
      "vnd.ms-excel" -> "xls"
      "vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> "xlsx"
      "vnd.ms-powerpoint" -> "ppt"
      "vnd.openxmlformats-officedocument.presentationml.presentation" -> "pptx"
      else ->
        MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)?.takeIf { it.isNotBlank() }
          ?: when (kind) {
            VaultMediaKind.VIDEO -> "mp4"
            VaultMediaKind.IMAGE -> "jpg"
            VaultMediaKind.AUDIO -> "mp3"
            VaultMediaKind.FILE -> "bin"
          }
    }
  }
}
