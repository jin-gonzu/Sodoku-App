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

    /**
     * Eine Seite ist eine Wand, wenn sie das Brett verlässt oder in ein anderes
     * Gebiet führt (Referenz: Board.isWall — „Brettrand oder Raumgrenze“).
     */
    fun isWall(row: Int, col: Int, size: Int, regions: IntArray, region: Int): Boolean {
        if (row < 0 || row >= size || col < 0 || col >= size) return true
        return regions[row * size + col] != region
    }

    /**
     * Ecke des EIGENEN Gebiets: zwei senkrechte Seiten sind Wände
     * (Referenz: Board.isCorner — innere Raum-Ecken zählen mit).
     */
    fun isCorner(i: Int, size: Int, regions: IntArray): Boolean {
        val r = rowOf(i, size)
        val c = colOf(i, size)
        val region = regions[i]
        val n = isWall(r - 1, c, size, regions, region)
        val s = isWall(r + 1, c, size, regions, region)
        val w = isWall(r, c - 1, size, regions, region)
        val e = isWall(r, c + 1, size, regions, region)
        return (n && e) || (e && s) || (s && w) || (w && n)
    }

    /**
     * An einer Wand: mindestens eine Seite ist eine Wand
     * (Referenz: Board.isAtWall).
     */
    fun isAtWall(i: Int, size: Int, regions: IntArray): Boolean {
        val r = rowOf(i, size)
        val c = colOf(i, size)
        val region = regions[i]
        return isWall(r - 1, c, size, regions, region) ||
            isWall(r + 1, c, size, regions, region) ||
            isWall(r, c - 1, size, regions, region) ||
            isWall(r, c + 1, size, regions, region)
    }
}
