package de.example.sudoku.logic

import de.example.sudoku.model.GameState

internal sealed interface Hint {
    /** Eine eingetragene Zahl ist falsch – es wird nur darauf hingewiesen. */
    data class Mistake(val cell: Int) : Hint

    sealed interface Placement : Hint {
        val cell: Int
        val number: Int
    }

    data class Naked(override val cell: Int, override val number: Int) : Placement
    data class Hidden(override val cell: Int, override val number: Int) : Placement
    data class Reveal(override val cell: Int, override val number: Int) : Placement
}

internal object HintEngine {

    fun find(s: GameState): Hint? {
        // 1. Erst auf Fehler hinweisen, bevor logische Schlüsse auf falschen Zahlen aufbauen.
        val mistake = (0 until 81).firstOrNull {
            s.puzzle[it] == 0 && s.values[it] != 0 && s.values[it] != s.solution[it]
        }
        if (mistake != null) return Hint.Mistake(mistake)

        val empty = (0 until 81).filter { s.values[it] == 0 }
        if (empty.isEmpty()) return null

        val cand = RuleChecker.candidates(s.values, s.cages)

        // 2. Naked Single (ausgewähltes Feld bevorzugt)
        val ordered = (listOf(s.selected) + empty).filter { it in 0..80 && s.values[it] == 0 }
        for (i in ordered) {
            if (Integer.bitCount(cand[i]) == 1) {
                return Hint.Naked(i, Integer.numberOfTrailingZeros(cand[i]) + 1)
            }
        }

        // 3. Hidden Single in Zeile, Spalte oder Box
        for (unit in Grid.UNITS) {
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
                if (count == 1) return Hint.Hidden(spot, d)
            }
        }

        // 4. Kein einfacher Zwangszug: sichere Lösungszahl zeigen
        val target = if (s.selected in 0..80 && s.values[s.selected] == 0) s.selected else empty.first()
        return Hint.Reveal(target, s.solution[target])
    }
}
