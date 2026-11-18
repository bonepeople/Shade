package androidx.shade.internal

import android.util.Log
import androidx.shade.Lighting
import androidx.shade.Protector
import com.bonepeople.android.widget.CoroutinesHolder
import com.bonepeople.android.widget.util.event.AppEvent
import com.bonepeople.android.widget.util.event.AppEventData
import com.bonepeople.android.widget.util.event.LibraryLogEvent
import kotlinx.coroutines.launch

internal object LibraryLogObserver {

    fun register() {
        AppEvent.register(CoroutinesHolder.default) { event ->
            Protector.protect { recordError(event) }
        }
    }

    private fun recordError(event: AppEventData) {
        if (event is LibraryLogEvent) {
            if (event.priority == Log.ERROR) {
                val location = "${event.className.substringAfterLast('.')}.${event.methodName}:${event.lineNumber}"
                val throwable = event.throwable?.let { "${it.javaClass.simpleName}: ${it.message.orEmpty()}" }.orEmpty()
                val message = listOf(event.message, throwable, location).filter { it.isNotEmpty() }.joinToString(" | ")
                CoroutinesHolder.io.launch { Lighting.c5("shade.library", event.priority, event.tag, message) }
            }
        }
    }
}