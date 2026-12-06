package de.example.sudoku.logic.murdoku.generator

import de.example.sudoku.logic.murdoku.MurdokuRules
import de.example.sudoku.logic.murdoku.MurdokuSolver
import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.MurdokuClue

/**
 * Generator für Murdoku-Level (Lösung zuerst, Clues danach):
 *
 *  1. Gebiete partitionieren und eine gültige Lösung platzieren (genau ein
 *     Verdächtiger im Opfer-Gebiet ⇒ eindeutiger Täter), siehe [MurdokuBoardGen].
 *  2. Pro Verdächtigem einen wahren Clue wählen (Schwierigkeit steuert die
 *     erlaubten Clue-Typen), siehe [MurdokuClueGen].
 *  3. Verifizieren: Der [MurdokuSolver] muss genau eine Lösung finden und der
 *     Täter muss eindeutig sein; danach werden redundante Clues entfernt
 *     (Pruning), solange die Eindeutigkeit erhalten bleibt.
 *
 *  Best-of-N: Es werden mehrere Versuche mit abgeleiteten Seeds innerhalb eines
 *  Zeitbudgets gestartet; das erste eindeutig lösbare Level gewinnt.
 *
 *  Reine Logik ohne Android-Bezug – im Unit-Test direkt prüfbar.
 */
internal object MurdokuGenerator {

    /** Standard-Brettgröße (wie die mitgelieferten Level). */
    const val DEFAULT_SIZE = 7

    /** Default-Zeitbudget pro Generierung in Millisekunden. */
    const val DEFAULT_BUDGET_MS = 15_000L

    /** Maximale Versuche pro Generierung (harte Grenze ist das Zeitbudget). */
    const val MAX_ATTEMPTS = 5_000

    /** Indizes in R.array.murdoku_names / R.array.murdoku_area_names. */
    private const val NAME_COUNT = 30
    private const val AREA_NAME_COUNT = 22

    /** Das Opfer ist die letzte Person; die Verdächtigen sind 1..size-1. */
    private fun victimOf(size: Int): Int = size

    /** Schwierigkeits-Tag wie die Asset-Unterordner (very-easy…expert). */
    private fun difficultyTag(difficulty: Difficulty): String = when (difficulty) {
        Difficulty.EASY -> "easy"
        Difficulty.MEDIUM -> "medium"
        Difficulty.HARD -> "hard"
        Difficulty.VERY_HARD -> "expert"
    }

    /**
     * Generiert ein eindeutiges Murdoku-Level. [seed] = null ⇒ zufälliger Seed.
     * Wirft [GenerationException], wenn innerhalb des Budgets kein Level gefunden wurde.
     */
    fun generate(
        size: Int = DEFAULT_SIZE,
        difficulty: Difficulty = Difficulty.EASY,
        seed: Long? = null,
        budgetMs: Long = DEFAULT_BUDGET_MS
    ): GeneratedMurdokuLevel {
        require(size in 4..9) { "size muss in 4..9 liegen, war $size" }
        val baseSeed = seed ?: MurdokuRng((System.nanoTime() xor System.currentTimeMillis())).nextLong()
        val deadline = System.currentTimeMillis() + budgetMs

        for (attempt in 0 until MAX_ATTEMPTS) {
            if (System.currentTimeMillis() > deadline) break
            val rng = MurdokuRng(baseSeed + attempt * 0x9E3779B9L)
            val level = tryGenerate(size, difficulty, baseSeed, attempt, rng) ?: continue
            return level
        }
        throw GenerationException(
            "Kein eindeutiges ${size}x$size-Level für $difficulty (Seed $baseSeed, Budget ${budgetMs}ms)"
        )
    }

    /** Ein Generierungsversuch; null, wenn das Ergebnis nicht eindeutig/eindeutig lösbar ist. */
    private fun tryGenerate(
        size: Int,
        difficulty: Difficulty,
        baseSeed: Long,
        attempt: Int,
        rng: MurdokuRng
    ): GeneratedMurdokuLevel? {
        val victimPerson = victimOf(size)
        val suspects = (1 until size).toList()

        // 1. Layout + Lösung (Gebiete mindestens 3 Zellen groß, siehe MurdokuBoardGen)
        val roomCount = kotlin.math.max(3, kotlin.math.round(suspects.size * 0.7).toInt())
            .coerceAtMost(size * size / 3)
        val regions = MurdokuBoardGen.generateRegions(size, roomCount, rng)
        val solution = MurdokuBoardGen.placeSolution(size, regions, victimPerson, rng) ?: return null
        val victimCell = solution.indexOf(victimPerson)

        // 2. Clues: alle in der Lösung wahren Kandidaten (sehr restriktiv ⇒ eindeutig),
        //    dann per Pruning auf ein Minimum reduzieren (schwierigkeits-abhängige Reihenfolge)
        val all = suspects.flatMap { MurdokuClueGen.candidatesFor(it, solution, size, regions, victimPerson, rng) }
        if (all.isEmpty()) return null
        val pruned = pruneToUnique(size, regions, victimCell, all, difficulty, rng) ?: return null
        val culprit = MurdokuRules.culprit(solution, size, regions, victimCell)
        if (culprit < 0) return null

        return GeneratedMurdokuLevel(
            title = "Generiert ${baseSeed + attempt}",
            size = size,
            seed = baseSeed + attempt,
            difficulty = difficultyTag(difficulty),
            regions = regions.toList(),
            objects = List(size * size) { 0 },
            givens = List(size * size) { 0 },
            solution = solution.toList(),
            victimCell = victimCell,
            victimPerson = victimPerson,
            clues = pruned,
            names = List(size) { rng.nextInt(NAME_COUNT) },
            regionNames = List(regions.max() + 1) { rng.nextInt(AREA_NAME_COUNT) }
        )
    }

    /**
     * Pruning: entfernt aus [clues] schrittweise jeden Clue, solange das Level dadurch
     * nicht seine Eindeutigkeit verliert. Die Reihenfolge hängt von [difficulty] ab:
     * EASY entfernt komplexe Clues zuerst (behält einfache/absolute), VERY_HARD umgekehrt.
     * null, wenn schon die volle Menge nicht eindeutig lösbar ist.
     */
    private fun pruneToUnique(
        size: Int,
        regions: IntArray,
        victimCell: Int,
        clues: List<MurdokuClue>,
        difficulty: Difficulty,
        rng: MurdokuRng
    ): List<MurdokuClue>? {
        if (!isUnique(size, regions, victimCell, clues)) return null
        // Entfernungs-Reihenfolge: Rang höher = wird zuerst entfernt.
        val rank = MurdokuClueGen.removalRank(difficulty)
        val order = rng.shuffled(clues).sortedByDescending { rank[it.type] ?: 0 }
        var current = clues
        for (clue in order) {
            val candidate = current - clue
            if (isUnique(size, regions, victimCell, candidate)) current = candidate
        }
        return current
    }

    /** true, wenn es zu [clues] genau eine Lösung gibt und der Täter eindeutig feststeht. */
    private fun isUnique(
        size: Int,
        regions: IntArray,
        victimCell: Int,
        clues: List<MurdokuClue>
    ): Boolean {
        val solver = MurdokuSolver(
            size = size,
            regions = regions,
            victimCell = victimCell,
            givens = IntArray(size * size),
            clues = clues,
            objects = IntArray(size * size)
        )
        solver.nodeLimit = 5_000_000L
        val solutions = solver.findSolutions(2)
        if (solver.aborted || solutions.size != 1) return false
        return MurdokuRules.culprit(solutions[0], size, regions, victimCell) >= 0
    }

    class GenerationException(message: String) : Exception(message)
}
