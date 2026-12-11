package de.example.sudoku.logic.murdoku.solver.rules

import de.example.sudoku.logic.murdoku.solver.DeductionKind
import de.example.sudoku.logic.murdoku.solver.DeductionRule
import de.example.sudoku.logic.murdoku.solver.DeductionState
import de.example.sudoku.logic.murdoku.solver.DeductionStep
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType

/**
 * Brett-Clue-Deduktion (Gewichtung 4) – Port von BoardCountTechnique und
 * EmptyRoomsTechnique aus dem Referenzprojekt. Beide sind reine Vorwärts-
 * Schlüsse ohne Fallunterscheidung:
 *
 *  PERSONS_ON_OBJECT („genau N Personen stehen auf Objekt T“):
 *   1. Ist die Zahl bereits erreicht (platziert + garantierte Personen auf T),
 *      darf niemand sonst auf T stehen.
 *   2. Können noch genau so viele Personen auf T, wie fehlen, ist jede von
 *      ihnen auf T confined (Zellen außerhalb scheiden aus).
 *
 *  EMPTY_AREAS („genau N Gebiete sind leer“):
 *   A. Sind schon R−N Gebiete sicher von VERDÄCHTIGEN belegt (das Opfer teilt
 *      nie allein ein Gebiet – Mord-Regel), muss jedes übrige Gebiet leer
 *      bleiben: niemand wird mehr dorthin platziert.
 *   B. Können genau N Gebiete keinen Verdächtigen mehr aufnehmen, muss jedes
 *      andere Gebiet belegt sein: ein Gebiet, das nur noch EIN Verdächtiger
 *      erreichen kann, confined ihn darauf.
 */
internal object BoardClueRule : DeductionRule {
    override val id = "board_clue"
    override val description = "Brett-weite Personen-Zahlen (auf Objekten / leere Gebiete) erzwingen Ausschlüsse."
    override val difficultyWeight = 4

    override fun findStep(state: DeductionState, stepIndex: Int): DeductionStep? {
        val boardClues = state.clues.filter { it.isBoardClue }
        for (clue in boardClues) {
            val step = when (clue.type) {
                MurdokuClueType.PERSONS_ON_OBJECT -> personsOnObject(state, clue, stepIndex)
                MurdokuClueType.EMPTY_AREAS -> emptyAreas(state, clue, stepIndex)
                else -> null
            }
            if (step != null) return step
        }
        return null
    }

    /** Referenz: BoardCountTechnique.applyCount. */
    private fun personsOnObject(state: DeductionState, clue: MurdokuClue, stepIndex: Int): DeductionStep? {
        val type = clue.other
        val n = clue.value
        val cells = (0 until state.cellCount).filter {
            state.objects.getOrElse(it) { 0 } == type || state.ground.getOrElse(it) { 0 } == type
        }.toSet()
        if (cells.isEmpty()) return null
        val unplaced = (1..state.size).filter { !state.isPlaced(it) }
        var placedOn = 0
        for (p in 1..state.size) {
            val cell = state.values.indexOf(p)
            if (cell >= 0 && cell in cells) placedOn++
        }
        val guaranteed = unplaced.filter { p -> state.candidates[p].isNotEmpty() && state.candidates[p].all { it in cells } }

        // 1. Zahl erreicht -> niemand sonst auf dem Objekt.
        if (placedOn + guaranteed.size == n) {
            for (q in unplaced) {
                if (q in guaranteed) continue
                val hit = (state.candidates[q] intersect cells).toSortedSet()
                if (hit.isNotEmpty()) {
                    return step(
                        state, stepIndex, q, hit,
                        clueIndex(state, clue),
                        "Auf ${objectLabel(clue)} stehen bereits genug Personen – Person $q scheidet dort aus."
                    )
                }
            }
            return null
        }

        // 2. Genau so viele Kandidaten wie fehlen -> jede auf das Objekt confined.
        val need = n - placedOn
        if (need > 0) {
            val possible = unplaced.filter { p -> state.candidates[p].any { it in cells } }
            if (possible.size == need) {
                for (p in possible) {
                    val outside = state.candidates[p].filter { it !in cells }.toSortedSet()
                    if (outside.isNotEmpty()) {
                        return step(
                            state, stepIndex, p, outside,
                            clueIndex(state, clue),
                            "Nur noch ${possible.size} Personen können auf ${objectLabel(clue)} – Person $p steht sicher darauf."
                        )
                    }
                }
            }

            // 3. LINE COVER (Referenz): Die erreichbaren Objektzellen verteilen sich
            //    auf genau `need` Zeilen (bzw. Spalten) – die fehlenden Objekt-Personen
            //    füllen genau diese Linien, jede auf einer Objektzelle: jede
            //    NICHT-Objekt-Zelle dieser Linien ist leer.
            val reachable = sortedSetOf<Int>()
            for (p in unplaced) {
                for (c in state.candidates[p]) if (c in cells) reachable.add(c)
            }
            for (isRow in listOf(true, false)) {
                val lines = reachable.mapTo(HashSet()) { c ->
                    if (isRow) c / state.width else c % state.width
                }
                if (lines.size != need) continue
                for (q in unplaced) {
                    val hit = state.candidates[q].filter { c ->
                        val line = if (isRow) c / state.width else c % state.width
                        line in lines && c !in cells
                    }.toSortedSet()
                    if (hit.isNotEmpty()) {
                        return step(
                            state, stepIndex, q, hit,
                            clueIndex(state, clue),
                            "Die Objekt-Zellen liegen in genau ${lines.size} ${if (isRow) "Zeilen" else "Spalten"} – " +
                                "dort stehen die fehlenden Objekt-Personen, Person $q scheidet auf den übrigen Zellen aus."
                        )
                    }
                }
            }
        }
        return null
    }

    /** Referenz: EmptyRoomsTechnique (A: Quote erreicht, B: confine). */
    private fun emptyAreas(state: DeductionState, clue: MurdokuClue, stepIndex: Int): DeductionStep? {
        val n = clue.value
        val areas = state.regions.distinct().toSet()
        val occupiedTarget = areas.size - n
        if (occupiedTarget < 0) return null
        val victimPerson = state.victimPerson

        // Sicher belegte Gebiete: platzierte oder confined VERDÄCHTIGE (das Opfer
        // belegt nie allein ein Gebiet – Mord-Regel).
        val certain = mutableSetOf<Int>()
        for (p in 1..state.size) {
            if (p == victimPerson) continue
            val cell = state.values.indexOf(p)
            if (cell >= 0) {
                certain.add(state.regions[cell])
            } else if (state.candidates[p].isNotEmpty() &&
                state.candidates[p].map { state.regions[it] }.distinct().size == 1
            ) {
                certain.add(state.regions[state.candidates[p].first()])
            }
        }

        // A. Besetzt-Quote erreicht -> jedes andere Gebiet bleibt leer.
        if (certain.size == occupiedTarget) {
            val unplaced = (1..state.size).filter { !state.isPlaced(it) }
            for (q in unplaced) {
                val hit = state.candidates[q].filter { state.regions[it] !in certain }.toSortedSet()
                if (hit.isNotEmpty()) {
                    return step(
                        state, stepIndex, q, hit,
                        clueIndex(state, clue),
                        "Genug Gebiete sind sicher belegt – Gebiet-Leer-Zahl stimmt nur, wenn Person $q dort nicht steht."
                    )
                }
            }
            return null
        }

        // B. Genau n Gebiete für Verdächtige unerreichbar -> jedes andere muss belegt
        //    sein; ein Gebiet mit nur einem möglichen Verdächtigen confined ihn.
        val live = mutableSetOf<Int>()
        live.addAll(certain)
        val reachable = mutableMapOf<Int, MutableSet<Int>>()
        for (p in 1..state.size) {
            if (p == victimPerson || state.isPlaced(p)) continue
            for (c in state.candidates[p]) {
                val r = state.regions[c]
                live.add(r)
                reachable.getOrPut(r) { mutableSetOf() }.add(p)
            }
        }
        val deadEmpty = areas.count { it !in live }
        if (deadEmpty == n) {
            for (area in areas) {
                if (area in certain || area !in live) continue
                val possible = reachable[area].orEmpty().filter { !state.isPlaced(it) }
                if (possible.size == 1) {
                    val p = possible.first()
                    val outside = state.candidates[p].filter { state.regions[it] != area }.toSortedSet()
                    if (outside.isNotEmpty()) {
                        return step(
                            state, stepIndex, p, outside,
                            clueIndex(state, clue),
                            "Nur Person $p kann Gebiet $area noch belegen – es darf nicht leer bleiben, also steht sie sicher dort."
                        )
                    }
                }
            }

            // C. LINE PROJECTION (Referenz): Jedes lebende Gebiet braucht einen
            //    Verdächtigen. Liegen seine erreichbaren Zellen alle in EINER
            //    Zeile/Spalte, ist der Gebiets-Beleger der Linien-Beleger – jede
            //    Zelle der Linie außerhalb des Gebiets ist leer (Opfer inklusive).
            for (area in areas) {
                if (area !in live) continue
                val placedHere = (1..state.size).any { p ->
                    p != victimPerson && state.values.indexOf(p).let { it >= 0 && state.regions[it] == area }
                }
                if (placedHere) continue
                val inRoom = sortedSetOf<Int>()
                for (p in 1..state.size) {
                    if (p == victimPerson || state.isPlaced(p)) continue
                    for (c in state.candidates[p]) if (state.regions[c] == area) inRoom.add(c)
                }
                if (inRoom.isEmpty()) continue
                for (isRow in listOf(true, false)) {
                    val lineSet = inRoom.mapTo(HashSet()) { c -> if (isRow) c / state.width else c % state.width }
                    if (lineSet.size != 1) continue
                    val line = lineSet.first()
                    val unplacedAll = (1..state.size).filter { !state.isPlaced(it) }
                    for (q in unplacedAll) {
                        val hit = state.candidates[q].filter { c ->
                            val l = if (isRow) c / state.width else c % state.width
                            l == line && state.regions[c] != area
                        }.toSortedSet()
                        if (hit.isNotEmpty()) {
                            return step(
                                state, stepIndex, q, hit,
                                clueIndex(state, clue),
                                "Gebiet $area wird sicher in ${if (isRow) "Zeile" else "Spalte"} ${line + 1} belegt – " +
                                    "deren Beleger steht im Gebiet, Person $q scheidet außerhalb aus."
                            )
                        }
                    }
                }
            }
        }
        return null
    }

    private fun objectLabel(clue: MurdokuClue): String = "Objekt ${clue.other}"

    private fun clueIndex(state: DeductionState, clue: MurdokuClue): List<Int> =
        listOf(state.clues.indexOf(clue)).filter { it >= 0 }

    private fun step(
        state: DeductionState,
        stepIndex: Int,
        person: Int,
        cells: Set<Int>,
        refClues: List<Int>,
        explanation: String
    ) = DeductionStep(
        ruleId = id, kind = DeductionKind.ELIMINATE, affectedPerson = person,
        eliminatedCells = cells,
        remainingCells = (state.effectiveCandidatesOf(person) - cells).toSet(),
        referencedClues = refClues,
        explanation = explanation,
        difficultyWeight = difficultyWeight, stepIndex = stepIndex
    )
}
