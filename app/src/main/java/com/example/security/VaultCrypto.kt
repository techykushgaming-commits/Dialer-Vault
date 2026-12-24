package com.example.security

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

/**
 * Hardware-backed AndroidKeyStore AES-256-GCM encryption utility for vault files
 * and salted PBKDF2-HMAC-SHA256 hashing for passcodes & recovery answers.
 */
object VaultCrypto {
  private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
  private const val KEY_ALIAS = "dialer_vault_master_key_v1"
  private const val TRANSFORMATION = "AES/GCM/NoPadding"
  private const val GCM_IV_LENGTH = 12
  private const val GCM_TAG_LENGTH_BITS = 128
  private const val IO_BUFFER_SIZE = 64 * 1024
  private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
  private const val PBKDF2_ITERATIONS = 100_000
  private const val PBKDF2_KEY_BITS = 256

  private val secureRandom = SecureRandom()

  @Synchronized
  private fun getOrCreateMasterKey(): SecretKey {
    val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
    val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
    if (existing != null) return existing.secretKey

    val keyGenerator =
      KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
    val spec =
      KeyGenParameterSpec.Builder(
          KEY_ALIAS,
          KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .setKeySize(256)
        .build()
    keyGenerator.init(spec)
    return keyGenerator.generateKey()
  }

  fun encryptStreamToFile(inputStream: InputStream, destinationFile: File): Long {
    destinationFile.parentFile?.mkdirs()
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
    val iv = cipher.iv
    var totalPlainBytes = 0L

    FileOutputStream(destinationFile).use { fos ->
      fos.write(iv)
      CipherOutputStream(fos, cipher).use { cos ->
        val buffer = ByteArray(IO_BUFFER_SIZE)
        while (true) {
          val read = inputStream.read(buffer)
          if (read <= 0) break
          cos.write(buffer, 0, read)
          totalPlainBytes += read
        }
        cos.flush()
      }
    }
    return totalPlainBytes
  }

  fun encryptBytesToFile(bytes: ByteArray, destinationFile: File) {
    destinationFile.parentFile?.mkdirs()
    val cipher = Cipher.getInstance(TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
    val iv = cipher.iv
    FileOutputStream(destinationFile).use { fos ->
      fos.write(iv)
      CipherOutputStream(fos, cipher).use { cos ->
        cos.write(bytes)
        cos.flush()
      }
    }
  }

  fun decryptFileToBytes(encryptedFile: File): ByteArray? {
    if (!encryptedFile.exists() || encryptedFile.length() <= GCM_IV_LENGTH) return null
    return try {
      FileInputStream(encryptedFile).use { fis ->
        val iv = ByteArray(GCM_IV_LENGTH)
        val ivRead = readFully(fis, iv)
        if (ivRead != GCM_IV_LENGTH) return null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
          Cipher.DECRYPT_MODE,
          getOrCreateMasterKey(),
          GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv),
        )
        CipherInputStream(fis, cipher).use { cis -> cis.readBytes() }
      }
    } catch (_: Exception) {
      null
    }
  }

  fun decryptFileToFile(encryptedFile: File, destinationFile: File): Boolean {
    if (!encryptedFile.exists() || encryptedFile.length() <= GCM_IV_LENGTH) return false
    destinationFile.parentFile?.mkdirs()
    return try {
      FileInputStream(encryptedFile).use { fis ->
        val iv = ByteArray(GCM_IV_LENGTH)
        if (readFully(fis, iv) != GCM_IV_LENGTH) return false
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(
          Cipher.DECRYPT_MODE,
          getOrCreateMasterKey(),
          GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv),
        )
        CipherInputStream(fis, cipher).use { cis ->
          FileOutputStream(destinationFile).use { fos ->
            val buffer = ByteArray(IO_BUFFER_SIZE)
            while (true) {
              val read = cis.read(buffer)
              if (read <= 0) break
              fos.write(buffer, 0, read)
            }
            fos.flush()
          }
        }
      }
      true
    } catch (_: Exception) {
      destinationFile.delete()
      false
    }
  }

  fun generateImageThumbnail(
    context: Context,
    uri: Uri,
    maxDimension: Int = 420,
  ): Triple<ByteArray?, Int, Int> {
    return try {
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
      }
      val origW = bounds.outWidth.coerceAtLeast(0)
      val origH = bounds.outHeight.coerceAtLeast(0)

      var sampleSize = 1
      while (origW / sampleSize > maxDimension * 2 || origH / sampleSize > maxDimension * 2) {
        sampleSize *= 2
      }

      val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
      val decoded =
        context.contentResolver.openInputStream(uri)?.use { stream ->
          BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return Triple(null, origW, origH)

      val scaled = scaleBitmapDown(decoded, maxDimension)
      val out = ByteArrayOutputStream()
      scaled.compress(Bitmap.CompressFormat.JPEG, 78, out)
      if (scaled !== decoded) scaled.recycle()
      decoded.recycle()
      Triple(out.toByteArray(), origW, origH)
    } catch (_: Exception) {
      Triple(null, 0, 0)
    }
  }

  data class VideoMeta(
    val thumbnailBytes: ByteArray?,
    val durationMs: Long,
    val width: Int,
    val height: Int,
  )

  fun extractVideoMeta(context: Context, uri: Uri, maxDimension: Int = 420): VideoMeta {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(context, uri)
      val duration =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
          ?: 0L
      val width =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull()
          ?: 0
      val height =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull()
          ?: 0
      val frame =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
          retriever.getScaledFrameAtTime(
            0L,
            MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
            maxDimension,
            maxDimension,
          )
        } else {
          retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        }
      val thumbBytes =
        frame?.let { bmp ->
          val scaled = scaleBitmapDown(bmp, maxDimension)
          val out = ByteArrayOutputStream()
          scaled.compress(Bitmap.CompressFormat.JPEG, 76, out)
          if (scaled !== bmp) scaled.recycle()
          bmp.recycle()
          out.toByteArray()
        }
      VideoMeta(thumbBytes, duration, width, height)
    } catch (_: Exception) {
      VideoMeta(null, 0L, 0, 0)
    } finally {
      try {
        retriever.release()
      } catch (_: Exception) {
        // Ignore release errors
      }
    }
  }

  private fun scaleBitmapDown(source: Bitmap, maxDimension: Int): Bitmap {
    val largest = maxOf(source.width, source.height)
    if (largest <= maxDimension || largest <= 0) return source
    val ratio = maxDimension.toFloat() / largest.toFloat()
    val w = (source.width * ratio).toInt().coerceAtLeast(1)
    val h = (source.height * ratio).toInt().coerceAtLeast(1)
    return Bitmap.createScaledBitmap(source, w, h, true)
  }

  private fun readFully(stream: InputStream, buffer: ByteArray): Int {
    var total = 0
    while (total < buffer.size) {
      val read = stream.read(buffer, total, buffer.size - total)
      if (read < 0) break
      total += read
    }
    return total
  }

  fun hashSecret(secret: String): String {
    val salt = ByteArray(16)
    secureRandom.nextBytes(salt)
    val derived = deriveKey(secret, salt)
    val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
    val hashB64 = Base64.encodeToString(derived, Base64.NO_WRAP)
    return "$saltB64:$hashB64"
  }

  fun verifySecret(candidate: String, stored: String?): Boolean {
    if (stored.isNullOrBlank()) return false
    val parts = stored.split(":")
    if (parts.size != 2) return false
    return try {
      val salt = Base64.decode(parts[0], Base64.NO_WRAP)
      val expected = Base64.decode(parts[1], Base64.NO_WRAP)
      val actual = deriveKey(candidate, salt)
      MessageDigest.isEqual(expected, actual)
    } catch (_: Exception) {
      false
    }
  }

  private fun deriveKey(secret: String, salt: ByteArray): ByteArray {
    val spec = PBEKeySpec(secret.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
    return SecretKeyFactory.getInstance(PBKDF2_ALGORITHM).generateSecret(spec).encoded
  }
}
