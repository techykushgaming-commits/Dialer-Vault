package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "vault_super_categories")
data class VaultSuperCategoryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val vaultScope: String,
  val accentIndex: Int = 0,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "vault_albums")
data class VaultAlbumEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val superCategoryId: Long? = null,
  val name: String,
  val vaultScope: String,
  val accentIndex: Int = 0,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "vault_media")
data class VaultMediaEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val albumId: Long? = null,
  val vaultScope: String,
  val displayName: String,
  val mimeType: String,
  val isVideo: Boolean,
  val encryptedFilePath: String,
  val encryptedThumbPath: String?,
  val fileSizeBytes: Long,
  val durationMs: Long = 0L,
  val width: Int = 0,
  val height: Int = 0,
  val createdAt: Long = System.currentTimeMillis(),
  val isTrashed: Boolean = false,
  val trashedAt: Long? = null,
)

@Entity(tableName = "vault_notes")
data class VaultNoteEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val vaultScope: String,
  val title: String,
  val content: String,
  val isPinned: Boolean = false,
  val colorIndex: Int = 0,
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "dial_history")
data class DialHistoryEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val phoneNumber: String,
  val dialedAt: Long = System.currentTimeMillis(),
)
