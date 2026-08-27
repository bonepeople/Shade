package androidx.shade.internal.logbox

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
internal interface LogBoxDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: LogBoxEntity): Long

    @Query(
        """
        SELECT * FROM log_box
        WHERE nextRetryAt <= :now
        ORDER BY nextRetryAt ASC
        LIMIT 1
        """
    )
    suspend fun getNextDue(now: Long): LogBoxEntity?

    @Query("DELETE FROM log_box WHERE eventId = :eventId")
    suspend fun delete(eventId: String): Int

    @Query(
        """
        UPDATE log_box
        SET retryCount = :retryCount,
            nextRetryAt = :nextRetryAt,
            lastError = :lastError
        WHERE eventId = :eventId
        """
    )
    suspend fun markFailure(
        eventId: String,
        retryCount: Int,
        nextRetryAt: Long,
        lastError: String,
    ): Int

    @Query("SELECT MIN(nextRetryAt) FROM log_box")
    suspend fun nextDueAt(): Long?
}