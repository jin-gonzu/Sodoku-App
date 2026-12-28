package de.example.sudoku.logic.murdoku

/**
 * Geometrie-Hilfen für ein Murdoku-Gitter (Referenz: Board.ts).
 * Zeilen-major-Index = Zeile * [width] + Spalte; [width] und [height] dürfen
 * verschieden sein (rechteckige Layouts, E2). Quadratische Aufrufer geben
 * beides gleich.
 */
internal object MurdokuGeometry {

    fun rowOf(i: Int, width: Int): Int = i / width
    fun colOf(i: Int, width: Int): Int = i % width

    /** Orthogonale Nachbarn (ohne Diagonale). */
    fun neighbors(i: Int, width: Int, height: Int): List<Int> {
        val r = rowOf(i, width)
        val c = colOf(i, width)
        return buildList {
            if (r > 0) add(i - width)
            if (r < height - 1) add(i + width)
            if (c > 0) add(i - 1)
            if (c < width - 1) add(i + 1)
        }
    }

    fun areAdjacent(a: Int, b: Int, width: Int): Boolean {
        if (a == b) return false
        val dr = rowOf(a, width) - rowOf(b, width)
        val dc = colOf(a, width) - colOf(b, width)
        return dr * dr + dc * dc == 1
    }

    /**
     * „Neben“ im Murdoku-Sinn: orthogonale Nachbarschaft UND dasselbe Gebiet.
     * Eine Gebietsgrenze wird also nicht ignoriert.
     */
    fun beside(a: Int, b: Int, width: Int, regions: IntArray): Boolean =
        areAdjacent(a, b, width) && regions[a] == regions[b]

    /**
     * Eine Seite ist eine Wand, wenn sie das Brett verlässt oder in ein anderes
     * Gebiet führt (Referenz: Board.isWall — „Brettrand oder Raumgrenze“).
     * Void-Zellen (regions == -1) gehören zu keinem Raum: Jede Seite einer
     * Raumzelle zur Void-Zelle ist eine Wand.
     */
    fun isWall(row: Int, col: Int, width: Int, height: Int, regions: IntArray, region: Int): Boolean {
        if (row < 0 || row >= height || col < 0 || col >= width) return true
        return regions[row * width + col] != region
    }

    /**
     * Ecke des EIGENEN Gebiets: zwei senkrechte Seiten sind Wände
     * (Referenz: Board.isCorner — innere Raum-Ecken zählen mit).
     */
    fun isCorner(i: Int, width: Int, height: Int, regions: IntArray): Boolean {
        val r = rowOf(i, width)
        val c = colOf(i, width)
        val region = regions[i]
        val n = isWall(r - 1, c, width, height, regions, region)
        val s = isWall(r + 1, c, width, height, regions, region)
        val w = isWall(r, c - 1, width, height, regions, region)
        val e = isWall(r, c + 1, width, height, regions, region)
        return (n && e) || (e && s) || (s && w) || (w && n)
    }

    /**
     * An einer Wand: mindestens eine Seite ist eine Wand
     * (Referenz: Board.isAtWall).
     */
    fun isAtWall(i: Int, width: Int, height: Int, regions: IntArray): Boolean {
        val r = rowOf(i, width)
        val c = colOf(i, width)
        val region = regions[i]
        return isWall(r - 1, c, width, height, regions, region) ||
            isWall(r + 1, c, width, height, regions, region) ||
            isWall(r, c - 1, width, height, regions, region) ||
            isWall(r, c + 1, width, height, regions, region)
    }
}
