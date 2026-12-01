package de.example.sudoku.logic.murdoku

/** Geometrie-Hilfen für ein n x n Murdoku-Gitter. */
internal object MurdokuGeometry {

    fun rowOf(i: Int, size: Int): Int = i / size
    fun colOf(i: Int, size: Int): Int = i % size

    /** Orthogonale Nachbarn (ohne Diagonale). */
    fun neighbors(i: Int, size: Int): List<Int> {
        val r = rowOf(i, size)
        val c = colOf(i, size)
        return buildList {
            if (r > 0) add(i - size)
            if (r < size - 1) add(i + size)
            if (c > 0) add(i - 1)
            if (c < size - 1) add(i + 1)
        }
    }

    fun areAdjacent(a: Int, b: Int, size: Int): Boolean {
        if (a == b) return false
        val dr = rowOf(a, size) - rowOf(b, size)
        val dc = colOf(a, size) - colOf(b, size)
        return dr * dr + dc * dc == 1
    }

    /**
     * „Neben“ im Murdoku-Sinn: orthogonale Nachbarschaft UND dasselbe Gebiet.
     * Eine Gebietsgrenze wird also nicht ignoriert.
     */
    fun beside(a: Int, b: Int, size: Int, regions: IntArray): Boolean =
        areAdjacent(a, b, size) && regions[a] == regions[b]

    fun isCorner(i: Int, size: Int): Boolean {
        val r = rowOf(i, size)
        val c = colOf(i, size)
        return (r == 0 || r == size - 1) && (c == 0 || c == size - 1)
    }

    fun isEdge(i: Int, size: Int): Boolean {
        val r = rowOf(i, size)
        val c = colOf(i, size)
        return r == 0 || r == size - 1 || c == 0 || c == size - 1
    }
}
