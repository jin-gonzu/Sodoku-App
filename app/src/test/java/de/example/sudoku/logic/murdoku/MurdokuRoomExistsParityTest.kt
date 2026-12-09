package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuBoardFeatures
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Referenz-Paritaet der ROOM_EXISTS-Erweiterung (socialClues.ts
 * RoomExistsClue):
 *  - Relationen corner/wall/window/door (Referenz: RoomExistsRelation);
 *    Fenster/Tuer kommen aus den Board-Features (Referenz:
 *    cellsNearWindow/cellsNearDoor).
 *  - candidateCells beschraenkt den Verdaechigen strukturell auf Gebiete,
 *    die mindestens einen qualifizierenden Platz bieten (Referenz-
 *    Ueberschreibung von Clue.candidateCells) – unabhaengig von der
 *    aktuellen Belegung.
 *  - Ohne Fenster-/Tuer-Features ist der zugehoerige Clue ueberall
 *    ausgeschlossen (Referenz: leere Spot-Menge -> leere Kandidaten).
 */
class MurdokuRoomExistsParityTest {

    private val size = 4
    private val cells = size * size
    private val regions = IntArray(cells) { if (it < 8) 0 else 1 }

    // Fenster auf Zelle 1 (Region 0), Tuer auf Zelle 10 (Region 1);
    // ein blockierender Baum auf Zelle 3 (Region 0).
    private val features = MurdokuBoardFeatures(
        windows = BooleanArray(cells) { it == 1 },
        doors = BooleanArray(cells) { it == 10 }
    )
    private val tree = MurdokuObject.TREE.ordinal + 1
    private val objects = IntArray(cells).also { it[3] = tree }

    // p1@6, p3@1 (Fensterzelle) in Region 0; p2@9, Opfer p4@12 in Region 1.
    private val values = IntArray(cells) { 0 }.also { it[6] = 1; it[1] = 3; it[9] = 2; it[12] = 4 }
    private val victimPerson = 4
    private val attrs = IntArray(size + 1)

    private fun holds(clue: MurdokuClue, feats: MurdokuBoardFeatures = features) =
        MurdokuClueEval.holds(
            clue, values, size, regions, -1, objects,
            victimPerson = victimPerson, attributes = attrs, features = feats
        )

    private fun violated(clue: MurdokuClue, feats: MurdokuBoardFeatures = features) =
        MurdokuClueEval.violated(
            clue, values, size, regions, -1, objects,
            victimPerson = victimPerson, attributes = attrs, features = feats
        )

    private fun candidateCells(clue: MurdokuClue, feats: MurdokuBoardFeatures = features): Set<Int> =
        MurdokuClueEval.candidateCells(
            clue, values, size, regions, -1, objects,
            victimPerson = victimPerson, attributes = attrs, features = feats
        )

    @Test
    fun `Fenster-Relation haelt bei Begleiter am Fenster im selben Gebiet`() {
        // p1 (Region 0): p3 steht auf der Fensterzelle 1 -> erfuellt.
        val clue = MurdokuClue(1, MurdokuClueType.ROOM_EXISTS, value2 = 4)
        assertTrue(holds(clue))
        assertFalse(violated(clue))

        // p2 (Region 1): niemand in Region 1 am Fenster -> nicht erfuellt
        // und (voll platziert) definitiv verletzt.
        val clue2 = MurdokuClue(2, MurdokuClueType.ROOM_EXISTS, value2 = 4)
        assertFalse(holds(clue2))
        assertTrue(violated(clue2))
    }

    @Test
    fun `Tuer-Relation haelt bei Begleiter an der Tuer im selben Gebiet`() {
        // p2 (Region 1): Opfer auf 12 ist keine Tuer; Begleiter fehlt -> verletzt.
        val noMate = MurdokuClue(2, MurdokuClueType.ROOM_EXISTS, value2 = 5)
        assertFalse(holds(noMate))
        assertTrue(violated(noMate))

        // Opfer zaehlt nie als Begleiter (Referenz: VICTIM_ID wird uebersprungen):
        // Opfer direkt auf die Tuerzelle bringen aendert das nicht.
        val victimAtDoor = values.copyOf().also { it[12] = 0; it[10] = 4 }
        val clue = MurdokuClue(2, MurdokuClueType.ROOM_EXISTS, value2 = 5)
        assertFalse(
            MurdokuClueEval.holds(
                clue, victimAtDoor, size, regions, -1, objects,
                victimPerson = victimPerson, attributes = attrs, features = features
            )
        )

        // p3 auf die Tuerzelle legen: p2s Raum hat jemanden an der Tuer.
        val mateAtDoor = values.copyOf().also { it[1] = 0; it[10] = 3 }
        assertTrue(
            MurdokuClueEval.holds(
                clue, mateAtDoor, size, regions, -1, objects,
                victimPerson = victimPerson, attributes = attrs, features = features
            )
        )
    }

    @Test
    fun `Fenster-Clue ohne Fenster-Features ist ueberall ausgeschlossen`() {
        // Referenz: cellsNearWindow() leer -> candidateCells leer.
        val clue = MurdokuClue(1, MurdokuClueType.ROOM_EXISTS, value2 = 4)
        assertTrue(candidateCells(clue, MurdokuBoardFeatures.NONE).isEmpty())
    }

    @Test
    fun `candidateCells beschraenkt auf Gebiete mit Fenster-Platz`() {
        // Fenster nur in Region 0 (Zelle 1) -> Kandidaten = begehbare Zellen
        // der Region 0; der blockierende Baum (Zelle 3) faellt heraus.
        val clue = MurdokuClue(1, MurdokuClueType.ROOM_EXISTS, value2 = 4)
        val cands = candidateCells(clue)
        assertTrue(cands.containsAll((0..7).toList() - 3))
        assertTrue(cands.none { it >= 8 })
        assertTrue("blockierte Zelle ist kein Kandidat", 3 !in cands)
    }

    @Test
    fun `candidateCells beschraenkt auf Gebiete mit Tuer-Platz`() {
        // Tuer nur in Region 1 (Zelle 10) -> nur Region-1-Zellen.
        val clue = MurdokuClue(1, MurdokuClueType.ROOM_EXISTS, value2 = 5)
        val cands = candidateCells(clue)
        assertTrue(cands.all { it in 8..15 })
        assertTrue(cands.contains(10))
    }

    @Test
    fun `candidateCells der Objekt-Relation folgt Referenz-Spot-Menge`() {
        // Stuhl nur in Region 1: 'on'-Kandidaten = begehbare Zellen in Region 1.
        val chair = MurdokuObject.CHAIR.ordinal + 1
        val obj = objects.copyOf().also { it[12] = 0; it[10] = chair }
        val clue = MurdokuClue(1, MurdokuClueType.ROOM_EXISTS, value2 = 0, value3 = chair)
        val cands = MurdokuClueEval.candidateCells(
            clue, values, size, regions, -1, obj,
            victimPerson = victimPerson, attributes = attrs, features = features
        )
        assertTrue(cands.all { it in 8..15 })
        assertTrue("Stuhl ist begehbar und bleibt Kandidat", 10 in cands)

        // 'near': neben dem Stuhl (Zelle 10) gibt es Zelle 14 in Region 1 –
        // Kandidaten bleiben auf Region 1 beschraenkt.
        val near = MurdokuClue(1, MurdokuClueType.ROOM_EXISTS, value2 = 1, value3 = chair)
        val nearCands = MurdokuClueEval.candidateCells(
            near, values, size, regions, -1, obj,
            victimPerson = victimPerson, attributes = attrs, features = features
        )
        assertTrue(nearCands.all { it in 8..15 })
    }

    @Test
    fun `candidateCells der Ecken- und Wand-Relation nutzt Raum-Geometrie`() {
        // Ecken (Referenz cornerCells, raumbasiert): Zelle 0 (Brett-Ecke,
        // Region 0) und Zelle 8/12/15 (Region 1) – beide Gebiete haben Ecken,
        // also bleiben alle begehbaren Zellen Kandidaten bis auf den Baum.
        val corner = MurdokuClue(1, MurdokuClueType.ROOM_EXISTS, value2 = 2)
        val cornerCands = candidateCells(corner)
        assertTrue(cornerCands.containsAll((0..15).toList() - 3))

        // Wand nur in Region 0 erzwingen: kuenstliches 2x4-Gebiet-Layout ist
        // hier nicht noetig – beide Regionen haben Waende, also unbeschraenkt.
        val wall = MurdokuClue(1, MurdokuClueType.ROOM_EXISTS, value2 = 3)
        val wallCands = candidateCells(wall)
        assertTrue(wallCands.containsAll((0..15).toList() - 3))
    }
}
