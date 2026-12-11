package de.example.sudoku.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.GameMode
import de.example.sudoku.model.GameState
import de.example.sudoku.model.KillerCage
import de.example.sudoku.model.MurdokuState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GameRepositoryTest {

    private lateinit var file: File
    private lateinit var scope: CoroutineScope
    private lateinit var store: DataStore<Preferences>

    private fun makeRepo(): GameRepository {
        file = File.createTempFile("sudoku-test", ".preferences_pb")
        file.delete()
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        store = PreferenceDataStoreFactory.create(scope = scope) { file }
        return GameRepository(store)
    }

    @After
    fun tearDown() {
        if (::scope.isInitialized) scope.cancel()
        if (::file.isInitialized && file.exists()) file.delete()
    }

    private fun fullSolution(): List<Int> {
        // Gültiges gelöstes Sudoku (Zeile für Zeile).
        return listOf(
            5, 3, 4, 6, 7, 8, 9, 1, 2,
            6, 7, 2, 1, 9, 5, 3, 4, 8,
            1, 9, 8, 3, 4, 2, 5, 6, 7,
            8, 5, 9, 7, 6, 1, 4, 2, 3,
            4, 2, 6, 8, 5, 3, 7, 9, 1,
            7, 1, 3, 9, 2, 4, 8, 5, 6,
            9, 6, 1, 5, 3, 7, 2, 8, 4,
            2, 8, 7, 4, 1, 9, 6, 3, 5,
            3, 4, 5, 2, 8, 6, 1, 7, 9
        )
    }

    private fun playingState(): GameState {
        val solution = fullSolution()
        val puzzle = solution.mapIndexed { i, v -> if (i < 40) v else 0 }
        val values = puzzle.toMutableList().also { it[45] = solution[45]; it[50] = solution[50] }
        val notes = List(81) { i -> if (i in 41..44) setOf(1, 5, 9) else emptySet() }
        val autoNotes = List(81) { i -> if (i in 60..63) setOf(2, 3) else emptySet() }
        return GameState(
            mode = GameMode.NORMAL,
            difficulty = Difficulty.HARD,
            puzzle = puzzle,
            solution = solution,
            values = values,
            notes = notes,
            autoNotes = autoNotes,
            autoManualCells = setOf(60, 61),
            selected = 17,
            mistakes = 2,
            hints = 3,
            undoDepth = 4,
            isLoading = false,
            message = de.example.sudoku.model.GameMessage.Select
        )
    }

    @Test
    fun `RoundTrip - speichern und laden liefert denselben Spielstand`() = runBlocking {
        val repo = makeRepo()
        val state = playingState()

        repo.saveGame(SavedGame.from(state, 777))
        val loaded = repo.load()

        assertNotNull("Spielstand sollte geladen werden", loaded.game)
        val restored = loaded.game!!.toState()

        assertEquals(state.puzzle, restored.puzzle)
        assertEquals(state.solution, restored.solution)
        assertEquals(state.values, restored.values)
        assertEquals(state.notes, restored.notes)
        assertEquals(state.autoNotes, restored.autoNotes)
        assertEquals(state.autoManualCells, restored.autoManualCells)
        assertEquals(state.selected, restored.selected)
        assertEquals(state.mistakes, restored.mistakes)
        assertEquals(state.hints, restored.hints)
        assertEquals(777, loaded.game!!.elapsed)
    }

    @Test
    fun `Reload - nach erneutem Oeffnen bleibt der Stand erhalten`() = runBlocking {
        // Erstes "App-Leben": Spiel speichern, DataStore schließen.
        val repo1 = makeRepo()
        repo1.saveGame(SavedGame.from(playingState(), 42))
        scope.cancel()
        // androidx DataStore meldet "multiple DataStores active for the same file",
        // wenn beim erneuten Oeffnen der alte Scope noch nicht vollstaendig
        // abgeschlossen ist. join() wartet deterministisch auf den Abschluss
        // (cancel allein genuegt nicht - das machte den Test intermittierend rote).
        runBlocking { scope.coroutineContext[Job]!!.join() }

        // Zweites "App-Leben": neue DataStore-Instanz auf derselben Datei.
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        store = PreferenceDataStoreFactory.create(scope = scope) { file }
        val repo2 = GameRepository(store)

        val loaded = repo2.load()
        assertNotNull("Spielstand sollte nach 'Neustart' geladen werden", loaded.game)
        val restored = loaded.game!!.toState()
        assertEquals(playingState().values, restored.values)
        assertEquals(42, loaded.game!!.elapsed)
    }

    @Test
    fun `MurdokuRoundTrip - Marks, Namen, Gebiete, begehbare Objekte und Hinweise überleben den Trip`() = runBlocking {
        val repo = makeRepo()
        val size = 5
        val cells = size * size
        val regions = List(cells) { 0 }.toMutableList().also { it[16] = 1; it[23] = 1 }
        val state = MurdokuState(
            difficulty = Difficulty.EASY,
            size = size,
            regions = regions,
            regionNames = listOf(2, 5),
            victimCell = 23,
            victimPerson = 5,
            givens = List(cells) { 0 }.toMutableList().also { it[23] = 5 }.toList(),
            clues = listOf(de.example.sudoku.model.MurdokuClue(1, de.example.sudoku.model.MurdokuClueType.IN_ROW, value = 0)),
            objects = List(cells) { 0 }.toMutableList().also { it[0] = 3 }.toList(),
            walkable = listOf(0),
            solution = List(cells) { 0 }.toMutableList().also {
                it[0] = 1; it[7] = 2; it[14] = 3; it[16] = 4; it[23] = 5
            }.toList(),
            values = List(cells) { 0 }.toMutableList().also { it[23] = 5; it[7] = 2 }.toList(),
            marks = List(cells) { 0 }.toMutableList().also { it[3] = 1 shl 0 }.toList(),
            notes = List(cells) { 0 }.toMutableList().also { it[5] = 1 shl 1 }.toList(),
            names = listOf(0, 1, 2, 3, 4),
            selectedCell = 7,
            selectedPerson = 1,
            mistakes = 2,
            hints = 3,
            isLoading = false
        )
        repo.saveMurdokuGame("bundled:test", SavedMurdokuGame.from(state, 123))
        val loaded = repo.loadMurdokuGame("bundled:test")
        assertNotNull(loaded)
        val restored = loaded!!.toState()
        assertEquals(state.regions, restored.regions)
        assertEquals(state.regionNames, restored.regionNames)
        assertEquals(state.objects, restored.objects)
        assertEquals(state.walkable, restored.walkable)
        assertEquals(state.values, restored.values)
        assertEquals(state.marks, restored.marks)
        assertEquals(state.notes, restored.notes)
        assertTrue(restored.isNoted(5, 2))
        assertEquals(state.names, restored.names)
        assertEquals(state.clues, restored.clues)
        assertEquals(2, restored.mistakes)
        assertEquals(3, restored.hints)
        assertEquals(123, loaded.elapsed)
        assertTrue(restored.isMarked(3, 1))
        // Täterermittlung aus der wiederhergestellten Lösung: p4 teilt das Gebiet mit dem Opfer
        assertEquals(4, de.example.sudoku.logic.murdoku.MurdokuRules.culprit(state.solution.toIntArray(), size, regions.toIntArray(), 23))
    }

    @Test
    fun `MurdokuRoundTrip - Undo-Historie überlebt den Trip (WP30, Referenz persistiert Undo)`() = runBlocking {
        val repo = makeRepo()
        val size = 4
        val cells = size * size
        val state = MurdokuState(
            difficulty = Difficulty.EASY,
            size = size,
            regions = List(cells) { 0 },
            victimCell = -1,
            victimPerson = 4,
            givens = List(cells) { 0 },
            clues = listOf(de.example.sudoku.model.MurdokuClue(1, de.example.sudoku.model.MurdokuClueType.IN_ROW, value = 0)),
            solution = List(cells) { 0 }.toMutableList().also { it[0] = 1; it[5] = 2; it[10] = 3; it[15] = 4 }.toList(),
            values = List(cells) { 0 }.toMutableList().also { it[0] = 1 }.toList(),
            isLoading = false
        )
        val undo = listOf(
            SavedMurdokuUndo(List(cells) { 0 }, List(cells) { 0 }, List(cells) { 0 }, -1, 1, -1, 4),
            SavedMurdokuUndo(List(cells) { 0 }.toMutableList().also { it[0] = 1 }.toList(), List(cells) { 0 }, List(cells) { 0 }, 0, 1, -1, 4)
        )
        repo.saveMurdokuGame("gen:1:4", SavedMurdokuGame.from(state, 42, undo))
        val loaded = repo.loadMurdokuGame("gen:1:4")
        assertNotNull(loaded)
        assertEquals(undo, loaded!!.undo)
        // alter Spielstand ohne Undo-Feld bleibt kompatibel (leer)
        assertEquals(0, SavedMurdokuGame.from(state, 1).undo.size)
    }

    @Test
    fun `MurdokuPerLevel - zwei Level haben unabhängige Spielstände, solved und bestHints persistieren (WP33)`() = runBlocking {
        val repo = makeRepo()
        val size = 4
        val cells = size * size
        fun stateWith(levelId: String, placed: Int) = MurdokuState(
            difficulty = Difficulty.EASY,
            size = size,
            regions = List(cells) { 0 },
            victimCell = -1,
            victimPerson = 4,
            givens = List(cells) { 0 },
            clues = listOf(de.example.sudoku.model.MurdokuClue(1, de.example.sudoku.model.MurdokuClueType.IN_ROW, value = 0)),
            solution = List(cells) { 0 },
            values = List(cells) { 0 }.toMutableList().also { if (placed >= 0) it[placed] = 1 }.toList(),
            levelId = levelId,
            isLoading = false
        )
        // Level A und B unterschiedlich speichern
        repo.saveMurdokuGame("bundled:a", SavedMurdokuGame.from(stateWith("bundled:a", -1), 10))
        repo.saveMurdokuGame("bundled:b", SavedMurdokuGame.from(stateWith("bundled:b", 5), 20))
        assertEquals(0, repo.loadMurdokuGame("bundled:a")!!.values[0])
        assertEquals(1, repo.loadMurdokuGame("bundled:b")!!.values[5])
        assertEquals(10, repo.loadMurdokuGame("bundled:a")!!.elapsed)
        assertEquals(20, repo.loadMurdokuGame("bundled:b")!!.elapsed)
        // letzter Stand: Level B
        repo.saveLastMurdokuLevel("bundled:b")
        assertEquals("bundled:b", repo.loadLastMurdokuLevel())
        // solved-set + best hints
        repo.saveMurdokuSolved(setOf("bundled:a"))
        assertEquals(setOf("bundled:a"), repo.loadMurdokuSolved())
        repo.saveMurdokuBestHints(mapOf("bundled:a" to 0, "bundled:b" to 3))
        assertEquals(0, repo.loadMurdokuBestHints()["bundled:a"])
        assertEquals(3, repo.loadMurdokuBestHints()["bundled:b"])
        // Löschen eines Levels löscht nur dessen Slot
        repo.deleteMurdokuGame("bundled:a")
        assertEquals(null, repo.loadMurdokuGame("bundled:a"))
        assertEquals(1, repo.loadMurdokuGame("bundled:b")!!.values[5])
    }

    @Test
    fun `MurdokuRoundTrip - 4x4-Spielstand überlebt den Neustart (Issue 32)`() = runBlocking {
        // Generator und Generate-Dialog erlauben 4x4; toState() verlangte früher
        // 5..16 und warf beim App-Start – der Spielstand wurde still verworfen.
        val repo = makeRepo()
        val size = 4
        val cells = size * size
        val regions = List(cells) { 0 }.toMutableList().also { it[9] = 1; it[15] = 1 }.toList()
        val state = MurdokuState(
            difficulty = Difficulty.EASY,
            size = size,
            regions = regions,
            victimCell = 15,
            victimPerson = 4,
            givens = List(cells) { 0 }.toMutableList().also { it[15] = 4 }.toList(),
            clues = listOf(de.example.sudoku.model.MurdokuClue(1, de.example.sudoku.model.MurdokuClueType.IN_ROW, value = 0)),
            solution = List(cells) { 0 }.toMutableList().also {
                it[0] = 1; it[5] = 2; it[10] = 3; it[15] = 4
            }.toList(),
            values = List(cells) { 0 }.toMutableList().also { it[0] = 1; it[5] = 2; it[15] = 4 }.toList(),
            marks = List(cells) { 0 }.toMutableList().also { it[3] = 1 shl 0 }.toList(),
            names = listOf(0, 1, 2, 3),
            selectedCell = 5,
            selectedPerson = 3,
            isLoading = false
        )
        repo.saveMurdokuGame("bundled:test2", SavedMurdokuGame.from(state, 42))
        val loaded = repo.loadMurdokuGame("bundled:test2")
        assertNotNull(loaded)
        // wirft vor dem Fix eine IllegalArgumentException (size in 5..16)
        val restored = loaded!!.toState()
        assertEquals(4, restored.size)
        assertEquals(state.values, restored.values)
        assertEquals(state.regions, restored.regions)
        assertEquals(state.marks, restored.marks)
        assertEquals(state.clues, restored.clues)
        assertEquals(42, loaded.elapsed)
    }

    @Test
    fun `KillerCages - runden den Trip`() = runBlocking {
        val repo = makeRepo()
        val solution = fullSolution()
        val puzzle = List(81) { 0 }
        val cages = (0..8).map { row ->
            KillerCage(cells = (row * 9 until row * 9 + 9).toList(), sum = 45)
        }
        val state = GameState(
            mode = GameMode.KILLER,
            difficulty = Difficulty.EASY,
            cages = cages,
            puzzle = puzzle,
            solution = solution,
            values = puzzle,
            isLoading = false
        )
        repo.saveGame(SavedGame.from(state, 0))
        val restored = repo.load().game!!.toState()
        assertEquals(cages, restored.cages)
    }

    @Test
    fun `updateStats - parallele Updates aus zwei Kontexten gehen nicht verloren (Issue 35)`() = runBlocking {
        // Issue #35: Sudoku- und Murdoku-ViewModel machen je read-modify-write auf
        // denselben Stats. updateStats serialisiert über die DataStore-Transaktion –
        // 2 x 25 parallel gestartete Updates müssen alle 50 ankommen.
        val repo = makeRepo()
        val jobs = (1..25).map { i ->
            launch { repo.updateStats { it.update("A") { e -> e.copy(played = e.played + 1) } } }
        } + (1..25).map {
            launch { repo.updateStats { it.update("B") { e -> e.copy(solved = e.solved + 1) } } }
        }
        jobs.joinAll()
        val stats = repo.loadStats()
        assertEquals(25, stats["A"].played)
        assertEquals(25, stats["B"].solved)
    }
}
