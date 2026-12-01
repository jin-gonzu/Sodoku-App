package de.example.sudoku.logic.murdoku

/** Regelprüfung für Murdoku: genau eine Person pro Zeile und pro Spalte. */
internal object MurdokuRules {

    /** Alle befüllten Felder, die an einem Regelverstoß beteiligt sind (doppelte Person in Zeile/Spalte). */
    fun conflicts(values: IntArray, size: Int): Set<Int> {
        val result = HashSet<Int>()
        if (size <= 0 || values.size != size * size) return result
        for (r in 0 until size) markDuplicates(r * size, r * size + size, 1, values, result)
        for (c in 0 until size) markDuplicates(c, size * size + c, size, values, result)
        return result
    }

    private fun markDuplicates(start: Int, endExclusive: Int, step: Int, values: IntArray, out: MutableSet<Int>) {
        val first = HashMap<Int, Int>()
        var i = start
        while (i < endExclusive) {
            val v = values[i]
            if (v != 0) {
                val prev = first.putIfAbsent(v, i)
                if (prev != null) {
                    out.add(prev)
                    out.add(i)
                }
            }
            i += step
        }
    }
}
