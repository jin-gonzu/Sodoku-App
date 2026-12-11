package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject

/**
 * Die zwei Tutorial-Level (Referenz: levels/demo-4x4.json + levels/Tutorial_Wohnung.json,
 * ids „demo-4x4“ und „editor-tutorial-wohnung“). Lokal programmatisch gebaut mit
 * strukturierten Clues – das murdoku.com-Asset-Format kann die Clues nur als Freitext.
 *
 * Phase 1 – Demo 4×4: Auswählen, Notizen, Setzen, Urteil.
 *   Lösung (Referenz-Solver): A=Z2/S3, B=Z4/S2, C=Z3/S4, V=Z1/S1 (1-basiert).
 * Phase 2 – „Tutorial Wohnung“ 6×6: Ausxen (X-Werkzeug), Zeilen-/Spalten-Logik, Tipp,
 *   Einstellungen, dann geführter Rest.
 *   Lösung (Referenz im Kommentar von useTutorialFlow.ts):
 *   A=Z1/S5, B=Z2/S6, V=Z3/S2, C=Z4/S3, D=Z5/S1, E=Z6/S4 (1-basiert).
 *
 * Eigene Level-IDs („tutorial:…“) → eigener Save-Slot, normale Level-Slots bleiben unberührt.
 */
object TutorialLevels {

    const val PHASE_DEMO = 1
    const val PHASE_WOHNUNG = 2

    /** Demo-Level 4×4 (Phase 1). */
    fun demo(): BundledMurdokuLevel {
        val n = 4
        val cells = n * n
        // rooms: „L“ oben (Wohnzimmer), „B“ unten (Schlafzimmer) – Referenz roomMap.
        val regions = List(cells) { if (it / n < 2) 0 else 1 }
        // Referenz topMap: "..t." / "f..." / ".b.." / ".b.p" – das Bett ist lokal ein
        // 2-Zellen-Objekt, daher (2,1)+(3,1) = EIN vertikales Bett (gleiche Kandidaten).
        val objects = IntArray(cells)
        objects[0 * n + 2] = MurdokuObject.TABLE.ordinal + 1   // Z1/S3
        objects[1 * n + 0] = MurdokuObject.TV.ordinal + 1      // Z2/S1
        objects[2 * n + 1] = MurdokuObject.BED.ordinal + 1    // Z3/S2
        objects[3 * n + 1] = MurdokuObject.BED.ordinal + 1    // Z4/S2 (zweite Bett-Hälfte)
        objects[3 * n + 3] = MurdokuObject.PLANT.ordinal + 1  // Z4/S4
        // Referenz windows: [{r:2,c:3,side:E}] – Fenster an der Ostkante von Z3/S4;
        // lokal pro Zelle: „auf dieser Zelle steht man neben einem Fenster“.
        val windows = BooleanArray(cells).also { it[2 * n + 3] = true }
        return BundledMurdokuLevel(
            title = "Tutorial",
            size = n,
            regions = regions,
            regionNames = listOf(0, 0),
            objects = objects.toList(),
            names = emptyList(),
            personNames = listOf("Alex", "Bernd", "Carmen", "Olli"),
            roomNames = listOf("Wohnzimmer", "Schlafzimmer"),
            clueTexts = emptyList(),
            bundledVictimPerson = 4, // Olli
            structuredClues = listOf(
                MurdokuClue(suspect = 1, type = MurdokuClueType.NEXT_TO_OBJECT_TYPE, other = MurdokuObject.TABLE.ordinal + 1),
                MurdokuClue(suspect = 2, type = MurdokuClueType.ON_OBJECT, other = MurdokuObject.BED.ordinal + 1),
                MurdokuClue(suspect = 3, type = MurdokuClueType.NEAR_WINDOW)
            ),
            windows = windows.toList(),
            difficulty = "tutorial",
            customLevelId = "tutorial:demo-4x4"
        )
    }

    /** „Tutorial Wohnung“ 6×6 (Phase 2). */
    fun wohnung(): BundledMurdokuLevel {
        val n = 6
        val cells = n * n
        // Referenz roomMap: Wohnzimmer links oben, Küche rechts oben, Kinderzimmer 1
        // rechts Mitte, Bad links unten, Kinderzimmer 2 rechts unten.
        val roomMap = listOf("000111", "000111", "000222", "000222", "333444", "333444")
        val regions = roomMap.flatMap { row -> row.map { it.digitToInt() } }
        // Referenz topMap (Top-Objekt schlägt Boden/Teppich):
        //   "ps.s.." / "s.s.s." / "....bb" / "p.s..t" / "T..t.." / ".t.bb."
        val topMap = listOf("ps.s..", "s.s.s.", "....bb", "p.s..t", "T..t..", ".t.bb.")
        // Referenz groundMap (Teppich, begehbar; nur wo kein Top-Objekt liegt):
        //   "....rr" / ".r...." / ".r..r." / "....r." / ".rr.r." / "....r."
        val groundMap = listOf("....rr", ".r....", ".r..r.", "....r.", ".rr.r.", "....r.")
        fun objType(ch: Char): Int = when (ch) {
            'p' -> MurdokuObject.PLANT.ordinal + 1
            's' -> MurdokuObject.CHAIR.ordinal + 1
            'b' -> MurdokuObject.BED.ordinal + 1
            't' -> MurdokuObject.TABLE.ordinal + 1
            'T' -> MurdokuObject.TOILET.ordinal + 1
            'r' -> MurdokuObject.CARPET.ordinal + 1
            else -> 0
        }
        val objects = IntArray(cells)
        val ground = IntArray(cells)
        for (r in 0 until n) {
            for (c in 0 until n) {
                val idx = r * n + c
                objects[idx] = objType(topMap[r][c])
                ground[idx] = objType(groundMap[r][c])
            }
        }
        val kitchen = 1 // Region-ID der Küche (roomMap '1')
        return BundledMurdokuLevel(
            title = "Tutorial Wohnung",
            size = n,
            regions = regions,
            regionNames = List(5) { 0 },
            objects = objects.toList(),
            ground = ground.toList(),
            names = emptyList(),
            personNames = listOf("Armin", "Bella", "Caro", "Diana", "Emil", "Opfer"),
            roomNames = listOf("Wohnzimmer", "Küche", "Kinderzimmer 1", "Badezimmer", "Kinderzimmer 2"),
            clueTexts = emptyList(),
            bundledVictimPerson = 6, // Opfer
            structuredClues = listOf(
                // Armin: in der Küche UND nördlich von Bella (IN_AREA: Gebiet in „other“).
                MurdokuClue(
                    suspect = 1, type = MurdokuClueType.AND_OF,
                    alternatives = listOf(
                        MurdokuClue(suspect = 1, type = MurdokuClueType.IN_AREA, other = kitchen),
                        MurdokuClue(suspect = 1, type = MurdokuClueType.NORTH_OF, other = 2)
                    )
                ),
                // Bella: in der Küche UND in einer (Raum-)Ecke.
                MurdokuClue(
                    suspect = 2, type = MurdokuClueType.AND_OF,
                    alternatives = listOf(
                        MurdokuClue(suspect = 2, type = MurdokuClueType.IN_AREA, other = kitchen),
                        MurdokuClue(suspect = 2, type = MurdokuClueType.CORNER)
                    )
                ),
                // Caro: auf einem Stuhl.
                MurdokuClue(suspect = 3, type = MurdokuClueType.ON_OBJECT, other = MurdokuObject.CHAIR.ordinal + 1),
                // Diana: auf einer Toilette.
                MurdokuClue(suspect = 4, type = MurdokuClueType.ON_OBJECT, other = MurdokuObject.TOILET.ordinal + 1),
                // Emil: neben einem Tisch UND in Zeile 6 (0-basiert 5).
                MurdokuClue(
                    suspect = 5, type = MurdokuClueType.AND_OF,
                    alternatives = listOf(
                        MurdokuClue(suspect = 5, type = MurdokuClueType.NEXT_TO_OBJECT_TYPE, other = MurdokuObject.TABLE.ordinal + 1),
                        MurdokuClue(suspect = 5, type = MurdokuClueType.IN_ROW, value = 5)
                    )
                )
            ),
            difficulty = "tutorial",
            customLevelId = "tutorial:wohnung-6x6"
        )
    }

    /** Level zur Tutorial-Phase (1 = Demo, 2 = Wohnung). */
    fun level(phase: Int): BundledMurdokuLevel =
        if (phase == PHASE_WOHNUNG) wohnung() else demo()
}
