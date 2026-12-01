package de.example.sudoku.logic.hint

import de.example.sudoku.logic.Grid
import de.example.sudoku.logic.UnitType

/** Gemeinsame Helfer für alle Strategien (nur reine Lesezugriffe). */
internal object StrategyCommon {

    fun unitTypeOf(unitIndex: Int): UnitType = when (unitIndex) {
        in 0..8 -> UnitType.ROW
        in 9..17 -> UnitType.COLUMN
        else -> UnitType.BOX
    }

    fun refOfUnit(unitIndex: Int): UnitRef = UnitRef(unitTypeOf(unitIndex), unitIndex % 9)

    fun peersOfPattern(cell: Int, values: List<Int>): List<Cell> =
        Grid.PEERS[cell].filter { values[it] != 0 }.map { Cell.of(it) }

    fun maskToDigits(mask: Int): List<Int> =
        (1..9).filter { d -> (mask and (1 shl (d - 1))) != 0 }
}

/**
 * Nackter Einer: Eine leere Zelle besitzt nur noch einen möglichen Kandidaten.
 * Ergebnis: Der Kandidat muss in diese Zelle.
 */
class NakedSingleStrategy : SudokuStrategy {

    override val technique = Technique.NAKED_SINGLE

    override fun findHints(board: SudokuBoardState, candidates: CandidateMap): List<SudokuHint> {
        val hints = mutableListOf<SudokuHint>()
        for (i in 0 until 81) {
            if (board.isFilled(i)) continue
            if (candidates.count(i) == 1) {
                val digit = candidates.digits(i).first()
                hints.add(
                    SudokuHint(
                        technique = technique,
                        difficulty = difficulty,
                        affectedCells = listOf(Cell.of(i)),
                        evidenceCells = StrategyCommon.peersOfPattern(i, board.values),
                        placements = listOf(Placement(Cell.of(i), digit)),
                        eliminations = emptyList(),
                        patternCells = listOf(Cell.of(i)),
                        numbers = listOf(digit)
                    )
                )
            }
        }
        return hints
    }
}

/**
 * Versteckter Einer: Eine Ziffer kommt innerhalb einer Einheit (Zeile, Spalte,
 * Block, optional Käfig) nur noch in einer einzigen Zelle vor.
 * Ergebnis: Die Ziffer gehört in diese Zelle.
 */
class HiddenSingleStrategy : SudokuStrategy {

    override val technique = Technique.HIDDEN_SINGLE

    override fun findHints(board: SudokuBoardState, candidates: CandidateMap): List<SudokuHint> {
        val hints = mutableListOf<SudokuHint>()

        fun scanUnit(cells: IntArray, ref: UnitRef) {
            for (d in 1..9) {
                var spot = -1
                var count = 0
                for (c in cells) {
                    if (!board.isFilled(c) && candidates.has(c, d)) {
                        spot = c
                        count++
                    }
                }
                if (count == 1) {
                    hints.add(
                        SudokuHint(
                            technique = technique,
                            difficulty = difficulty,
                            affectedCells = listOf(Cell.of(spot)),
                            evidenceCells = cells.map { Cell.of(it) },
                            placements = listOf(Placement(Cell.of(spot), d)),
                            eliminations = emptyList(),
                            unit = ref,
                            patternCells = listOf(Cell.of(spot)),
                            numbers = listOf(d)
                        )
                    )
                }
            }
        }

        for (u in Grid.UNITS.indices) {
            scanUnit(Grid.UNITS[u], StrategyCommon.refOfUnit(u))
        }
        // Killer: Käfig ist eine zusätzliche Einheit.
        board.cages.forEachIndexed { idx, cage ->
            scanUnit(cage.cells.toIntArray(), UnitRef(UnitType.CAGE, idx))
        }
        return hints
    }
}

/**
 * Nacktes Paar: Zwei Zellen derselben Einheit besitzen exakt dieselben zwei
 * Kandidaten. Ergebnis: Beide Ziffern können aus allen anderen Zellen der
 * Einheit entfernt werden.
 */
class NakedPairStrategy : SudokuStrategy {

    override val technique = Technique.NAKED_PAIR

    override fun findHints(board: SudokuBoardState, candidates: CandidateMap): List<SudokuHint> {
        val hints = mutableListOf<SudokuHint>()
        for (u in Grid.UNITS.indices) {
            val unit = Grid.UNITS[u]
            val empty = unit.filter { !board.isFilled(it) && candidates.count(it) == 2 }
            for (i in empty.indices) {
                val c1 = empty[i]
                for (j in i + 1 until empty.size) {
                    val c2 = empty[j]
                    if (candidates.mask(c1) != candidates.mask(c2)) continue
                    val pairMask = candidates.mask(c1)
                    val eliminations = unit.filter {
                        it != c1 && it != c2 && !board.isFilled(it) &&
                            (candidates.mask(it) and pairMask) != 0
                    }.flatMap { cell ->
                        StrategyCommon.maskToDigits(pairMask).filter { candidates.has(cell, it) }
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
                            patternCells = listOf(Cell.of(c1), Cell.of(c2)),
                            numbers = StrategyCommon.maskToDigits(pairMask)
                        )
                    )
                }
            }
        }
        return hints
    }
}

/**
 * Pointing Pair / Pointing Triple: Ein Kandidat kommt innerhalb eines Blocks
 * nur in einer einzigen Zeile oder Spalte vor.
 * Ergebnis: Der Kandidat kann außerhalb des Blocks aus dieser Zeile/Spalte
 * entfernt werden.
 */
class PointingPairTripleStrategy : SudokuStrategy {

    override val technique = Technique.POINTING_PAIR_TRIPLE

    override fun findHints(board: SudokuBoardState, candidates: CandidateMap): List<SudokuHint> {
        val hints = mutableListOf<SudokuHint>()
        for (b in 0..8) {
            val box = Grid.BOXES[b]
            for (d in 1..9) {
                val inBox = box.filter { !board.isFilled(it) && candidates.has(it, d) }
                if (inBox.size !in 2..3) continue
                val sameRow = inBox.all { it / 9 == inBox.first() / 9 }
                val sameCol = inBox.all { it % 9 == inBox.first() % 9 }
                val (lineType, lineIdx, lineCells) = when {
                    sameRow -> Triple(UnitType.ROW, inBox.first() / 9, Grid.ROWS[inBox.first() / 9])
                    sameCol -> Triple(UnitType.COLUMN, inBox.first() % 9, Grid.COLS[inBox.first() % 9])
                    else -> continue
                }
                val eliminations = lineCells.filter {
                    it !in box && !board.isFilled(it) && candidates.has(it, d)
                }.map { Elimination(Cell.of(it), d) }
                if (eliminations.isEmpty()) continue
                hints.add(
                    SudokuHint(
                        technique = technique,
                        difficulty = difficulty,
                        affectedCells = eliminations.map { it.cell }.distinct(),
                        evidenceCells = (box.toList() + lineCells.toList()).map { Cell.of(it) }.distinct(),
                        placements = emptyList(),
                        eliminations = eliminations,
                        unit = UnitRef(UnitType.BOX, b),
                        extraUnit = UnitRef(lineType, lineIdx),
                        patternCells = inBox.map { Cell.of(it) },
                        numbers = listOf(d)
                    )
                )
            }
        }
        return hints
    }
}

/**
 * Box-Line Reduction: Ein Kandidat kommt innerhalb einer Zeile oder Spalte
 * nur in einem einzigen Block vor.
 * Ergebnis: Der Kandidat kann aus den anderen Zellen dieses Blocks entfernt
 * werden.
 */
class BoxLineReductionStrategy : SudokuStrategy {

    override val technique = Technique.BOX_LINE_REDUCTION

    override fun findHints(board: SudokuBoardState, candidates: CandidateMap): List<SudokuHint> {
        val hints = mutableListOf<SudokuHint>()
        for (lineType in listOf(UnitType.ROW, UnitType.COLUMN)) {
            val lines = if (lineType == UnitType.ROW) Grid.ROWS else Grid.COLS
            for (l in lines.indices) {
                val line = lines[l]
                for (d in 1..9) {
                    val inLine = line.filter { !board.isFilled(it) && candidates.has(it, d) }
                    if (inLine.size < 2) continue
                    val boxes = inLine.map { Grid.box(it) }.distinct()
                    if (boxes.size != 1) continue
                    val boxIdx = boxes.first()
                    val box = Grid.BOXES[boxIdx]
                    val eliminations = box.filter {
                        it !in line && !board.isFilled(it) && candidates.has(it, d)
                    }.map { Elimination(Cell.of(it), d) }
                    if (eliminations.isEmpty()) continue
                    hints.add(
                        SudokuHint(
                            technique = technique,
                            difficulty = difficulty,
                            affectedCells = eliminations.map { it.cell }.distinct(),
                            evidenceCells = (line.toList() + box.toList()).map { Cell.of(it) }.distinct(),
                            placements = emptyList(),
                            eliminations = eliminations,
                            unit = UnitRef(lineType, l),
                            extraUnit = UnitRef(UnitType.BOX, boxIdx),
                            patternCells = inLine.map { Cell.of(it) },
                            numbers = listOf(d)
                        )
                    )
                }
            }
        }
        return hints
    }
}
