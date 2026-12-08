package de.example.sudoku.logic.murdoku.validation

import de.example.sudoku.logic.murdoku.BundledMurdokuLevel
import de.example.sudoku.logic.murdoku.MurdokuClueEval
import de.example.sudoku.logic.murdoku.MurdokuSolver
import de.example.sudoku.logic.murdoku.requireValid
import de.example.sudoku.logic.murdoku.toState
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.walkableCellsOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Spieler-Modell als Maßstab der Validierung (Fehlerbericht Seed 148886735270664):
 * Objekt-Hinweise werden als „neben einem <Objektname>“ angezeigt – die Auswertung
 * zählt deshalb JEDES gleichartige Objekt. Das Opfer wird vom Spieler platziert
 * (beweglich, Issue #57) – Lösungen mit woanders platziertem Opfer sind sichtbar.
 * Mehrdeutige Level muss die Validierung als MULTIPLE erkennen und damit ablehnen.
 */
class AmbiguityValidationTest {

    private val shelf = MurdokuObject.SHELF.ordinal + 1

    // ---------------------------------------------------------------- Mehrdeutigkeit

    /**
     * 5x5, Gebiet 0 = Spalten 3–4, Opfer (Person 5) frei platzierbar. Zwei Regale
     * (Zeile 3): Person 3 kann laut Hinweistext („neben einem Regal“, typbasiert)
     * auf Zelle 23 ODER 24 stehen – mit dem Opfer jeweils auf der anderen
     * Restspalte. Zwei vollständige, regelkonforme Lösungen (je genau ein
     * Verdächtiger im Opfer-Gebiet) ⇒ MULTIPLE.
     */
    @Test
    fun `mehrdeutiges Level wird als MULTIPLE abgelehnt`() {
        val size = 5
        val regions = IntArray(25) { if (it % 5 >= 3) 0 else 1 }
        val objects = IntArray(25).also { it[18] = shelf; it[19] = shelf }
        val clues = listOf(
            MurdokuClue(4, MurdokuClueType.IN_ROW, value = 0),
            MurdokuClue(4, MurdokuClueType.IN_COL, value = 0),
            MurdokuClue(1, MurdokuClueType.IN_ROW, value = 2),
            MurdokuClue(1, MurdokuClueType.IN_COL, value = 1),
            MurdokuClue(2, MurdokuClueType.IN_ROW, value = 3),
            MurdokuClue(2, MurdokuClueType.IN_COL, value = 2),
            MurdokuClue(3, MurdokuClueType.IN_ROW, value = 4),
            MurdokuClue(3, MurdokuClueType.NEXT_TO_OBJECT, other = 18)
        )
        val result = LevelValidator.validate(
            size = size, regions = regions, victimCell = 0,
            objects = objects, clues = clues, victimPerson = 5
        )
        assertEquals(ValidationResult.MULTIPLE, result)
    }

    // ------------------------------------------------- Gemeldetes Level (Seed 148886735270664)

    private val reportedRegions = intArrayOf(
        0,0,0,0,1,2,2, 0,0,0,0,1,2,2, 0,1,1,1,1,2,2,
        0,1,1,1,3,3,2, 0,0,1,3,3,3,2, 0,1,1,3,3,3,3, 1,1,1,3,3,3,3
    )
    private val reportedObjects = intArrayOf(
        0,0,0,0,60,2,0, 0,0,3,3,0,1,2, 4,0,0,0,0,2,0,
        0,4,0,0,0,8,0, 0,6,0,7,0,8,0, 5,0,0,0,0,8,0, 81,8,8,7,0,0,0
    )
    private val reportedClues = listOf(
        MurdokuClue(6, MurdokuClueType.IN_COL, value = 5),
        MurdokuClue(5, MurdokuClueType.IN_AREA, other = 1),
        MurdokuClue(3, MurdokuClueType.NEXT_TO_OBJECT, other = 44),
        MurdokuClue(1, MurdokuClueType.NEXT_TO_OBJECT, other = 19),
        MurdokuClue(2, MurdokuClueType.IN_AREA, other = 0),
        MurdokuClue(4, MurdokuClueType.NEXT_TO_OBJECT, other = 33),
        MurdokuClue(4, MurdokuClueType.NEXT_TO_OBJECT_TYPE, other = 7),
        MurdokuClue(4, MurdokuClueType.NEXT_TO_OBJECT, other = 31),
        MurdokuClue(4, MurdokuClueType.IN_AREA, other = 3),
        MurdokuClue(2, MurdokuClueType.CORNER)
    )

    /**
     * Kern des Fehlerberichts, Sicht des Referenz-Modells (Issue #57): Das Opfer ist
     * frei platzierbar – die zweite vollständige Lösung (Opfer auf einer BETT-Zelle)
     * wird dadurch sichtbar und muss das Level als MULTIPLE ablehnen. Unter der
     * früheren Fixierung (Opfer per Vorgabe am Tatort) blieb diese Lösung unsichtbar.
     */
    @Test
    fun `gemeldetes Level ist mit beweglichem Opfer mehrdeutig`() {
        val result = LevelValidator.validate(
            size = 7, regions = reportedRegions, victimCell = 8,
            objects = reportedObjects, clues = reportedClues, victimPerson = 7
        )
        assertEquals(ValidationResult.MULTIPLE, result)
    }

    /** Die eindeutige Lösung ist die intendierte Belegung (C auf Spalte 3/Zeile 6, Zelle 37). */
    @Test
    fun `eindeutige Loesung des gemeldeten Levels ist die intendierte`() {
        val givens = IntArray(49).also { it[8] = 7 }
        val solver = MurdokuSolver(
            size = 7, regions = reportedRegions, victimCell = 8,
            givens = givens, clues = reportedClues, objects = reportedObjects,
            walkable = walkableCellsOf(reportedObjects.toList()).toSet()
        )
        val solutions = solver.findSolutions(3)
        assertEquals(1, solutions.size)
        val intended = IntArray(49).also {
            it[0] = 2; it[8] = 7; it[20] = 1; it[24] = 5; it[32] = 4; it[37] = 3; it[47] = 6
        }
        assertEquals(intended.toList(), solutions[0].toList())
    }

    /**
     * Kern des Fehlerberichts: Der Spieler stellte C auf Spalte 2/Zeile 6 (Zelle 36),
     * neben das Regal auf Spalte 2/Zeile 7 (Zelle 43). Der angezeigte Hinweistext
     * („neben einem Regal“) ist damit erfüllt – die Auswertung muss das anerkennen.
     * (Die Platzierung scheitert im Spiel trotzdem sichtbar am Spaltenkonflikt mit
     * dem festliegenden Opfer, nicht mehr an der unsichtbaren Zell-Pinnerei.)
     */
    @Test
    fun `Nutzer-Platzierung von C erfuellt den Hinweistext`() {
        val clue = MurdokuClue(3, MurdokuClueType.NEXT_TO_OBJECT, other = 44)
        val userPlacement = IntArray(49).also { it[36] = 3 }
        assertTrue(MurdokuClueEval.holds(clue, userPlacement, 7, reportedRegions, 8, reportedObjects))
        assertFalse(MurdokuClueEval.violated(clue, userPlacement, 7, reportedRegions, 8, reportedObjects))
        // Intendierte Position (Zelle 37) erfüllt ebenfalls; Regal-freie Zelle nicht.
        val intended = IntArray(49).also { it[37] = 3 }
        assertTrue(MurdokuClueEval.holds(clue, intended, 7, reportedRegions, 8, reportedObjects))
        val farAway = IntArray(49).also { it[0] = 3 }
        assertFalse(MurdokuClueEval.holds(clue, farAway, 7, reportedRegions, 8, reportedObjects))
        assertTrue(MurdokuClueEval.violated(clue, farAway, 7, reportedRegions, 8, reportedObjects))
    }

    // ---------------------------------------------------------------- Opfer-Vorgabe

    private fun bundledLevel(victimPerson: Int, victimCell: Int) = BundledMurdokuLevel(
        title = "Test", size = 5,
        regions = List(25) { 0 }, regionNames = listOf(0), objects = List(25) { 0 },
        names = emptyList(), clueTexts = emptyList(),
        bundledVictimPerson = victimPerson, bundledVictimCell = victimCell
    )

    /**
     * Bewegliches Opfer (Issue #57): Das Opfer startet unpositioniert und ist KEINE
     * Vorgabe – die Opfer-Karte ist wählbar, die Tatort-Zelle editierbar. Die Position
     * aus den Leveldaten bleibt Metadaten.
     */
    @Test
    fun `Opfer startet unpositioniert und ist frei platzierbar`() {
        val state = bundledLevel(victimPerson = 3, victimCell = 7).toState()
        assertEquals(-1, state.victimCell)
        assertEquals(0, state.values[7])
        assertEquals(0, state.givens[7])
        assertFalse("Opfer noch nicht positioniert", state.victimSet)
        assertTrue("Opfer-Zelle muss editierbar sein", state.canEdit(7))
    }

    @Test
    fun `Opfer ohne bekannte Position startet unpositioniert`() {
        val state = bundledLevel(victimPerson = 3, victimCell = -1).toState()
        assertEquals(-1, state.victimCell)
        assertEquals(0, state.values[7])
        assertTrue(state.canEdit(7))
    }

    @Test
    fun `Opferzelle ausserhalb des Grids wirft statt kaputten Zustand zu bauen`() {
        assertThrows(IllegalArgumentException::class.java) {
            bundledLevel(victimPerson = 3, victimCell = 25).requireValid()
        }
    }
}
