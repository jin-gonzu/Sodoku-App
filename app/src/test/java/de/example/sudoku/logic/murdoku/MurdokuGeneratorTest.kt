package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.Difficulty
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MurdokuGeneratorTest {

    private val sizeRanges = mapOf(
        Difficulty.EASY to 5..6,
        Difficulty.MEDIUM to 7..9,
        Difficulty.HARD to 10..12,
        Difficulty.VERY_HARD to 13..16
    )

    @Test
    fun `Generator erzeugt für jede Schwierigkeit ein gültiges eindeutiges Rätsel`() = runBlocking {
        for ((difficulty, range) in sizeRanges) {
            val game = MurdokuGenerator.generate(difficulty)

            assertTrue("size ${game.size} soll in $range liegen", game.size in range)
            val cells = game.size * game.size
            assertEquals(cells, game.regions.size)
            assertEquals(cells, game.givens.size)
            assertEquals(cells, game.solution.size)

            // Lösung ist eine Permutation: jede Zeile/Spalte genau eine Person
            val sol = game.solution.toIntArray()
            assertTrue(MurdokuRules.conflicts(sol, game.size).isEmpty())
            assertEquals(game.size, sol.filter { it != 0 }.distinct().size)

            // Opfer ist vorgegeben und teilt sein Gebiet mit genau einer zweiten Person (dem Täter)
            assertEquals(game.solution[game.victimCell], game.victimPerson)
            assertEquals(game.victimPerson, game.givens[game.victimCell])
            val inVictimRegion = (0 until cells).count { game.regions[it] == game.regions[game.victimCell] && sol[it] != 0 }
            assertEquals("Gebiet des Opfers muss genau 2 Personen enthalten", 2, inVictimRegion)

            // Regionen sind zusammenhängend
            val regionCount = game.regions.max() + 1
            for (reg in 0 until regionCount) {
                val regionCells = (0 until cells).filter { game.regions[it] == reg }
                assertTrue("Region $reg darf nicht leer sein", regionCells.isNotEmpty())
                val seen = mutableSetOf<Int>()
                val queue = ArrayDeque<Int>().also { it.add(regionCells.first()) }
                while (queue.isNotEmpty()) {
                    val c = queue.removeFirst()
                    if (!seen.add(c)) continue
                    queue.addAll(MurdokuGeometry.neighbors(c, game.size).filter { it in regionCells && it !in seen })
                }
                assertEquals("Region $reg muss zusammenhängend sein", regionCells.size, seen.size)
            }

            // Alle Clues gelten in der Lösung
            for (clue in game.clues) {
                assertTrue(
                    "Clue $clue muss in der Lösung gelten",
                    MurdokuClueEval.holds(clue, sol, game.size, game.regions.toIntArray(), game.victimCell)
                )
                assertTrue("Clue-Verdächtiger darf nicht das Opfer sein", clue.suspect != game.victimPerson)
            }
            assertTrue("Jeder Verdächtige braucht mindestens einen Clue", game.clues.map { it.suspect }.distinct().size == game.size - 1)

            // Vorgaben sind konsistent mit der Lösung
            for (i in 0 until cells) {
                assertTrue(game.givens[i] == 0 || game.givens[i] == sol[i])
            }

            // Objekte: nie auf einer Personenzelle (inkl. Opfer), Größe stimmt
            assertEquals(cells, game.objects.size)
            for (i in 0 until cells) {
                if (game.objects[i] != 0) assertEquals("Objekt darf nicht auf Person stehen", 0, sol[i])
            }
            assertEquals(0, game.objects[game.victimCell])

            // Vorgaben + Clues haben genau eine Lösung: die generierte
            val solver = MurdokuSolver(game.size, game.regions.toIntArray(), game.victimCell, game.givens.toIntArray(), game.clues)
            val found = solver.findSolutions(2)
            assertEquals("Rätsel muss eindeutig lösbar sein", 1, found.size)
            assertTrue(found[0].contentEquals(sol))
        }
    }

    @Test
    fun `sizeFor liegt im erwarteten Bereich`() {
        repeat(20) {
            for ((difficulty, range) in sizeRanges) {
                assertTrue(MurdokuGenerator.sizeFor(difficulty) in range)
            }
        }
    }

    @Test
    fun `primär keine Personen vorgegeben, nur das Opfer bleibt gesetzt`() = runBlocking {
        // Zufall: ein Versuch mit wenigen übrigen Vorgaben genügt (siehe repeatUntilQuality
        // in SudokuGeneratorTest); ein echter Regressionsfehler schlägt in allen Versuchen fehl.
        var lastGame: de.example.sudoku.logic.murdoku.GeneratedMurdoku? = null
        repeat(5) {
            val game = MurdokuGenerator.generate(Difficulty.EASY)
            lastGame = game
            val suspectGivens = game.givens.count { it != 0 } - 1
            assertEquals("Opfer muss vorgegeben sein", game.victimPerson, game.givens[game.victimCell])
            // Jede verbleibende Verdächtigen-Vorgabe ist nötig: Entfernt man sie, wird es mehrdeutig.
            var allNecessary = true
            for (i in 0 until game.givens.size) {
                val p = game.givens[i]
                if (p == 0 || p == game.victimPerson) continue
                val reduced = game.givens.toIntArray().also { it[i] = 0 }
                val solver = MurdokuSolver(game.size, game.regions.toIntArray(), game.victimCell, reduced, game.clues)
                val found = solver.findSolutions(2)
                if (!solver.aborted && found.size == 1) {
                    allNecessary = false
                    break
                }
            }
            if (suspectGivens <= game.size / 2 && allNecessary) return@runBlocking
        }
        val game = lastGame!!
        val suspectGivens = game.givens.count { it != 0 } - 1
        assertTrue(
            "nur wenige Verdächtige sollten vorgegeben bleiben (size=${game.size}, suspectGivens=$suspectGivens)",
            suspectGivens <= game.size / 2
        )
    }
}
