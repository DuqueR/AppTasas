package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        HistoryOperationEntity::class,
        ShoppingListEntity::class,
        ShoppingItemEntity::class,
        CachedRateEntity::class,
        RateHistoryPointEntity::class,
        TargetPriceAlertEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun shoppingDao(): ShoppingDao
    abstract fun cachedRateDao(): CachedRateDao
    abstract fun rateHistoryDao(): RateHistoryDao
    abstract fun targetPriceAlertDao(): TargetPriceAlertDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rate_history_points` (
                        `asset` TEXT NOT NULL,
                        `dateIso` TEXT NOT NULL,
                        `value` TEXT NOT NULL,
                        `epochMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`asset`, `dateIso`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_rate_history_points_asset_epochMillis`
                    ON `rate_history_points` (`asset`, `epochMillis`)
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `target_price_alerts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `assetId` TEXT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `targetPrice` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `wasInsideTargetZone` INTEGER NOT NULL,
                        `lastTriggeredPrice` TEXT,
                        `lastTriggeredAtMillis` INTEGER,
                        `createdAtMillis` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE INDEX IF NOT EXISTS `index_target_price_alerts_assetId_isActive`
                    ON `target_price_alerts` (`assetId`, `isActive`)
                    """.trimIndent()
                )
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "calculadora_venezuela.db"
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
