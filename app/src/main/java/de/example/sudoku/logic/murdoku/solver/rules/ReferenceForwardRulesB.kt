package de.example.sudoku.logic.murdoku.solver.rules

import de.example.sudoku.logic.murdoku.rules.CandidateSets
import de.example.sudoku.logic.murdoku.solver.DeductionRule
import de.example.sudoku.logic.murdoku.solver.DeductionState
import de.example.sudoku.logic.murdoku.solver.DeductionStep
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType

/**
 * Forward-Techniken der Referenz (Batch B): CrossCenter, Rectangle, InsideXor.
 * Die fehlenden Brett-Clue-Teilregeln (LINE COVER, LINE PROJECTION) liegen in
 * [BoardClueRule].
 */

/**
 * Referenz: CrossCenterTechnique (difficulty 3) – „Plus/Kreuz“: liegen alle
 * Kandidaten einer Person in einer Zeile R plus einer Spalte C (Kreuz
 * durch (R,C)), verbraucht ihre Zeile ODER Spalte die Mittel-Zelle – niemand
 * sonst kann dort stehen; ist (R,C) selbst kein Kandidat, ist die Zelle
 * bewiesen leer.
 */
internal object CrossCenterRule : DeductionRule {
    override val id = "cross_center"
    override val description = "Kandidaten bilden ein Kreuz – die Mittel-Zelle ist für niemanden möglich."
    override val difficultyWeight = 3

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        val cache = DomainCache(state)
        val blocked = CandidateSets.blockedCells(state.objects, state.cellCount, state.walkable)
        val unplaced = cache.unplaced()
        for (p in unplaced) {
            val cells = cache.domain(p)
            if (cells.size < 2) continue
            val rows = cells.mapTo(HashSet()) { axisOf(it, AXIS_ROW, state.width) }
            if (rows.size < 2) continue
            for (row in rows) {
                val outCols = cells.filter { axisOf(it, AXIS_ROW, state.width) != row }
                    .mapTo(HashSet()) { axisOf(it, AXIS_COL, state.width) }
                if (outCols.size != 1) continue
                val col = outCols.first()
                val center = row * state.width + col
                if (center in cells || blocked.getOrElse(center) { true }) continue
                for (other in unplaced) {
                    if (other == p) continue
                    val step = eliminationStep(
                        state, id, difficultyWeight, other,
                        listOf(center), emptyList(),
                        "Person $p kann nur in Zeile ${row + 1} oder Spalte ${col + 1} stehen – " +
                            "die Kreuzung Z${row + 1}/S${col + 1} ist für Person $other unmöglich.",
                        stepIndex
                    )
                    if (step != null) return step
                }
            }
        }
        return null
    }
}

/**
 * Referenz: RectangleTechnique (difficulty 3) – teilt jede Kandidaten-Zelle einer
 * Person die Zeile oder Spalte mit Zelle D (aber D ist selbst kein Kandidat),
 * blockiert die Person D so oder so – niemand sonst kann auf D stehen.
 */
internal object RectangleRule : DeductionRule {
    override val id = "rectangle"
    override val description = "Jede Kandidatenzelle blockiert dieselbe Kreuzungs-Zelle – sie ist für andere tot."
    override val difficultyWeight = 3

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        val cache = DomainCache(state)
        val unplaced = cache.unplaced()
        for (p in unplaced) {
            val domain = cache.domain(p)
            if (domain.size < 2 || domain.size > 4) continue
            val rows = domain.mapTo(HashSet()) { axisOf(it, AXIS_ROW, state.width) }
            val cols = domain.mapTo(HashSet()) { axisOf(it, AXIS_COL, state.width) }
            for (r in rows) {
                for (c in cols) {
                    val d = r * state.width + c
                    if (d in domain) continue
                    val alwaysBlocks = domain.all {
                        axisOf(it, AXIS_ROW, state.width) == r || axisOf(it, AXIS_COL, state.width) == c
                    }
                    if (!alwaysBlocks) continue
                    for (other in unplaced) {
                        if (other == p) continue
                        val step = eliminationStep(
                            state, id, difficultyWeight, other,
                            listOf(d), emptyList(),
                            "Person $p blockiert Zelle $d auf jedem ihrer Kandidaten – Person $other kann dort nicht stehen.",
                            stepIndex
                        )
                        if (step != null) return step
                    }
                }
            }
        }
        return null
    }
}

/**
 * Referenz: InsideXorTechnique (difficulty 3) – „einer drinnen, einer draußen“:
 * ist eine Seite auf eine Seite (innen/außen) festgelegt, muss die andere auf
 * die Gegenseite.
 */
internal object InsideXorRule : DeductionRule {
    override val id = "inside_xor"
    override val description = "insideXor: Eine festgelegte Seite zwingt die andere auf die Gegenseite."
    override val difficultyWeight = 3

    private fun xorClues(state: DeductionState): List<Pair<MurdokuClue, Int>> =
        state.clues.flatMap { c ->
            when {
                c.isBoardClue -> emptyList()
                c.type == MurdokuClueType.INSIDE_XOR -> listOf(c to c.suspect)
                c.type == MurdokuClueType.AND_OF -> c.alternatives
                    .filter { it.type == MurdokuClueType.INSIDE_XOR }
                    .map { it to c.suspect }
                else -> emptyList()
            }
        }

    /** true = außen, false = innen, null = gemischt/offen. */
    private fun sideOf(cache: DomainCache, state: DeductionState, p: Int): Boolean? {
        val cell = cache.cellOf(p)
        val cells: Set<Int> = if (cell >= 0) setOf(cell) else cache.domain(p)
        var side: Boolean? = null
        for (c in cells) {
            val out = state.features.isOutsideRegion(state.regions[c])
            if (side == null) side = out
            else if (side != out) return null
        }
        return side
    }

    private fun link(
        cache: DomainCache, state: DeductionState, a: Int, b: Int,
        refClues: List<Int>, stepIndex: Int
    ): DeductionStep? {
        if (cache.cellOf(b) >= 0) return null
        val side = sideOf(cache, state, a) ?: return null
        return eliminationStep(
            state, id, difficultyWeight, b,
            state.candidates[b].filter { state.features.isOutsideRegion(state.regions[it]) == side },
            refClues,
            "Person $a steht sicher ${if (side) "draußen" else "drinnen"} – " +
                "Person $b muss genau umgekehrt ${if (side) "drinnen" else "draußen"} stehen.",
            stepIndex
        )
    }

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        val cache = DomainCache(state)
        for ((clue, subject) in xorClues(state)) {
            val refs = state.clueIndicesOf(subject)
            val step = link(cache, state, subject, clue.other, refs, stepIndex)
                ?: link(cache, state, clue.other, subject, refs, stepIndex)
            if (step != null) return step
        }
        return null
    }
}
