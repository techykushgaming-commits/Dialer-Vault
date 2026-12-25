package com.example.security

import android.media.MediaDataSource
import java.io.File
import java.io.RandomAccessFile
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Seekable MediaDataSource that decrypts VLT2 (AES-256-CTR) video files directly in memory
 * with O(1) random-access seeking and zero temporary plaintext files written to disk.
 */
class EncryptedVideoDataSource private constructor(
  private val raf: RandomAccessFile,
  private val baseIv: ByteArray,
  private val dekSpec: SecretKeySpec,
  private val plaintextSize: Long,
) : MediaDataSource() {

  private val cipher: Cipher = Cipher.getInstance("AES/CTR/NoPadding")
  private var closed = false

  @Synchronized
  override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
    if (closed || size <= 0) return 0
    if (position < 0L || position >= plaintextSize) return -1

    val remaining = plaintextSize - position
    val toRead = minOf(size.toLong(), remaining).toInt()

    val blockIndex = position / AES_BLOCK_SIZE
    val inBlockOffset = (position % AES_BLOCK_SIZE).toInt()
    val fileOffset = VaultCrypto.VLT2_HEADER_SIZE + blockIndex * AES_BLOCK_SIZE
    val cipherReadLength = inBlockOffset + toRead

    val cipherBuf = ByteArray(cipherReadLength)
    raf.seek(fileOffset)
    var totalRead = 0
    while (totalRead < cipherReadLength) {
      val read = raf.read(cipherBuf, totalRead, cipherReadLength - totalRead)
      if (read < 0) break
      totalRead += read
    }
    if (totalRead <= inBlockOffset) return -1

    val counterBlock = VaultCrypto.computeCounterBlock(baseIv, blockIndex)
    cipher.init(Cipher.DECRYPT_MODE, dekSpec, IvParameterSpec(counterBlock))
    val plainBuf = cipher.doFinal(cipherBuf, 0, totalRead)
    val available = minOf(plainBuf.size - inBlockOffset, toRead)
    if (available <= 0) return -1

    System.arraycopy(plainBuf, inBlockOffset, buffer, offset, available)
    return available
  }

  @Synchronized
  override fun getSize(): Long = if (closed) -1L else plaintextSize

  @Synchronized
  override fun close() {
    if (closed) return
    closed = true
    try {
      raf.close()
    } catch (_: Exception) {
      // Ignore close errors
    }
  }

  companion object {
    private const val AES_BLOCK_SIZE = 16L

    fun open(encryptedFile: File): EncryptedVideoDataSource? {
      if (!encryptedFile.exists() || encryptedFile.length() < VaultCrypto.VLT2_HEADER_SIZE) {
        return null
      }
      var raf: RandomAccessFile? = null
      return try {
        val opened = RandomAccessFile(encryptedFile, "r")
        raf = opened
        val header = ByteArray(VaultCrypto.VLT2_HEADER_SIZE)
        opened.readFully(header)
        val magic = header.copyOfRange(0, 4)
        if (!magic.contentEquals(VaultCrypto.VLT2_MAGIC)) {
          opened.close()
          return null
        }
        val iv = header.copyOfRange(4, VaultCrypto.VLT2_HEADER_SIZE)
        val plainSize = opened.length() - VaultCrypto.VLT2_HEADER_SIZE
        val dek = VaultCrypto.getOrCreateSessionDek()
        EncryptedVideoDataSource(opened, iv, dek, plainSize)
      } catch (_: Exception) {
        try {
          raf?.close()
        } catch (_: Exception) {
          // Ignore
        }
        null
      }
    }
  }
}
