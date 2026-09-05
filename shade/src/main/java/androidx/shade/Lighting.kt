package androidx.shade

import androidx.shade.data.LogRequest
import androidx.shade.internal.logbox.LogBoxRepository
import androidx.shade.internal.logbox.LogBoxScheduler
import androidx.shade.util.InternalLogUtil
import com.bonepeople.android.widget.util.AppSystem
import kotlinx.coroutines.CancellationException

object Lighting {
    suspend fun c5(type: String, code: Int, name: String, message: String) {
        if (Protector.skipLog(type)) return
        val info = LogRequest(
            appName = Protector.appName,
            androidId = AppSystem.androidId,
            type = type,
            code = code,
            name = name,
            message = message,
            time = EarthTime.now(),
        )
        try {
            LogBoxRepository.enqueue(info)
        } catch (exception: CancellationException) {
            throw exception
        } catch (throwable: Throwable) {
            InternalLogUtil.warn("Lighting.c5 failed to persist log => ${throwable.message}")
            return
        }
        try {
            LogBoxScheduler.kickNow()
        } catch (exception: CancellationException) {
            throw exception
        } catch (throwable: Throwable) {
            InternalLogUtil.warn("Lighting.c5 failed to schedule LogBox processing => ${throwable.message}")
        }
    }
}