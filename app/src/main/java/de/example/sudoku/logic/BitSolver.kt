package de.example.sudoku.logic

import de.example.sudoku.model.KillerCage

/**
 * Backtracking-Solver mit Bitmasken (Bit d-1 = Ziffer d) und "Minimum Remaining Values".
 * Unterstützt optional Killer-Käfige (keine doppelten Ziffern, Summe, Summen-Machbarkeit).
 */
internal class BitSolver(initial: IntArray, cages: List<KillerCage> = emptyList()) {

    private val grid = IntArray(81)
    private val rowMask = IntArray(9)
    private val colMask = IntArray(9)
    private val boxMask = IntArray(9)

    private val cageOf = IntArray(81) { -1 }
    private val cageUsed = IntArray(cages.size)
    private val cageEmpty = IntArray(cages.size)
    private val cageRem = IntArray(cages.size)

    private var nodes = 0L

    /** Bricht die Suche nach so vielen Knoten ab (dann ist [aborted] true). */
    var nodeLimit: Long = Long.MAX_VALUE
    var aborted: Boolean = false
        private set

    init {
        cages.forEachIndexed { idx, cage ->
            cage.cells.forEach { cageOf[it] = idx }
            cageEmpty[idx] = cage.cells.size
            cageRem[idx] = cage.sum
        }
        for (i in 0 until 81) if (initial[i] != 0) place(i, initial[i])
    }

    /** Mögliche Ziffern für ein leeres Feld als Bitmaske. */
    fun candidateMask(i: Int): Int {
        var mask = ALL and (rowMask[i / 9] or colMask[i % 9] or boxMask[Grid.box(i)]).inv()
        val c = cageOf[i]
        if (c >= 0 && mask != 0) {
            mask = mask and cageUsed[c].inv()
            val others = cageEmpty[c] - 1
            val lo = Grid.minSum(others)
            val hi = Grid.maxSum(others)
            var rest = mask
            var out = 0
            while (rest != 0) {
                val bit = rest and -rest
                val d = Integer.numberOfTrailingZeros(bit) + 1
                if (cageRem[c] - d in lo..hi) out = out or bit
                rest = rest xor bit
            }
            mask = out
        }
        return mask
    }

    /** Findet bis zu [limit] Lösungen. Bei [randomOrder] werden Ziffern zufällig probiert. */
    fun findSolutions(limit: Int, randomOrder: Boolean = false): List<IntArray> {
        val out = ArrayList<IntArray>()
        nodes = 0
        aborted = false
        search(limit, randomOrder, out)
        return out
    }

    private fun search(limit: Int, random: Boolean, out: MutableList<IntArray>): Int {
        if (++nodes > nodeLimit) {
            aborted = true
            return 0
        }
        var best = -1
        var bestMask = 0
        var bestCount = 10
        for (i in 0 until 81) {
            if (grid[i] != 0) continue
            val m = candidateMask(i)
            val n = Integer.bitCount(m)
            if (n == 0) return 0
            if (n < bestCount) {
                best = i; bestMask = m; bestCount = n
                if (n == 1) break
            }
        }
        if (best == -1) {
            out.add(grid.copyOf())
            return 1
        }
        val digits = digitsOf(bestMask)
        if (random) digits.shuffle()
        var found = 0
        for (d in digits) {
            place(best, d)
            found += search(limit - found, random, out)
            unplace(best)
            if (found >= limit || aborted) break
        }
        return found
    }

    private fun digitsOf(mask: Int): IntArray {
        val result = IntArray(Integer.bitCount(mask))
        var rest = mask
        var idx = 0
        while (rest != 0) {
            val bit = rest and -rest
            result[idx++] = Integer.numberOfTrailingZeros(bit) + 1
            rest = rest xor bit
        }
        return result
    }

    private fun place(i: Int, d: Int) {
        val bit = 1 shl (d - 1)
        grid[i] = d
        rowMask[i / 9] = rowMask[i / 9] or bit
        colMask[i % 9] = colMask[i % 9] or bit
        boxMask[Grid.box(i)] = boxMask[Grid.box(i)] or bit
        val c = cageOf[i]
        if (c >= 0) {
            cageUsed[c] = cageUsed[c] or bit
            cageEmpty[c]--
            cageRem[c] -= d
        }
    }

    private fun unplace(i: Int) {
        val d = grid[i]
        val bit = 1 shl (d - 1)
        grid[i] = 0
        rowMask[i / 9] = rowMask[i / 9] and bit.inv()
        colMask[i % 9] = colMask[i % 9] and bit.inv()
        boxMask[Grid.box(i)] = boxMask[Grid.box(i)] and bit.inv()
        val c = cageOf[i]
        if (c >= 0) {
            cageUsed[c] = cageUsed[c] and bit.inv()
            cageEmpty[c]++
            cageRem[c] += d
        }
    }

    private companion object {
        const val ALL = 0x1FF
    }
}
