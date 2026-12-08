package de.example.sudoku

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * SaveQueue (Issue #34): Schreibfehler dürfen nie als geschrieben verbucht werden,
 * der Stand wird wiederholt; ein Retry verdrängt nie einen neueren Stand, und ein
 * saveNow-Timeout verwirft den Stand nicht, sondern reiht ihn nach.
 */
class SaveQueueTest {

    /**
     * Eigener Scope fuer die Queue: der Writer ist eine Endlosschleife und darf kein
     * Kind des runBlocking-Jobs sein (runBlocking wuerde am Testende auf ihn warten).
     * Gleicher Dispatcher -> alles laeuft auf einem Thread, deterministisch.
     */
    private fun CoroutineScope.queueScope(): CoroutineScope = CoroutineScope(coroutineContext + Job())

    /** Wartet bis [cond] wahr ist (max. 5 s) und liefert false bei Timeout. */
    private suspend fun await(cond: () -> Boolean): Boolean {
        repeat(500) {
            if (cond()) return true
            delay(10)
        }
        return cond()
    }

    @Test
    fun `Schreibfehler wird wiederholt und erst bei Erfolg verbucht`() = runBlocking {
        val written = mutableListOf<Int>()
        val errors = mutableListOf<Throwable>()
        var failuresLeft = 2
        val queue = SaveQueue<Int>(queueScope(), write = { v ->
            if (failuresLeft > 0) {
                failuresLeft--
                throw IOException("disk full")
            }
            written.add(v)
        }, retryDelayMs = 20, onWriteError = { errors.add(it) })

        queue.enqueue(42)
        // vor dem Fix war lastWritten auch beim Fehler verbucht -> kein Retry, Stand verloren
        assertTrue("Stand muss nach Fehlern wiederholt geschrieben werden", await { written.isNotEmpty() })
        assertEquals(listOf(42), written)
        assertEquals("beide Fehlversuche müssen gemeldet werden", 2, errors.size)
        assertTrue(errors.all { it is IOException })
    }

    @Test
    fun `Retry verdraengt nie einen neueren Stand`() = runBlocking {
        val written = mutableListOf<Int>()
        val queue = SaveQueue<Int>(queueScope(), write = { v ->
            if (v == 1) throw IOException("io") // Stand 1 schlägt IMMER fehl
            written.add(v)
        }, retryDelayMs = 50, onWriteError = {})

        queue.enqueue(1)
        delay(30) // Writer hat (1) übernommen, ist fehlgeschlagen und im Retry-Delay
        queue.enqueue(2) // neuerer Stand – darf vom Retry nie verdrängt werden
        assertTrue("neuerer Stand muss geschrieben werden", await { 2 in written })
        assertFalse("fehlgeschlagener, überholter Stand darf nie landen", 1 in written)
        assertEquals(listOf(2), written)
    }

    @Test
    fun `saveNow-Timeout verwirft den Stand nicht, sondern zieht ihn nach`() = runBlocking {
        val written = mutableListOf<Int>()
        val queue = SaveQueue<Int>(queueScope(), write = { v ->
            delay(200)
            written.add(v)
        }, retryDelayMs = 10, onWriteError = {})

        val t0 = System.currentTimeMillis()
        queue.saveNow(7, timeoutMs = 50) // write() dauert länger als das Timeout
        val elapsed = System.currentTimeMillis() - t0
        assertTrue("saveNow muss nach dem Timeout zurückkehren (${elapsed}ms)", elapsed < 1_000)
        assertTrue("Stand muss asynchron nachgezogen werden", await { 7 in written })
        assertEquals(listOf(7), written)
    }

    @Test
    fun `saveNow schreibt blockierend und die Reihenfolge bleibt erhalten`() = runBlocking {
        val written = mutableListOf<Int>()
        val queue = SaveQueue<Int>(queueScope(), write = { v -> written.add(v) }, onWriteError = {})

        queue.saveNow(3)
        queue.saveNow(5)
        assertEquals("beide blockierenden Writes kommen der Reihe nach an", listOf(3, 5), written)
        queue.enqueue(1)
        queue.enqueue(2)
        assertTrue(await { written.size == 4 })
        assertEquals(listOf(3, 5, 1, 2), written)
    }
}
