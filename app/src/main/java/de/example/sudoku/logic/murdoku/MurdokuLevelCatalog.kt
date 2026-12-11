package de.example.sudoku.logic.murdoku

/**
 * Level-Katalog für die Auswahlliste (Referenz game/levels.ts): eine gemeinsame
 * Liste aus mitgelieferten + eigenen Leveln, dedupliziert nach Level-ID, sortiert
 * nach Schwierigkeit → Fläche → Titel, mit persistiertem Filter
 * (Schwierigkeit/Größe/Gelöst-Status) und Gelöst-Stempel samt bester Tippzahl.
 */
object MurdokuLevelCatalog {

    /**
     * Der Geheim-Autor (Referenz levels.ts HIDDEN_AUTHOR): seine Level sind in der
     * Liste versteckt, bis der Spieler sie mit dem Geheim-Toggle (fünf schnelle
     * Tips auf den Listentitel) freischaltet. Standardmäßig aus.
     */
    const val HIDDEN_AUTHOR = "Manuel Garand"

    /** Universum der Liste abzüglich des Geheim-Autors (Referenz authorVisibleLevels). */
    fun authorVisibleLevels(
        levels: List<BundledMurdokuLevel>,
        showHidden: Boolean
    ): List<BundledMurdokuLevel> =
        if (showHidden) levels else levels.filter { it.author != HIDDEN_AUTHOR }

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
        val size: Int? = null,            // null = alle (Brettfläche width*height als Schlüssel)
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
            (filter.size == null || e.level.width * e.level.height == filter.size) &&
            (filter.status == Status.ALL ||
                (filter.status == Status.SOLVED) == e.solved)
    }

    /** Vorhandene Größen (Fläche n*n), aufsteigend (Referenz availableSizes). */
    fun availableSizes(entries: List<Entry>): List<Int> =
        entries.map { it.level.width * it.level.height }.distinct().sorted()

    /** Vorhandene Schwierigkeitsstufen in fester Reihenfolge, leere ausgeblendet. */
    fun availableDifficulties(entries: List<Entry>): List<String> =
        BundledMurdokuLevel.DIFFICULTY_ORDER.filter { d -> entries.any { it.level.difficulty == d } }

    /**
     * Nächstes Level nach [current] innerhalb der (sortierten, gefilterten) Liste
     * (Referenz nextLevel): der erste Eintrag, der NACH current sortiert, sonst
     * Umschlag ans Listenende → erster anderer Eintrag; null ohne weitere Level.
     */
    fun nextEntry(current: Entry, filtered: List<Entry>): Entry? {
        val others = filtered.filter { it.levelId != current.levelId }
        if (others.isEmpty()) return null
        return others.firstOrNull { compareEntries(current, it) < 0 } ?: others.first()
    }

    /**
     * Vorheriges Level vor [current] (Referenz prevLevel): der letzte Eintrag, der
     * VOR current sortiert, sonst Umschlag zum Listenanfang → letzter anderer Eintrag.
     */
    fun prevEntry(current: Entry, filtered: List<Entry>): Entry? {
        val others = filtered.filter { it.levelId != current.levelId }
        if (others.isEmpty()) return null
        return others.lastOrNull { compareEntries(it, current) < 0 } ?: others.last()
    }
}

/** Erstellt einen Filter aus persistierten Werten (für DataStore, WP34). */
fun murdokuFilterFromMap(map: Map<String, String?>): MurdokuLevelCatalog.Filter {
    return MurdokuLevelCatalog.Filter(
        difficulty = map["difficulty"],
        size = map["size"]?.toIntOrNull(),
        status = map["status"]?.let { s ->
            try { MurdokuLevelCatalog.Status.valueOf(s) } catch (e: IllegalArgumentException) { MurdokuLevelCatalog.Status.ALL }
        } ?: MurdokuLevelCatalog.Status.ALL
    )
}

/** Konvertiert Filter zu Map für DataStore (WP34). */
fun MurdokuLevelCatalog.Filter.toMap(): Map<String, String?> {
    return mapOf(
        "difficulty" to this.difficulty,
        "size" to this.size?.toString(),
        "status" to this.status.name
    )
}
