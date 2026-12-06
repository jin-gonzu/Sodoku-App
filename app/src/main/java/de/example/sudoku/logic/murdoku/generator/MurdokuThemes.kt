package de.example.sudoku.logic.murdoku.generator

/**
 * Thematische Settings für den Generator (portiert aus dem Referenzprojekt murdoku).
 * Jedes Theme hat 15 Raumnamen (deutsche Anzeigenamen, passend zu R.array.murdoku_area_names
 * und darüber hinaus) und eine Liste der Outdoor-Räume (für Cars und Inside/Outside-Clues).
 *
 * Die Raumnamen sind Freitext-Keys, die der Furnisher per Keyword-Heuristik einem Archetyp
 * zuordnet (siehe MurdokuFurnishingRecipes).
 */
internal object MurdokuThemes {

    data class Theme(
        val id: String,
        val displayName: String,
        val rooms: List<String>,
        val outdoor: List<String>
    )

    val ALL: List<Theme> = listOf(
        Theme(
            id = "wohnung",
            displayName = "Wohnung",
            rooms = listOf("Badezimmer", "Küche", "Wohnzimmer", "Gästezimmer", "Flur", "Kinderzimmer 1", "Kinderzimmer 2", "Arbeitszimmer", "Garage", "Schlafzimmer", "Esszimmer", "Balkon", "Abstellraum", "Waschküche", "Speisekammer"),
            outdoor = listOf("Garage", "Balkon")
        ),
        Theme(
            id = "tatort",
            displayName = "Tatort",
            rooms = listOf("Flur", "Wohnzimmer", "Küche", "Bad", "Schlafzimmer", "Arbeitszimmer", "Keller", "Garage", "Esszimmer", "Dachboden", "Gästezimmer", "Hauswirtschaftsraum", "Waschküche", "Veranda", "Kinderzimmer"),
            outdoor = listOf("Garage", "Veranda")
        ),
        Theme(
            id = "autowerkstatt",
            displayName = "Autowerkstatt",
            rooms = listOf("Werkstatt", "Lager", "Büro", "Wartebereich", "Hof", "Waschhalle", "Teilelager", "Reifenlager", "Empfang", "Lackiererei", "Montage", "Prüfstand", "Pausenraum", "Kasse", "Tankstelle"),
            outdoor = listOf("Werkstatt", "Hof", "Waschhalle", "Montage", "Lackiererei", "Prüfstand", "Tankstelle")
        ),
        Theme(
            id = "spielabend",
            displayName = "Spielabend",
            rooms = listOf("Wohnzimmer", "Esszimmer", "Küche", "Flur", "Balkon", "Spielzimmer", "Bar", "Lounge", "Terrasse", "Bibliothek", "Wintergarten", "Eingang", "Speisekammer", "Gästebad", "Arbeitszimmer"),
            outdoor = listOf("Balkon", "Terrasse")
        ),
        Theme(
            id = "büro",
            displayName = "Büro",
            rooms = listOf("Großraumbüro", "Chefbüro", "Besprechungsraum", "Empfang", "Flur", "Druckraum", " Kopierraum", "Sekretariat", "Archiv", "Serverraum", "Pausenraum", "Garderobe", "Terrasse", "Konferenzraum", "Bibliothek"),
            outdoor = listOf("Terrasse")
        ),
        Theme(
            id = "villa",
            displayName = "Villa",
            rooms = listOf("Eingangshalle", "Wohnzimmer", "Esszimmer", "Bibliothek", "Schlafzimmer", "Gästezimmer", "Badezimmer", "Ankleidezimmer", "Weinkeller", "Hauswirtschaftsraum", "Küche", "Speisekammer", "Garage", "Pool", "Terrasse"),
            outdoor = listOf("Garage", "Pool", "Terrasse")
        ),
        Theme(
            id = "hotel",
            displayName = "Hotel",
            rooms = listOf("Eingangshalle", "Empfang", "Bar", "Lounge", "Restaurant", "Küche", "Weinkeller", "Fitnessraum", "Wellness", "Pool", "Garage", "Gästezimmer", "Schlafzimmer", "Bad", "Flur"),
            outdoor = listOf("Pool", "Garage")
        ),
        Theme(
            id = "schule",
            displayName = "Schule",
            rooms = listOf("Klassenzimmer", "Lehrerzimmer", "Bibliothek", "Chemielabor", "Physikraum", "Aula", "Turnhalle", "Pausenhof", "Sekretariat", "Direktor", "Cafeteria", "Musikzimmer", "Kunstraum", "Serverraum", "Abstellraum"),
            outdoor = listOf("Pausenhof", "Turnhalle")
        ),
        Theme(
            id = "krankenhaus",
            displayName = "Krankenhaus",
            rooms = listOf("Empfang", "Wartezimmer", "Untersuchungszimmer", "OP", "Röntgen", "Intensivstation", "Patientenzimmer", "Schlafsaal", "Apotheke", "Labor", "Speisesaal", "Kapelle", "Bibliothek", "Verwaltung", "Parkplatz"),
            outdoor = listOf("Parkplatz")
        ),
        Theme(
            id = "museum",
            displayName = "Museum",
            rooms = listOf("Eingangshalle", "Hauptausstellung", "Sonderausstellung", "Tresor", "Café", "Sicherheit", "Werkstatt", "Archiv", "Garderobe", "Vortragssaal", "Foyer", "Bibliothek", "Lager", "Aula", "WC"),
            outdoor = listOf()
        ),
        Theme(
            id = "restaurant",
            displayName = "Restaurant",
            rooms = listOf("Speisesaal", "Küche", "Bar", "Weinkeller", "Terrasse", "Lager", "Büro", "Empfang", "Spülküche", "Vorbereitungsraum", "Kühlraum", "Personalraum", "Lounge", "WC", "Garderobe"),
            outdoor = listOf("Terrasse")
        ),
        Theme(
            id = "bauernhof",
            displayName = "Bauernhof",
            rooms = listOf("Weide", "Hof", "Garten", "Schuppen", "Bauernhaus", "Kuhstall", "Schweinestall", "Scheune", "Hühnerstall", "Pferdestall", "Gewächshaus", "Speisekammer", "Molkerei", "Feld", "Teich"),
            outdoor = listOf("Weide", "Hof", "Garten", "Feld", "Teich")
        ),
        Theme(
            id = "supermarkt",
            displayName = "Supermarkt",
            rooms = listOf("Kasse", "Snacks", "Getränke", "Metzgerei", "Obst", "Kühlregal", "Spielzeug", "Lager", "Bäckerei", "Gemüse", "Käse", "Tiefkühl", "Drogerie", "Personalraum", "Parkplatz"),
            outdoor = listOf("Parkplatz")
        ),
        Theme(
            id = "polizei",
            displayName = "Polizeirevier",
            rooms = listOf("Asservatenkammer", "Großraumbüro", "Empfang", "Chefbüro", "Verhörraum", "Zelle 1", "Zelle 2", "Waffenkammer", "Kriminaltechnik", "Einsatzzentrale", "Garderobe", "Pausenraum", "Archiv", "Besprechung", "Garage"),
            outdoor = listOf("Garage")
        ),
        Theme(
            id = "camping",
            displayName = "Campingplatz",
            rooms = listOf("Wald", "Lichtung", "See", "Zeltplatz 1", "Zeltplatz 2", "Lagerfeuer", "Picknickplatz", "Steg", "Spielplatz", "Parkplatz", "WC", "Dusche", "Kiosk", "Empfang", "Hütte"),
            outdoor = listOf("Wald", "Lichtung", "See", "Zeltplatz 1", "Zeltplatz 2", "Lagerfeuer", "Picknickplatz", "Steg", "Spielplatz", "Parkplatz")
        ),
        Theme(
            id = "burg",
            displayName = "Burg",
            rooms = listOf("Thronsaal", "Rittersaal", "Waffenkammer", "Kapelle", "Verlies", "Turmzimmer", "Zinnen", "Innenhof", "Pferdestall", "Weinkeller", "Burgküche", "Bibliothek", "Kammer", "Torhaus", "Burggraben"),
            outdoor = listOf("Zinnen", "Innenhof", "Burggraben")
        ),
        Theme(
            id = "schwimmbad",
            displayName = "Schwimmbad",
            rooms = listOf("Hauptbecken", "Kinderbecken", "Liegewiese", "Sauna", "Dampfbad", "Rutschturm", "Massageraum", "Ruheraum", "Garderobe", "Duschen", "WC", "Kiosk", "Bar", "Empfang", "Terrasse"),
            outdoor = listOf("Hauptbecken", "Kinderbecken", "Liegewiese", "Rutschturm", "Terrasse")
        )
    )

    val DEFAULT: Theme get() = ALL.first()

    fun byId(id: String?): Theme = ALL.find { it.id == id } ?: DEFAULT
}
