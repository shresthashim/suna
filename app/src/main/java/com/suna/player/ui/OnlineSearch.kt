package com.suna.player.ui

import androidx.compose.runtime.*
import com.suna.player.data.StreamResult
import com.suna.player.online.Audius
import com.suna.player.online.CatalogError
import kotlinx.coroutines.*

/** Online searches have their own text and never populate the local recent-search list. */
internal class OnlineSearch(private val client: Audius, private val scope: CoroutineScope) {
    var query by mutableStateOf("")
        private set
    var results by mutableStateOf<List<StreamResult>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var submitted by mutableStateOf<String?>(null)
        private set
    private var request: Job? = null

    fun edit(text: String) {
        cancel()
        submitted = null
        error = null
        results = emptyList()
        query = text.lineSequence().firstOrNull().orEmpty().take(120)
    }

    fun cancel() {
        request?.cancel()
        request = null
        if (loading) submitted = null
        loading = false
    }

    fun search(text: String = query) {
        cancel()
        val term = text.trim()
        query = term
        submitted = term
        loading = true
        error = null
        results = emptyList()
        request = scope.launch {
            try {
                val found = withTimeoutOrNull(18_000) { client.find(term.takeIf { it.isNotEmpty() }) }
                ensureActive()
                if (found == null) error = "Audius took too long to respond. Try again."
                else results = found
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (isActive) error = when ((e as? CatalogError)?.status) {
                    429 -> "Audius is busy. Try again in a little while."
                    in 500..599 -> "Audius is temporarily unavailable."
                    else -> "Couldn’t reach Audius. Check your connection and try again."
                }
            } finally {
                if (isActive) loading = false
            }
        }
    }
}
