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

    data class HiddenPair(
        val pairCells: Pair<Int, Int>,
        val pairNumbers: Set<Int>,
        override val unitType: UnitType,
        override val unitIndex: Int,
        override val highlightCells: Set<Int>
    ) : Actionable {
        override val targetCell: Int = pairCells.first
        override val secondaryCells: Set<Int> = setOf(pairCells.second)
        override val number: Int = 0

        override fun applyTo(values: List<Int>, notes: List<Set<Int>>): Pair<List<Int>, List<Set<Int>>> {
            val updatedNotes = notes.toMutableList()
            for (c in listOf(pairCells.first, pairCells.second)) {
                if ((updatedNotes[c] - pairNumbers).isNotEmpty()) {
                    updatedNotes[c] = updatedNotes[c].intersect(pairNumbers)
                }
            }
            return Pair(values, updatedNotes)
        }
    }

    data class NakedTriple(
        val tripleCells: List<Int>,
        val tripleNumbers: Set<Int>,
        override val unitType: UnitType,
        override val unitIndex: Int,
        override val highlightCells: Set<Int>,
        val affectedCells: Set<Int>
    ) : Actionable {
        override val targetCell: Int = tripleCells.first()
        override val secondaryCells: Set<Int> = tripleCells.drop(1).toSet()
        override val number: Int = 0

        override fun applyTo(values: List<Int>, notes: List<Set<Int>>): Pair<List<Int>, List<Set<Int>>> {
            val updatedNotes = notes.toMutableList()
            for (c in affectedCells) {
                updatedNotes[c] = updatedNotes[c] - tripleNumbers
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

    data class XWing(
        override val number: Int,
        val lineType: UnitType,
        val lines: Pair<Int, Int>,
        override val highlightCells: Set<Int>,
        val affectedCells: Set<Int>
    ) : Actionable {
        override val targetCell: Int = affectedCells.firstOrNull() ?: 0
        override val secondaryCells: Set<Int> = affectedCells.drop(1).toSet()
        override val unitType: UnitType = lineType
        override val unitIndex: Int = lines.first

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

        // Hinweise basieren ausschließlich auf echten Kandidaten (berechnet aus
        // dem Regelwerk). Nutzer-Notizen sind eine reine Anzeigeebene: falsche
        // oder veraltete Notizen dürfen die Hinweissuche niemals beeinflussen,
        // sonst entstehen illegale Hinweise wie ein falscher "Nächster Einer"
        // (Naked Single), obwohl mehrere Ziffern möglich sind.
        val raw = RuleChecker.candidates(s.values, s.cages)
        // Ausschluesse aus bereits angewendeten Hinweisen abziehen: Notiz-Hinweise
        // aendern keine Ziffern, ohne dieses Overlay wuerde find() sie endlos
        // wiederfinden.
        val cand = IntArray(81) { raw[it] and s.eliminations[it].inv() }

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
                        val affected = emptyInUnit.filter { it != c1 && it != c2 && (cand[it] and m1) != 0 }.toSet()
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

        // 4b. Hidden Pair in einer Einheit
        for (uIdx in Grid.UNITS.indices) {
            val unit = Grid.UNITS[uIdx]
            val type = when (uIdx) {
                in 0..8 -> UnitType.ROW
                in 9..17 -> UnitType.COLUMN
                else -> UnitType.BOX
            }
            val numIdx = (uIdx % 9) + 1
            val emptyInUnit = unit.filter { s.values[it] == 0 }
            val digitsList = (1..9).toList()
            for (i in digitsList.indices) {
                for (j in i + 1 until digitsList.size) {
                    val d1 = digitsList[i]
                    val d2 = digitsList[j]
                    val bit1 = 1 shl (d1 - 1)
                    val bit2 = 1 shl (d2 - 1)
                    val cellsWithD1D2 = emptyInUnit.filter { c ->
                        (cand[c] and (bit1 or bit2)) != 0
                    }
                    if (cellsWithD1D2.size == 2) {
                        val c1 = cellsWithD1D2[0]
                        val c2 = cellsWithD1D2[1]
                        val m1 = cand[c1]
                        val m2 = cand[c2]
                        if ((m1 and bit1) != 0 && (m1 and bit2) != 0 &&
                            (m2 and bit1) != 0 && (m2 and bit2) != 0
                        ) {
                            val pairMask = bit1 or bit2
                            if ((m1 and pairMask.inv()) != 0 || (m2 and pairMask.inv()) != 0) {
                                return Hint.HiddenPair(
                                    pairCells = Pair(c1, c2),
                                    pairNumbers = setOf(d1, d2),
                                    unitType = type,
                                    unitIndex = numIdx,
                                    highlightCells = unit.toSet()
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4c. Naked Triple in einer Einheit
        for (uIdx in Grid.UNITS.indices) {
            val unit = Grid.UNITS[uIdx]
            val type = when (uIdx) {
                in 0..8 -> UnitType.ROW
                in 9..17 -> UnitType.COLUMN
                else -> UnitType.BOX
            }
            val numIdx = (uIdx % 9) + 1
            val emptyInUnit = unit.filter { s.values[it] == 0 && Integer.bitCount(cand[it]) in 2..3 }
            if (emptyInUnit.size >= 3) {
                for (i in emptyInUnit.indices) {
                    for (j in i + 1 until emptyInUnit.size) {
                        for (k in j + 1 until emptyInUnit.size) {
                            val c1 = emptyInUnit[i]
                            val c2 = emptyInUnit[j]
                            val c3 = emptyInUnit[k]
                            val union = cand[c1] or cand[c2] or cand[c3]
                            if (Integer.bitCount(union) == 3) {
                                val nums = (1..9).filter { ((union shr (it - 1)) and 1) == 1 }.toSet()
                                val affected = unit.filter { it !in listOf(c1, c2, c3) && s.values[it] == 0 && (cand[it] and union) != 0 }.toSet()
                                if (affected.isNotEmpty()) {
                                    return Hint.NakedTriple(
                                        tripleCells = listOf(c1, c2, c3),
                                        tripleNumbers = nums,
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
                        val affected = rowCells.filter { it !in boxCells && s.values[it] == 0 && (cand[it] and bit) != 0 }.toSet()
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
                        val affected = colCells.filter { it !in boxCells && s.values[it] == 0 && (cand[it] and bit) != 0 }.toSet()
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

        // 5b. X-Wing
        for (d in 1..9) {
            val bit = 1 shl (d - 1)
            for (r1 in 0..8) {
                val cols1 = Grid.ROWS[r1].indices.filter { cIdx ->
                    val cell = Grid.ROWS[r1][cIdx]
                    s.values[cell] == 0 && (cand[cell] and bit) != 0
                }
                if (cols1.size == 2) {
                    val (c1, c2) = cols1
                    for (r2 in r1 + 1..8) {
                        val cols2 = Grid.ROWS[r2].indices.filter { cIdx ->
                            val cell = Grid.ROWS[r2][cIdx]
                            s.values[cell] == 0 && (cand[cell] and bit) != 0
                        }
                        if (cols2.size == 2 && cols2[0] == c1 && cols2[1] == c2) {
                            val affected = mutableSetOf<Int>()
                            for (r in 0..8) {
                                if (r != r1 && r != r2) {
                                    for (colIdx in listOf(c1, c2)) {
                                        val cell = Grid.ROWS[r][colIdx]
                                        if (s.values[cell] == 0 && (cand[cell] and bit) != 0) {
                                            affected.add(cell)
                                        }
                                    }
                                }
                            }
                            if (affected.isNotEmpty()) {
                                val highlight = (Grid.ROWS[r1].toList() + Grid.ROWS[r2].toList()).toSet()
                                return Hint.XWing(
                                    number = d,
                                    lineType = UnitType.ROW,
                                    lines = Pair(r1 + 1, r2 + 1),
                                    highlightCells = highlight,
                                    affectedCells = affected
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. Reveal Fallback
        val target = if (s.selected in 0..80 && s.values[s.selected] == 0) s.selected else empty.first()
        return Hint.Reveal(target, s.solution[target])
    }

    /**
     * Effektive Kandidaten pro Zelle: Regel-Kandidaten abzueglich des
     * Elimination-Overlays. Das ist die Engine-Wahrheit, gegen die im
     * manuellen Notiz-Modus die sichtbaren Notizen abgeglichen werden.
     */
    fun effectiveCandidates(
        values: List<Int>,
        cages: List<KillerCage>,
        eliminations: List<Int>
    ): List<Set<Int>> {
        val raw = RuleChecker.candidates(values, cages)
        return List(81) { i ->
            if (values[i] != 0) {
                emptySet()
            } else {
                (1..9).filterTo(HashSet()) { d ->
                    val bit = 1 shl (d - 1)
                    (raw[i] and bit) != 0 && (eliminations[i] and bit) == 0
                }
            }
        }
    }

    /**
     * Zellen, deren sichtbare Notizen von der Engine-Wahrheit abweichen
     * (fehlende, ueberfluessige oder ganz fehlende Kandidaten). Im manuellen
     * Modus ist das Stufe 0 des Hinweises: Erst wenn die sichtbare Ebene
     * synchron ist, sind Technik-Hinweise auf dem Bildschirm nachvollziehbar.
     */
    fun incompleteNoteCells(notes: List<Set<Int>>, effective: List<Set<Int>>): List<Int> =
        (0 until 81).filter { notes[it] != effective[it] }

    /**
     * Liefert die durch einen angewendeten Hinweis neu hergeleiteten Kandidaten-
     * Ausschluesse als Bitmaske pro Zelle (0 = keine Aenderung). Der Aufrufer
     * OR-verknuepft sie mit dem bestehenden Overlay im GameState.
     *
     * [cand] muss dabei dieselben (bereits um das Overlay reduzierten)
     * Kandidaten sein, die auch die Hinweissuche gesehen hat.
     */
    fun eliminationsFor(hint: Hint, cand: IntArray): List<Int> {
        val out = IntArray(81)
        fun maskOf(digits: Set<Int>): Int =
            digits.fold(0) { acc, d -> acc or (1 shl (d - 1)) }
        when (hint) {
            is Hint.NakedPair -> {
                val mask = maskOf(hint.pairNumbers)
                for (c in hint.affectedCells) out[c] = out[c] or (cand[c] and mask)
            }
            is Hint.NakedTriple -> {
                val mask = maskOf(hint.tripleNumbers)
                for (c in hint.affectedCells) out[c] = out[c] or (cand[c] and mask)
            }
            is Hint.HiddenPair -> {
                val mask = maskOf(hint.pairNumbers)
                for (c in listOf(hint.pairCells.first, hint.pairCells.second)) {
                    out[c] = out[c] or (cand[c] and mask.inv())
                }
            }
            is Hint.PointingPair -> {
                val bit = 1 shl (hint.number - 1)
                for (c in hint.affectedCells) out[c] = out[c] or (cand[c] and bit)
            }
            is Hint.XWing -> {
                val bit = 1 shl (hint.number - 1)
                for (c in hint.affectedCells) out[c] = out[c] or (cand[c] and bit)
            }
            // NakedSingle, HiddenSingle, Mistake und Reveal setzen Ziffern und
            // erzeugen keine Notiz-Ausschluesse.
            else -> {}
        }
        return out.toList()
    }
}
