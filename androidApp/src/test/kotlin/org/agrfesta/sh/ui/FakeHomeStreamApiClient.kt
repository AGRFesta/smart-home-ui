package org.agrfesta.sh.ui

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.transformWhile
import org.agrfesta.sh.ui.api.HomeResponse
import org.agrfesta.sh.ui.api.HomeStreamApiClient
import org.agrfesta.sh.ui.api.HomeStreamEvent
import java.io.IOException

/**
 * Each event reaches one connection only: a new connection receives nothing until the next event.
 * As in the real client, a rejected token closes the connection.
 */
class FakeHomeStreamApiClient : HomeStreamApiClient {
    private var events = Channel<HomeStreamEvent>(Channel.UNLIMITED)

    override fun streamHome(token: String): Flow<HomeStreamEvent> = flow {
        emitAll(events.receiveAsFlow().transformWhile { event ->
            emit(event)
            event != HomeStreamEvent.Unauthorized
        })
    }

    fun send(home: HomeResponse) {
        events.trySend(HomeStreamEvent.Data(home))
    }

    fun rejectToken() {
        events.trySend(HomeStreamEvent.Unauthorized)
    }

    /** Drops the open connection, and refuses the new ones until [restoreNetwork]. */
    fun dropNetwork() {
        events.close(IOException("network down"))
    }

    fun restoreNetwork() {
        events = Channel(Channel.UNLIMITED)
    }
}
