package de.example.sudoku.logic.murdoku

/**
 * Level-Katalog für die Auswahlliste (Referenz game/levels.ts): eine gemeinsame
 * Liste aus mitgelieferten + eigenen Leveln, dedupliziert nach Level-ID, sortiert
 * nach Schwierigkeit → Fläche → Titel, mit persistiertem Filter
 * (Schwierigkeit/Größe/Gelöst-Status) und Gelöst-Stempel samt bester Tippzahl.
 */
object MurdokuLevelCatalog {

    /** Ein Listeneintrag: Level + gelöster Status + beste Tippzahl (Solo-Medaille bei 0). */
    data class Entry(
        val level: BundledMurdokuLevel,
        val levelId: String,
        val solved: Boolean,
        val bestHints: Int?
    )

    enum class Status { ALL, SOLVED, UNSOLVED }

    /** Filterauswahl (persistierbar, Referenz LevelFilter). */
    data class Filter(
        val difficulty: String? = null,   // null = alle
        val size: Int? = null,            // null = alle (Brettfläche n*n als Schlüssel)
        val status: Status = Status.ALL
    )

    /** Sortierung wie Referenz compareLevels: Schwierigkeit → Fläche → Titel. */
    fun compareEntries(a: Entry, b: Entry): Int {
        fun orderOf(d: String) = BundledMurdokuLevel.DIFFICULTY_ORDER.indexOf(d).let { if (it < 0) BundledMurdokuLevel.DIFFICULTY_ORDER.size else it }
        val da = orderOf(a.level.difficulty)
        val db = orderOf(b.level.difficulty)
        if (da != db) return da - db
        val areaA = a.level.size * a.level.size
        val areaB = b.level.size * b.level.size
        if (areaA != areaB) return areaA - areaB
        return a.level.title.compareTo(b.level.title)
    }

    /** Universum der Liste: dedupliziert nach levelId, sortiert (Referenz allLevels). */
    fun buildEntries(
        levels: List<BundledMurdokuLevel>,
        solved: Set<String>,
        bestHints: Map<String, Int>
    ): List<Entry> {
        val seen = HashSet<String>()
        return levels
            .filter { seen.add(it.levelId()) }
            .map { Entry(it, it.levelId(), solved.contains(it.levelId()), bestHints[it.levelId()]) }
            .sortedWith(::compareEntries)
    }

    /** Filter anwenden (Referenz filterLevels). */
    fun filterEntries(entries: List<Entry>, filter: Filter): List<Entry> = entries.filter { e ->
        (filter.difficulty == null || e.level.difficulty == filter.difficulty) &&
            (filter.size == null || e.level.size * e.level.size == filter.size) &&
            (filter.status == Status.ALL ||
                (filter.status == Status.SOLVED) == e.solved)
    }

    /** Vorhandene Größen (Fläche n*n), aufsteigend (Referenz availableSizes). */
    fun availableSizes(entries: List<Entry>): List<Int> =
        entries.map { it.level.size * it.level.size }.distinct().sorted()

    /** Vorhandene Schwierigkeitsstufen in fester Reihenfolge, leere ausgeblendet. */
    fun availableDifficulties(entries: List<Entry>): List<String> =
        BundledMurdokuLevel.DIFFICULTY_ORDER.filter { d -> entries.any { it.level.difficulty == d } }
}
