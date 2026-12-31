package vn.paymentalert.app.ui.screens

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import vn.paymentalert.app.AcceptedEventSignal

internal suspend fun collectHomeTransferMotion(
    lifecycle: Lifecycle,
    homeSelected: Flow<Boolean>,
    isHomeSelected: () -> Boolean,
    events: Flow<AcceptedEventSignal>,
    accountUid: String,
    sessionGeneration: Long = 0,
    sessionCurrent: () -> Boolean = { true },
    play: suspend (String) -> Unit,
) {
    lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
        homeSelected.collectLatest { selected ->
            if (!selected) return@collectLatest
            events.filter { it.accountUid == accountUid && it.sessionGeneration == sessionGeneration }.collect { signal ->
                // The outgoing Home stays composed during Crossfade. Read the selected route
                // again before playing in case its flow has yet to cancel this collector.
                if (sessionCurrent() && isHomeSelected() && lifecycle.currentState == Lifecycle.State.RESUMED) {
                    play(signal.transactionId)
                }
            }
        }
    }
}
