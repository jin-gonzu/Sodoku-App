package de.example.sudoku.logic.hint

import de.example.sudoku.logic.Grid
import de.example.sudoku.logic.UnitType

/**
 * Verstecktes Paar: Zwei Ziffern kommen innerhalb einer Einheit nur noch in
 * genau zwei Zellen vor. Ergebnis: Alle anderen Kandidaten dieser beiden
 * Zellen können entfernt werden.
 *
 * Vorbereitet für Phase 2, über dieselbe [SudokuStrategy]-Schnittstelle.
 */
class HiddenPairStrategy : SudokuStrategy {

    override val technique = Technique.HIDDEN_PAIR

    override fun findHints(board: SudokuBoardState, candidates: CandidateMap): List<SudokuHint> {
        val hints = mutableListOf<SudokuHint>()
        for (u in Grid.UNITS.indices) {
            val unit = Grid.UNITS[u]
            val empty = unit.filter { !board.isFilled(it) }
            for (d1 in 1..8) {
                for (d2 in d1 + 1..9) {
                    val cells = empty.filter {
                        candidates.has(it, d1) || candidates.has(it, d2)
                    }
                    if (cells.size != 2) continue
                    val (c1, c2) = cells
                    if (!candidates.has(c1, d1) || !candidates.has(c1, d2) ||
                        !candidates.has(c2, d1) || !candidates.has(c2, d2)
                    ) continue
                    val eliminations = buildList {
                        for (c in listOf(c1, c2)) {
                            for (d in candidates.digits(c)) {
                                if (d != d1 && d != d2) add(Elimination(Cell.of(c), d))
                            }
                        }
                    }
                    if (eliminations.isEmpty()) continue
                    hints.add(
                        SudokuHint(
                            technique = technique,
                            difficulty = difficulty,
                            affectedCells = eliminations.map { it.cell }.distinct(),
                            evidenceCells = unit.map { Cell.of(it) },
                            placements = emptyList(),
                            eliminations = eliminations,
                            unit = StrategyCommon.refOfUnit(u),
                            patternCells = listOf(Cell.of(c1), Cell.of(c2)),
                            numbers = listOf(d1, d2)
                        )
                    )
                }
            }
        }
        return hints
    }
}

/**
 * Nackter Drilling: Drei Zellen derselben Einheit haben gemeinsam höchstens
 * drei Kandidaten. Ergebnis: Diese drei Kandidaten können aus allen anderen
 * Zellen der Einheit entfernt werden.
 */
class NakedTripleStrategy : SudokuStrategy {

    override val technique = Technique.NAKED_TRIPLE

    override fun findHints(board: SudokuBoardState, candidates: CandidateMap): List<SudokuHint> {
        val hints = mutableListOf<SudokuHint>()
        for (u in Grid.UNITS.indices) {
            val unit = Grid.UNITS[u]
            val empty = unit.filter { !board.isFilled(it) && candidates.count(it) in 2..3 }
            if (empty.size < 3) continue
            for (i in empty.indices) {
                for (j in i + 1 until empty.size) {
                    for (k in j + 1 until empty.size) {
                        val c1 = empty[i]; val c2 = empty[j]; val c3 = empty[k]
                        val union = candidates.mask(c1) or candidates.mask(c2) or candidates.mask(c3)
                        if (Integer.bitCount(union) != 3) continue
                        val triple = listOf(c1, c2, c3)
                        val eliminations = unit.filter {
                            it !in triple && !board.isFilled(it) &&
                                (candidates.mask(it) and union) != 0
                        }.flatMap { cell ->
                            StrategyCommon.maskToDigits(union).filter { candidates.has(cell, it) }
                                .map { d -> Elimination(Cell.of(cell), d) }
                        }
                        if (eliminations.isEmpty()) continue
                        hints.add(
                            SudokuHint(
                                technique = technique,
                                difficulty = difficulty,
                                affectedCells = eliminations.map { it.cell }.distinct(),
                                evidenceCells = unit.map { Cell.of(it) },
                                placements = emptyList(),
                                eliminations = eliminations,
                                unit = StrategyCommon.refOfUnit(u),
                                patternCells = triple.map { Cell.of(it) },
                                numbers = StrategyCommon.maskToDigits(union)
                            )
                        )
                    }
                }
            }
        }
        return hints
    }
}

/**
 * X-Wing: Eine Ziffer hat in zwei Zeilen (bzw. Spalten) jeweils genau zwei
 * Kandidatenpositionen, die dieselben zwei Spalten (bzw. Zeilen) bilden.
 * Ergebnis: Die Ziffer kann aus den übrigen Zellen dieser Spalten (Zeilen)
 * entfernt werden.
 */
class XWingStrategy : SudokuStrategy {

    override val technique = Technique.X_WING

    override fun findHints(board: SudokuBoardState, candidates: CandidateMap): List<SudokuHint> {
        val hints = mutableListOf<SudokuHint>()

        fun scan(baseIsRow: Boolean) {
            for (d in 1..9) {
                val linesWithTwo = (0..8).mapNotNull { l ->
                    val line = if (baseIsRow) Grid.ROWS[l] else Grid.COLS[l]
                    val pos = line.filter { !board.isFilled(it) && candidates.has(it, d) }
                        .map { if (baseIsRow) it % 9 else it / 9 }
                    if (pos.size == 2) l to pos else null
                }
                for (i in linesWithTwo.indices) {
                    for (j in i + 1 until linesWithTwo.size) {
                        val (l1, p1) = linesWithTwo[i]
                        val (l2, p2) = linesWithTwo[j]
                        if (p1 != p2) continue
                        val baseType = if (baseIsRow) UnitType.ROW else UnitType.COLUMN
                        val crossType = if (baseIsRow) UnitType.COLUMN else UnitType.ROW
                        val eliminations = mutableListOf<Elimination>()
                        for (cross in p1) {
                            val line = if (crossType == UnitType.ROW) Grid.ROWS[cross] else Grid.COLS[cross]
                            for (cell in line) {
                                val onBase = (if (baseIsRow) cell / 9 else cell % 9) == l1 ||
                                    (if (baseIsRow) cell / 9 else cell % 9) == l2
                                if (onBase || board.isFilled(cell)) continue
                                if (candidates.has(cell, d)) eliminations.add(Elimination(Cell.of(cell), d))
                            }
                        }
                        if (eliminations.isEmpty()) continue
                        val pattern = listOf(l1, l2).flatMap { l ->
                            val line = if (baseIsRow) Grid.ROWS[l] else Grid.COLS[l]
                            p1.map { c -> line[c] }
                        }
                        hints.add(
                            SudokuHint(
                                technique = technique,
                                difficulty = difficulty,
                                affectedCells = eliminations.map { it.cell }.distinct(),
                                evidenceCells = pattern.map { Cell.of(it) },
                                placements = emptyList(),
                                eliminations = eliminations,
                                unit = UnitRef(baseType, l1),
                                extraUnit = UnitRef(baseType, l2),
                                patternCells = pattern.map { Cell.of(it) },
                                numbers = listOf(d)
                            )
                        )
                    }
                }
            }
        }

        scan(true)
        scan(false)
        return hints
    }
}
