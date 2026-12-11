package de.example.sudoku.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import de.example.sudoku.logic.murdoku.SavedTutorialProgress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

/**
 * WP35: eigener Save-Slot für den Tutorial-Fortschritt
 * (GameRepository: „murdoku_tutorial_progress“) – Roundtrip + Clear.
 */
class TutorialProgressTest {

    private lateinit var file: File
    private lateinit var scope: CoroutineScope
    private lateinit var repo: GameRepository
    private val json = Json { ignoreUnknownKeys = true }

    private fun makeRepo(): GameRepository {
        file = File.createTempFile("sudoku-tut-test", ".preferences_pb")
        file.delete()
        scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val store: DataStore<Preferences> = PreferenceDataStoreFactory.create(scope = scope) { file }
        return GameRepository(store).also { repo = it }
    }

    @After
    fun tearDown() {
        if (::scope.isInitialized) scope.cancel()
        if (::file.isInitialized && file.exists()) file.delete()
    }

    @Test
    fun `Tutorial-Fortschritt Roundtrip und Clear`() = runBlocking {
        makeRepo()
        assertNull(repo.loadTutorialProgress())
        val p = SavedTutorialProgress(phase = 2, step = 14, active = true)
        repo.saveTutorialProgress(json.encodeToString(SavedTutorialProgress.serializer(), p))
        val back = repo.loadTutorialProgress()
            ?.let { json.decodeFromString(SavedTutorialProgress.serializer(), it) }
        assertEquals(p, back)
        repo.clearTutorialProgress()
        assertNull(repo.loadTutorialProgress())
    }

    @Test
    fun `Tutorial-Level-Slot liegt neben den normalen Level-Slots`() = runBlocking {
        makeRepo()
        // normaler Level-Slot und Tutorial-Slot unabhängig
        repo.saveMurdokuGame("bundled:Test", SavedMurdokuGame(size = 4, regions = List(16) { 0 }, victimCell = -1, victimPerson = -1, givens = List(16) { 0 }, clues = emptyList(), solution = List(16) { 0 }, values = List(16) { 0 }, levelId = "bundled:Test"))
        repo.saveMurdokuGame("tutorial:demo-4x4", SavedMurdokuGame(size = 4, regions = List(16) { 0 }, victimCell = -1, victimPerson = 4, givens = List(16) { 0 }, clues = emptyList(), solution = List(16) { 0 }, values = List(16) { 0 }, levelId = "tutorial:demo-4x4"))
        assertEquals(4, repo.loadMurdokuGame("tutorial:demo-4x4")?.victimPerson)
        assertEquals(-1, repo.loadMurdokuGame("bundled:Test")?.victimPerson)
        assertNull(repo.loadMurdokuGame("tutorial:wohnung-6x6"))
    }
}
