package de.example.sudoku.logic.hint

/** Helfer für Strategie-Tests: Masken und handgebaute Bretter. */
internal object T {

    /** Bitmaske für Ziffern (Bit d-1 = Ziffer d). */
    fun mask(vararg digits: Int): Int =
        digits.fold(0) { acc, d -> acc or (1 shl (d - 1)) }

    /** Brett: gefüllte Zellen als (Index -> Ziffer), Rest leer. */
    fun board(filled: Map<Int, Int>): SudokuBoardState {
        val values = List(81) { filled[it] ?: 0 }
        return SudokuBoardState(values)
    }

    /** Kandidatenkarte nur für ausgewählte leere Zellen (Rest 0). */
    fun candidates(vararg pairs: Pair<Int, Int>): CandidateMap {
        val masks = IntArray(81)
        for ((cell, m) in pairs) masks[cell] = m
        return CandidateMap(masks)
    }

    /** Gültiges Referenz-Sudoku (vollständig gelöst). */
    val SOLUTION: List<Int> = listOf(
        5, 3, 4, 6, 7, 8, 9, 1, 2,
        6, 7, 2, 1, 9, 5, 3, 4, 8,
        1, 9, 8, 3, 4, 2, 5, 6, 7,
        8, 5, 9, 7, 6, 1, 4, 2, 3,
        4, 2, 6, 8, 5, 3, 7, 9, 1,
        7, 1, 3, 9, 2, 4, 8, 5, 6,
        9, 6, 1, 5, 3, 7, 2, 8, 4,
        2, 8, 7, 4, 1, 9, 6, 3, 5,
        3, 4, 5, 2, 8, 6, 1, 7, 9
    )

    /** Referenz-Sudoku mit geleerten Zellen (Indizes). */
    fun puzzle(vararg blanks: Int): List<Int> {
        val v = SOLUTION.toMutableList()
        for (b in blanks) v[b] = 0
        return v
    }
}
