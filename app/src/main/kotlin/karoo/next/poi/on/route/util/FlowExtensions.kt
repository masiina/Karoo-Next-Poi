package karoo.next.poi.on.route.util

import io.hammerhead.karooext.KarooSystemService
import io.hammerhead.karooext.models.KarooEvent
import io.hammerhead.karooext.models.OnStreamState
import io.hammerhead.karooext.models.StreamState
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow

/**
 * Stream a data type as a Flow.
 *
 * Uses [BufferOverflow.DROP_OLDEST] with a small buffer to avoid blocking
 * the Karoo system's binder thread. The Karoo system delivers all consumer
 * callbacks on the same binder thread — if we block it (e.g. with a
 * suspending send when the channel is full), ALL other consumers stall.
 *
 * DROP_OLDEST ensures we always have the most recent value available
 * for collectors, never block the binder thread, and never fill up
 * the channel buffer.
 */
fun KarooSystemService.streamDataFlow(dataTypeId: String): Flow<StreamState> = callbackFlow {
    val listenerId = addConsumer(OnStreamState.StartStreaming(dataTypeId)) { event: OnStreamState ->
        trySend(event.state)
    }
    awaitClose { removeConsumer(listenerId) }
}.buffer(capacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

inline fun <reified T : KarooEvent> KarooSystemService.consumerFlow(): Flow<T> = callbackFlow {
    val listenerId = addConsumer<T> {
        trySend(it)
    }
    awaitClose { removeConsumer(listenerId) }
}.buffer(capacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)
