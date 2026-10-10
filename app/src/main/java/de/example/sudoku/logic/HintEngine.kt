package de.example.sudoku.logic

import de.example.sudoku.model.GameMode
import de.example.sudoku.model.GameState

enum class UnitType {
    ROW, COLUMN, BOX, CAGE, CELL
}

sealed interface Hint {
    val targetCell: Int
    val highlightCells: Set<Int>
    val secondaryCells: Set<Int>
    val unitType: UnitType?
    val unitIndex: Int // 1..9 oder -1
    val number: Int // Betroffene Ziffer oder 0

    data class Mistake(
        override val targetCell: Int,
        val wrongValue: Int,
        val correctValue: Int
    ) : Hint {
        override val highlightCells: Set<Int> = setOf(targetCell)
        override val secondaryCells: Set<Int> = emptySet()
        override val unitType: UnitType = UnitType.CELL
        override val unitIndex: Int = -1
        override val number: Int = correctValue
    }

    sealed interface Actionable : Hint {
        fun applyTo(values: List<Int>, notes: List<Set<Int>>): Pair<List<Int>, List<Set<Int>>>
    }

    data class NakedSingle(
        override val targetCell: Int,
        override val number: Int,
        override val highlightCells: Set<Int>,
        override val secondaryCells: Set<Int> = emptySet()
    ) : Actionable {
        override val unitType: UnitType = UnitType.CELL
        override val unitIndex: Int = -1

        override fun applyTo(values: List<Int>, notes: List<Set<Int>>): Pair<List<Int>, List<Set<Int>>> {
            val updatedValues = values.toMutableList().also { it[targetCell] = number }
            val updatedNotes = notes.toMutableList().also { it[targetCell] = emptySet() }
            for (p in Grid.PEERS[targetCell]) {
                if (number in updatedNotes[p]) updatedNotes[p] = updatedNotes[p] - number
            }
            return Pair(updatedValues, updatedNotes)
        }
    }

    data class HiddenSingle(
        override val targetCell: Int,
        override val number: Int,
        override val unitType: UnitType,
        override val unitIndex: Int, // 1..9
        override val highlightCells: Set<Int>
    ) : Actionable {
        override val secondaryCells: Set<Int> = emptySet()

        override fun applyTo(values: List<Int>, notes: List<Set<Int>>): Pair<List<Int>, List<Set<Int>>> {
            val updatedValues = values.toMutableList().also { it[targetCell] = number }
            val updatedNotes = notes.toMutableList().also { it[targetCell] = emptySet() }
            for (p in Grid.PEERS[targetCell]) {
                if (number in updatedNotes[p]) updatedNotes[p] = updatedNotes[p] - number
            }
            return Pair(updatedValues, updatedNotes)
        }
    }

    data class NakedPair(
        val pairCells: Pair<Int, Int>,
        val pairNumbers: Set<Int>,
        override val unitType: UnitType,
        override val unitIndex: Int,
        override val highlightCells: Set<Int>,
        val affectedCells: Set<Int>
    ) : Actionable {
        override val targetCell: Int = pairCells.first
        override val secondaryCells: Set<Int> = setOf(pairCells.second)
        override val number: Int = 0

        override fun applyTo(values: List<Int>, notes: List<Set<Int>>): Pair<List<Int>, List<Set<Int>>> {
            val updatedNotes = notes.toMutableList()
            for (c in affectedCells) {
                updatedNotes[c] = updatedNotes[c] - pairNumbers
            }
            return Pair(values, updatedNotes)
        }
    }

    data class PointingPair(
        val pairCells: List<Int>,
        override val number: Int,
        val boxIndex: Int,
        val lineType: UnitType,
        val lineIndex: Int,
        override val highlightCells: Set<Int>,
        val affectedCells: Set<Int>
    ) : Actionable {
        override val targetCell: Int = pairCells.first()
        override val secondaryCells: Set<Int> = pairCells.drop(1).toSet()
        override val unitType: UnitType = lineType
        override val unitIndex: Int = lineIndex

        override fun applyTo(values: List<Int>, notes: List<Set<Int>>): Pair<List<Int>, List<Set<Int>>> {
            val updatedNotes = notes.toMutableList()
            for (c in affectedCells) {
                updatedNotes[c] = updatedNotes[c] - number
            }
            return Pair(values, updatedNotes)
        }
    }

    data class Reveal(
        override val targetCell: Int,
        override val number: Int
    ) : Actionable {
        override val highlightCells: Set<Int> = setOf(targetCell)
        override val secondaryCells: Set<Int> = emptySet()
        override val unitType: UnitType = UnitType.CELL
        override val unitIndex: Int = -1

        override fun applyTo(values: List<Int>, notes: List<Set<Int>>): Pair<List<Int>, List<Set<Int>>> {
            val updatedValues = values.toMutableList().also { it[targetCell] = number }
            val updatedNotes = notes.toMutableList().also { it[targetCell] = emptySet() }
            for (p in Grid.PEERS[targetCell]) {
                if (number in updatedNotes[p]) updatedNotes[p] = updatedNotes[p] - number
            }
            return Pair(updatedValues, updatedNotes)
        }
    }
}

object HintEngine {

    fun find(s: GameState): Hint? {
        // 1. Erst auf Fehler hinweisen
        for (i in 0 until 81) {
            if (s.puzzle[i] == 0 && s.values[i] != 0 && s.values[i] != s.solution[i]) {
                return Hint.Mistake(
                    targetCell = i,
                    wrongValue = s.values[i],
                    correctValue = s.solution[i]
                )
            }
        }

        val empty = (0 until 81).filter { s.values[it] == 0 }
        if (empty.isEmpty()) return null

        val cand = RuleChecker.candidates(s.values, s.cages)

        // 2. Naked Single (ausgewähltes Feld bevorzugt)
        val ordered = (listOf(s.selected) + empty).distinct().filter { it in 0..80 && s.values[it] == 0 }
        for (i in ordered) {
            if (Integer.bitCount(cand[i]) == 1) {
                val digit = Integer.numberOfTrailingZeros(cand[i]) + 1
                val peersFilled = Grid.PEERS[i].filter { s.values[it] != 0 }.toSet()
                return Hint.NakedSingle(
                    targetCell = i,
                    number = digit,
                    highlightCells = setOf(i) + peersFilled
                )
            }
        }

        // 3. Hidden Single in Zeile, Spalte, Box
        for (uIdx in Grid.UNITS.indices) {
            val unit = Grid.UNITS[uIdx]
            val type = when (uIdx) {
                in 0..8 -> UnitType.ROW
                in 9..17 -> UnitType.COLUMN
                else -> UnitType.BOX
            }
            val numIdx = (uIdx % 9) + 1

            for (d in 1..9) {
                val bit = 1 shl (d - 1)
                var spot = -1
                var count = 0
                for (c in unit) {
                    if (s.values[c] == 0 && (cand[c] and bit) != 0) {
                        spot = c
                        count++
                    }
                }
                if (count == 1) {
                    return Hint.HiddenSingle(
                        targetCell = spot,
                        number = d,
                        unitType = type,
                        unitIndex = numIdx,
                        highlightCells = unit.toSet()
                    )
                }
            }
        }

        // 3b. Hidden Single in Killer Cage
        if (s.mode == GameMode.KILLER) {
            for (cageIdx in s.cages.indices) {
                val cage = s.cages[cageIdx]
                for (d in 1..9) {
                    val bit = 1 shl (d - 1)
                    var spot = -1
                    var count = 0
                    for (c in cage.cells) {
                        if (s.values[c] == 0 && (cand[c] and bit) != 0) {
                            spot = c
                            count++
                        }
                    }
                    if (count == 1) {
                        return Hint.HiddenSingle(
                            targetCell = spot,
                            number = d,
                            unitType = UnitType.CAGE,
                            unitIndex = cage.sum,
                            highlightCells = cage.cells.toSet()
                        )
                    }
                }
            }
        }

        // 4. Naked Pair in einer Einheit
        for (uIdx in Grid.UNITS.indices) {
            val unit = Grid.UNITS[uIdx]
            val type = when (uIdx) {
                in 0..8 -> UnitType.ROW
                in 9..17 -> UnitType.COLUMN
                else -> UnitType.BOX
            }
            val numIdx = (uIdx % 9) + 1
            val emptyInUnit = unit.filter { s.values[it] == 0 }
            for (i in emptyInUnit.indices) {
                val c1 = emptyInUnit[i]
                val m1 = cand[c1]
                if (Integer.bitCount(m1) != 2) continue
                for (j in i + 1 until emptyInUnit.size) {
                    val c2 = emptyInUnit[j]
                    val m2 = cand[c2]
                    if (m1 == m2) {
                        val nums = (1..9).filter { ((m1 shr (it - 1)) and 1) == 1 }.toSet()
                        val affected = emptyInUnit.filter { it != c1 && it != c2 && s.notes[it].intersect(nums).isNotEmpty() }.toSet()
                        if (affected.isNotEmpty()) {
                            return Hint.NakedPair(
                                pairCells = Pair(c1, c2),
                                pairNumbers = nums,
                                unitType = type,
                                unitIndex = numIdx,
                                highlightCells = unit.toSet(),
                                affectedCells = affected
                            )
                        }
                    }
                }
            }
        }

        // 5. Pointing Pair/Triple in Box
        for (b in 0..8) {
            val boxCells = Grid.BOXES[b]
            for (d in 1..9) {
                val bit = 1 shl (d - 1)
                val cellsWithD = boxCells.filter { s.values[it] == 0 && (cand[it] and bit) != 0 }
                if (cellsWithD.size in 2..3) {
                    val sameRow = cellsWithD.all { it / 9 == cellsWithD.first() / 9 }
                    val sameCol = cellsWithD.all { it % 9 == cellsWithD.first() % 9 }
                    if (sameRow) {
                        val rowIdx = cellsWithD.first() / 9
                        val rowCells = Grid.ROWS[rowIdx]
                        val affected = rowCells.filter { it !in boxCells && s.values[it] == 0 && s.notes[it].contains(d) }.toSet()
                        if (affected.isNotEmpty()) {
                            return Hint.PointingPair(
                                pairCells = cellsWithD,
                                number = d,
                                boxIndex = b + 1,
                                lineType = UnitType.ROW,
                                lineIndex = rowIdx + 1,
                                highlightCells = boxCells.toSet() + rowCells.toSet(),
                                affectedCells = affected
                            )
                        }
                    } else if (sameCol) {
                        val colIdx = cellsWithD.first() % 9
                        val colCells = Grid.COLS[colIdx]
                        val affected = colCells.filter { it !in boxCells && s.values[it] == 0 && s.notes[it].contains(d) }.toSet()
                        if (affected.isNotEmpty()) {
                            return Hint.PointingPair(
                                pairCells = cellsWithD,
                                number = d,
                                boxIndex = b + 1,
                                lineType = UnitType.COLUMN,
                                lineIndex = colIdx + 1,
                                highlightCells = boxCells.toSet() + colCells.toSet(),
                                affectedCells = affected
                            )
                        }
                    }
                }
            }
        }

        // 6. Reveal Fallback
        val target = if (s.selected in 0..80 && s.values[s.selected] == 0) s.selected else empty.first()
        return Hint.Reveal(target, s.solution[target])
    }
}
