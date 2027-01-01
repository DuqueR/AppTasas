package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history_operations ORDER BY timestampMillis DESC")
    fun observeAll(): Flow<List<HistoryOperationEntity>>

    @Query("SELECT * FROM history_operations ORDER BY timestampMillis DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<HistoryOperationEntity>>

    @Query("SELECT * FROM history_operations ORDER BY timestampMillis DESC LIMIT 1")
    suspend fun getLatest(): HistoryOperationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: HistoryOperationEntity): Long

    @Query("DELETE FROM history_operations WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM history_operations")
    suspend fun deleteAll()
}

@Dao
interface ShoppingDao {
    @Query("SELECT * FROM shopping_lists ORDER BY createdAtMillis DESC")
    fun observeLists(): Flow<List<ShoppingListEntity>>

    @Query("SELECT * FROM shopping_items WHERE listId = :listId ORDER BY isPurchased ASC, updatedAtMillis DESC")
    fun observeItemsForList(listId: Long): Flow<List<ShoppingItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertList(list: ShoppingListEntity): Long

    @Update
    suspend fun updateList(list: ShoppingListEntity)

    @Query("DELETE FROM shopping_lists WHERE id = :listId")
    suspend fun deleteListById(listId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: ShoppingItemEntity): Long

    @Update
    suspend fun updateItem(item: ShoppingItemEntity)

    @Query("DELETE FROM shopping_items WHERE id = :itemId")
    suspend fun deleteItemById(itemId: Long)

    @Query("DELETE FROM shopping_lists")
    suspend fun deleteAllLists()
}

@Dao
interface CachedRateDao {
    @Query("SELECT * FROM cached_rates WHERE id = 1 LIMIT 1")
    fun observeLatest(): Flow<CachedRateEntity?>

    @Query("SELECT * FROM cached_rates WHERE id = 1 LIMIT 1")
    suspend fun getLatestOnce(): CachedRateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CachedRateEntity)

    @Query("DELETE FROM cached_rates")
    suspend fun clear()
}

@Dao
interface RateHistoryDao {
    @Query("SELECT * FROM rate_history_points ORDER BY epochMillis ASC")
    fun observeAll(): Flow<List<RateHistoryPointEntity>>

    @Query("SELECT COUNT(*) FROM rate_history_points")
    suspend fun countAll(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(points: List<RateHistoryPointEntity>)

    @Query("DELETE FROM rate_history_points")
    suspend fun clear()

    @Transaction
    suspend fun replaceAll(points: List<RateHistoryPointEntity>) {
        clear()
        upsertAll(points)
    }
}

@Dao
interface TargetPriceAlertDao {
    @Query("SELECT * FROM target_price_alerts ORDER BY isActive DESC, createdAtMillis DESC")
    fun observeAll(): Flow<List<TargetPriceAlertEntity>>

    @Query("SELECT * FROM target_price_alerts WHERE isActive = 1 ORDER BY createdAtMillis DESC")
    suspend fun getAllActiveOnce(): List<TargetPriceAlertEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: TargetPriceAlertEntity): Long

    @Update
    suspend fun update(entity: TargetPriceAlertEntity)

    @Query("DELETE FROM target_price_alerts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM target_price_alerts")
    suspend fun deleteAll()
}
