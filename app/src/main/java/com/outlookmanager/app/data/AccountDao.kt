package com.outlookmanager.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {

    @Query("SELECT * FROM accounts")
    fun observeAll(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY sortOrder ASC, id ASC")
    suspend fun getAll(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): AccountEntity?

    @Query("SELECT MAX(sortOrder) FROM accounts")
    suspend fun maxSortOrder(): Long?

    @Insert
    suspend fun insert(entity: AccountEntity): Long

    @Update
    suspend fun update(entity: AccountEntity)

    @Delete
    suspend fun delete(entity: AccountEntity)

    @Query("UPDATE accounts SET name = :name, groupName = :groupName, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateMeta(id: Long, name: String, groupName: String, updatedAt: Long)

    @Query("UPDATE accounts SET status = :status, statusUpdatedAt = :updatedAt, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, updatedAt: Long)

    @Query("UPDATE accounts SET lastOpenedAt = :timestamp WHERE id = :id")
    suspend fun touchOpened(id: Long, timestamp: Long)

    @Query("UPDATE accounts SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun updateSortOrder(id: Long, sortOrder: Long)

    /** 仅供自动化测试重置数据使用。 */
    @Query("DELETE FROM accounts")
    suspend fun deleteAll()
}