package de.example.sudoku.logic.murdoku

/** Zentrale Regelprüfung für Murdoku: eine Person pro Zeile/Spalte, Täterermittlung, Spielzüge. */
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

    /**
     * Täterermittlung: die einzige Person außer dem Opfer, die im Gebiet des Opfers steht.
     * Liefert -1, solange das nicht eindeutig feststeht (z. B. bei Teilbelegung).
     */
    fun culprit(values: IntArray, size: Int, regions: IntArray, victimCell: Int): Int {
        if (size <= 0 || victimCell !in 0 until size * size) return -1
        val victimRegion = regions[victimCell]
        val others = (0 until size * size).filter {
            it != victimCell && values[it] != 0 && regions[it] == victimRegion
        }
        return if (others.size == 1) values[others[0]] else -1
    }

    /**
     * Platziert [person] auf [cell] und entfernt sie dabei von ihrer bisherigen Zelle
     * (Verschieben). Es entstehen dadurch keine doppelten Personen.
     */
    fun applyPlacement(values: List<Int>, cell: Int, person: Int): List<Int> {
        val m = values.toMutableList()
        for (i in m.indices) {
            if (m[i] == person && i != cell) m[i] = 0
        }
        m[cell] = person
        return m
    }

    /** Schaltet die ✕-Markierung von [person] auf [cell] um (Bit p-1 der Maske). */
    fun toggleMark(marks: List<Int>, cell: Int, person: Int, cellCount: Int): List<Int> {
        val m = marks.toMutableList()
        while (m.size < cellCount) m.add(0)
        val bit = 1 shl (person - 1)
        m[cell] = m[cell] xor bit
        return m
    }

    fun isMarked(marks: List<Int>, cell: Int, person: Int): Boolean =
        (marks.getOrElse(cell) { 0 } shr (person - 1)) and 1 == 1

    /**
     * Entfernt die Notiz von [person] aus [cell] und allen Peers (gleiche Zeile,
     * Spalte oder Gebiet). Bit p-1 wird in jeder betroffenen Zelle gelöscht.
     */
    fun removeNotesForPerson(
        notes: List<Int>,
        cell: Int,
        person: Int,
        size: Int,
        regions: List<Int>
    ): List<Int> {
        val cellCount = size * size
        val m = notes.toMutableList()
        while (m.size < cellCount) m.add(0)
        val bit = 1 shl (person - 1)
        val r = cell / size
        val c = cell % size
        val region = regions.getOrElse(cell) { -1 }
        for (i in 0 until cellCount) {
            if (i == cell || i / size == r || i % size == c || regions.getOrElse(i) { -1 } == region) {
                m[i] = m[i] and bit.inv()
            }
        }
        return m
    }
}
