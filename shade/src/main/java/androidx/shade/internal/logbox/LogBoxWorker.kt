package androidx.shade.internal.logbox

import android.content.Context
import androidx.shade.EarthTime
import androidx.shade.data.LogRequest
import androidx.shade.net.Remote
import androidx.shade.net.Response
import androidx.shade.util.InternalLogUtil
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.bonepeople.android.widget.util.AppGson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal class LogBoxWorker(
    appContext: Context,
    workerParameters: WorkerParameters,
) : CoroutineWorker(appContext, workerParameters) {
    override suspend fun doWork(): Result {
        var result = Result.success()
        try {
            var processed = 0
            while (processed < MAX_EVENTS_PER_RUN) {
                val entity = LogBoxRepository.getNextDue(EarthTime.now()) ?: break
                processed++
                if (LogBoxRepository.isExpired(entity, EarthTime.now())) {
                    LogBoxRepository.delete(entity.eventId)
                    continue
                }

                val request = try {
                    AppGson.toObject<LogRequest>(LogBoxCrypto.decrypt(entity.payload))
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    LogBoxRepository.delete(entity.eventId)
                    InternalLogUtil.warn("LogBox dropped unreadable event => id=${entity.eventId}, cause=${exception.javaClass.simpleName}")
                    continue
                }

                val response = Remote.log(request)
                currentCoroutineContext().ensureActive()
                when (response.code) {
                    Response.SUCCESSFUL -> LogBoxRepository.delete(entity.eventId)
                    else -> LogBoxRepository.markFailure(entity, EarthTime.now(), response.code, response.msg)
                }
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (throwable: Throwable) {
            InternalLogUtil.warn("LogBox processing failed => ${throwable.message}")
        } finally {
            val schedulingSucceeded = withContext(NonCancellable) {
                try {
                    LogBoxScheduler.scheduleNext(applicationContext)
                    true
                } catch (throwable: Throwable) {
                    InternalLogUtil.warn("Failed to schedule the next LogBox run => ${throwable.message}")
                    false
                }
            }
            if (!schedulingSucceeded) result = Result.retry()
        }
        return result
    }

    private companion object {
        const val MAX_EVENTS_PER_RUN = 20
    }
}