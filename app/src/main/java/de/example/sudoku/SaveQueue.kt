package de.example.sudoku

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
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
 * Schreibfehler werden nicht als geschrieben verbucht (Issue #34): [lastWritten] rückt
 * nur bei erfolgreichem Write vor, der fehlgeschlagene Stand wird nach [retryDelayMs]
 * erneut versucht. Ein Retry verdrängt nie einen neueren Stand – ist seit dem Fehlschlag
 * ein neuerer Stand eingereiht, übernimmt dieser (Conflated-Semantik: der neueste Stand
 * geht durch einen Write-Fehler nie verloren). Auch ein [saveNow]-Timeout verwirft den
 * Stand nicht, sondern reiht ihn asynchron nach.
 *
 * Der Writer läuft im übergebenen [scope] (bei den ViewModels ein eigener Scope, damit
 * blockierende Saves in onStop() den Writer nicht blockieren).
 */
internal class SaveQueue<T>(
    scope: CoroutineScope,
    private val write: suspend (T) -> Unit,
    private val retryDelayMs: Long = 1_000,
    private val onWriteError: (Throwable) -> Unit = { e ->
        Log.e("SaveQueue", "Spielstand-Schreibfehler, Retry läuft", e)
    }
) {
    private val requests = Channel<Pair<Long, T>>(Channel.CONFLATED)
    private val seq = AtomicLong(0)
    private val lastWritten = AtomicLong(0)
    private val mutex = Mutex()

    /**
     * Serialisiert Sequenz-Vergabe und Channel-Sends: Einem Retry darf kein neuerer
     * Stand „untergejubelt" werden, der dann im Conflated-Kanal verdrängt würde.
     */
    private val sendLock = Any()

    init {
        scope.launch {
            for ((s, item) in requests) {
                val ok = mutex.withLock { tryWrite(s, item) }
                if (!ok) {
                    delay(retryDelayMs)
                    // nur erneut einreihen, wenn kein neuerer Stand seitdem wartet
                    synchronized(sendLock) {
                        if (s >= seq.get()) requests.trySend(s to item)
                    }
                }
            }
        }
    }

    /** Asynchroner Write über den Writer-Scope. */
    fun enqueue(item: T) {
        synchronized(sendLock) {
            requests.trySend(seq.incrementAndGet() to item)
        }
    }

    /** Blockierender Write (z. B. aus Activity.onStop()), mit Timeout. */
    fun saveNow(item: T, timeoutMs: Long = 1_000) {
        val s = synchronized(sendLock) { seq.incrementAndGet() }
        val written = runBlocking {
            withTimeoutOrNull(timeoutMs) {
                mutex.withLock { tryWrite(s, item) }
            }
        }
        if (written != true) {
            // Timeout oder Fehler: Stand asynchron nachziehen statt ihn zu verwerfen
            synchronized(sendLock) {
                if (s >= seq.get()) requests.trySend(s to item)
            }
        }
    }

    /**
     * Schreibt [item], wenn [seqNo] neuer ist als alles bereits Geschriebene.
     * true = erledigt (geschrieben oder veraltet), false = fehlgeschlagen und nicht
     * verbucht – der Aufrufer muss einen Retry veranlassen.
     */
    private suspend fun tryWrite(seqNo: Long, item: T): Boolean {
        if (seqNo <= lastWritten.get()) return true // veraltet: neuerer Stand existiert schon
        val ok = runCatching { write(item) }
            .onFailure { e ->
                if (e is CancellationException) throw e // Abbruch ist kein Schreibfehler
                onWriteError(e)
            }
            .isSuccess
        if (ok) lastWritten.updateAndGet { cur -> maxOf(cur, seqNo) }
        return ok
    }
}
