package de.example.sudoku.logic.murdoku

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Tests für den Deep-Link-Parser (Referenz App.tsx initialScreen): Android-URI
 * `murdoku://…` und die Web-Hash-Formate der Referenz (`#game=<id>` usw.).
 */
class MurdokuDeepLinkTest {

    @Test
    fun androidUriGameMitKodierterLevelId() {
        val route = MurdokuDeepLinks.parse("murdoku://game/bundled%3ADer%20erste%20Fall")
        assertEquals(MurdokuDeepLink.Game("bundled:Der erste Fall"), route)
    }

    @Test
    fun androidUriGameMitGenLevel() {
        val route = MurdokuDeepLinks.parse("murdoku://game/gen%3A42%3A7")
        assertEquals(MurdokuDeepLink.Game("gen:42:7"), route)
    }

    @Test
    fun androidUriGameOhneLevelIdIstNull() {
        assertNull(MurdokuDeepLinks.parse("murdoku://game"))
        assertNull(MurdokuDeepLinks.parse("murdoku://game/"))
    }

    @Test
    fun androidUriEinfacheZiele() {
        assertEquals(MurdokuDeepLink.Tutorial, MurdokuDeepLinks.parse("murdoku://tutorial"))
        assertEquals(MurdokuDeepLink.Generate, MurdokuDeepLinks.parse("murdoku://generate"))
        assertEquals(MurdokuDeepLink.Editor, MurdokuDeepLinks.parse("murdoku://editor"))
    }

    @Test
    fun webHashWieReferenz() {
        assertEquals(MurdokuDeepLink.Game("bundled:X"), MurdokuDeepLinks.parse("#game=bundled%3AX"))
        assertEquals(MurdokuDeepLink.Game("a&b"), MurdokuDeepLinks.parse("#other=1&game=a%26b"))
        assertEquals(MurdokuDeepLink.Tutorial, MurdokuDeepLinks.parse("#tutorial"))
        assertEquals(MurdokuDeepLink.Generate, MurdokuDeepLinks.parse("#generate"))
        assertEquals(MurdokuDeepLink.Editor, MurdokuDeepLinks.parse("#editor"))
    }

    @Test
    fun unbekannteUndLeereEingabenSindNull() {
        assertNull(MurdokuDeepLinks.parse(null))
        assertNull(MurdokuDeepLinks.parse(""))
        assertNull(MurdokuDeepLinks.parse("#unbekannt"))
        assertNull(MurdokuDeepLinks.parse("murdoku://unbekannt"))
        assertNull(MurdokuDeepLinks.parse("https://example.com"))
    }
}
