package com.example.backup

import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.common.api.Scope
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONArray
import org.json.JSONObject

data class DriveBackupFile(
  val id: String,
  val name: String,
  val sizeBytes: Long,
  val modifiedTimeMs: Long,
)

class DriveAuthExpiredException(message: String) : IOException(message)

/**
 * Direct Google Drive v3 REST client strictly scoped to `drive.file` (app-created files only)
 * and `userinfo.email` for displaying the connected account.
 *
 * Uses Google Identity Services AuthorizationClient for short-lived in-memory OAuth tokens —
 * no client secrets or tokens are ever hardcoded or persisted to disk.
 */
object GoogleDriveBackupClient {
  private const val SCOPE_DRIVE_FILE = "https://www.googleapis.com/auth/drive.file"
  private const val SCOPE_USER_EMAIL = "https://www.googleapis.com/auth/userinfo.email"
  private const val BACKUP_FOLDER_NAME = "Dialer Vault Backups"
  private const val FOLDER_MIME_TYPE = "application/vnd.google-apps.folder"
  private const val BACKUP_MIME_TYPE = "application/octet-stream"
  private const val DRIVE_API_HOST = "www.googleapis.com"
  private const val DRIVE_FILES_URL = "https://www.googleapis.com/drive/v3/files"
  private const val DRIVE_UPLOAD_URL = "https://www.googleapis.com/upload/drive/v3/files"
  private const val USER_INFO_URL = "https://www.googleapis.com/oauth2/v2/userinfo"
  private const val IO_BUFFER_SIZE = 64 * 1024

  private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
  private val DRIVE_ID_REGEX = Regex("^[A-Za-z0-9_-]{8,128}$")

  private val httpClient: OkHttpClient =
    OkHttpClient.Builder()
      .connectTimeout(30, TimeUnit.SECONDS)
      .readTimeout(120, TimeUnit.SECONDS)
      .writeTimeout(120, TimeUnit.SECONDS)
      .followRedirects(false)
      .followSslRedirects(false)
      .build()

  val requiredScopes: List<Scope> = listOf(Scope(SCOPE_DRIVE_FILE), Scope(SCOPE_USER_EMAIL))

  fun buildAuthorizationRequest(): AuthorizationRequest =
    AuthorizationRequest.builder()
      .setRequestedScopes(requiredScopes)
      .build()

  suspend fun fetchAccountEmail(accessToken: String): String? =
    withContext(Dispatchers.IO) {
      val request =
        Request.Builder()
          .url(USER_INFO_URL)
          .header("Authorization", "Bearer $accessToken")
          .get()
          .build()
      httpClient.newCall(request).execute().use { response ->
        if (!response.isSuccessful) return@withContext null
        val body = response.body?.string().orEmpty()
        try {
          JSONObject(body).optString("email").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
          null
        }
      }
    }

  suspend fun listBackups(accessToken: String): List<DriveBackupFile> =
    withContext(Dispatchers.IO) {
      val folderId = findBackupFolderId(accessToken) ?: return@withContext emptyList()
      val query =
        "'${escapeDriveQueryValue(folderId)}' in parents and trashed = false and name contains '.${VaultBackupManager.BACKUP_EXTENSION}'"
      val url =
        DRIVE_FILES_URL.toHttpUrl()
          .newBuilder()
          .addQueryParameter("q", query)
          .addQueryParameter("fields", "files(id,name,size,modifiedTime)")
          .addQueryParameter("orderBy", "modifiedTime desc")
          .addQueryParameter("pageSize", "50")
          .addQueryParameter("spaces", "drive")
          .build()

      val request =
        Request.Builder()
          .url(url)
          .header("Authorization", "Bearer $accessToken")
          .get()
          .build()

      httpClient.newCall(request).execute().use { response ->
        checkAuthOrThrow(response.code, response.message)
        if (!response.isSuccessful) {
          throw IOException("Could not load backups from Google Drive (${response.code}).")
        }
        val body = response.body?.string().orEmpty()
        val filesArray =
          try {
            JSONObject(body).optJSONArray("files") ?: JSONArray()
          } catch (_: Exception) {
            JSONArray()
          }
        buildList {
          for (i in 0 until filesArray.length()) {
            val obj = filesArray.optJSONObject(i) ?: continue
            val id = obj.optString("id")
            val name = obj.optString("name")
            if (!DRIVE_ID_REGEX.matches(id) || name.isBlank()) continue
            val size = obj.optString("size").toLongOrNull() ?: 0L
            val modifiedMs = parseRfc3339Millis(obj.optString("modifiedTime"))
            add(
              DriveBackupFile(
                id = id,
                name = name,
                sizeBytes = size,
                modifiedTimeMs = modifiedMs,
              )
            )
          }
        }
      }
    }

  suspend fun uploadEncryptedBackup(
    accessToken: String,
    sourceFile: File,
    fileName: String,
    onProgress: (uploadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
  ): DriveBackupFile =
    withContext(Dispatchers.IO) {
      val totalBytes = sourceFile.length().coerceAtLeast(1L)
      val folderId = findOrCreateBackupFolder(accessToken)

      // Step 1: Start resumable upload session
      val metadataJson =
        JSONObject()
          .put("name", fileName)
          .put("parents", JSONArray().put(folderId))
          .put("mimeType", BACKUP_MIME_TYPE)

      val initUrl =
        DRIVE_UPLOAD_URL.toHttpUrl()
          .newBuilder()
          .addQueryParameter("uploadType", "resumable")
          .addQueryParameter("fields", "id,name,size,modifiedTime")
          .build()

      val initRequest =
        Request.Builder()
          .url(initUrl)
          .header("Authorization", "Bearer $accessToken")
          .header("X-Upload-Content-Type", BACKUP_MIME_TYPE)
          .header("X-Upload-Content-Length", totalBytes.toString())
          .post(metadataJson.toString().toRequestBody(JSON_MEDIA_TYPE))
          .build()

      val sessionUrl =
        httpClient.newCall(initRequest).execute().use { response ->
          checkAuthOrThrow(response.code, response.message)
          if (!response.isSuccessful) {
            throw IOException("Failed to start Google Drive upload (${response.code}).")
          }
          val location = response.header("Location")
            ?: throw IOException("Google Drive did not return an upload URL.")
          val parsed = location.toHttpUrl()
          if (parsed.scheme != "https" || parsed.host != DRIVE_API_HOST) {
            throw IOException("Unexpected upload host returned by Google Drive.")
          }
          parsed
        }

      // Step 2: Stream encrypted archive bytes directly to the resumable session
      val streamingBody =
        object : RequestBody() {
          override fun contentType() = BACKUP_MIME_TYPE.toMediaType()

          override fun contentLength(): Long = totalBytes

          override fun writeTo(sink: BufferedSink) {
            val buffer = ByteArray(IO_BUFFER_SIZE)
            var uploaded = 0L
            FileInputStream(sourceFile).use { input ->
              while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                sink.write(buffer, 0, read)
                uploaded += read
                onProgress(uploaded, totalBytes)
              }
            }
          }
        }

      val uploadRequest =
        Request.Builder()
          .url(sessionUrl)
          .header("Authorization", "Bearer $accessToken")
          .put(streamingBody)
          .build()

      httpClient.newCall(uploadRequest).execute().use { response ->
        checkAuthOrThrow(response.code, response.message)
        if (!response.isSuccessful) {
          throw IOException("Google Drive upload failed (${response.code}).")
        }
        val body = response.body?.string().orEmpty()
        val obj = JSONObject(body)
        DriveBackupFile(
          id = obj.optString("id"),
          name = obj.optString("name", fileName),
          sizeBytes = obj.optString("size").toLongOrNull() ?: totalBytes,
          modifiedTimeMs = parseRfc3339Millis(obj.optString("modifiedTime")),
        )
      }
    }

  suspend fun downloadBackup(
    accessToken: String,
    fileId: String,
    targetFile: File,
    expectedSizeBytes: Long = 0L,
    onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
  ): Unit =
    withContext(Dispatchers.IO) {
      requireValidDriveId(fileId)
      val url =
        DRIVE_FILES_URL.toHttpUrl()
          .newBuilder()
          .addPathSegment(fileId)
          .addQueryParameter("alt", "media")
          .build()

      val request =
        Request.Builder()
          .url(url)
          .header("Authorization", "Bearer $accessToken")
          .get()
          .build()

      httpClient.newCall(request).execute().use { response ->
        checkAuthOrThrow(response.code, response.message)
        if (!response.isSuccessful) {
          throw IOException("Could not download backup from Google Drive (${response.code}).")
        }
        val body = response.body ?: throw IOException("Empty response from Google Drive.")
        val total =
          body.contentLength().takeIf { it > 0L } ?: expectedSizeBytes.coerceAtLeast(1L)
        var downloaded = 0L
        val buffer = ByteArray(IO_BUFFER_SIZE)
        body.byteStream().use { input ->
          FileOutputStream(targetFile).use { output ->
            while (true) {
              val read = input.read(buffer)
              if (read < 0) break
              output.write(buffer, 0, read)
              downloaded += read
              onProgress(downloaded, total)
            }
            output.flush()
          }
        }
      }
    }

  suspend fun deleteBackup(accessToken: String, fileId: String): Boolean =
    withContext(Dispatchers.IO) {
      requireValidDriveId(fileId)
      val url =
        DRIVE_FILES_URL.toHttpUrl()
          .newBuilder()
          .addPathSegment(fileId)
          .build()

      val request =
        Request.Builder()
          .url(url)
          .header("Authorization", "Bearer $accessToken")
          .delete()
          .build()

      httpClient.newCall(request).execute().use { response ->
        checkAuthOrThrow(response.code, response.message)
        response.isSuccessful || response.code == 404
      }
    }

  private fun findBackupFolderId(accessToken: String): String? {
    val query =
      "name = '${escapeDriveQueryValue(BACKUP_FOLDER_NAME)}' and mimeType = '$FOLDER_MIME_TYPE' and trashed = false"
    val url =
      DRIVE_FILES_URL.toHttpUrl()
        .newBuilder()
        .addQueryParameter("q", query)
        .addQueryParameter("fields", "files(id,name)")
        .addQueryParameter("pageSize", "1")
        .addQueryParameter("spaces", "drive")
        .build()

    val request =
      Request.Builder()
        .url(url)
        .header("Authorization", "Bearer $accessToken")
        .get()
        .build()

    httpClient.newCall(request).execute().use { response ->
      checkAuthOrThrow(response.code, response.message)
      if (!response.isSuccessful) return null
      val body = response.body?.string().orEmpty()
      val files = JSONObject(body).optJSONArray("files") ?: return null
      val id = files.optJSONObject(0)?.optString("id").orEmpty()
      return id.takeIf { DRIVE_ID_REGEX.matches(it) }
    }
  }

  private fun findOrCreateBackupFolder(accessToken: String): String {
    findBackupFolderId(accessToken)?.let { return it }

    val metadata =
      JSONObject()
        .put("name", BACKUP_FOLDER_NAME)
        .put("mimeType", FOLDER_MIME_TYPE)

    val url =
      DRIVE_FILES_URL.toHttpUrl()
        .newBuilder()
        .addQueryParameter("fields", "id")
        .build()

    val request =
      Request.Builder()
        .url(url)
        .header("Authorization", "Bearer $accessToken")
        .post(metadata.toString().toRequestBody(JSON_MEDIA_TYPE))
        .build()

    httpClient.newCall(request).execute().use { response ->
      checkAuthOrThrow(response.code, response.message)
      if (!response.isSuccessful) {
        throw IOException("Could not create backup folder in Google Drive (${response.code}).")
      }
      val body = response.body?.string().orEmpty()
      val id = JSONObject(body).optString("id")
      requireValidDriveId(id)
      return id
    }
  }

  private fun checkAuthOrThrow(code: Int, message: String) {
    if (code == 401) {
      throw DriveAuthExpiredException("Google Drive session expired ($message). Please reconnect.")
    }
  }

  private fun requireValidDriveId(id: String) {
    if (!DRIVE_ID_REGEX.matches(id)) {
      throw IllegalArgumentException("Invalid Google Drive file identifier.")
    }
  }

  private fun escapeDriveQueryValue(value: String): String =
    value.replace("\\", "\\\\").replace("'", "\\'")

  private fun parseRfc3339Millis(raw: String): Long {
    if (raw.isBlank()) return 0L
    val patterns =
      listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSX",
        "yyyy-MM-dd'T'HH:mm:ssX",
      )
    for (pattern in patterns) {
      try {
        val sdf = SimpleDateFormat(pattern, Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.parse(raw)?.time ?: continue
      } catch (_: Exception) {
        // Try next pattern
      }
    }
    return 0L
  }
}
