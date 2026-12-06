package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MurdokuSolverTest {

    // 5x5: p1 -> (0,0)=0, p2 -> (1,2)=7, p3 -> (2,4)=14, p4 -> (3,1)=16, p5 -> (4,3)=23 (Opfer)
    private val size = 5
    private val solution = IntArray(25).also {
        it[0] = 1; it[7] = 2; it[14] = 3; it[16] = 4; it[23] = 5
    }
    private val victimCell = 23
    private val regions = IntArray(25) { 0 }.also { it[16] = 1; it[23] = 1 }

    @Test
    fun `ANY_OF-Clue schraenkt Loesungen auf die Alternativen ein`() {
        val givens = IntArray(25).also { it[victimCell] = 5 }
        // p2 darf nur in Spalte 0 oder Spalte 4 stehen
        val anyOf = MurdokuClue(
            2, MurdokuClueType.ANY_OF,
            alternatives = listOf(
                MurdokuClue(2, MurdokuClueType.IN_COL, value = 0),
                MurdokuClue(2, MurdokuClueType.IN_COL, value = 4)
            )
        )
        val solver = MurdokuSolver(size, regions, victimCell, givens, listOf(anyOf))
        val found = solver.findSolutions(200)
        assertTrue(found.isNotEmpty())
        assertTrue(found.all { it.indexOf(2) % 5 in listOf(0, 4) })
    }

    @Test
    fun `NOT_NEXT_TO_OBJECT_TYPE-Clue wird vom Solver respektiert`() {
        val givens = IntArray(25).also { it[victimCell] = 5 }
        // Baum auf Zelle 0: p2 darf nicht auf Zelle 1 oder 5 stehen
        val tree = MurdokuObject.TREE.ordinal + 1
        val objects = IntArray(25).also { it[0] = tree }
        val clue = MurdokuClue(2, MurdokuClueType.NOT_NEXT_TO_OBJECT_TYPE, other = tree)
        val solver = MurdokuSolver(size, regions, victimCell, givens, listOf(clue), objects, emptySet())
        val found = solver.findSolutions(200)
        assertTrue(found.isNotEmpty())
        assertTrue(found.all { it.indexOf(2) !in listOf(1, 5) })
    }

    @Test
    fun `alle Vorgaben given, genau eine Loesung`() {
        val solver = MurdokuSolver(size, regions, victimCell, solution.copyOf(), emptyList())
        val found = solver.findSolutions(2)
        assertEquals(1, found.size)
        assertTrue(found[0].contentEquals(solution))
    }

    @Test
    fun `nur Opfer vorgegeben und keine Clues, viele Loesungen`() {
        val givens = IntArray(25).also { it[victimCell] = 5 }
        val solver = MurdokuSolver(size, regions, victimCell, givens, emptyList())
        val found = solver.findSolutions(2)
        assertEquals(2, found.size) // Limit 2 erreicht -> nicht eindeutig
    }

    @Test
    fun `Zeilen- und Spalten-Clues für alle Verdächtigen, eindeutig`() {
        val givens = IntArray(25).also { it[victimCell] = 5 }
        val clues = mutableListOf<MurdokuClue>()
        for (p in 1..4) {
            val cell = solution.indexOf(p)
            clues += MurdokuClue(p, MurdokuClueType.IN_ROW, value = cell / size)
            clues += MurdokuClue(p, MurdokuClueType.IN_COL, value = cell % size)
        }
        val solver = MurdokuSolver(size, regions, victimCell, givens, clues)
        val found = solver.findSolutions(2)
        assertEquals(1, found.size)
        assertTrue(found[0].contentEquals(solution))
    }

    @Test
    fun `widersprüchliche Clues, keine Loesung`() {
        val givens = IntArray(25).also { it[victimCell] = 5 }
        val clues = listOf(
            MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0),
            MurdokuClue(1, MurdokuClueType.IN_ROW, value = 1) // unmöglich
        )
        val solver = MurdokuSolver(size, regions, victimCell, givens, clues)
        assertTrue(solver.findSolutions(2).isEmpty())
    }

    @Test
    fun `nodeLimit bricht Suche ab`() {
        val givens = IntArray(25).also { it[victimCell] = 5 }
        val solver = MurdokuSolver(size, regions, victimCell, givens, emptyList())
        solver.nodeLimit = 10
        solver.findSolutions(120)
        assertTrue(solver.aborted)
    }

    @Test
    fun `blockierte Objekt-Zellen werden nicht belegt`() {
        // p1 soll laut Lösung auf Zelle 0; Zelle 0 ist blockiert -> keine Lösung mit p1 dort
        val objects = IntArray(25).also { it[0] = 1 } // blockierender Tisch auf (0,0)
        val givens = IntArray(25).also { it[victimCell] = 5 }
        val clues = (1..4).flatMap { p ->
            val cell = solution.indexOf(p)
            listOf(
                MurdokuClue(p, MurdokuClueType.IN_ROW, value = cell / size),
                MurdokuClue(p, MurdokuClueType.IN_COL, value = cell % size)
            )
        }
        val solver = MurdokuSolver(size, regions, victimCell, givens, clues, objects, emptySet())
        // p1 kann nicht auf 0 stehen -> widersprüchlich, keine Lösung
        assertTrue(solver.findSolutions(2).isEmpty())
    }

    @Test
    fun `begehbare Objekt-Zelle darf belegt werden und ON_OBJECT-Clue greift`() {
        // Bett (begehabel, ordinal 2 -> Wert 3) auf Zelle 0, wo p1 in der Lösung steht
        val objects = IntArray(25).also { it[0] = 3 }
        val walkable = setOf(0)
        val givens = IntArray(25).also { it[victimCell] = 5 }
        val clues = (1..4).flatMap { p ->
            val cell = solution.indexOf(p)
            listOf(
                MurdokuClue(p, MurdokuClueType.IN_ROW, value = cell / size),
                MurdokuClue(p, MurdokuClueType.IN_COL, value = cell % size)
            )
        } + MurdokuClue(1, MurdokuClueType.ON_OBJECT, other = 3)
        val solver = MurdokuSolver(size, regions, victimCell, givens, clues, objects, walkable)
        val found = solver.findSolutions(2)
        assertEquals(1, found.size)
        assertTrue(found[0].contentEquals(solution))
        // ohne walkable-Markierung ist Zelle 0 blockiert -> keine Lösung
        val solver2 = MurdokuSolver(size, regions, victimCell, givens, clues, objects, emptySet())
        assertTrue(solver2.findSolutions(2).isEmpty())
    }

    @Test
    fun `COUNT_IN_AREA-Clue wird respektiert`() {
        // Gebiet 1 = {16, 23} enthält in der Lösung 2 Personen (p4 + Opfer)
        val givens = IntArray(25).also { it[victimCell] = 5 }
        val clues = (1..4).flatMap { p ->
            val cell = solution.indexOf(p)
            listOf(
                MurdokuClue(p, MurdokuClueType.IN_ROW, value = cell / size),
                MurdokuClue(p, MurdokuClueType.IN_COL, value = cell % size)
            )
        } + MurdokuClue(1, MurdokuClueType.COUNT_IN_AREA, other = 1, value = 2, value2 = 2)
        val solver = MurdokuSolver(size, regions, victimCell, givens, clues)
        val found = solver.findSolutions(2)
        assertEquals(1, found.size)
        // widersprüchliche Mengenvorgabe (max 1 in Gebiet 1) -> keine Lösung
        val bad = clues.dropLast(1) + MurdokuClue(1, MurdokuClueType.COUNT_IN_AREA, other = 1, value = 1, value2 = 1)
        val solver2 = MurdokuSolver(size, regions, victimCell, givens, bad)
        assertTrue(solver2.findSolutions(2).isEmpty())
    }

    @Test
    fun `Richtungs-Clues schränken ein`() {
        // p1 (0,0): NORTH_OF p2 (1,2) wahr; fordere fälschlich SOUTH_OF p2 -> keine Lösung
        val givens = IntArray(25).also { it[victimCell] = 5 }
        val base = (2..4).flatMap { p ->
            val cell = solution.indexOf(p)
            listOf(
                MurdokuClue(p, MurdokuClueType.IN_ROW, value = cell / size),
                MurdokuClue(p, MurdokuClueType.IN_COL, value = cell % size)
            )
        } + listOf(
            MurdokuClue(1, MurdokuClueType.IN_ROW, value = 0),
            MurdokuClue(1, MurdokuClueType.IN_COL, value = 0),
            MurdokuClue(1, MurdokuClueType.NORTH_OF, other = 2)
        )
        val ok = MurdokuSolver(size, regions, victimCell, givens, base)
        assertEquals(1, ok.findSolutions(2).size)
        val bad = base.dropLast(1) + MurdokuClue(1, MurdokuClueType.SOUTH_OF, other = 2)
        val ko = MurdokuSolver(size, regions, victimCell, givens, bad)
        assertTrue(ko.findSolutions(2).isEmpty())
    }
}
