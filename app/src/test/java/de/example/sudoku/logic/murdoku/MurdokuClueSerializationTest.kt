package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Persistierte Clues (SavedMurdokuGame) duerfen beim neuen Feld [MurdokuClue.alternatives]
 * und den neuen Typen (ANY_OF, NOT_NEXT_TO_OBJECT_TYPE, NOT_CORNER) abwaertskompatibel bleiben.
 */
class MurdokuClueSerializationTest {

    @Test
    fun `alter Clue ohne alternatives-Feld deserialisiert mit leerer Liste`() {
        val clue = Json.decodeFromString<MurdokuClue>(
            """{"suspect":2,"type":"IN_ROW","other":0,"value":1,"value2":-1}"""
        )
        assertEquals(2, clue.suspect)
        assertEquals(MurdokuClueType.IN_ROW, clue.type)
        assertEquals(1, clue.value)
        assertEquals(emptyList<MurdokuClue>(), clue.alternatives)
    }

    @Test
    fun `ANY_OF-Clue mit Alternativen ueberlebt Roundtrip`() {
        val original = MurdokuClue(
            2, MurdokuClueType.ANY_OF,
            alternatives = listOf(
                MurdokuClue(2, MurdokuClueType.FIRST_COL),
                MurdokuClue(2, MurdokuClueType.LAST_COL)
            )
        )
        val decoded = Json.decodeFromString<MurdokuClue>(Json.encodeToString(MurdokuClue.serializer(), original))
        assertEquals(original, decoded)
    }

    @Test
    fun `neue Typen serialisieren per Name`() {
        assertEquals(
            MurdokuClueType.NOT_NEXT_TO_OBJECT_TYPE,
            Json.decodeFromString<MurdokuClue>("""{"suspect":1,"type":"NOT_NEXT_TO_OBJECT_TYPE","other":3,"value":0,"value2":-1}""").type
        )
        assertEquals(
            MurdokuClueType.NOT_CORNER,
            Json.decodeFromString<MurdokuClue>("""{"suspect":1,"type":"NOT_CORNER","other":0,"value":0,"value2":-1}""").type
        )
    }
}
