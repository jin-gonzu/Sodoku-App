package de.example.sudoku.logic.murdoku

import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuTraits
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Referenz-Paritaet fuer besideSameObject (NEXT_TO_SAME_OBJECT_AS) und
 * directionFromObject (DIRECTION_FROM_OBJECT):
 *  - Mate „irgendjemand“ (any), namentliche Person (person, ueberschreibt Merkmal)
 *    und Merkmal (attr) – Mate ist nie das Opfer (mates() filtert Verdächtige).
 *  - Optionale Richtung: der Mate steht in Richtung des Subjekts (8 Wege).
 *  - Zellanker (at) bei directionFromObject: Anker auf EINE konkrete Instanz.
 */
class MurdokuSameObjectMateTest {

    private val size = 4
    private val cells = size * size
    private val regions = IntArray(cells) // ein Gebiet
    private val chair = MurdokuObject.CHAIR.ordinal + 1
    private val plant = MurdokuObject.PLANT.ordinal + 1
    private val victimPerson = 4

    // Stuhl-Instanzen auf Zelle 1 und 2; Pflanzen auf 0 und 3.
    private val objects = IntArray(cells).also { it[1] = chair; it[2] = chair; it[0] = plant; it[3] = plant }

    // p1@5 (neben Stuhl Zelle 1), p2@6 (neben Stuhl Zelle 2), p3@0 (AUF Pflanze, neben Stuhl 1), Opfer p4@15.
    private val values = IntArray(cells) { 0 }.also { it[5] = 1; it[6] = 2; it[0] = 3; it[15] = 4 }

    // p3 hat Bart, p2 nicht; p1 nicht.
    private val attrs = IntArray(size + 1).also {
        it[1] = MurdokuTraits.pack(male = true, beard = false, glasses = false, bald = false, hair = 1)
        it[2] = MurdokuTraits.pack(male = true, beard = false, glasses = false, bald = false, hair = 2)
        it[3] = MurdokuTraits.pack(male = true, beard = true, glasses = false, bald = false, hair = 3)
        it[4] = MurdokuTraits.pack(male = false, beard = false, glasses = false, bald = false, hair = 0)
    }

    private fun holds(clue: MurdokuClue) =
        MurdokuClueEval.holds(clue, values, size, regions, -1, objects, victimPerson = victimPerson, attributes = attrs)

    private fun violated(clue: MurdokuClue) =
        MurdokuClueEval.violated(clue, values, size, regions, -1, objects, victimPerson = victimPerson, attributes = attrs)

    @Test
    fun `Mate irgendein anderer Verdaechtiger`() {
        // p1 und p3 stehen beide neben Stuhl-Instanz Zelle 1 -> „wie jemand“ haelt.
        val anyMate = MurdokuClue(1, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS, other = 0, other2 = 0, value = chair)
        assertTrue(holds(anyMate))
        assertFalse(violated(anyMate))
    }

    @Test
    fun `Mate namentlich - getrennte Instanzen halten nicht`() {
        // p2 steht neben einer ANDEREN Stuhl-Instanz (Zelle 2) -> haelt nicht.
        val named2 = MurdokuClue(1, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS, other = 2, value = chair)
        assertFalse(holds(named2))
        assertTrue("beide platziert ohne gemeinsame Instanz ist definitiv verletzt", violated(named2))

        // p3 steht neben derselben Instanz (Zelle 1) -> haelt.
        val named3 = MurdokuClue(1, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS, other = 3, value = chair)
        assertTrue(holds(named3))
    }

    @Test
    fun `Mate per Merkmal`() {
        // „wie jemand mit Bart“: p3 (Bart) teilt die Stuhl-Instanz -> haelt.
        val bearded = MurdokuClue(
            1, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS,
            other = 0, other2 = MurdokuTraits.ATTR_BEARD, value2 = 1, value = chair
        )
        assertTrue(holds(bearded))
        // „wie jemand mit Brille“: niemand hat Brille -> haelt nicht.
        val glasses = MurdokuClue(
            1, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS,
            other = 0, other2 = MurdokuTraits.ATTR_GLASSES, value2 = 1, value = chair
        )
        assertFalse(holds(glasses))
    }

    @Test
    fun `Richtungs-Variante - Mate in Himmelsrichtung vom Subjekt`() {
        // p3 (Zelle 0) steht NOERDLICH von p1 (Zelle 5): value3 = 0 (N) + 1.
        val north = MurdokuClue(1, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS, other = 3, value = chair, value3 = 1)
        assertTrue(holds(north))
        // suedlich (value3 = 3): p3 steht nicht suedlich -> haelt nicht.
        val south = MurdokuClue(1, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS, other = 3, value = chair, value3 = 3)
        assertFalse(holds(south))
        // Opfer als Mate bleibt ausgeschlossen, auch mit Richtung.
        val victimMate = MurdokuClue(1, MurdokuClueType.NEXT_TO_SAME_OBJECT_AS, other = 4, value = chair, value3 = 1)
        assertFalse(holds(victimMate))
    }

    @Test
    fun `DIRECTION_FROM_OBJECT mit Zellanker`() {
        // Pflanzen auf Zelle 0 und 3; p1 auf (1,1)=5: suedoestlich (dir 5) von Pflanze@0.
        val anchored = MurdokuClue(1, MurdokuClueType.DIRECTION_FROM_OBJECT, other = plant, value = 5, value3 = 1)
        assertTrue("Anker auf Zelle 0: SE haelt", holds(anchored))
        // Anker auf Zelle 3: (1,1) ist nicht suedoestlich von (0,3).
        val anchoredWrong = MurdokuClue(1, MurdokuClueType.DIRECTION_FROM_OBJECT, other = plant, value = 5, value3 = 4)
        assertFalse(holds(anchoredWrong))
        // Ohne Anker (Existenz-Form): SE von IRGENDEINER Pflanze -> Zelle 0 passt.
        val plain = MurdokuClue(1, MurdokuClueType.DIRECTION_FROM_OBJECT, other = plant, value = 5)
        assertTrue(holds(plain))
        // All-Form ohne Anker: SE von JEDER Pflanze -> Zelle 3 passt nicht.
        val all = MurdokuClue(1, MurdokuClueType.DIRECTION_FROM_OBJECT, other = plant, value = 5, value2 = 1)
        assertFalse(holds(all))
    }
}
