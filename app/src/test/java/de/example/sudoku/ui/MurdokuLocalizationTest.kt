package de.example.sudoku.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MurdokuLocalizationTest {

    @Test
    fun generatedTitleSeed_acceptsSeedBeyondIntRange() {
        assertEquals("174081812922", generatedTitleSeed("Generiert 174081812922"))
    }

    @Test
    fun generatedTitleSeed_acceptsNegativeSeed() {
        assertEquals("-42", generatedTitleSeed("Generiert -42"))
    }

    @Test
    fun generatedTitleSeed_keepsArbitrarilyLargeSeedAsText() {
        val seed = "999999999999999999999999999999"
        assertEquals(seed, generatedTitleSeed("Generiert $seed"))
    }

    @Test
    fun generatedTitleSeed_rejectsOtherTitles() {
        assertNull(generatedTitleSeed("Eigenes Level"))
        assertNull(generatedTitleSeed("Generiert 12x"))
        assertNull(generatedTitleSeed("Generated 12"))
    }
}
