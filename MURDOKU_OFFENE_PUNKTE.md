# Murdoku: Offene Punkte bis zur Referenz-Parität

Stand: Commit 9416cc8 (WP20). `testDebugUnitTest` und `assembleDebug` grün.
Referenz: `C:\Users\MaxDo\AppData\Local\Temp\murdoku-ref` (TS/React/Capacitor).
Regel für die weitere Arbeit: **Die Referenz gewinnt.** Tests werden angepasst, nicht die
Referenz-Semantik. Keine Änderungen an Sudoku/Killer-Sudoku.

## Bereits erreichte Parität (Kurzreferenz der Commits)

- Solver: 24/24 Referenz-Techniken (Forward A/B, Raum C1/C2, Hypothesen: EmptyRoomForcing,
  CaseSplit convergent/tight), `stripLineOf`-Semantik, Difficulty-Leiter exakt `difficultyOf`,
  Diagnose-API (`hasSolutionWith`, `allSolutions`, `unsatisfiedClues`, `startCoverage`).
- Clues: Fenster/Tür/innen-außen-Brettmodell (`NEAR_WINDOW/DOOR`, `INSIDE/OUTSIDE`,
  `INSIDE_XOR`, `NOT_ALONE`, `EVERY_AREA_COUNT`), 6 Haarfarben, Instanzen enden an
  Raumgrenzen, onObject in-Präpositionen, `countOnObject` zählt Opfer, Parser für Sozial-/
  Merkmals-Familien, generisches NOT/AND (NOT_OF/AND_OF).
- Generator: Tighten/Loosen, Technik-Ränge, feine Clue-Familien (`leafTypes`, `UNCAPPED_TYPES`,
  `cappedFamilyOf`, `familyCapOf` line/direction = 1), blattbasierte `isHardClue`.
- Spielmodell: zellbasierte X-Semantik (Auto-Kreuz Zeile/Spalte), Hint-Aktions-Modell
  `MurdokuHintActions` (CROSS/PLACE/UNPLACE/UNCROSS/UNMARK, ready-Filter, lastBy/seq) —
  **Logik fertig, aber noch nicht an die UI verdrahtet** (siehe A1).

## Offene Änderungen

### Gruppe A – Hint-/Assistenz-Wiring

- **A1 Hint-Board-Highlight + aktives Hint-Modell — ERLEDIGT 6f97217 (WP25)**
  `MurdokuHintActions` public mit `focusCells`/`isDone` (Referenz hintHL/hintDone),
  `activeHint: MurdokuHintAction?` bleibt bis erledigt/Platzierungs-Änderung stehen,
  schwarze Hint-Ebene im Board (HIGHLIGHT_DIM 0.7 auf ausgeschlossenen Zellen),
  Zählung pro Anfrage wie Referenz, NoHint-Meldung. Verbleibend in A1: Familien-Badges
  (fam.*) und Widerspruchskette (A3).
- **A2 Ermittlungshilfe beim Auswählen (WP26)**
  Referenz: `GameScreen.showHint` → Board-Highlight (Zielzellen schwarz über blauer
  Auswahl), Hint bleibt sichtbar, bis er „erledigt“ ist (Platzierung geändert, Zielzellen
  gekreuzt, Notizen entfernt); Hint-Typen place/exclude/unmark/uncross/unplace mit je
  eigenem Warum-Text; „Gerade kein Tipp verfügbar“-Meldung; Hinweis-Familien-Badges.
  Umsetzung: `MurdokuHintActions` (ae20867) in `MurdokuViewModel`/`MurdokuScreen`/
  `MurdokuBoard` verdrahten; Hint-Zähler wie Referenz (jede Anfrage mit Ergebnis zählt,
  Solo-Ehre bei 0). Dateien: `logic/murdoku/MurdokuHintActions.kt`, `MurdokuViewModel.kt`,
  `ui/MurdokuScreen.kt`, `ui/MurdokuBoard.kt`.
  Abnahme: ViewModel-Tests (Aktion erledigt → Hint verschwindet; ready-Filter; lastBy/seq),
  Hint-Zähler-Test (keine Doppelzählung desselben Schritts).
- **A2 Ermittlungshilfe beim Auswählen — ERLEDIGT (WP26)**
  `InvestigationHelp` (rein, getestet): FULL = Schnittmenge der strukturellen
  Kandidatenmengen (`fixedCandidateCells`, Referenz highlight), REDUCED = helpMarks
  (Areas/Ringe/Räume/Fenster-Türen gestrichelt, NOT_OF und NOT_* rot), relatedSuspects
  (clueRefs-Port: namentliche Personen + Merkmalsträger, Selbst/Opfer ausgenommen).
  Setting `helpMode` (Assistent/Kommissar/Meisterdetektiv) in Settings + DataStore;
  Board: blaue Kandidaten-Ebene (sekundär unter schwarzem Hint, HIGHLIGHT_DIM bei
  platzierter Person/ausgeschlossenen Zellen), gestrichelte helpMarks, Karten-Puls.
- **A3 Widerspruchskette im Hinweis (optional, WP27)**
  Referenz: lesbare „wenn X hier → … → unmöglich“-Kette als mehrzeilige Erklärung.
  Umsetzung: aus `CaseSplit`/Trial-Daten der Engine eine Kette rendern. Nur wenn A1 sitzt.

### Gruppe B – Spielablauf

- **B1 Eingabe-Gesten auf Referenz umstellen (WP28)**
  Referenz: Karte antippen = Auswahl; Zelle ~1 s **halten** zum Platzieren;
  **Drag über Kandidatenzellen malt Notizen**; Long-Press auf stehende Figur entfernt sie;
  Haptik-Tick beim Long-Press. Lokal aktuell: Tap = Notiz, LongPress = platzieren,
  Entfernen nur per Radierer, keine Haptik.
  Umsetzung: `MurdokuViewModel.onCellTap/onCellLongPress`, `ui/MurdokuBoard.kt`
  (Drag-Detektion), `ui/SudokuApp.kt` (VibrationPermission-frei, `HapticFeedback`).
  Abnahme: ViewModel-Tests (Tap wählt nur, Halten platziert, Drag toggelt Notizen mehrerer
  Zellen); bestehende Tests auf alte Tap-Semantik anpassen.
- **B2 Automatische Opfer-Platzierung (WP29)**
  Referenz `autoPlaceVictim`: Opfer wird automatisch gesetzt, sobald nur noch ein
  betretbares Feld frei ist; Opfer-Karte zeigt Aussage „war allein mit dem Mörder“.
  Lokal: Spieler platziert das Opfer bei Asset-Leveln selbst.
  Umsetzung: `MurdokuRules`/`MurdokuViewModel` nach jeder Platzierung prüfen; Opfer-Karten-Text.
  Abnahme: Regel-Test (letzte freie Zelle → Opfer automatisch platziert, Spiel beendet).
- **B3 Unbegrenztes + persistiertes Undo, Reset-Haltetaste (WP30)**
  Referenz: Undo unbegrenzt, komplette Undo-Historie wird pro Level persistiert;
  Reset als Halte-Button (700 ms Fortschrittsring), löscht auch Tippzähler.
  Lokal: max. 200 Schritte, nur im Speicher, kein Reset-Button in der Murdoku-Leiste.
  Abnahme: Undo-Historie-Roundtrip im Save-Format (SavedMurdokuGame), Entfernen von
  MAX_UNDO-Begrenzung.
- **B4 Urteils-Dialoge (WP31)**
  Referenz: „Lösen“ prüft das Placement direkt (nie gegen gespeicherte Lösung) und listet
  alle verletzten Hinweise als Sätze; Gewinn-Dialog mit Mörder (Name, Raum, Avatar),
  Tippzahl/Solo-Ehre, „Nächstes Level“; Niederlage „Das stimmt noch nicht“ + Retry;
  Urteil weglegen und per Brett-Tap zurückholen.
  Lokal: Sieg automatisch, nur „Täter ist überführt“, kein Mörder-Dialog (`murdoku_win_title`
  existiert ungenutzt).
  Abnahme: ViewModel-Tests (Gewinn-Dialog-Inhalt aus State, Mörder-Name/Raum), Niederlage-Pfad.
- **B5 Fehleranzeige bei Asset-Leveln fixen (WP32)**
  Beobachtung aus dem Vergleich: Bei Asset-Leveln ist `solution` leer (Nullen), mit
  aktivierter Fehleranzeige zählt `person != solution[i]` faktisch jede Platzierung als
  Fehler. Referenz prüft nie gegen eine Lösung.
  Umsetzung: `MurdokuViewModel.placeAt` — Fehlerprüfung nur, wenn `solution` vollständig
  gefüllt (generierte Level); Asset-Leveln ohne Endverifikation gegen Lösung.
  Abnahme: Unit-Test mit leerer solution → keine Fehlermeldung.

### Gruppe C – Persistenz & Levelverwaltung

- **C1 Spielstand pro Level (WP33)**
  Referenz: pro Level-ID — Platzierungen, Kreuze, Notizen, komplette Undo-Historie,
  verbrauchte Zeit, Tippzähler; global — Gelöst-Menge, beste Tippzahl, Filter,
  Einstellungen. Lokal: genau ein globaler Slot `murdoku_game_v1`; Fortschritt geht beim
  Levelwechsel verloren.
  Umsetzung: `data/GameRepository.kt` + `SavedMurdokuGame` um Level-ID-Schlüssel erweitern;
  Level-Status (gelöst, beste Tippzahl, Bestzeit) pro Level persistieren.
  Abnahme: Repository-Tests (zwei Level unabhängig, Restore identisch).
- **C2 Vereinheitlichte Level-Liste (WP34)**
  Referenz: EINE Liste (gebündelt + eigene), sortiert Schwierigkeit → Fläche → Titel;
  Filter Schwierigkeit/Größe/Status (gelöst/ungelöst) persistiert; Brett-Miniatur,
  Gelöst-Stempel, „Eigen“-Badge, Tipp-Anzahl/Solo-Medaille.
  Lokal: zwei getrennte Seiten, nur Schwierigkeits-Filter, keine Gelöst-Markierung.
  Abnahme: Sortier-/Filter-Logik als reine Funktion testen (z. B. `MurdokuLevelCatalog`).

### Gruppe D – Große Features (eigene Arbeitspakete)

- **D1 Tutorial (WP35)** – Zwei Phasen (Demo-Level 4×4 + „Tutorial Wohnung“ 6×6),
  Coach-Karte mit Spotlight/Dimming, Schritt-Zähler, Skip, gezielte Fehlermeldungen,
  eigener Save-Slot. Lokal existiert nur der statische Hilfe-Dialog.
- **D2 Level-Editor (WP36)** – Räume/Boden/Objekte/Global-Ebenen, Wände/Fenster/Türen
  kantenweise (Engine kann beides bereits: `MurdokuBoardFeatures`), Objekte begehbar/
  blockiert pro Level, Verdächtigen-Editor mit Merkmalen, Clue-Builder,
  „Prüfen“ mit Eindeutigkeitssuche (Knoten-Budget, pure vs. contradiction,
  Startabdeckung — Diagnose-API aus WP15/16 vorhanden), Export/Import eigener Level.
- **D3 Englische Lokalisierung (WP37)** – `values-en/`, Sprachumschalter, generierte
  Clue-Texte zweisprachig; Referenz rendert Clues aus sprachneutralen Erklärungen.

### Gruppe E – Bewusste Reste (dokumentiert, kein Termin)

- **E1** Solver ohne Bitset-Optimierung (Referenz `SearchSolver` bitset-propagiert) —
  funktional parität, nur Performance.
- **E2** Quadratische Bretter, keine Void-Zellen, keine rechteckigen Layouts
  (`width × height` in der Referenz).
- **E3** Kein Ground+Top-Layer: Teppich unter einem Objekt geht im Zellenmodell verloren
  (Referenz: `Tile {ground, top}`, Begehbarkeit vom obersten Objekt).
- **E4** Referenz-Extras ohne lokales Pendant: Ctrl+B-Konsolen-Deduktions-Dump
  (lokal: Dev-Render-Screens), Deep-Links/URL-Hash-Navigation (Web-Konzept),
  Geheim-Autor-Toggle, n/p-Tastaturnavigation (Desktop).
- **E5** Level-Kanon bleibt murdoku.com-Originalformat (73/75 Level, keine gemeinsamen
  IDs mit den 148 Referenz-Leveln) — bewusst, da 1:1-Optik und player hints gewollt sind.

## Vorgeschlagene Reihenfolge

A1 (WP25) → A2 (WP26) → B5 (WP32, kleiner Fix) → B2 (WP29) → B1 (WP28) → B4 (WP31) →
B3 (WP30) → C1 (WP33) → C2 (WP34) → A3 (WP27) → D1–D3.
Jeder Schritt: Implementierung + Unit-Tests + `./gradlew testDebugUnitTest` grün +
Commit (deutsch, Vibe-Trailer). Referenz-Quellen für A/B: `src/screens/GameScreen.tsx`,
`src/game/useGameSession.ts`, `src/game/helpMarks.ts`, `src/game/storage.ts`,
`src/game/levels.ts`, `src/components/Toolbar.tsx`, `src/game/backHandler.ts`.
