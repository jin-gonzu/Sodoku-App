package de.example.sudoku

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicLong

/**
 * Serialisiert asynchrone Schreibzugriffe auf den Spielstand.
 *
 * Conflated: es zählt nur der jeweils neueste Stand, und die Reihenfolge bleibt garantiert.
 * Jeder Stand trägt eine monotone Sequenznummer; veraltete Writes werden verworfen,
 * damit ein asynchroner Write nie einen neueren, blockierend geschriebenen Stand überschreibt.
 *
 * Der Writer läuft im übergebenen [scope] (bei den ViewModels ein eigener Scope, damit
 * blockierende Saves in onStop() den Writer nicht blockieren).
 */
internal class SaveQueue<T>(
    scope: CoroutineScope,
    private val write: suspend (T) -> Unit
) {
    private val requests = Channel<Pair<Long, T>>(Channel.CONFLATED)
    private val seq = AtomicLong(0)
    private val lastWritten = AtomicLong(0)
    private val mutex = Mutex()

    init {
        scope.launch {
            for ((s, item) in requests) {
                mutex.withLock {
                    if (s > lastWritten.get()) {
                        runCatching { write(item) }
                        lastWritten.updateAndGet { cur -> maxOf(cur, s) }
                    }
                }
            }
        }
    }

    /** Asynchroner Write über den Writer-Scope. */
    fun enqueue(item: T) {
        requests.trySend(seq.incrementAndGet() to item)
    }

    /** Blockierender Write (z. B. aus Activity.onStop()), mit Timeout. */
    fun saveNow(item: T, timeoutMs: Long = 2_000) {
        val s = seq.incrementAndGet()
        runBlocking {
            withTimeoutOrNull(timeoutMs) {
                mutex.withLock {
                    runCatching { write(item) }
                    lastWritten.updateAndGet { cur -> maxOf(cur, s) }
                }
            }
        }
    }
}
