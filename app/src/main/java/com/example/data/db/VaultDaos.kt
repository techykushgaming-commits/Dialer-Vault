package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultSuperCategoryDao {
  @Query("SELECT * FROM vault_super_categories WHERE vaultScope = :scope ORDER BY createdAt ASC")
  fun observeSuperCategories(scope: String): Flow<List<VaultSuperCategoryEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSuperCategory(category: VaultSuperCategoryEntity): Long

  @Query("UPDATE vault_super_categories SET name = :name WHERE id = :id")
  suspend fun renameSuperCategory(id: Long, name: String)

  @Query("SELECT * FROM vault_super_categories WHERE vaultScope = :scope ORDER BY createdAt ASC")
  suspend fun getAllByScope(scope: String): List<VaultSuperCategoryEntity>

  @Query("SELECT * FROM vault_super_categories ORDER BY vaultScope ASC, createdAt ASC")
  suspend fun getAllSnapshot(): List<VaultSuperCategoryEntity>

  @Query("DELETE FROM vault_super_categories WHERE id = :id")
  suspend fun deleteSuperCategoryById(id: Long)

  @Query("UPDATE vault_super_categories SET vaultScope = 'decoy' WHERE vaultScope LIKE 'decoy_%'")
  suspend fun mergeLegacyDecoyScopes()
}

@Dao
interface VaultAlbumDao {
  @Query("SELECT * FROM vault_albums WHERE vaultScope = :scope ORDER BY createdAt DESC")
  fun observeAlbums(scope: String): Flow<List<VaultAlbumEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertAlbum(album: VaultAlbumEntity): Long

  @Query("UPDATE vault_albums SET name = :name WHERE id = :id")
  suspend fun renameAlbum(id: Long, name: String)

  @Query("UPDATE vault_albums SET superCategoryId = :superCategoryId WHERE id = :id")
  suspend fun moveAlbumToSuperCategory(id: Long, superCategoryId: Long?)

  @Query("UPDATE vault_albums SET superCategoryId = NULL WHERE superCategoryId = :superCategoryId")
  suspend fun clearSuperCategoryReference(superCategoryId: Long)

  @Query("SELECT * FROM vault_albums ORDER BY vaultScope ASC, createdAt ASC")
  suspend fun getAllSnapshot(): List<VaultAlbumEntity>

  @Query("DELETE FROM vault_albums WHERE id = :id")
  suspend fun deleteAlbumById(id: Long)

  @Query("UPDATE vault_albums SET vaultScope = 'decoy' WHERE vaultScope LIKE 'decoy_%'")
  suspend fun mergeLegacyDecoyScopes()
}

@Dao
interface VaultMediaDao {
  @Query(
    "SELECT * FROM vault_media WHERE vaultScope = :scope AND isTrashed = 0 ORDER BY createdAt DESC"
  )
  fun observeActiveMedia(scope: String): Flow<List<VaultMediaEntity>>

  @Query(
    "SELECT * FROM vault_media WHERE vaultScope = :scope AND isTrashed = 1 ORDER BY trashedAt DESC"
  )
  fun observeTrashedMedia(scope: String): Flow<List<VaultMediaEntity>>

  @Query("SELECT * FROM vault_media WHERE id = :id LIMIT 1")
  suspend fun getMediaById(id: Long): VaultMediaEntity?

  @Query("SELECT * FROM vault_media WHERE vaultScope = :scope AND isTrashed = 1")
  suspend fun getTrashedMediaSnapshot(scope: String): List<VaultMediaEntity>

  @Query("SELECT * FROM vault_media ORDER BY vaultScope ASC, createdAt ASC")
  suspend fun getAllSnapshot(): List<VaultMediaEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertMedia(item: VaultMediaEntity): Long

  @Update suspend fun updateMedia(item: VaultMediaEntity)

  @Query("UPDATE vault_media SET albumId = :albumId WHERE id IN (:ids)")
  suspend fun moveToAlbum(ids: List<Long>, albumId: Long?)

  @Query("UPDATE vault_media SET albumId = NULL WHERE albumId = :albumId")
  suspend fun clearAlbumReference(albumId: Long)

  @Query("UPDATE vault_media SET isTrashed = 1, trashedAt = :now WHERE id IN (:ids)")
  suspend fun trashByIds(ids: List<Long>, now: Long)

  @Query("UPDATE vault_media SET isTrashed = 0, trashedAt = NULL WHERE id IN (:ids)")
  suspend fun restoreByIds(ids: List<Long>)

  @Query("UPDATE vault_media SET isTrashed = 0, trashedAt = NULL WHERE vaultScope = :scope")
  suspend fun restoreAllInScope(scope: String)

  @Query("DELETE FROM vault_media WHERE id IN (:ids)")
  suspend fun deleteByIds(ids: List<Long>)

  @Query("UPDATE vault_media SET vaultScope = 'decoy' WHERE vaultScope LIKE 'decoy_%'")
  suspend fun mergeLegacyDecoyScopes()
}

@Dao
interface VaultNoteDao {
  @Query(
    "SELECT * FROM vault_notes WHERE vaultScope = :scope ORDER BY isPinned DESC, updatedAt DESC"
  )
  fun observeNotes(scope: String): Flow<List<VaultNoteEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertNote(note: VaultNoteEntity): Long

  @Update suspend fun updateNote(note: VaultNoteEntity)

  @Query("SELECT * FROM vault_notes ORDER BY vaultScope ASC, updatedAt ASC")
  suspend fun getAllSnapshot(): List<VaultNoteEntity>

  @Query("DELETE FROM vault_notes WHERE id = :id")
  suspend fun deleteNoteById(id: Long)

  @Query("UPDATE vault_notes SET vaultScope = 'decoy' WHERE vaultScope LIKE 'decoy_%'")
  suspend fun mergeLegacyDecoyScopes()
}

@Dao
interface DialHistoryDao {
  @Query("SELECT * FROM dial_history ORDER BY dialedAt DESC LIMIT 50")
  fun observeHistory(): Flow<List<DialHistoryEntity>>

  @Insert suspend fun insertEntry(entry: DialHistoryEntity)

  @Query("DELETE FROM dial_history")
  suspend fun clearAll()
}
