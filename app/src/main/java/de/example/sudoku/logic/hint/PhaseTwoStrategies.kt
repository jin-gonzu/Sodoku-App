package de.example.sudoku.logic.hint

import de.example.sudoku.logic.Grid
import de.example.sudoku.logic.UnitType

/**
 * Nackter Vierer: Vier Zellen derselben Einheit haben gemeinsam höchstens
 * vier Kandidaten. Ergebnis: Diese Kandidaten können aus allen anderen Zellen
 * der Einheit entfernt werden.
 */
class NakedQuadStrategy : SudokuStrategy {

    override val technique = Technique.NAKED_QUAD

    override fun findHints(board: SudokuBoardState, candidates: CandidateMap): List<SudokuHint> {
        val hints = mutableListOf<SudokuHint>()
        for (u in Grid.UNITS.indices) {
            val unit = Grid.UNITS[u]
            val empty = unit.filter { !board.isFilled(it) && candidates.count(it) in 2..4 }
            if (empty.size < 4) continue
            for (i in empty.indices) {
                for (j in i + 1 until empty.size) {
                    for (k in j + 1 until empty.size) {
                        for (l in k + 1 until empty.size) {
                            val quad = listOf(empty[i], empty[j], empty[k], empty[l])
                            val union = quad.fold(0) { acc, c -> acc or candidates.mask(c) }
                            if (Integer.bitCount(union) != 4) continue
                            val eliminations = unit.filter {
                                it !in quad && !board.isFilled(it) &&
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
                                    patternCells = quad.map { Cell.of(it) },
                                    numbers = StrategyCommon.maskToDigits(union)
                                )
                            )
                        }
                    }
                }
            }
        }
        return hints
    }
}

/**
 * Versteckter Drilling: Drei Ziffern kommen innerhalb einer Einheit nur noch
 * in genau drei Zellen vor. Ergebnis: Alle anderen Kandidaten dieser drei
 * Zellen können entfernt werden.
 */
class HiddenTripleStrategy : SudokuStrategy {

    override val technique = Technique.HIDDEN_TRIPLE

    override fun findHints(board: SudokuBoardState, candidates: CandidateMap): List<SudokuHint> =
        findHiddenSet(board, candidates, technique, difficulty, 3)
}

/**
 * Versteckter Vierer: Vier Ziffern kommen innerhalb einer Einheit nur noch in
 * genau vier Zellen vor. Ergebnis: Alle anderen Kandidaten dieser vier Zellen
 * können entfernt werden.
 */
class HiddenQuadStrategy : SudokuStrategy {

    override val technique = Technique.HIDDEN_QUAD

    override fun findHints(board: SudokuBoardState, candidates: CandidateMap): List<SudokuHint> =
        findHiddenSet(board, candidates, technique, difficulty, 4)
}

/**
 * Gemeinsame Implementierung für versteckte Mengen (Hidden Set) der Größe
 * [size]. Voraussetzung: Jede der Ziffern kommt in der Einheit nur in den
 * Muster-Zellen vor, und die Muster-Zellen haben weitere Kandidaten, die
 * gestrichen werden können.
 */
private fun findHiddenSet(
    board: SudokuBoardState,
    candidates: CandidateMap,
    technique: Technique,
    difficulty: Int,
    size: Int
): List<SudokuHint> {
    val hints = mutableListOf<SudokuHint>()
    for (u in Grid.UNITS.indices) {
        val unit = Grid.UNITS[u]
        val empty = unit.filter { !board.isFilled(it) }
        if (empty.size <= size) continue
        for (digits in (1..9).toList().combinations(size)) {
            // Positionen aller Mengen-Ziffern in der Einheit.
            val positions = empty.filter { c ->
                digits.any { candidates.has(c, it) }
            }
            if (positions.size != size) continue
            // Jede Ziffer muss mindestens einmal in der Einheit vorkommen und
            // vollständig innerhalb der Muster-Zellen liegen. (Eine Ziffer ohne
            // Vorkommen darf nicht im Set sein – sonst ist es kein echter
            // versteckter Drilling/Vierer.)
            val inside = digits.all { d ->
                val pos = empty.filter { candidates.has(it, d) }
                pos.isNotEmpty() && pos.all { it in positions }
            }
            if (!inside) continue
            val eliminations = buildList {
                for (c in positions) {
                    for (d in candidates.digits(c)) {
                        if (d !in digits) add(Elimination(Cell.of(c), d))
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
                    patternCells = positions.map { Cell.of(it) },
                    numbers = digits
                )
            )
        }
    }
    return hints
}

/** Alle Kombinationen der Länge [k] ohne Wiederholung, aufsteigend geordnet. */
private fun <T> List<T>.combinations(k: Int): List<List<T>> {
    val result = mutableListOf<List<T>>()
    fun rec(start: Int, acc: MutableList<T>) {
        if (acc.size == k) {
            result.add(acc.toList())
            return
        }
        for (idx in start until size) {
            acc.add(this[idx])
            rec(idx + 1, acc)
            acc.removeAt(acc.size - 1)
        }
    }
    rec(0, mutableListOf())
    return result
}

/**
 * Swordfish: Eine Ziffer hat in drei Basislinien (Zeilen bzw. Spalten)
 * jeweils zwei oder drei Kandidatenpositionen, die gemeinsam nur drei
 * Querlinien (Spalten bzw. Zeilen) belegen.
 * Ergebnis: Die Ziffer kann aus den übrigen Zellen dieser Querlinien
 * entfernt werden.
 */
class SwordfishStrategy : SudokuStrategy {

    override val technique = Technique.SWORDFISH

    override fun findHints(board: SudokuBoardState, candidates: CandidateMap): List<SudokuHint> {
        val hints = mutableListOf<SudokuHint>()

        fun scan(baseIsRow: Boolean) {
            val baseType = if (baseIsRow) UnitType.ROW else UnitType.COLUMN
            val crossType = if (baseIsRow) UnitType.COLUMN else UnitType.ROW
            for (d in 1..9) {
                // Basislinien mit 2-3 Kandidatenpositionen.
                val lines = (0..8).mapNotNull { l ->
                    val line = if (baseIsRow) Grid.ROWS[l] else Grid.COLS[l]
                    val pos = line.filter { !board.isFilled(it) && candidates.has(it, d) }
                    if (pos.size in 2..3) {
                        l to pos.map { if (baseIsRow) it % 9 else it / 9 }.toSet()
                    } else null
                }
                if (lines.size < 3) continue
                for (i in lines.indices) {
                    for (j in i + 1 until lines.size) {
                        for (k in j + 1 until lines.size) {
                            val base = listOf(lines[i], lines[j], lines[k])
                            val cover = base.flatMap { it.second }.toSet()
                            if (cover.size != 3) continue
                            // Eliminierungen in den Querlinien außerhalb der Basislinien.
                            val eliminations = mutableListOf<Elimination>()
                            for (cross in cover) {
                                val line = if (crossType == UnitType.ROW) Grid.ROWS[cross] else Grid.COLS[cross]
                                for (cell in line) {
                                    val onBase = (if (baseIsRow) cell / 9 else cell % 9) in
                                        setOf(base[0].first, base[1].first, base[2].first)
                                    if (onBase || board.isFilled(cell)) continue
                                    if (candidates.has(cell, d)) eliminations.add(Elimination(Cell.of(cell), d))
                                }
                            }
                            if (eliminations.isEmpty()) continue
                            val pattern = base.flatMap { (l, cols) ->
                                cols.map { c ->
                                    if (baseIsRow) l * 9 + c else c * 9 + l
                                }
                            }.sorted()
                            hints.add(
                                SudokuHint(
                                    technique = technique,
                                    difficulty = difficulty,
                                    affectedCells = eliminations.map { it.cell }.distinct(),
                                    evidenceCells = pattern.map { Cell.of(it) },
                                    placements = emptyList(),
                                    eliminations = eliminations,
                                    unit = UnitRef(baseType, base[0].first),
                                    extraUnit = UnitRef(baseType, base[2].first),
                                    patternCells = pattern.map { Cell.of(it) },
                                    numbers = listOf(d)
                                )
                            )
                        }
                    }
                }
            }
        }

        scan(true)
        scan(false)
        return hints
    }
}

/**
 * XY-Wing: Eine Pinzette-Zelle (Pivot) mit exakt zwei Kandidaten {x, y} und
 * zwei weitere Zellen mit {x, z} bzw. {y, z}, die beide den Pivot sehen.
 * Ergebnis: Die Ziffer z kann aus allen Zellen gestrichen werden, die beide
 * Pinzetten sehen.
 */
class XYWingStrategy : SudokuStrategy {

    override val technique = Technique.XY_WING

    override fun findHints(board: SudokuBoardState, candidates: CandidateMap): List<SudokuHint> {
        val hints = mutableListOf<SudokuHint>()
        val empty = (0 until 81).filter { !board.isFilled(it) && candidates.count(it) == 2 }

        for (pivot in empty) {
            val pv = candidates.digits(pivot)
            val (x, y) = pv[0] to pv[1]
            // Pinzetten: zweikandidatige Zellen, die den Pivot sehen.
            val pincers = empty.filter { it != pivot && Grid.PEERS[it].contains(pivot) }
            for (a in pincers.indices) {
                for (b in a + 1 until pincers.size) {
                    val ca = candidates.digits(pincers[a])
                    val cb = candidates.digits(pincers[b])
                    // {x, z} und {y, z} mit gemeinsamer dritter Ziffer z.
                    val z = ca.firstOrNull { it != x && it != y && it in cb } ?: continue
                    val az = ca.toSet()
                    val bz = cb.toSet()
                    val aIsX = az == setOf(x, z)
                    val bIsY = bz == setOf(y, z)
                    val aIsY = az == setOf(y, z)
                    val bIsX = bz == setOf(x, z)
                    if (!((aIsX && bIsY) || (aIsY && bIsX))) continue
                    val pincerA = pincers[a]
                    val pincerB = pincers[b]
                    // Eliminierungen: Zellen, die beide Pinzetten sehen und z tragen.
                    val eliminations = (0 until 81).filter {
                        it != pivot && it != pincerA && it != pincerB &&
                            !board.isFilled(it) && candidates.has(it, z) &&
                            Grid.PEERS[it].contains(pincerA) && Grid.PEERS[it].contains(pincerB)
                    }.map { Elimination(Cell.of(it), z) }
                    if (eliminations.isEmpty()) continue
                    hints.add(
                        SudokuHint(
                            technique = technique,
                            difficulty = difficulty,
                            affectedCells = eliminations.map { it.cell }.distinct(),
                            evidenceCells = listOf(Cell.of(pivot), Cell.of(pincerA), Cell.of(pincerB)),
                            placements = emptyList(),
                            eliminations = eliminations,
                            patternCells = listOf(Cell.of(pivot), Cell.of(pincerA), Cell.of(pincerB)),
                            numbers = listOf(z)
                        )
                    )
                }
            }
        }
        return hints
    }
}
