package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities =
    [
      VaultSuperCategoryEntity::class,
      VaultAlbumEntity::class,
      VaultMediaEntity::class,
      VaultNoteEntity::class,
      DialHistoryEntity::class,
    ],
  version = 2,
  exportSchema = false,
)
abstract class VaultDatabase : RoomDatabase() {
  abstract fun superCategoryDao(): VaultSuperCategoryDao

  abstract fun albumDao(): VaultAlbumDao

  abstract fun mediaDao(): VaultMediaDao

  abstract fun noteDao(): VaultNoteDao

  abstract fun dialHistoryDao(): DialHistoryDao

  companion object {
    @Volatile private var INSTANCE: VaultDatabase? = null

    val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `vault_super_categories` (
              `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
              `name` TEXT NOT NULL,
              `vaultScope` TEXT NOT NULL,
              `accentIndex` INTEGER NOT NULL,
              `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL("ALTER TABLE `vault_albums` ADD COLUMN `superCategoryId` INTEGER")
        }
      }

    fun getInstance(context: Context): VaultDatabase {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                VaultDatabase::class.java,
                "dialer_vault.db",
              )
              .addMigrations(MIGRATION_1_2)
              .build()
              .also { INSTANCE = it }
        }
    }
  }
}
