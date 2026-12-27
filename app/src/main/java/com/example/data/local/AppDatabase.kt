package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        HistoryOperationEntity::class,
        ShoppingListEntity::class,
        ShoppingItemEntity::class,
        CachedRateEntity::class,
        RateHistoryPointEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun shoppingDao(): ShoppingDao
    abstract fun cachedRateDao(): CachedRateDao
    abstract fun rateHistoryDao(): RateHistoryDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "calculadora_venezuela.db"
            )
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
