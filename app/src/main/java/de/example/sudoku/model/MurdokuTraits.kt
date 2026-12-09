package de.example.sudoku.model

import de.example.sudoku.R

/**
 * Merkmals-System (Referenz: attributes – gender, beard, glasses, bald, hair).
 * Jede Person trägt ein gepacktes Merkmals-Int: Bit 0 = männlich, Bit 1 = Bart,
 * Bit 2 = Brille, Bit 3 = Glatze, Bits 4-7 = Haarfarbe (1..4, 0 = keine – bei
 * Glatze). Das Opfer hat ebenfalls Merkmale (für die Auswertung), sie werden
 * in der UI aber NICHT angezeigt (Referenz: „victim's looks are hidden“);
 * deshalb dürfen nur Merkmale in Clues auftauchen, die ein VERDÄCHTIGER trägt
 * (außer Geschlecht – siehe Referenz usableTrait).
 */
object MurdokuTraits {

    /** Merkmal-IDs (Referenz: attribute). */
    const val ATTR_GENDER = 0
    const val ATTR_BEARD = 1
    const val ATTR_GLASSES = 2
    const val ATTR_BALD = 3
    const val ATTR_HAIR = 4

    /** Werte für ATTR_GENDER. */
    const val GENDER_M = 1
    const val GENDER_F = 2

    /** Werte für ATTR_HAIR (0 = keine). Referenz HAIR_COLORS: blond, brown, black, red, grey, white. */
    const val HAIR_BLOND = 1
    const val HAIR_BROWN = 2
    const val HAIR_BLACK = 3
    const val HAIR_RED = 4
    const val HAIR_GREY = 5
    const val HAIR_WHITE = 6

    const val HAIR_COUNT = 6

    /** Verdächtige Palette für die Generierung (Referenz attrDirPairs/attrPairs). */
    val ATTR_ALL = listOf(ATTR_GENDER, ATTR_BEARD, ATTR_GLASSES, ATTR_BALD, ATTR_HAIR)

    fun pack(male: Boolean, beard: Boolean, glasses: Boolean, bald: Boolean, hair: Int): Int =
        (if (male) 1 else 0) or (if (beard) 2 else 0) or (if (glasses) 4 else 0) or
            (if (bald) 8 else 0) or ((if (bald) 0 else hair) shl 4)

    fun isMale(packed: Int): Boolean = packed and 1 != 0
    fun hasBeard(packed: Int): Boolean = packed and 2 != 0
    fun hasGlasses(packed: Int): Boolean = packed and 4 != 0
    fun isBald(packed: Int): Boolean = packed and 8 != 0
    fun hairOf(packed: Int): Int = (packed shr 4) and 0xF

    /** Merkmal-Wert der Person (Gender: GENDER_M/GENDER_F, Boolesche: 1/0, Haar: Farbe). */
    fun valueOf(packed: Int, attr: Int): Int = when (attr) {
        ATTR_GENDER -> if (isMale(packed)) GENDER_M else GENDER_F
        ATTR_BEARD -> if (hasBeard(packed)) 1 else 0
        ATTR_GLASSES -> if (hasGlasses(packed)) 1 else 0
        ATTR_BALD -> if (isBald(packed)) 1 else 0
        else -> hairOf(packed)
    }

    /** Trägt die Person das Merkmal mit dem Wert? (Boolesche: value = 1.) */
    fun matches(packed: Int, attr: Int, value: Int): Boolean = valueOf(packed, attr) == value

    /** Merkmals-Texte für die Personen-Ansicht (UI). */
    fun describeRes(packed: Int): List<Int> = buildList {
        add(if (isMale(packed)) R.string.murdoku_trait_male else R.string.murdoku_trait_female)
        if (hasBeard(packed)) add(R.string.murdoku_trait_beard)
        if (hasGlasses(packed)) add(R.string.murdoku_trait_glasses)
        if (isBald(packed)) add(R.string.murdoku_trait_bald)
        when (hairOf(packed)) {
            HAIR_BLOND -> add(R.string.murdoku_trait_hair_1)
            HAIR_BROWN -> add(R.string.murdoku_trait_hair_2)
            HAIR_BLACK -> add(R.string.murdoku_trait_hair_3)
            HAIR_RED -> add(R.string.murdoku_trait_hair_4)
            HAIR_GREY -> add(R.string.murdoku_trait_hair_5)
            HAIR_WHITE -> add(R.string.murdoku_trait_hair_6)
        }
    }

    /** Dativ-Phrase nach „mit“ (für Personen-mit-Merkmal-Clues). */
    fun dativPhraseRes(attr: Int, value: Int): Int = when (attr) {
        ATTR_GENDER -> if (value == GENDER_M) R.string.murdoku_gender_dat_sg_m else R.string.murdoku_gender_dat_sg_f
        ATTR_BEARD -> R.string.murdoku_trait_beard
        ATTR_GLASSES -> R.string.murdoku_trait_glasses
        ATTR_BALD -> R.string.murdoku_trait_bald
        else -> when (value) {
            HAIR_BLOND -> R.string.murdoku_trait_hair_dat_1
            HAIR_BROWN -> R.string.murdoku_trait_hair_dat_2
            HAIR_BLACK -> R.string.murdoku_trait_hair_dat_3
            HAIR_RED -> R.string.murdoku_trait_hair_dat_4
            HAIR_GREY -> R.string.murdoku_trait_hair_dat_5
            else -> R.string.murdoku_trait_hair_dat_6
        }
    }

    /** Akkusativ-Phrase nach „haben“ (für Raum-Attribut-Clues). */
    fun accusativePhraseRes(attr: Int, value: Int): Int = when (attr) {
        ATTR_GENDER -> if (value == GENDER_M) R.string.murdoku_gender_acc_m else R.string.murdoku_gender_acc_f
        ATTR_BEARD -> R.string.murdoku_trait_beard
        ATTR_GLASSES -> R.string.murdoku_trait_glasses_acc
        ATTR_BALD -> R.string.murdoku_trait_bald_acc
        else -> when (value) {
            HAIR_BLOND -> R.string.murdoku_trait_hair_acc_1
            HAIR_BROWN -> R.string.murdoku_trait_hair_acc_2
            HAIR_BLACK -> R.string.murdoku_trait_hair_acc_3
            HAIR_RED -> R.string.murdoku_trait_hair_acc_4
            HAIR_GREY -> R.string.murdoku_trait_hair_acc_5
            else -> R.string.murdoku_trait_hair_acc_6
        }
    }

    /** Ist das Merkmal in der Merkmals-Palette sichtbar (Gender getrennt behandelt)? */
    fun isGender(attr: Int): Boolean = attr == ATTR_GENDER
}
