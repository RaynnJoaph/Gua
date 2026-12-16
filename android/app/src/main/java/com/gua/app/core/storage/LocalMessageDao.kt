package com.gua.app.core.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalMessageDao {

    @Query("SELECT * FROM local_messages WHERE roomId = :roomId ORDER BY timestamp ASC, id ASC")
    fun observeMessages(roomId: String): Flow<List<LocalMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: LocalMessageEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(entities: List<LocalMessageEntity>)

    /**
     * 查询某房间 sinceTs 之后最新的最多 limit 条消息，返回时仍按时间升序排列。
     */
    @Query(
        """
        SELECT * FROM (
            SELECT * FROM local_messages
            WHERE roomId = :roomId AND timestamp >= :sinceTs
            ORDER BY timestamp DESC, id DESC
            LIMIT :limit
        ) ORDER BY timestamp ASC, id ASC
        """
    )
    suspend fun queryRecent(roomId: String, sinceTs: Long, limit: Int): List<LocalMessageEntity>

    @Query("SELECT MAX(timestamp) FROM local_messages WHERE roomId = :roomId")
    suspend fun getLatestTimestamp(roomId: String): Long?

    @Query("DELETE FROM local_messages WHERE roomId = :roomId")
    suspend fun clearRoom(roomId: String)
}
