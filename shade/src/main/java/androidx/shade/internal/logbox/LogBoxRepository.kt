package androidx.shade.internal.logbox

import androidx.shade.EarthTime
import androidx.shade.data.LogRequest
import com.bonepeople.android.widget.ApplicationHolder
import com.bonepeople.android.widget.util.AppGson

internal object LogBoxRepository {
    private val dao: LogBoxDao
        get() = LogBoxDatabase.get(ApplicationHolder.app).logBoxDao()

    suspend fun enqueue(request: LogRequest): Boolean {
        val now = EarthTime.now()
        return dao.insert(
            LogBoxEntity(
                eventId = request.id,
                payload = AppGson.toJson(request),
                createdAt = now,
                nextRetryAt = now,
            )
        ) != INSERT_IGNORED
    }

    private const val INSERT_IGNORED = -1L
}