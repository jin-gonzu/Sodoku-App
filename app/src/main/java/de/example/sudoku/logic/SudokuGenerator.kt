package de.example.sudoku.logic

import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.GameMode
import de.example.sudoku.model.KillerCage
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlin.random.Random

internal class GeneratedGame(
    val puzzle: List<Int>,
    val solution: List<Int>,
    val cages: List<KillerCage>
) {
    val givenCount: Int get() = puzzle.count { it != 0 }
}

internal object SudokuGenerator {

    // Stellschrauben für den Killer-Generator
    private const val KILLER_ATTEMPTS = 3        // verschiedene Käfig-Layouts probieren
    private const val KILLER_GOOD_ENOUGH = 8     // so viele Vorgaben sind akzeptabel
    private const val NODE_LIMIT = 100_000L      // Abbruch einer einzelnen Eindeutigkeitsprüfung

    /** Läuft am besten auf Dispatchers.Default und ist abbrechbar. */
    suspend fun generate(mode: GameMode, difficulty: Difficulty): GeneratedGame {
        val solution = randomSolution()
        return when (mode) {
            GameMode.NORMAL -> {
                var bestPuzzle = carve(solution, difficulty.clues)
                if (difficulty == Difficulty.VERY_HARD) {
                    var foundAdvanced = false
                    for (attempt in 1..8) {
                        currentCoroutineContext().ensureActive()
                        val p = carve(solution, difficulty.clues)
                        if (requiresAdvancedMethods(p.toIntArray())) {
                            bestPuzzle = p
                            foundAdvanced = true
                            break
                        }
                    }
                    if (!foundAdvanced) {
                        // Fallback: Wenn kein perfektes mit fortgeschrittenen Methoden gefunden wurde,
                        // nehmen wir das letzte Ergebnis.
                    }
                }
                GeneratedGame(bestPuzzle, solution.toList(), emptyList())
            }
            GameMode.KILLER -> generateKiller(solution)
        }
    }

    private fun randomSolution(): IntArray =
        BitSolver(IntArray(81)).findSolutions(1, randomOrder = true).first()

    /** Prüft, ob ein Rätsel fortgeschrittene Methoden erfordert (nicht nur einfache Singles). */
    internal fun requiresAdvancedMethods(puzzle: IntArray): Boolean {
        val values = puzzle.toMutableList()
        val cages = emptyList<KillerCage>()
        while (true) {
            val cand = RuleChecker.candidates(values, cages)
            var progress = false
            // Try Naked Singles
            for (i in 0 until 81) {
                if (values[i] == 0 && Integer.bitCount(cand[i]) == 1) {
                    values[i] = Integer.numberOfTrailingZeros(cand[i]) + 1
                    progress = true
                    break
                }
            }
            if (progress) continue

            // Try Hidden Singles
            var foundHidden = false
            for (u in Grid.UNITS) {
                for (d in 1..9) {
                    val bit = 1 shl (d - 1)
                    var spot = -1
                    var count = 0
                    for (c in u) {
                        if (values[c] == 0 && (cand[c] and bit) != 0) {
                            spot = c
                            count++
                        }
                    }
                    if (count == 1) {
                        values[spot] = d
                        foundHidden = true
                        break
                    }
                }
                if (foundHidden) break
            }
            if (foundHidden) continue

            // Wenn keine Singles mehr greifen, aber das Brett noch nicht voll ist,
            // benötigt das Rätsel fortgeschrittene Methoden (Paare, Drillinge, X-Wing etc.).
            return !values.all { it != 0 }
        }
    }

    /** Entfernt Zahlen in zufälliger Reihenfolge, solange die Lösung eindeutig bleibt. */
    private suspend fun carve(solution: IntArray, clues: Int): List<Int> {
        val puzzle = solution.copyOf()
        var filled = 81
        for (i in (0 until 81).shuffled()) {
            if (filled <= clues) break
            currentCoroutineContext().ensureActive()
            val old = puzzle[i]
            puzzle[i] = 0
            if (BitSolver(puzzle).findSolutions(2).size == 1) filled-- else puzzle[i] = old
        }
        return puzzle.toList()
    }

    /**
     * Erzeugt zufällige Käfige und macht das Rätsel eindeutig: Solange es eine zweite Lösung gibt,
     * wird eine Zahl, in der sie sich unterscheidet, als Vorgabe verraten.
     */
    private suspend fun generateKiller(solution: IntArray): GeneratedGame {
        var best: GeneratedGame? = null
        for (attempt in 1..KILLER_ATTEMPTS) {
            val cages = makeCages(solution)
            val givens = IntArray(81)
            while (true) {
                currentCoroutineContext().ensureActive()
                val solver = BitSolver(givens, cages).also { it.nodeLimit = NODE_LIMIT }
                val found = solver.findSolutions(2)
                if (!solver.aborted && found.size <= 1) break

                val alternative = found.firstOrNull { !it.contentEquals(solution) }
                val candidates = (0 until 81).filter {
                    givens[it] == 0 && (alternative == null || alternative[it] != solution[it])
                }
                if (candidates.isEmpty()) break
                // Abbruch ohne Gegenbeispiel: etwas großzügiger helfen, damit es sicher terminiert.
                val amount = if (alternative != null) 1 else 3
                for (cell in candidates.shuffled().take(amount)) givens[cell] = solution[cell]
            }
            val game = GeneratedGame(givens.toList(), solution.toList(), cages)
            if (best == null || game.givenCount < best.givenCount) best = game
            if (game.givenCount <= KILLER_GOOD_ENOUGH) break
        }
        return best!!
    }

    fun makeCages(solution: IntArray): List<KillerCage> {
        val remaining = (0 until 81).toMutableSet()
        val cages = mutableListOf<KillerCage>()
        while (remaining.isNotEmpty()) {
            val first = remaining.random()
            remaining.remove(first)
            val cells = mutableListOf(first)
            val target = randomCageSize()
            while (cells.size < target) {
                val frontier = cells.flatMap { neighbours(it) }
                    .filter { n -> n in remaining && cells.none { c -> solution[c] == solution[n] } }
                    .distinct()
                if (frontier.isEmpty()) break
                val next = frontier.random()
                cells += next
                remaining.remove(next)
            }
            cages += KillerCage(cells.sorted(), cells.sumOf { solution[it] })
        }
        return cages
    }

    /** Gewichtet: wenige Einzelfelder (verschenken Zahlen), viele 2er und 3er. */
    private fun randomCageSize(): Int {
        val r = Random.nextInt(100)
        return when {
            r < 8 -> 1
            r < 40 -> 2
            r < 78 -> 3
            else -> 4
        }
    }

    private fun neighbours(i: Int): List<Int> {
        val r = i / 9
        val c = i % 9
        return buildList {
            if (r > 0) add(i - 9)
            if (r < 8) add(i + 9)
            if (c > 0) add(i - 1)
            if (c < 8) add(i + 1)
        }
    }
}
