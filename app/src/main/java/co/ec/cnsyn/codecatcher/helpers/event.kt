package co.ec.cnsyn.codecatcher.helpers

import co.ec.cnsyn.codecatcher.sms.SmsData
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance
import kotlin.coroutines.coroutineContext

object EventBus {
    private val _events = MutableSharedFlow<Any>(extraBufferCapacity = 16)
    val events = _events.asSharedFlow()

    suspend fun publish(event: Any) {
        _events.tryEmit(event)
    }

    suspend inline fun <reified T> subscribe(crossinline onEvent: (T) -> Unit) {
        events.filterIsInstance<T>()
            .collectLatest { event ->
                coroutineContext.ensureActive()
                onEvent(event)
            }
    }
}

data class SmsCaught(var sms: SmsData)

data class SettingsChange(var name: String, var value: Any?=null)

data class CatcherSaved(var id:Int)