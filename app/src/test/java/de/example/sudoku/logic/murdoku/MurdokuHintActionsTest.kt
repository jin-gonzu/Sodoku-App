package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/**
 * Referenz-Paritaet des Hint-Aktions-Modells (WP22, Referenz DeductionEngine.nextHint):
 * Korrekturen zuerst (falsche Figur, falsches Kreuz, falsche Notiz), danach
 * die erste noch nicht ausgefuehrte Aktion des Ableitungslaufs vom Spieler-Brett.
 */
class MurdokuHintActionsTest {

    private val size = 4
    private val cells = size * size
    private val regions = IntArray(cells) { it / 4 / 2 }

    /** Voll loesbares Szenario: p1 (0,0), p2 (1,1), p3 (2,2), Opfer p4 (3,3). */
    private val rowColClues = listOf(
        MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0),
        MurdokuClue(1, MurdokuClueType.IN_COL, value = 0),
        MurdokuClue(2, MurdokuClueType.IN_ROW, value = 1),
        MurdokuClue(2, MurdokuClueType.IN_COL, value = 1),
        MurdokuClue(3, MurdokuClueType.IN_ROW, value = 2),
        MurdokuClue(3, MurdokuClueType.IN_COL, value = 2)
    )

    private fun nextAction(
        values: IntArray = IntArray(cells),
        notes: List<Int> = List(cells) { 0 },
        marks: List<Int> = List(cells) { 0 },
        clues: List<MurdokuClue> = rowColClues
    ) = MurdokuHintActions.nextAction(
        values = values, size = size, regions = regions, victimCell = -1,
        givens = IntArray(cells), clues = clues, notes = notes, marks = marks,
        objects = IntArray(cells), walkable = (0 until cells).toSet(), victimPerson = size
    )

    @Test
    fun `leeres Brett - erster Schritt ist PLACE der feststehenden Person`() {
        val action = nextAction()
        assertNotNull(action)
        assertEquals(MurdokuHintActionKind.PLACE, action!!.kind)
        assertEquals(1, action.person)
        assertEquals(listOf(0), action.cells)
    }

    @Test
    fun `falsche Platzierung wird vor jeder Deduktion entfernt`() {
        // p1 steht auf (0,1) – die Engine-Loesung sagt (0,0)
        val action = nextAction(values = IntArray(cells).also { it[1] = 1 })
        assertNotNull(action)
        assertEquals(MurdokuHintActionKind.UNPLACE, action!!.kind)
        assertEquals(1, action.person)
        assertEquals(listOf(1), action.cells)
        assertEquals("player_error", action.step.ruleId)
    }

    @Test
    fun `falsches Kreuz wird entfernt - dort steht laut Engine jemand`() {
        val marks = MurdokuRules.toggleCross(List(cells) { 0 }, 0, size, cells)
        val action = nextAction(marks = marks)
        assertNotNull(action)
        assertEquals(MurdokuHintActionKind.UNCROSS, action!!.kind)
        assertEquals(listOf(0), action.cells)
    }

    @Test
    fun `einzelne Notiz setzt die Person - falsche einzelne Notiz wird entfernt`() {
        // Notizen von p2: nur Zelle 5 – die Engine-Loesung sagt p2@5 -> PLACE
        val notes = MurdokuRules.toggleMark(List(cells) { 0 }, 5, 2, cells)
        val action = nextAction(notes = notes)
        assertNotNull(action)
        assertEquals(MurdokuHintActionKind.PLACE, action!!.kind)
        assertEquals(2, action.person)
        assertEquals(listOf(5), action.cells)

        // Notizen von p2: nur Zelle 6 (falsch) -> UNMARK
        val wrongNotes = MurdokuRules.toggleMark(List(cells) { 0 }, 6, 2, cells)
        val correction = nextAction(notes = wrongNotes)
        assertNotNull(correction)
        assertEquals(MurdokuHintActionKind.UNMARK, correction!!.kind)
        assertEquals(2, correction.person)
        assertEquals(listOf(6), correction.cells)
    }

    @Test
    fun `Kreuz umfasst nur leerlaufende Zellen mit lastBy - erledigte werden uebersprungen`() {
        // p1 und p2 sind auf Zeile 0 beschraenkt, p3 auf Zeile 2 -> das Opfer ist
        // die einzige Person fuer Zeile 1 (Hidden Single) und verliert alle anderen
        // Zellen: die Zeile 3 (12-15) laeuft fuer JEDEN leer -> CROSS mit lastBy.
        val rowClues = listOf(
            MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0),
            MurdokuClue(2, MurdokuClueType.IN_ROW, value = 0),
            MurdokuClue(3, MurdokuClueType.IN_ROW, value = 2)
        )
        val action = nextAction(clues = rowClues)
        assertNotNull(action)
        assertEquals(MurdokuHintActionKind.CROSS, action!!.kind)
        assertEquals(4, action.person)
        assertEquals(listOf(12, 13, 14, 15), action.cells)
        // lastBy: das Opfer war der letzte moegliche Beleger dieser Zellen
        assertEquals(mapOf(12 to listOf(4), 13 to listOf(4), 14 to listOf(4), 15 to listOf(4)), action.lastBy)

        // Bereits gekreuzte Zellen werden uebersprungen: sind 12-15 alle gekreuzt,
        // ist der Schritt erledigt und der Lauf findet keinen weiteren Schritt.
        var marks = List(cells) { 0 }
        for (c in 12..15) marks = MurdokuRules.toggleCross(marks, c, size, cells)
        val next = nextAction(clues = rowClues, marks = marks)
        assertEquals(null, next)
    }
}
