package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities =
    [
      VaultAlbumEntity::class,
      VaultMediaEntity::class,
      VaultNoteEntity::class,
      DialHistoryEntity::class,
    ],
  version = 1,
  exportSchema = false,
)
abstract class VaultDatabase : RoomDatabase() {
  abstract fun albumDao(): VaultAlbumDao

  abstract fun mediaDao(): VaultMediaDao

  abstract fun noteDao(): VaultNoteDao

  abstract fun dialHistoryDao(): DialHistoryDao

  companion object {
    @Volatile private var INSTANCE: VaultDatabase? = null

    fun getInstance(context: Context): VaultDatabase {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                VaultDatabase::class.java,
                "dialer_vault.db",
              )
              .build()
              .also { INSTANCE = it }
        }
    }
  }
}
