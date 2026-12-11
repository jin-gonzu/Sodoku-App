package de.example.sudoku.logic.murdoku

/** Zentrale Regelprüfung für Murdoku: eine Person pro Zeile/Spalte, Täterermittlung, Spielzüge. */
internal object MurdokuRules {

    /** LONGPRESS_MS der Referenz (BoardCanvas.tsx). */
    const val LONG_PRESS_MS = 1000L

    /** Ergebnis einer Zell-Geste (Referenz BoardCanvas: Tap/LongPress auf leer/besetzt). */
    enum class CellGesture { NOTE_TOGGLE, PLACE, REMOVE, SELECT_OCCUPANT, NONE }

    /**
     * Referenz-Gestenmodell (BoardCanvas.tsx onPointerDown/endPointer):
     * - besetzte Zelle: kurzer Tap selektiert die Figur, Long-Press (1 s) entfernt sie
     *   (nur wenn editierbar, sonst nur Selektion);
     * - leere bearbeitbare Zelle: kurzer Tap toggelt die Notiz der gewählten Person,
     *   Long-Press platziert die Figur.
     */
    fun gestureAction(occupied: Boolean, canEdit: Boolean, canNote: Boolean, longPress: Boolean): CellGesture =
        when {
            occupied && longPress && canEdit -> CellGesture.REMOVE
            occupied && !longPress -> CellGesture.SELECT_OCCUPANT
            occupied && longPress -> CellGesture.SELECT_OCCUPANT // nicht editierbar (Vorgabe)
            !occupied && longPress && canEdit -> CellGesture.PLACE
            !occupied && !longPress && canNote -> CellGesture.NOTE_TOGGLE
            else -> CellGesture.NONE
        }


    /**
     * Alle befüllten Felder, die an einem Regelverstoß beteiligt sind (doppelte
     * Person in Zeile/Spalte). Rechteckige Bretter: [width] Spalten, [height]
     * Zeilen (Default quadratisch).
     */
    fun conflicts(values: IntArray, width: Int, height: Int = width): Set<Int> {
        val result = HashSet<Int>()
        if (width <= 0 || values.size != width * height) return result
        for (r in 0 until height) markDuplicates(r * width, r * width + width, 1, values, result)
        for (c in 0 until width) markDuplicates(c, height * width + c, width, values, result)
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
     * Das Opfer wird über seine Person-ID ausgeschlossen ([victimPerson], z. B. aus dem
     * Level, Issue #28); ist sie unbekannt (0), fällt die Prüfung auf die Person auf der
     * Opfer-Zelle zurück (Spielkontext: das Opfer wird vom Spieler auf [victimCell]
     * platziert) und verhält sich exakt wie der frühere Zell-Ausschluss.
     */
    /**
     * Inhalt des Gewinn-Dialogs (Referenz ResultDialog): Mörder mit Gebiet des
     * Opfers, Tippzahl und Solo-Ehre (0 Hinweise). null, wenn nicht eindeutig.
     */
    data class WinSummary(
        val murderer: Int,
        val victimRegion: Int,
        val hints: Int,
        val solo: Boolean
    )

    fun winSummary(
        values: IntArray, size: Int, regions: IntArray,
        victimCell: Int, victimPerson: Int, hints: Int
    ): WinSummary? {
        val murderer = culprit(values, size, regions, victimCell, victimPerson)
        if (murderer <= 0 || victimCell !in values.indices) return null
        return WinSummary(murderer, regions[victimCell], hints, hints == 0)
    }

    fun culprit(values: IntArray, size: Int, regions: IntArray, victimCell: Int, victimPerson: Int = 0): Int {
        if (size <= 0 || victimCell !in values.indices) return -1
        val victimRegion = regions[victimCell]
        val vp = if (victimPerson in 1..size) victimPerson else values[victimCell]
        val others = values.indices.filter {
            values[it] != 0 && values[it] != vp && regions[it] == victimRegion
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

    /**
     * Volle Zell-Maske (Referenz crosses): zellbasiertes ✕ – die Zelle ist fuer
     * ALLE Personen ausgeschlossen. Gespeichert als volle Bitmaske in [marks],
     * damit Kandidatenberechnung und Spielstand unveraendert bleiben.
     */
    fun crossMask(size: Int): Int = if (size >= 31) Int.MAX_VALUE else (1 shl size) - 1

    /** Schaltet das zellbasierte ✕ auf [cell] um (Referenz manualCrosses-Toggle). */
    fun toggleCross(marks: List<Int>, cell: Int, size: Int, cellCount: Int): List<Int> {
        val m = marks.toMutableList()
        while (m.size < cellCount) m.add(0)
        m[cell] = if (m[cell] == crossMask(size)) 0 else crossMask(size)
        return m
    }

    /** Manuelles zellbasiertes ✕ auf [cell]? */
    /**
     * Referenz autoPlaceVictim (useGameSession.ts): Ist das Opfer noch nicht
     * platziert und genau EINE begehbare Zelle frei (nicht besetzt, nicht
     * gekreuzt), wird das Opfer dort automatisch gesetzt. Ergebnis: die Zelle
     * oder -1.
     */
    fun autoVictimCell(
        values: List<Int>,
        marks: List<Int>,
        size: Int,
        walkable: Set<Int>,
        victimPerson: Int
    ): Int {
        if (victimPerson !in 1..size) return -1
        if (values.indexOf(victimPerson) >= 0) return -1 // schon platziert
        val occupied = values.indices.filter { values[it] != 0 }.toSet()
        var free = -1
        for (c in walkable) {
            if (c in occupied || isCrossedCell(marks, c, size)) continue
            if (free != -1) return -1 // mehr als eine frei -> noch nicht setzen
            free = c
        }
        return free
    }

    fun isCrossedCell(marks: List<Int>, cell: Int, size: Int): Boolean =
        marks.getOrElse(cell) { 0 } == crossMask(size)

    /**
     * Referenz place: Eine Platzierung kreuzt automatisch die ganze Zeile und
     * Spalte und loescht dort ALLE Notizen (inkl. der gesetzten Zelle).
     */
    fun notesClearedAround(notes: List<Int>, cell: Int, width: Int, cellCount: Int): List<Int> {
        val m = notes.toMutableList()
        while (m.size < cellCount) m.add(0)
        val r = cell / width
        val c = cell % width
        for (i in m.indices) {
            if (i / width == r || i % width == c) m[i] = 0
        }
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

    /** Löscht die Notiz von [person] auf genau einer Zelle (Bit p-1). */
    fun clearNote(notes: List<Int>, cell: Int, person: Int, cellCount: Int): List<Int> {
        val m = notes.toMutableList()
        while (m.size < cellCount) m.add(0)
        val bit = 1 shl (person - 1)
        m[cell] = m[cell] and bit.inv()
        return m
    }

    /**
     * Entfernt ALLE Notizen von [person] auf dem gesamten Brett.
     * Bit p-1 wird in jeder Zelle gelöscht.
     */
    fun removeNotesForPerson(
        notes: List<Int>,
        person: Int,
        cellCount: Int
    ): List<Int> {
        val m = notes.toMutableList()
        while (m.size < cellCount) m.add(0)
        val bit = 1 shl (person - 1)
        for (i in m.indices) {
            m[i] = m[i] and bit.inv()
        }
        return m
    }
}
