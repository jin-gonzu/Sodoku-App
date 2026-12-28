package de.example.sudoku.logic.murdoku.validation

import de.example.sudoku.logic.murdoku.MurdokuClueEval
import de.example.sudoku.logic.murdoku.MurdokuRules
import de.example.sudoku.model.MurdokuBoardFeatures
import de.example.sudoku.model.MurdokuClue

/**
 * Diagnose-API der Referenz (WP16): pro-Clue-Fehlerdiagnose und Start-Abdeckung.
 *
 * Referenz: diagnose.ts `unsatisfiedClues` und coverage.ts `startCoverage`.
 */

/** Eine verletzte Bedingung einer Belegung (Referenz ClueFailure). */
internal data class ClueFailure(
    /** Der Verdächtige, dessen eigener Clue scheitert; null = Brett-Regel/Board-Clue. */
    val personId: Int?,
    /** Index des gescheiterten Clues in der Clue-Liste; -1 = Kern-Szenario-Regel. */
    val clueIndex: Int,
    /** Der gescheiterte Clue (null bei der Mord-Regel). */
    val clue: MurdokuClue?
)

/**
 * Referenz unsatisfiedClues: JEDE Bedingung, die eine vollständige (oder
 * teilweise) Belegung verletzt – der eigene Clue jedes Verdächtigen, die
 * Kernregel „das Opfer war allein mit genau einem Verdächtigen“ und alle
 * Brett-Clues. Leer bei einer gültigen Lösung; der UI sagt dem Spieler,
 * WELCHER Hinweis nicht passt, statt nur „etwas stimmt nicht“.
 */
internal fun unsatisfiedClues(
    size: Int,
    regions: IntArray,
    victimCell: Int,
    clues: List<MurdokuClue>,
    values: IntArray,
    objects: IntArray = IntArray(0),
    victimPerson: Int = 0,
    attributes: IntArray = IntArray(0),
    features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE,
    width: Int = size,
    height: Int = size,
    /** Boden-Ebene pro Zelle (Referenz Tile.ground, E3). */
    ground: IntArray = IntArray(0)
): List<ClueFailure> {
    val personCell = IntArray(size + 1) { -1 }
    for (i in values.indices) if (values[i] in 1..size) personCell[values[i]] = i
    val failures = mutableListOf<ClueFailure>()

    // Eigene Clues jedes Verdächtigen (Opfer trägt nie Clues, Referenz puzzle.suspects)
    for ((index, clue) in clues.withIndex()) {
        if (clue.isBoardClue) continue
        if (!MurdokuClueEval.holds(clue, values, size, regions, victimCell, objects, personCell, victimPerson, attributes, features, width, height, ground)) {
            failures.add(ClueFailure(clue.suspect, index, clue))
        }
    }

    // Kern-Szenario-Regel: das Opfer teilte sich das Gebiet mit genau EINEM Verdächtigen.
    val vp = if (victimPerson in 1..size) victimPerson else 0
    val vCell = when {
        vp != 0 -> personCell[vp]
        victimCell in values.indices -> victimCell
        else -> -1
    }
    if (vCell >= 0) {
        val culprit = MurdokuRules.culprit(values, size, regions, vCell, vp)
        if (culprit < 0) failures.add(ClueFailure(null, -1, null))
    }

    // Brett-weite Clues
    for ((index, clue) in clues.withIndex()) {
        if (!clue.isBoardClue) continue
        if (!MurdokuClueEval.holds(clue, values, size, regions, victimCell, objects, personCell, victimPerson, attributes, features, width, height, ground)) {
            failures.add(ClueFailure(null, index, clue))
        }
    }
    return failures
}

/** Start-Abdeckung der Clues (Referenz CoverageReport). */
internal data class CoverageReport(
    /** Alle begehbaren Zellen. */
    val total: Int,
    /** Union aller Start-Kandidaten der Verdächtigen / total, 0..1. */
    val ratio: Double,
    /** Union nur der BESCHRÄNKTEN Verdächtigen / total, 0..1 – ein Clue, der
     *  keine Zelle pinnt („allein“, „im selben Gebiet wie X“), deckt trivial
     *  das ganze Brett und würde die schlichte Union aufblähen. */
    val constrainedRatio: Double,
    /** Mittel der Kandidatenzahlen je Verdächtigem / total, 0..1 – niedrig,
     *  wenn die meisten Personen auf wenige Zellen startfestgetackert sind. */
    val avgBreadth: Double,
    /** Kandidatenzahl des engsten Verdächtigen (Information). */
    val minSuspectCells: Int
)

/**
 * Referenz startCoverage: Start-Abdeckung allein aus den Clues (die blauen
 * Kandidaten, die der Spieler beim Auswählen sieht; Opfer ausgeschlossen).
 * Niedrige Abdeckung = „da kann keiner stehen“ – das Level fühlt sich leer an.
 */
internal fun startCoverage(
    size: Int,
    regions: IntArray,
    victimCell: Int,
    clues: List<MurdokuClue>,
    objects: IntArray,
    walkable: Set<Int>,
    victimPerson: Int = 0,
    attributes: IntArray = IntArray(0),
    features: MurdokuBoardFeatures = MurdokuBoardFeatures.NONE,
    width: Int = size,
    height: Int = size,
    /** Boden-Ebene pro Zelle (Referenz Tile.ground, E3). */
    ground: IntArray = IntArray(0)
): CoverageReport {
    val total = walkable.size
    val emptyValues = IntArray(width * height)
    val personCell = IntArray(size + 1) { -1 }
    val union = HashSet<Int>()
    val constrainedUnion = HashSet<Int>()
    var minSuspectCells = total
    var breadthSum = 0
    var suspectCount = 0
    for (p in 1..size) {
        if (p == victimPerson) continue // Opfer ausgeschlossen (Referenz suspects)
        suspectCount++
        val domain = HashSet<Int>(walkable)
        for (clue in clues) {
            if (clue.suspect != p) continue
            val cells = MurdokuClueEval.candidateCells(
                clue, emptyValues, size, regions, victimCell, objects, personCell, victimPerson, attributes, features, width, height, ground
            )
            domain.retainAll(cells)
        }
        val restricted = domain.size < total
        for (c in domain) {
            union.add(c)
            if (restricted) constrainedUnion.add(c)
        }
        breadthSum += domain.size
        minSuspectCells = minOf(minSuspectCells, domain.size)
    }
    val suspects = maxOf(1, suspectCount)
    return CoverageReport(
        total = total,
        ratio = if (total == 0) 0.0 else union.size.toDouble() / total,
        constrainedRatio = if (total == 0) 0.0 else constrainedUnion.size.toDouble() / total,
        avgBreadth = if (total == 0) 0.0 else breadthSum.toDouble() / suspects / total,
        minSuspectCells = minSuspectCells
    )
}
