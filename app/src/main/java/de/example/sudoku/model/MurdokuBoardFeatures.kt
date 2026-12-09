package de.example.sudoku.model

/**
 * Brett-Features (Referenz: Fenster/Türen als Kanten-Features auf Board,
 * Room.outside-Flag): im lokalen Modell als Per-Zell-Flags abgebildet –
 * [windows][cell] = true heißt „auf dieser Zelle steht man neben einem Fenster“
 * (Referenz: hasWindow(cell), Fenster gehören der Zelle, die sie deklariert),
 * [doors][cell] analog (Referenz: Türen sind zweiseitig registriert).
 * [outsideRegions] pro Gebiets-ID: Außenbereich (Referenz: Room.outside).
 *
 * Fehlende Daten (leere Arrays) bedeuten wie in der Referenz: kein Fenster/keine
 * Tür auf dem Brett (der zugehörige Clue ist dann unerfüllbar), alle Gebiete
 * innen (INSIDE schränkt nicht ein, OUTSIDE ist unerfüllbar).
 */
class MurdokuBoardFeatures(
    val windows: BooleanArray = BooleanArray(0),
    val doors: BooleanArray = BooleanArray(0),
    val outsideRegions: BooleanArray = BooleanArray(0)
) {
    /** Ist die Zelle „neben einem Fenster“? */
    fun hasWindow(cell: Int): Boolean = cell in windows.indices && windows[cell]

    /** Ist die Zelle „neben einer Tür“? */
    fun hasDoor(cell: Int): Boolean = cell in doors.indices && doors[cell]

    /** Liegt das Gebiet im Freien? */
    fun isOutsideRegion(region: Int): Boolean =
        region in outsideRegions.indices && outsideRegions[region]

    /** Gibt es überhaupt Fenster auf dem Brett? */
    val anyWindows: Boolean get() = windows.any()

    /** Gibt es überhaupt Türen auf dem Brett? */
    val anyDoors: Boolean get() = doors.any()

    companion object {
        /** Keine Features (Referenz: Brett ohne Fenster/Türen, alle Räume innen). */
        val NONE: MurdokuBoardFeatures = MurdokuBoardFeatures()
    }
}
