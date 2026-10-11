package de.example.sudoku.logic

internal data class AnalysisResult(
    val initialNakedSingles: Int,
    val totalNakedSingles: Int,
    val totalHiddenSingles: Int,
    val advancedTechniquesUsed: Int,
    val solvedWithSinglesOnly: Boolean,
    val solvedWithAdvanced: Boolean,
    val solvedCellsCountWithSingles: Int
)

internal object SudokuAnalyzer {

    /**
     * Zählt, wie viele leere Felder im aktuellen Zustand des Rätsels
     * nur eine einzige zugelassene Ziffer (Naked Single) haben.
     */
    fun countNakedSingles(puzzle: IntArray): Int {
        val cand = RuleChecker.candidates(puzzle.toList(), emptyList())
        var count = 0
        for (i in 0 until 81) {
            if (puzzle[i] == 0 && Integer.bitCount(cand[i]) == 1) {
                count++
            }
        }
        return count
    }

    /**
     * Analysiert ein Rätsel logisch Schritt für Schritt:
     * - Zählt initiale Naked Singles (Startzustand)
     * - Prüft, ob das Rätsel nur mit einfachen Singles (Naked + Hidden) lösbar ist
     * - Prüft, ob fortgeschrittene Techniken (Paare, Drillinge, Pointing Pairs, X-Wing) benötigt werden
     */
    fun analyze(puzzle: IntArray): AnalysisResult {
        val initialNakedSingles = countNakedSingles(puzzle)

        // 1. Simulation: Nur mit Singles (Naked & Hidden)
        val valuesSingles = puzzle.copyOf()
        var singlesNakedCount = 0
        var singlesHiddenCount = 0

        while (true) {
            val cand = RuleChecker.candidates(valuesSingles.toList(), emptyList())

            // Try Naked Single
            var foundNaked = -1
            for (i in 0 until 81) {
                if (valuesSingles[i] == 0 && Integer.bitCount(cand[i]) == 1) {
                    foundNaked = i
                    break
                }
            }
            if (foundNaked != -1) {
                val digit = Integer.numberOfTrailingZeros(cand[foundNaked]) + 1
                valuesSingles[foundNaked] = digit
                singlesNakedCount++
                continue
            }

            // Try Hidden Single
            var foundHiddenCell = -1
            var foundHiddenDigit = -1
            for (unit in Grid.UNITS) {
                for (d in 1..9) {
                    val bit = 1 shl (d - 1)
                    var count = 0
                    var spot = -1
                    for (c in unit) {
                        if (valuesSingles[c] == 0 && (cand[c] and bit) != 0) {
                            count++
                            spot = c
                        }
                    }
                    if (count == 1) {
                        foundHiddenCell = spot
                        foundHiddenDigit = d
                        break
                    }
                }
                if (foundHiddenCell != -1) break
            }

            if (foundHiddenCell != -1) {
                valuesSingles[foundHiddenCell] = foundHiddenDigit
                singlesHiddenCount++
                continue
            }

            break
        }

        val solvedWithSinglesOnly = valuesSingles.all { it != 0 }
        val solvedCellsCountWithSingles = valuesSingles.count { it != 0 }

        // 2. Simulation: Mit Singles UND fortgeschrittenen Methoden
        val valuesAdv = puzzle.copyOf()
        var advNakedCount = 0
        var advHiddenCount = 0
        var advancedTechniquesUsed = 0

        val currentCand = RuleChecker.candidates(valuesAdv.toList(), emptyList())

        fun refreshCandidates() {
            val freshCand = RuleChecker.candidates(valuesAdv.toList(), emptyList())
            for (i in 0 until 81) {
                currentCand[i] = if (valuesAdv[i] != 0) 0 else (currentCand[i] and freshCand[i])
            }
        }

        while (true) {
            refreshCandidates()

            // Try Naked Single
            var foundNaked = -1
            for (i in 0 until 81) {
                if (valuesAdv[i] == 0 && Integer.bitCount(currentCand[i]) == 1) {
                    foundNaked = i
                    break
                }
            }
            if (foundNaked != -1) {
                val digit = Integer.numberOfTrailingZeros(currentCand[foundNaked]) + 1
                valuesAdv[foundNaked] = digit
                advNakedCount++
                continue
            }

            // Try Hidden Single
            var foundHiddenCell = -1
            var foundHiddenDigit = -1
            for (unit in Grid.UNITS) {
                for (d in 1..9) {
                    val bit = 1 shl (d - 1)
                    var count = 0
                    var spot = -1
                    for (c in unit) {
                        if (valuesAdv[c] == 0 && (currentCand[c] and bit) != 0) {
                            count++
                            spot = c
                        }
                    }
                    if (count == 1) {
                        foundHiddenCell = spot
                        foundHiddenDigit = d
                        break
                    }
                }
                if (foundHiddenCell != -1) break
            }

            if (foundHiddenCell != -1) {
                valuesAdv[foundHiddenCell] = foundHiddenDigit
                advHiddenCount++
                continue
            }

            // Versuche fortgeschrittene Techniken (Kandidaten-Reduktion)
            var eliminatedCandidates = false

            // Pointing Pairs / Triples
            for (b in 0..8) {
                val boxCells = Grid.BOXES[b]
                for (d in 1..9) {
                    val bit = 1 shl (d - 1)
                    val cellsWithD = boxCells.filter { valuesAdv[it] == 0 && (currentCand[it] and bit) != 0 }
                    if (cellsWithD.size in 2..3) {
                        val sameRow = cellsWithD.all { it / 9 == cellsWithD.first() / 9 }
                        val sameCol = cellsWithD.all { it % 9 == cellsWithD.first() % 9 }
                        if (sameRow) {
                            val r = cellsWithD.first() / 9
                            for (c in Grid.ROWS[r]) {
                                if (c !in boxCells && valuesAdv[c] == 0 && (currentCand[c] and bit) != 0) {
                                    currentCand[c] = currentCand[c] and bit.inv()
                                    eliminatedCandidates = true
                                }
                            }
                        } else if (sameCol) {
                            val cIdx = cellsWithD.first() % 9
                            for (c in Grid.COLS[cIdx]) {
                                if (c !in boxCells && valuesAdv[c] == 0 && (currentCand[c] and bit) != 0) {
                                    currentCand[c] = currentCand[c] and bit.inv()
                                    eliminatedCandidates = true
                                }
                            }
                        }
                    }
                }
            }

            if (eliminatedCandidates) {
                advancedTechniquesUsed++
                continue
            }

            // Naked Pairs
            for (unit in Grid.UNITS) {
                val emptyInUnit = unit.filter { valuesAdv[it] == 0 && Integer.bitCount(currentCand[it]) == 2 }
                for (i in emptyInUnit.indices) {
                    for (j in i + 1 until emptyInUnit.size) {
                        val c1 = emptyInUnit[i]
                        val c2 = emptyInUnit[j]
                        if (currentCand[c1] == currentCand[c2]) {
                            val mask = currentCand[c1]
                            for (other in unit) {
                                if (other != c1 && other != c2 && valuesAdv[other] == 0 && (currentCand[other] and mask) != 0) {
                                    currentCand[other] = currentCand[other] and mask.inv()
                                    eliminatedCandidates = true
                                }
                            }
                        }
                    }
                }
            }

            if (eliminatedCandidates) {
                advancedTechniquesUsed++
                continue
            }

            // Hidden Pairs
            for (unit in Grid.UNITS) {
                val emptyInUnit = unit.filter { valuesAdv[it] == 0 }
                for (d1 in 1..8) {
                    val bit1 = 1 shl (d1 - 1)
                    for (d2 in d1 + 1..9) {
                        val bit2 = 1 shl (d2 - 1)
                        val cellsWithD1D2 = emptyInUnit.filter { (currentCand[it] and (bit1 or bit2)) != 0 }
                        if (cellsWithD1D2.size == 2) {
                            val c1 = cellsWithD1D2[0]
                            val c2 = cellsWithD1D2[1]
                            if ((currentCand[c1] and bit1) != 0 && (currentCand[c1] and bit2) != 0 &&
                                (currentCand[c2] and bit1) != 0 && (currentCand[c2] and bit2) != 0
                            ) {
                                val pairMask = bit1 or bit2
                                if ((currentCand[c1] and pairMask.inv()) != 0 || (currentCand[c2] and pairMask.inv()) != 0) {
                                    currentCand[c1] = currentCand[c1] and pairMask
                                    currentCand[c2] = currentCand[c2] and pairMask
                                    eliminatedCandidates = true
                                }
                            }
                        }
                    }
                }
            }

            if (eliminatedCandidates) {
                advancedTechniquesUsed++
                continue
            }

            // Naked Triples
            for (unit in Grid.UNITS) {
                val emptyInUnit = unit.filter { valuesAdv[it] == 0 && Integer.bitCount(currentCand[it]) in 2..3 }
                if (emptyInUnit.size >= 3) {
                    for (i in emptyInUnit.indices) {
                        for (j in i + 1 until emptyInUnit.size) {
                            for (k in j + 1 until emptyInUnit.size) {
                                val c1 = emptyInUnit[i]
                                val c2 = emptyInUnit[j]
                                val c3 = emptyInUnit[k]
                                val union = currentCand[c1] or currentCand[c2] or currentCand[c3]
                                if (Integer.bitCount(union) == 3) {
                                    for (other in unit) {
                                        if (other !in listOf(c1, c2, c3) && valuesAdv[other] == 0 && (currentCand[other] and union) != 0) {
                                            currentCand[other] = currentCand[other] and union.inv()
                                            eliminatedCandidates = true
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (eliminatedCandidates) {
                advancedTechniquesUsed++
                continue
            }

            // X-Wing
            for (d in 1..9) {
                val bit = 1 shl (d - 1)
                val rowsWithTwo = (0..8).mapNotNull { r ->
                    val cols = Grid.ROWS[r].filter { valuesAdv[it] == 0 && (currentCand[it] and bit) != 0 }.map { it % 9 }
                    if (cols.size == 2) Pair(r, cols) else null
                }
                for (i in rowsWithTwo.indices) {
                    for (j in i + 1 until rowsWithTwo.size) {
                        val (r1, cols1) = rowsWithTwo[i]
                        val (r2, cols2) = rowsWithTwo[j]
                        if (cols1 == cols2) {
                            val c1 = cols1[0]
                            val c2 = cols1[1]
                            for (r in 0..8) {
                                if (r != r1 && r != r2) {
                                    val cell1 = Grid.ROWS[r][c1]
                                    val cell2 = Grid.ROWS[r][c2]
                                    if (valuesAdv[cell1] == 0 && (currentCand[cell1] and bit) != 0) {
                                        currentCand[cell1] = currentCand[cell1] and bit.inv()
                                        eliminatedCandidates = true
                                    }
                                    if (valuesAdv[cell2] == 0 && (currentCand[cell2] and bit) != 0) {
                                        currentCand[cell2] = currentCand[cell2] and bit.inv()
                                        eliminatedCandidates = true
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (eliminatedCandidates) {
                advancedTechniquesUsed++
                continue
            }

            // Keine weitere Technik greift
            break
        }

        val solvedWithAdvanced = valuesAdv.all { it != 0 }

        return AnalysisResult(
            initialNakedSingles = initialNakedSingles,
            totalNakedSingles = singlesNakedCount,
            totalHiddenSingles = singlesHiddenCount,
            advancedTechniquesUsed = advancedTechniquesUsed,
            solvedWithSinglesOnly = solvedWithSinglesOnly,
            solvedWithAdvanced = solvedWithAdvanced,
            solvedCellsCountWithSingles = solvedCellsCountWithSingles
        )
    }
}
