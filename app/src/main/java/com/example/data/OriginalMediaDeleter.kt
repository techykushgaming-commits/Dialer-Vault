package com.example.data

import android.app.RecoverableSecurityException
import android.content.ContentUris
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Result of attempting to permanently remove imported source files from the device
 * without requesting broad storage permissions.
 */
data class DeleteOriginalsResult(
  val deletedDirectlyCount: Int,
  val pendingIntentSender: IntentSender?,
  val pendingDeleteCount: Int,
  val failedCount: Int,
)

/**
 * Permanently deletes original device copies of files that have already been encrypted
 * and saved inside the vault.
 *
 * Uses zero broad storage permissions:
 * - For SAF documents (e.g. Downloads / SD card / Internal storage), deletes directly
 *   via [DocumentsContract.deleteDocument].
 * - For MediaStore / MediaDocumentsProvider items on Android 11+ (API 30+), creates a
 *   single batched [MediaStore.createDeleteRequest] system confirmation dialog that
 *   permanently removes the originals (bypassing the gallery Trash).
 */
object OriginalMediaDeleter {
  private const val AUTHORITY_MEDIA_DOCUMENTS = "com.android.providers.media.documents"
  private const val AUTHORITY_MEDIA_STORE = "media"

  suspend fun deleteOriginals(context: Context, uris: List<Uri>): DeleteOriginalsResult =
    withContext(Dispatchers.IO) {
      if (uris.isEmpty()) {
        return@withContext DeleteOriginalsResult(0, null, 0, 0)
      }

      val resolver = context.contentResolver
      var deletedDirectly = 0
      var failed = 0
      val mediaStoreUris = mutableListOf<Uri>()

      for (uri in uris.distinct()) {
        val isMediaDocument = uri.authority == AUTHORITY_MEDIA_DOCUMENTS
        val isMediaStoreUri = uri.authority == AUTHORITY_MEDIA_STORE

        if (isMediaDocument || isMediaStoreUri) {
          val resolved = resolveMediaStoreUri(context, uri)
          if (resolved != null) {
            mediaStoreUris.add(resolved)
          } else if (tryDirectDocumentDelete(context, uri)) {
            deletedDirectly++
          } else {
            failed++
          }
          continue
        }

        // Non-MediaStore SAF document (Downloads, SD card, external storage folder, etc.)
        if (tryDirectDocumentDelete(context, uri)) {
          deletedDirectly++
          continue
        }

        // Fallback: check if the document maps to a MediaStore entry we can delete via system prompt
        val fallbackMediaUri = resolveMediaStoreUri(context, uri)
        if (fallbackMediaUri != null) {
          mediaStoreUris.add(fallbackMediaUri)
        } else {
          failed++
        }
      }

      if (mediaStoreUris.isEmpty()) {
        return@withContext DeleteOriginalsResult(deletedDirectly, null, 0, failed)
      }

      val distinctMediaUris = mediaStoreUris.distinct()
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        return@withContext try {
          val intentSender = MediaStore.createDeleteRequest(resolver, distinctMediaUris).intentSender
          DeleteOriginalsResult(
            deletedDirectlyCount = deletedDirectly,
            pendingIntentSender = intentSender,
            pendingDeleteCount = distinctMediaUris.size,
            failedCount = failed,
          )
        } catch (_: Exception) {
          // If batch fails (e.g. mixed/invalid URI), try per-item delete silently where allowed
          var extraDeleted = 0
          var extraFailed = 0
          for (mediaUri in distinctMediaUris) {
            if (tryDirectMediaDelete(context, mediaUri)) extraDeleted++ else extraFailed++
          }
          DeleteOriginalsResult(deletedDirectly + extraDeleted, null, 0, failed + extraFailed)
        }
      }

      // Android 10 (API 29) and below
      var recoverableSender: IntentSender? = null
      var extraDeleted = 0
      var extraFailed = 0
      for (mediaUri in distinctMediaUris) {
        try {
          val rows = resolver.delete(mediaUri, null, null)
          if (rows > 0) extraDeleted++ else extraFailed++
        } catch (e: SecurityException) {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is RecoverableSecurityException) {
            if (recoverableSender == null) {
              recoverableSender = e.userAction.actionIntent.intentSender
            } else {
              extraFailed++
            }
          } else {
            extraFailed++
          }
        } catch (_: Exception) {
          extraFailed++
        }
      }

      DeleteOriginalsResult(
        deletedDirectlyCount = deletedDirectly + extraDeleted,
        pendingIntentSender = recoverableSender,
        pendingDeleteCount = if (recoverableSender != null) 1 else 0,
        failedCount = failed + extraFailed,
      )
    }

  private fun tryDirectDocumentDelete(context: Context, uri: Uri): Boolean {
    return try {
      if (DocumentsContract.isDocumentUri(context, uri)) {
        DocumentsContract.deleteDocument(context.contentResolver, uri)
      } else {
        false
      }
    } catch (_: Exception) {
      false
    }
  }

  private fun tryDirectMediaDelete(context: Context, uri: Uri): Boolean {
    return try {
      context.contentResolver.delete(uri, null, null) > 0
    } catch (_: Exception) {
      false
    }
  }

  private fun resolveMediaStoreUri(context: Context, uri: Uri): Uri? {
    if (uri.authority == AUTHORITY_MEDIA_STORE) {
      val path = uri.path.orEmpty()
      // Ignore transient Photo Picker virtual paths that MediaStore.createDeleteRequest rejects
      return if (path.startsWith("/picker")) null else uri
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      try {
        MediaStore.getMediaUri(context, uri)?.let { return it }
      } catch (_: Exception) {
        // Fall through to document ID parsing
      }
    }

    if (uri.authority == AUTHORITY_MEDIA_DOCUMENTS && DocumentsContract.isDocumentUri(context, uri)) {
      return try {
        val docId = DocumentsContract.getDocumentId(uri)
        val parts = docId.split(':')
        if (parts.size == 2) {
          val type = parts[0]
          val id = parts[1].toLongOrNull() ?: return null
          val base =
            when (type) {
              "image" -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
              "video" -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
              "audio" -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
              else -> MediaStore.Files.getContentUri("external")
            }
          ContentUris.withAppendedId(base, id)
        } else {
          null
        }
      } catch (_: Exception) {
        null
      }
    }

    return null
  }
}
