package de.example.sudoku.logic.murdoku.generator

/**
 * Aus den mitgelieferten Asset-Levels extrahierte Farbkonzepte (~10 Stück).
 * Ein Konzept liefert Raum-Füll-/Kanten-/Texturfarben, Boden-Texturen und Objektfarben;
 * beim Generieren werden die Farben zyklisch auf die Gebiete abgebildet.
 */
internal object MurdokuColorSchemes {

    val ALL: List<MurdokuColorScheme> = listOf(
        MurdokuColorScheme(
            name = "The botanical garden",
            fillColors = listOf(0x9AE0ABL, 0xD8D3DAL, 0xB6D5CAL, 0x80E1B0L, 0x6AC5C6L, 0xA48EB2L, 0xDCD3E1L, 0xFDF7D1L, 0xFDF7E0L, 0xFFF8DFL),
            edgeColors = listOf(0x64BC6CL, 0xAC97BAL, 0x6C908AL, 0x70BBBCL, 0xACF4F0L, 0x6F6190L, 0xD2BAD5L, 0xCFC6A7L, 0xD8CEA9L, 0xC3BCA9L),
            textureColors = listOf(),
            floorTypes = listOf(10, 10, 0, 10, 12, 0, 4, 8, 8, 8),
            objectColors = mapOf(1 to (0xFEF0AEL to 0xB2AA66L), 2 to (0xE4F4F8L to 0x65CFB8L), 3 to (0xFFFFFFL to 0xE6F0F0L), 4 to (0x71FE75L to 0x79A26CL), 6 to (0x8F93A9L to 0xFFFFFFL), 83 to (0xFFFFFFL to 0xE6F0F0L))
        ),
        MurdokuColorScheme(
            name = "Blackout",
            fillColors = listOf(0x4D4557L, 0x646370L, 0x3C4758L, 0x322F41L, 0x4F4D69L, 0x575C7FL),
            edgeColors = listOf(0x4D4557L, 0x646370L, 0x3C4758L, 0x322F41L, 0x4F4D69L, 0x575C7FL),
            textureColors = listOf(0x31303EL, 0x3A3645L, 0x232534L, 0x0D111CL, 0x3F305AL, 0x3C3767L),
            floorTypes = listOf(0, 16, 0, 0, 16, 0),
            objectColors = mapOf(1 to (0x121216L to 0x090A0BL), 2 to (0x4B4F54L to 0x020100L), 3 to (0x747676L to 0x000A26L), 4 to (0x151716L to 0x242B24L), 6 to (0x040001L to 0x4F6468L))
        ),
        MurdokuColorScheme(
            name = "Lakeside cabin",
            fillColors = listOf(0xE9B807L, 0x4497CAL, 0xD2BD89L, 0xE1B609L, 0xB29E90L),
            edgeColors = listOf(0xE9B807L, 0x4497CAL, 0xD2BD89L, 0xE1B609L, 0xB29E90L),
            textureColors = listOf(0xC06816L, 0x2568C1L, 0x89784DL, 0xC87414L, 0x766356L),
            floorTypes = listOf(10, 11, 0, 10, 3),
            objectColors = mapOf(1 to (0xD1BC97L to 0x807878L), 2 to (0xC2AB89L to 0x7D715FL), 4 to (0xE5CECEL to 0x79A26CL), 6 to (0x8F93A9L to 0x8F93A9L))
        ),
        MurdokuColorScheme(
            name = "Lake fishing",
            fillColors = listOf(0x648D90L, 0x7E9095L, 0x70B1B2L, 0x70B1B2L, 0x928198L),
            edgeColors = listOf(0x648D90L, 0x7E9095L, 0x70B1B2L, 0x70B1B2L, 0x928198L),
            textureColors = listOf(0xB9CFD4L, 0x2C3031L, 0x426566L, 0x426566L, 0x56455FL),
            floorTypes = listOf(12, 2, 19, 19, 3),
            objectColors = mapOf()
        ),
        MurdokuColorScheme(
            name = "The pigsty",
            fillColors = listOf(0xEAC98FL, 0xF0D089L, 0xDEBAABL),
            edgeColors = listOf(0xEAC98FL, 0xF0D089L, 0xDEBAABL),
            textureColors = listOf(0xA88171L, 0x8F7A4DL, 0x6F5D4DL),
            floorTypes = listOf(12, 10, 0),
            objectColors = mapOf(1 to (0xC7B2A2L to 0x808080L))
        ),
        MurdokuColorScheme(
            name = "Lisboa quiosque",
            fillColors = listOf(0x85E7FFL, 0xAAB1BBL, 0xFBD074L),
            edgeColors = listOf(0x85E7FFL, 0xAAB1BBL, 0xFBD074L),
            textureColors = listOf(0x58ABADL, 0x797A81L, 0xA89171L),
            floorTypes = listOf(0, 22, 0),
            objectColors = mapOf(1 to (0x4A8AB5L to 0x808080L))
        ),
        MurdokuColorScheme(
            name = "The flower store",
            fillColors = listOf(0xFEE7D2L, 0xFFCCD2L, 0xFFF7F0L),
            edgeColors = listOf(0xFEE7D2L, 0xFFCCD2L, 0xFFF7F0L),
            textureColors = listOf(0xFFB8B8L, 0xA78688L, 0xD9A5A5L),
            floorTypes = listOf(16, 3, 8),
            objectColors = mapOf(1 to (0xFEC3EBL to 0xFFE0E0L), 2 to (0xFFFAFFL to 0xD2B5D4L))
        ),
        MurdokuColorScheme(
            name = "The golf",
            fillColors = listOf(0x40A463L, 0x74DE85L, 0x56C680L, 0x52BE7AL, 0xFEE2ADL, 0x87E09FL, 0xFDE6B4L, 0xF4E5AEL),
            edgeColors = listOf(0x40A463L, 0x74DE85L, 0x56C680L, 0x52BE7AL, 0xFEE2ADL, 0x87E09FL, 0xFDE6B4L, 0xF4E5AEL),
            textureColors = listOf(0x004844L, 0x008B7EL, 0x40773BL, 0x478E3AL, 0xECD29BL, 0x2FA58DL, 0xEAD595L, 0xEAD2A9L),
            floorTypes = listOf(10, 10, 10, 10, 11, 10, 11, 11),
            objectColors = mapOf(1 to (0xC7B2A2L to 0x808080L), 4 to (0xE5CECEL to 0x79A26CL), 6 to (0x8F93A9L to 0x8F93A9L))
        ),
        MurdokuColorScheme(
            name = "The panic room",
            fillColors = listOf(0x60616CL, 0x54696DL, 0xE8EBEDL, 0xCDCAE2L, 0xD6C7CCL, 0xD8D0D3L, 0xD1DAE6L, 0xF1F5F9L, 0xE3D3DDL),
            edgeColors = listOf(0x60616CL, 0x54696DL, 0xE8EBEDL, 0xCDCAE2L, 0xD6C7CCL, 0xD8D0D3L, 0xD1DAE6L, 0xF1F5F9L, 0xE3D3DDL),
            textureColors = listOf(0x9B9AACL, 0x414F40L, 0xA6B1B9L, 0x767396L, 0xF4EBEEL, 0xFAF9FAL, 0x8189A2L, 0xFFEBF1L, 0xA88A94L),
            floorTypes = listOf(28, 10, 0, 0, 1, 29, 0, 6, 0),
            objectColors = mapOf(1 to (0xFAFAFFL to 0xFFFFFFL), 2 to (0xFFFFFFL to 0x93B2BEL), 4 to (0x7774A4L to 0x9DD0DDL), 6 to (0x474D62L to 0xFAFEFFL), 83 to (0xFBF4F4L to 0xB7D5E1L))
        ),
        MurdokuColorScheme(
            name = "The terracotta courtyard",
            fillColors = listOf(0xF0ADADL, 0x628ED5L, 0xD48673L, 0xA38A80L, 0xE4A595L, 0xA7A59AL, 0xE9CC9BL),
            edgeColors = listOf(0xF0ADADL, 0x628ED5L, 0xD48673L, 0xA38A80L, 0xE4A595L, 0xA7A59AL, 0xE9CC9BL),
            textureColors = listOf(0xA36666L, 0xFFFFFFL, 0xDFCBC8L, 0x86645FL, 0x815846L, 0xF2F7A1L, 0x906E47L),
            floorTypes = listOf(16, 12, 2, 6, 0, 28, 0),
            objectColors = mapOf(1 to (0xD9935EL to 0xE4A877L), 2 to (0xFFF0F0L to 0xC28970L), 4 to (0xA06464L to 0x8AEAA2L), 6 to (0x959890L to 0xFFFFFFL), 83 to (0xFFFDE5L to 0xFFDD80L))
        ),
    )

    val DEFAULT: MurdokuColorScheme get() = ALL.first()
}
