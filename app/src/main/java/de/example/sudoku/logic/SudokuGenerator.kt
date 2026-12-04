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
            GameMode.NORMAL -> generateNormal(solution, difficulty)
            GameMode.KILLER -> generateKiller(solution)
            // Murdoku ist ein eigenes Spiel und wird nicht vom SudokuGenerator erzeugt.
            GameMode.MURDOKU -> throw IllegalArgumentException("Murdoku wird nicht vom SudokuGenerator erzeugt")
        }
    }

    private fun randomSolution(): IntArray =
        BitSolver(IntArray(81)).findSolutions(1, randomOrder = true).first()

    private suspend fun generateNormal(solution: IntArray, difficulty: Difficulty): GeneratedGame {
        return when (difficulty) {
            Difficulty.EASY, Difficulty.MEDIUM -> {
                val puzzle = carve(solution, difficulty.clues)
                GeneratedGame(puzzle, solution.toList(), emptyList())
            }
            Difficulty.HARD -> {
                // Schwer: Zu Beginn möglichst KEINE Naked Singles (initialNakedSingles == 0),
                // und insgesamt seltenes Auftreten von Naked Singles.
                var bestPuzzle = carveSmart(solution, difficulty.clues, avoidInitialSingles = true)
                var bestAnalysis = SudokuAnalyzer.analyze(bestPuzzle.toIntArray())

                if (bestAnalysis.initialNakedSingles != 0 || bestAnalysis.totalNakedSingles > 4) {
                    for (attempt in 1..25) {
                        currentCoroutineContext().ensureActive()
                        val candPuzzle = carveSmart(solution, difficulty.clues, avoidInitialSingles = true)
                        val candAnalysis = SudokuAnalyzer.analyze(candPuzzle.toIntArray())

                        val currentScore = scoreHard(bestAnalysis)
                        val candidateScore = scoreHard(candAnalysis)

                        if (candidateScore < currentScore) {
                            bestPuzzle = candPuzzle
                            bestAnalysis = candAnalysis
                            if (bestAnalysis.initialNakedSingles == 0 && bestAnalysis.totalNakedSingles <= 4) {
                                break
                            }
                        }
                    }
                }
                GeneratedGame(bestPuzzle, solution.toList(), emptyList())
            }
            Difficulty.VERY_HARD -> {
                // Sehr Schwer: Muss fortgeschrittene/komplexere Methoden erfordern (nicht nur Singles),
                // und vorzugsweise auch keine initialen Naked Singles aufweisen.
                var bestPuzzle: List<Int>? = null
                var bestAnalysis: AnalysisResult? = null

                for (attempt in 1..35) {
                    currentCoroutineContext().ensureActive()
                    val candPuzzle = carveSmart(solution, difficulty.clues, avoidInitialSingles = true)
                    val candAnalysis = SudokuAnalyzer.analyze(candPuzzle.toIntArray())

                    // Perfektes Match: Benötigt fortgeschrittene Methoden (solvedWithSinglesOnly == false)
                    // UND hat keine initialen Naked Singles.
                    if (!candAnalysis.solvedWithSinglesOnly && candAnalysis.initialNakedSingles == 0) {
                        bestPuzzle = candPuzzle
                        bestAnalysis = candAnalysis
                        break
                    }

                    // Zweitbeste Wahl: Benötigt fortgeschrittene Methoden
                    if (!candAnalysis.solvedWithSinglesOnly) {
                        val currentBest = bestAnalysis
                        if (bestPuzzle == null || (currentBest != null && candAnalysis.initialNakedSingles < currentBest.initialNakedSingles)) {
                            bestPuzzle = candPuzzle
                            bestAnalysis = candAnalysis
                        }
                    } else if (bestPuzzle == null) {
                        bestPuzzle = candPuzzle
                        bestAnalysis = candAnalysis
                    }
                }

                val finalPuzzle = bestPuzzle ?: carve(solution, difficulty.clues)
                GeneratedGame(finalPuzzle, solution.toList(), emptyList())
            }
        }
    }

    private fun scoreHard(analysis: AnalysisResult): Int {
        val initialPenalty = analysis.initialNakedSingles * 10_000
        val totalPenalty = analysis.totalNakedSingles * 10
        return initialPenalty + totalPenalty
    }

    /** Prüft, ob ein Rätsel fortgeschrittene Methoden erfordert (nicht nur einfache Singles). */
    internal fun requiresAdvancedMethods(puzzle: IntArray): Boolean {
        return !SudokuAnalyzer.analyze(puzzle).solvedWithSinglesOnly
    }

    /**
     * Intelligentes Entfernen von Zahlen (Carving):
     * Versucht in Pass 1, nur Zahlen zu entfernen, die KEINE neuen initialen Naked Singles erzeugen.
     * Wenn das Ziel noch nicht erreicht ist, werden in Pass 2 verbleibende Felder probiert.
     */
    private suspend fun carveSmart(solution: IntArray, clues: Int, avoidInitialSingles: Boolean): List<Int> {
        val puzzle = solution.copyOf()
        var filled = 81
        val shuffledIndices = (0 until 81).shuffled()
        val deferred = mutableListOf<Int>()

        // Pass 1: Bevorzuge Removals, die keine Naked Singles im Startzustand erzeugen
        for (i in shuffledIndices) {
            if (filled <= clues) break
            currentCoroutineContext().ensureActive()

            val old = puzzle[i]
            puzzle[i] = 0

            if (BitSolver(puzzle).findSolutions(2).size == 1) {
                if (avoidInitialSingles && SudokuAnalyzer.countNakedSingles(puzzle) > 0) {
                    puzzle[i] = old
                    deferred.add(i)
                } else {
                    filled--
                }
            } else {
                puzzle[i] = old
            }
        }

        // Pass 2: Falls Ziel-Clue-Anzahl noch nicht erreicht, Deferred-Felder probieren
        if (filled > clues) {
            for (i in deferred) {
                if (filled <= clues) break
                currentCoroutineContext().ensureActive()

                val old = puzzle[i]
                puzzle[i] = 0

                if (BitSolver(puzzle).findSolutions(2).size == 1) {
                    filled--
                } else {
                    puzzle[i] = old
                }
            }
        }

        return puzzle.toList()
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
