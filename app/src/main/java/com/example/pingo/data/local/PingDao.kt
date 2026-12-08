package com.example.pingo.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * رابط دسترسی به داده‌های پینگ (DAO) با پشتیبانی از Flow برای به‌روزرسانی واکنش‌گرا
 */
@Dao
interface PingDao {

    @Query("SELECT * FROM ping_sessions ORDER BY timestampMillis DESC")
    fun getAllSessions(): Flow<List<PingSessionEntity>>

    @Transaction
    @Query("SELECT * FROM ping_sessions WHERE id = :sessionId")
    fun getSessionWithResults(sessionId: Long): Flow<PingSessionWithResultsEntity?>

    @Query("SELECT * FROM ping_sessions WHERE targetHost = :host ORDER BY timestampMillis ASC")
    fun getSessionsForHost(host: String): Flow<List<PingSessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: PingSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResults(results: List<PingResultEntity>)

    @Transaction
    suspend fun insertSessionWithResults(
        session: PingSessionEntity,
        results: List<PingResultEntity>
    ): Long {
        val sessionId = insertSession(session)
        val boundResults = results.map { it.copy(sessionId = sessionId) }
        insertResults(boundResults)
        return sessionId
    }

    @Query("DELETE FROM ping_sessions WHERE id = :sessionId")
    suspend fun deleteSessionById(sessionId: Long)

    @Query("DELETE FROM ping_sessions")
    suspend fun clearAllSessions()
}
