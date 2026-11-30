package de.example.sudoku.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.GameMode
import de.example.sudoku.model.GameState
import de.example.sudoku.model.KillerCage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
}
