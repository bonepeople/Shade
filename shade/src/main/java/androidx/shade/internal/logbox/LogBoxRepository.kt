package androidx.shade.internal.logbox

import androidx.shade.EarthTime
import androidx.shade.data.LogRequest
import com.bonepeople.android.widget.ApplicationHolder
import com.bonepeople.android.widget.util.AppGson

internal object LogBoxRepository {
    private const val RETRY_BASE_MILLIS = 30_000L
    private const val RETRY_MAX_MILLIS = 6 * 60 * 60 * 1000L
    private const val MAX_RETRY_EXPONENT = 10
    private const val MAX_ERROR_LENGTH = 512
    private const val RETENTION_MILLIS = 7 * 24 * 60 * 60 * 1000L

    private val dao: LogBoxDao
        get() = LogBoxDatabase.get(ApplicationHolder.app).logBoxDao()

    suspend fun enqueue(request: LogRequest): Boolean {
        val now = EarthTime.now()
        return dao.insert(
            LogBoxEntity(
                eventId = request.id,
                payload = LogBoxCrypto.encrypt(AppGson.toJson(request)),
                createdAt = now,
                nextRetryAt = now,
            )
        ) != INSERT_IGNORED
    }

    suspend fun getNextDue(now: Long): LogBoxEntity? {
        return dao.getNextDue(now)
    }

    suspend fun delete(eventId: String) {
        dao.delete(eventId)
    }

    suspend fun markFailure(entity: LogBoxEntity, now: Long, code: Int, message: String) {
        val retryCount = if (entity.retryCount == Int.MAX_VALUE) Int.MAX_VALUE else entity.retryCount + 1
        dao.markFailure(
            eventId = entity.eventId,
            retryCount = retryCount,
            nextRetryAt = now + retryDelay(retryCount),
            lastError = errorSummary(code, message),
        )
    }

    fun retryDelay(retryCount: Int): Long {
        val exponent = (retryCount.coerceAtLeast(1) - 1).coerceAtMost(MAX_RETRY_EXPONENT)
        return (RETRY_BASE_MILLIS shl exponent).coerceAtMost(RETRY_MAX_MILLIS)
    }

    fun errorSummary(code: Int, message: String): String {
        return "code=$code, message=$message".take(MAX_ERROR_LENGTH)
    }

    fun isExpired(entity: LogBoxEntity, now: Long): Boolean {
        return now >= entity.createdAt && now - entity.createdAt >= RETENTION_MILLIS
    }

    suspend fun nextWakeAt(): Long? {
        return dao.nextDueAt()
    }

    private const val INSERT_IGNORED = -1L
}