package org.agrfesta.sh.ui.auth

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import org.agrfesta.sh.ui.platform.TokenRepository

class AuthViewModel(
    private val tokenRepository: TokenRepository,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    // Android can recreate the activity while the token is being saved: the event waits for the next collector.
    private val _navigationEvent = Channel<Unit>(Channel.CONFLATED)
    val navigationEvent: Flow<Unit> = _navigationEvent.receiveAsFlow()

    fun saveToken(token: String) {
        scope.launch(ioDispatcher) {
            tokenRepository.saveToken(token)
            _navigationEvent.send(Unit)
        }
    }
}
