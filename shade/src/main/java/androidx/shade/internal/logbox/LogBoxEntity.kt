package androidx.shade.internal.logbox

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "log_box",
    indices = [Index(value = ["nextRetryAt"])],
)
internal data class LogBoxEntity(
    @PrimaryKey
    val eventId: String,
    val payload: String,
    val createdAt: Long,
    val nextRetryAt: Long,
    val retryCount: Int = 0,
    val lastError: String = "",
)