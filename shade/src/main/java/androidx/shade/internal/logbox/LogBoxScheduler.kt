package androidx.shade.internal.logbox

import android.content.Context
import androidx.shade.EarthTime
import androidx.shade.util.InternalLogUtil
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.await
import com.bonepeople.android.widget.ApplicationHolder
import com.bonepeople.android.widget.CoroutinesHolder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import java.util.concurrent.TimeUnit

internal object LogBoxScheduler {
    private const val WORK_NAME = "androidx.shade.logbox"
    private const val TARGET_TAG_PREFIX = "androidx.shade.logbox.target:"
    private const val ENQUEUED_AT_TAG_PREFIX = "androidx.shade.logbox.enqueued-at:"
    private val reconcileMutex = Mutex()

    fun initialize(context: Context) {
        val appContext = context.applicationContext
        CoroutinesHolder.io.launch {
            try {
                scheduleNext(appContext)
            } catch (exception: CancellationException) {
                throw exception
            } catch (throwable: Throwable) {
                InternalLogUtil.warn("Failed to initialize LogBox => ${throwable.message}")
            }
        }
    }

    suspend fun kickNow(context: Context? = null) {
        scheduleNext(context?.applicationContext ?: ApplicationHolder.app)
    }

    suspend fun scheduleNext(context: Context) {
        reconcileMutex.withLock {
            reconcile(context.applicationContext, LogBoxRepository.nextWakeAt())
        }
    }

    private suspend fun reconcile(context: Context, targetAt: Long?) {
        val workManager = WorkManager.getInstance(context)
        val activeWork = workManager.getWorkInfosForUniqueWorkFlow(WORK_NAME)
            .first()
            .filterNot { it.state.isFinished }
        val queuedWork = activeWork.filter {
            it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.BLOCKED
        }

        if (targetAt == null) {
            queuedWork.forEach { workManager.cancelWorkById(it.id).await() }
            return
        }

        if (queuedWork.isNotEmpty()) {
            queuedWork.forEach {
                val referenceTime = if (it.state == WorkInfo.State.BLOCKED) EarthTime.now() else enqueuedAt(it)
                workManager.updateWork(createRequest(targetAt, it.id, referenceTime)).await()
            }
            return
        }

        val policy = if (activeWork.any { it.state == WorkInfo.State.RUNNING }) {
            ExistingWorkPolicy.APPEND_OR_REPLACE
        } else {
            ExistingWorkPolicy.REPLACE
        }
        workManager.enqueueUniqueWork(
            WORK_NAME,
            policy,
            createRequest(targetAt),
        ).await()
    }

    private fun createRequest(
        targetAt: Long,
        id: UUID? = null,
        originalEnqueuedAt: Long? = null,
    ): OneTimeWorkRequest {
        val enqueuedAt = originalEnqueuedAt ?: EarthTime.now()
        val builder = OneTimeWorkRequestBuilder<LogBoxWorker>()
            .setConstraints(networkConstraints())
            .setInitialDelay((targetAt - enqueuedAt).coerceAtLeast(0L), TimeUnit.MILLISECONDS)
            .addTag("$TARGET_TAG_PREFIX$targetAt")
            .addTag("$ENQUEUED_AT_TAG_PREFIX$enqueuedAt")
        if (id != null) builder.setId(id)
        return builder.build()
    }

    private fun enqueuedAt(workInfo: WorkInfo): Long {
        return workInfo.tags.firstNotNullOfOrNull { tag ->
            tag.takeIf { it.startsWith(ENQUEUED_AT_TAG_PREFIX) }
                ?.removePrefix(ENQUEUED_AT_TAG_PREFIX)
                ?.toLongOrNull()
        } ?: EarthTime.now()
    }

    private fun networkConstraints(): Constraints {
        return Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
    }
}