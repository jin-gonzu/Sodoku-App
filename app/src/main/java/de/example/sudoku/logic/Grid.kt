package de.example.sudoku.logic

/** Vorberechnete Geometrie des 9x9-Gitters. */
internal object Grid {
    val ROWS: Array<IntArray> = Array(9) { r -> IntArray(9) { r * 9 + it } }
    val COLS: Array<IntArray> = Array(9) { c -> IntArray(9) { it * 9 + c } }
    val BOXES: Array<IntArray> = Array(9) { b ->
        IntArray(9) { (b / 3 * 3 + it / 3) * 9 + b % 3 * 3 + it % 3 }
    }
    val UNITS: Array<IntArray> = ROWS + COLS + BOXES

    val PEERS: Array<IntArray> = Array(81) { i ->
        (ROWS[i / 9].asList() + COLS[i % 9].asList() + BOXES[box(i)].asList())
            .filter { it != i }.distinct().toIntArray()
    }

    fun box(i: Int): Int = i / 27 * 3 + i % 9 / 3

    /** Kleinste / größte Summe von k verschiedenen Ziffern 1..9. */
    fun minSum(k: Int): Int = k * (k + 1) / 2
    fun maxSum(k: Int): Int = k * (19 - k) / 2
}
