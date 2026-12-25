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
import java.io.OutputStream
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
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Envelope encryption engine:
 * - Hardware-backed AndroidKeyStore AES-256-GCM master key wraps a random 256-bit DEK once.
 * - New files (VLT2 format: [4B "VLT2"][16B IV][AES-256-CTR ciphertext]) encrypt/decrypt at
 *   full CPU speed and support instant O(1) random-access video streaming via MediaDataSource.
 * - Legacy v1 files ([12B GCM IV][AndroidKeyStore AES-GCM ciphertext]) remain readable
 *   automatically via header detection with zero re-import required.
 */
object VaultCrypto {
  private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
  private const val KEY_ALIAS = "dialer_vault_master_key_v1"
  private const val GCM_TRANSFORMATION = "AES/GCM/NoPadding"
  private const val CTR_TRANSFORMATION = "AES/CTR/NoPadding"
  private const val LEGACY_GCM_IV_LENGTH = 12
  private const val GCM_TAG_LENGTH_BITS = 128
  const val VLT2_IV_LENGTH = 16
  val VLT2_MAGIC = byteArrayOf('V'.code.toByte(), 'L'.code.toByte(), 'T'.code.toByte(), '2'.code.toByte())
  const val VLT2_HEADER_SIZE = 4 + VLT2_IV_LENGTH
  private const val IO_BUFFER_SIZE = 128 * 1024
  private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
  private const val PBKDF2_ITERATIONS = 100_000
  private const val PBKDF2_KEY_BITS = 256

  private val secureRandom = SecureRandom()

  @Volatile private var prefsRef: VaultPreferences? = null
  private var cachedMasterKey: SecretKey? = null
  private var cachedDekBytes: ByteArray? = null
  private var cachedDekSpec: SecretKeySpec? = null

  fun attachPreferences(prefs: VaultPreferences) {
    prefsRef = prefs
  }

  /**
   * Pre-unwraps the hardware-wrapped DEK into memory once when the vault unlocks
   * so thumbnail grids and media open without repeated Keystore IPC stalls.
   */
  @Synchronized
  fun warmSessionKey() {
    getOrCreateSessionDek()
  }

  /** Zeroes and drops the in-memory DEK immediately when the vault locks. */
  @Synchronized
  fun clearSessionKey() {
    cachedDekBytes?.fill(0)
    cachedDekBytes = null
    cachedDekSpec = null
  }

  @Synchronized
  private fun getOrCreateMasterKey(): SecretKey {
    cachedMasterKey?.let { return it }
    val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
    val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
    if (existing != null) {
      cachedMasterKey = existing.secretKey
      return existing.secretKey
    }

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
    val generated = keyGenerator.generateKey()
    cachedMasterKey = generated
    return generated
  }

  @Synchronized
  internal fun getOrCreateSessionDek(): SecretKeySpec {
    cachedDekSpec?.let { return it }
    val prefs =
      checkNotNull(prefsRef) { "VaultCrypto.attachPreferences must be called before encryption" }
    val masterKey = getOrCreateMasterKey()

    val existingWrapped = prefs.wrappedDekBase64
    val rawDek =
      if (!existingWrapped.isNullOrBlank()) {
        unwrapDek(existingWrapped, masterKey)
      } else {
        null
      } ?: run {
        val fresh = ByteArray(32)
        secureRandom.nextBytes(fresh)
        prefs.wrappedDekBase64 = wrapDek(fresh, masterKey)
        fresh
      }

    cachedDekBytes = rawDek
    val keySpec = SecretKeySpec(rawDek, "AES")
    cachedDekSpec = keySpec
    return keySpec
  }

  private fun wrapDek(rawDek: ByteArray, masterKey: SecretKey): String {
    val cipher = Cipher.getInstance(GCM_TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, masterKey)
    val iv = cipher.iv
    val ciphertext = cipher.doFinal(rawDek)
    val blob = ByteArray(iv.size + ciphertext.size)
    System.arraycopy(iv, 0, blob, 0, iv.size)
    System.arraycopy(ciphertext, 0, blob, iv.size, ciphertext.size)
    return Base64.encodeToString(blob, Base64.NO_WRAP)
  }

  private fun unwrapDek(wrappedB64: String, masterKey: SecretKey): ByteArray? {
    return try {
      val blob = Base64.decode(wrappedB64, Base64.NO_WRAP)
      if (blob.size <= LEGACY_GCM_IV_LENGTH) return null
      val iv = blob.copyOfRange(0, LEGACY_GCM_IV_LENGTH)
      val ciphertext = blob.copyOfRange(LEGACY_GCM_IV_LENGTH, blob.size)
      val cipher = Cipher.getInstance(GCM_TRANSFORMATION)
      cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
      cipher.doFinal(ciphertext)
    } catch (_: Exception) {
      null
    }
  }

  /** Encrypts short metadata text using the hardware-backed Android Keystore master key. */
  fun encryptTextWithMasterKey(plaintext: String): String {
    val cipher = Cipher.getInstance(GCM_TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
    val iv = cipher.iv
    val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
    val blob = ByteArray(iv.size + ciphertext.size)
    System.arraycopy(iv, 0, blob, 0, iv.size)
    System.arraycopy(ciphertext, 0, blob, iv.size, ciphertext.size)
    return Base64.encodeToString(blob, Base64.NO_WRAP)
  }

  /** Decrypts metadata text encrypted by [encryptTextWithMasterKey]. */
  fun decryptTextWithMasterKey(encoded: String): String? {
    return try {
      val blob = Base64.decode(encoded, Base64.NO_WRAP)
      if (blob.size <= LEGACY_GCM_IV_LENGTH) return null
      val iv = blob.copyOfRange(0, LEGACY_GCM_IV_LENGTH)
      val ciphertext = blob.copyOfRange(LEGACY_GCM_IV_LENGTH, blob.size)
      val cipher = Cipher.getInstance(GCM_TRANSFORMATION)
      cipher.init(
        Cipher.DECRYPT_MODE,
        getOrCreateMasterKey(),
        GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv),
      )
      String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    } catch (_: Exception) {
      null
    }
  }

  fun isVlt2File(file: File): Boolean {
    if (!file.exists() || file.length() < VLT2_HEADER_SIZE) return false
    return try {
      FileInputStream(file).use { fis ->
        val header = ByteArray(4)
        readFully(fis, header) == 4 && header.contentEquals(VLT2_MAGIC)
      }
    } catch (_: Exception) {
      false
    }
  }

  /** Fast CPU AES-256-CTR streaming encryption using the hardware-wrapped DEK (VLT2 format). */
  fun encryptStreamToFile(inputStream: InputStream, destinationFile: File): Long {
    destinationFile.parentFile?.mkdirs()
    val dek = getOrCreateSessionDek()
    val iv = ByteArray(VLT2_IV_LENGTH).also { secureRandom.nextBytes(it) }
    val cipher = Cipher.getInstance(CTR_TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, dek, IvParameterSpec(iv))
    var totalPlainBytes = 0L

    FileOutputStream(destinationFile).use { fos ->
      fos.write(VLT2_MAGIC)
      fos.write(iv)
      val inBuf = ByteArray(IO_BUFFER_SIZE)
      val outBuf = ByteArray(IO_BUFFER_SIZE)
      while (true) {
        val read = inputStream.read(inBuf)
        if (read <= 0) break
        val produced = cipher.update(inBuf, 0, read, outBuf, 0)
        if (produced > 0) fos.write(outBuf, 0, produced)
        totalPlainBytes += read
      }
      val finalBytes = cipher.doFinal()
      if (finalBytes.isNotEmpty()) fos.write(finalBytes)
      fos.flush()
    }
    return totalPlainBytes
  }

  /** Fast CPU AES-256-CTR encryption for small byte arrays such as thumbnails (VLT2 format). */
  fun encryptBytesToFile(bytes: ByteArray, destinationFile: File) {
    destinationFile.parentFile?.mkdirs()
    val dek = getOrCreateSessionDek()
    val iv = ByteArray(VLT2_IV_LENGTH).also { secureRandom.nextBytes(it) }
    val cipher = Cipher.getInstance(CTR_TRANSFORMATION)
    cipher.init(Cipher.ENCRYPT_MODE, dek, IvParameterSpec(iv))
    val ciphertext = cipher.doFinal(bytes)
    FileOutputStream(destinationFile).use { fos ->
      fos.write(VLT2_MAGIC)
      fos.write(iv)
      fos.write(ciphertext)
      fos.flush()
    }
  }

  /** Decrypts either fast VLT2 (AES-CTR) or legacy v1 (Keystore AES-GCM) files into memory. */
  fun decryptFileToBytes(encryptedFile: File): ByteArray? {
    if (!encryptedFile.exists() || encryptedFile.length() <= LEGACY_GCM_IV_LENGTH) return null
    return if (isVlt2File(encryptedFile)) {
      decryptVlt2ToBytes(encryptedFile)
    } else {
      decryptLegacyV1ToBytes(encryptedFile)
    }
  }

  /** Streams decrypted plaintext directly to any OutputStream (e.g. MediaStore) with no temp copy. */
  fun decryptFileToStream(encryptedFile: File, outputStream: OutputStream): Boolean {
    if (!encryptedFile.exists() || encryptedFile.length() <= LEGACY_GCM_IV_LENGTH) return false
    return if (isVlt2File(encryptedFile)) {
      decryptVlt2ToStream(encryptedFile, outputStream)
    } else {
      decryptLegacyV1ToStream(encryptedFile, outputStream)
    }
  }

  fun decryptFileToFile(encryptedFile: File, destinationFile: File): Boolean {
    if (!encryptedFile.exists() || encryptedFile.length() <= LEGACY_GCM_IV_LENGTH) return false
    destinationFile.parentFile?.mkdirs()
    val ok =
      try {
        FileOutputStream(destinationFile).use { fos ->
          decryptFileToStream(encryptedFile, fos)
        }
      } catch (_: Exception) {
        false
      }
    if (!ok) destinationFile.delete()
    return ok
  }

  private fun decryptVlt2ToBytes(file: File): ByteArray? {
    return try {
      val dek = getOrCreateSessionDek()
      FileInputStream(file).use { fis ->
        val header = ByteArray(VLT2_HEADER_SIZE)
        if (readFully(fis, header) != VLT2_HEADER_SIZE) return null
        val iv = header.copyOfRange(4, VLT2_HEADER_SIZE)
        val cipher = Cipher.getInstance(CTR_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, dek, IvParameterSpec(iv))
        val ciphertext = fis.readBytes()
        cipher.doFinal(ciphertext)
      }
    } catch (_: Exception) {
      null
    }
  }

  private fun decryptVlt2ToStream(file: File, outputStream: OutputStream): Boolean {
    return try {
      val dek = getOrCreateSessionDek()
      FileInputStream(file).use { fis ->
        val header = ByteArray(VLT2_HEADER_SIZE)
        if (readFully(fis, header) != VLT2_HEADER_SIZE) return false
        val iv = header.copyOfRange(4, VLT2_HEADER_SIZE)
        val cipher = Cipher.getInstance(CTR_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, dek, IvParameterSpec(iv))
        val inBuf = ByteArray(IO_BUFFER_SIZE)
        val outBuf = ByteArray(IO_BUFFER_SIZE)
        while (true) {
          val read = fis.read(inBuf)
          if (read <= 0) break
          val produced = cipher.update(inBuf, 0, read, outBuf, 0)
          if (produced > 0) outputStream.write(outBuf, 0, produced)
        }
        val finalBytes = cipher.doFinal()
        if (finalBytes.isNotEmpty()) outputStream.write(finalBytes)
        outputStream.flush()
      }
      true
    } catch (_: Exception) {
      false
    }
  }

  private fun decryptLegacyV1ToBytes(encryptedFile: File): ByteArray? {
    return try {
      FileInputStream(encryptedFile).use { fis ->
        val iv = ByteArray(LEGACY_GCM_IV_LENGTH)
        if (readFully(fis, iv) != LEGACY_GCM_IV_LENGTH) return null
        val cipher = Cipher.getInstance(GCM_TRANSFORMATION)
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

  private fun decryptLegacyV1ToStream(encryptedFile: File, outputStream: OutputStream): Boolean {
    return try {
      FileInputStream(encryptedFile).use { fis ->
        val iv = ByteArray(LEGACY_GCM_IV_LENGTH)
        if (readFully(fis, iv) != LEGACY_GCM_IV_LENGTH) return false
        val cipher = Cipher.getInstance(GCM_TRANSFORMATION)
        cipher.init(
          Cipher.DECRYPT_MODE,
          getOrCreateMasterKey(),
          GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv),
        )
        CipherInputStream(fis, cipher).use { cis ->
          val buffer = ByteArray(IO_BUFFER_SIZE)
          while (true) {
            val read = cis.read(buffer)
            if (read <= 0) break
            outputStream.write(buffer, 0, read)
          }
          outputStream.flush()
        }
      }
      true
    } catch (_: Exception) {
      false
    }
  }

  fun computeCounterBlock(baseIv: ByteArray, blockIndex: Long): ByteArray {
    val counter = baseIv.copyOf(VLT2_IV_LENGTH)
    var carry = blockIndex
    var i = VLT2_IV_LENGTH - 1
    while (i >= 0 && carry != 0L) {
      val sum = (counter[i].toInt() and 0xFF) + (carry and 0xFFL)
      counter[i] = (sum and 0xFFL).toByte()
      carry = (carry ushr 8) + (sum ushr 8)
      i--
    }
    return counter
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
