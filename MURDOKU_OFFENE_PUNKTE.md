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
- **A2 Ermittlungshilfe beim Auswählen (WP26) — ERLEDIGT**
  Referenz: `GameScreen.showHint` → Board-Highlight (Zielzellen schwarz über blauer
  Auswahl), Hint bleibt sichtbar, bis er "erledigt" ist (Platzierung geändert, Zielzellen
  gekreuzt, Notizen entfernt); Hint-Typen place/exclude/unmark/uncross/unplace mit je
  eigenem Warum-Text; "Gerade kein Tipp verfügbar"-Meldung; Hinweis-Familien-Badges.
  Umsetzung: `MurdokuHintActions` (ae20867) in `MurdokuViewModel`/`MurdokuScreen`/
  `MurdokuBoard` verdrahten; Hint-Zähler wie Referenz (jede Anfrage mit Ergebnis zählt,
  Solo-Ehre bei 0). Dateien: `logic/murdoku/MurdokuHintActions.kt`, `MurdokuViewModel.kt`,
  `ui/MurdokuScreen.kt`, `ui/MurdokuBoard.kt`.
  Abnahme: ViewModel-Tests (Aktion erledigt → Hint verschwindet; ready-Filter; lastBy/seq),
  Hint-Zähler-Test (keine Doppelzählung desselben Schritts).
  Erledigt: Board-Highlight, aktives Hint-Modell und NoHint-Meldung kamen schon mit
  WP25 (6f97217); dazu jetzt `MurdokuHintActions.settled`/`nextHintCount` im ViewModel
  (Zähler: jede Anfrage mit Ergebnis +1, keine Anfrage doppelt, ohne Ergebnis unverändert),
  Warum-Text je Typ (`whyText`: place aus Notizen fester Text, uncross fest wie
  Referenz tool.uncrossWhy, sonst step-Erklärung mit Sammel-Fallback) und
  Familien-Badges (`familyOf` auf die sechs Referenz-Familien, farbige Pille im
  Hinweis-Kasten, Referenz-Labels via strings_game.xml). Tests in
  MurdokuHintActionsTest (Familien, Warum-Texte, erledigt→weg, Zähler, seq/lastBy).
  > Empfohlenes Modell: GLM 5.3 Niedrig – Feature-Arbeit über 4 Dateien (ViewModel + Screen + Board + Logic) mit Tests, aber klare Referenz-Implementierung. GLM 5.3 Flash reicht nicht wegen der Anzahl betroffener Dateien und der Notwendigkeit, Logik mit UI zu verknüpfen.
- **A2 Ermittlungshilfe beim Auswählen — ERLEDIGT (WP26)**
  `InvestigationHelp` (rein, getestet): FULL = Schnittmenge der strukturellen
  Kandidatenmengen (`fixedCandidateCells`, Referenz highlight), REDUCED = helpMarks
  (Areas/Ringe/Räume/Fenster-Türen gestrichelt, NOT_OF und NOT_* rot), relatedSuspects
  (clueRefs-Port: namentliche Personen + Merkmalsträger, Selbst/Opfer ausgenommen).
  Setting `helpMode` (Assistent/Kommissar/Meisterdetektiv) in Settings + DataStore;
  Board: blaue Kandidaten-Ebene (sekundär unter schwarzem Hint, HIGHLIGHT_DIM bei
  platzierter Person/ausgeschlossenen Zellen), gestrichelte helpMarks, Karten-Puls.
- **A3 Widerspruchskette im Hinweis (optional, WP27) — ERLEDIGT**
  `CaseSplitChain` (rein, getestet): aus den Trial-Daten der `CaseSplitRule` wird
  die lesbare „wenn X hier → … → unmöglich“-Kette als mehrzeilige Erklärung
  gerendert – tight: Zwangs-Platzierungen der Weiter-Propagierung, Person ohne
  freies Feld (bzw. gescheiterter Mord), Widerspruch; convergent: eine Zeile je
  Fall (Zwangs-Platzierungen bzw. gesperrte Zeile/Spalte) plus die in JEDEM Fall
  blockierten Zellen. Zellen als Zr/Ss benannt (Issue #56); der Hinweis-Kasten
  zeigt die Kette direkt (warumText → step.explanation).
  > Empfohlenes Modell: GLM 5.3 Niedrig – Klar umrissene Aufgabe (String-Generierung aus bestehenden Engine-Daten), wenige Dateien betroffen (logic + UI-Rendering).

### Gruppe B – Spielablauf

- **B1 Eingabe-Gesten — ERLEDIGT (WP28)**
  `MurdokuRules.gestureAction` (rein, getestet): besetzte Zelle = Tap selektiert Figur /
  LongPress entfernt sie (nicht editierbar → nur Selektion); leere Zelle = Tap toggelt
  Notiz / LongPress platziert. LONG_PRESS_MS = 1000 wie Referenz, Haptik-Tick beim
  Long-Press (LocalHapticFeedback). Drag-Paint im Screen: Notizen (Platzier-Modus) bzw.
  Kreuze (X-Modus), Modus aus der Startzelle, nur bei zoom==1, ein Undo pro Geste
  (beginPaint/paintNote/paintCross). Test: MurdokuGestureTest.
- **B2 Automatische Opfer-Platzierung — ERLEDIGT (WP29)**
  `MurdokuRules.autoVictimCell` (Referenz autoPlaceVictim): genau eine begehbare, freie,
  nicht gekreuzte Zelle übrig → Opfer landet dort; nach Platzieren und Kreuzen im
  ViewModel verdrahtet (mit derselben Undo-Stufe). Tests: MurdokuAutoVictimTest.
  Offen: Opfer-Karten-Aussage „war allein mit dem Mörder“ (Text-Cosmetik, siehe B4).
- **B3 Unbegrenztes + persistiertes Undo, Reset-Haltetaste — ERLEDIGT (WP30)**
  MAX_UNDO entfernt (unbegrenztes Undo); `SavedMurdokuUndo`-Historie wird im Spielstand
  persistiert und beim Laden wiederhergestellt (Roundtrip-Test in GameRepositoryTest);
  reset() setzt den Tippzähler zurück (Referenz „fresh attempt“); Reset-Halte-Button
  (700 ms Fortschrittsring, HoldToResetButton) in der Murdoku-Aktionsleiste.
- **B4 Urteils-Dialoge — TEILWEISE ERLEDIGT (WP31)**
  Gewinn-Dialog wie Referenz ResultDialog: Mörder mit Name/Buchstabe und Opfer-Raum,
  Tippzahl + Solo-Ehre bei 0 Hinweisen (`MurdokuRules.winSummary`, getestet in
  MurdokuWinSummaryTest; `murdoku_win_title` wird jetzt genutzt). Niederlage-Pfad
  existiert bereits als "Hinweise prüfen"-Dialog mit Verursacher-Liste.
  Offen: "Nächstes Level"-Navigation im Gewinn-Dialog (kommt mit C2/WP34),
  Urteil weglegen/zurückholen.
  > Empfohlenes Modell: GLM 5.3 Flash – Zwei kleine, unabhängige UI-Erweiterungen (Navigation + Dialog-Funktionen). Jeder Unterpunkt ist klar umrissen und kann separat umgesetzt werden.
- **B5 Fehleranzeige bei Asset-Leveln — ERLEDIGT (WP32)**
  `MurdokuState.hasSolution` (volle Lösung vorhanden) guardet `isSolutionMismatch` in
  ViewModel.placeAt und Board-Rendering; Asset-Level mit Null-Lösung werden nie gegen
  eine Lösung geprüft (Referenz prüft nie gegen gespeicherte Lösung). Test: MurdokuErrorDisplayTest.

### Gruppe C – Persistenz & Levelverwaltung

- **C1 Spielstand pro Level — ERLEDIGT (WP33)**
  Pro-Level-Schlüssel `murdoku_game_<levelId>` (levelId = „bundled:<title>“ /
  „gen:<seed>:<size>“), letzter Stand via `murdoku_last_level` wieder aufgenommen,
  Undo-Historie inklusive; solved-set und beste Tippzahl pro Level persistiert
  (`solvedLevels`/`bestHints`-Flows im ViewModel für die Level-Liste). Migration: alter
  globaler Slot `murdoku_game_v1` wird als Fallback gelesen. Test: MurdokuPerLevel in
  GameRepositoryTest (zwei Level unabhängig, delete, solved/bestHints, last).
- **C2 Vereinheitlichte Level-Liste — ERLEDIGT (WP34)**
  Eine Liste (gebündelt + eigene) statt zwei Seiten; `MurdokuLevelCatalog` (rein, getestet):
  Dedup nach levelId, Sortierung Schwierigkeit → Fläche → Titel, Filter
  Schwierigkeit/Größe/Status. Karten mit Gelöst-Stempel, bester Tippzahl/Solo-Medaille,
  „Eigen“-Badge; eigene Level löschbar/exportierbar. Test: MurdokuLevelCatalogTest.
  Offen: Brett-Miniaturvorschau (BoardPreview), persistierte Filter, „Nächstes Level“
  im Gewinn-Dialog (braucht Nachbarschaft in der gefilterten Liste).
  > Empfohlenes Modell: GLM 5.3 Niedrig – Drei Unterpunkte: BoardPreview (neue UI-Komponente mit Rendering-Logik) ist der komplexeste Teil. persistierte Filter (DataStore) und Nächstes Level (Listennachbarschaft) sind klar umrissen. GLM 5.3 Flash reicht nicht für die BoardPreview-Implementierung.

### Gruppe D – Große Features (eigene Arbeitspakete)

- **D1 Tutorial (WP35) — ERLEDIGT 7bbdd86**
  Zwei Phasen (Demo-Level 4×4 + "Tutorial Wohnung" 6×6) als programmatische Level
  mit strukturierten Clues (`TutorialLevels`, eigene levelId `tutorial:…` → eigener
  Save-Slot). Reiner Flow `TutorialFlow` (22 + 28 Schritte, Schritt-Zähler, Skip,
  gezielte Fehlermeldungen, liveCandidates, Verdict-Sprung Phase 1→2, getestet in
  TutorialFlowTest – Level-Lösungen parität zur Referenz). Coach-Karte
  (`TutorialCoach`) mit Spotlight/Dimming, Schritt-Zähler n/total, Skip und
  Fehlertexten. Persistenz: Spielstand unter `murdoku_game_tutorial_*`, Fortschritt
  (Phase/Schritt/aktiv) unter `murdoku_tutorial_progress` (TutorialProgressTest).
  Wiring in MurdokuViewModel/MurdokuScreen/SudokuApp: X-Tool/Hint/Zahnrad vom Flow
  gesteuert, Verdict als In-Composition-Overlay (Zurück in Phase 1 gesperrt),
  Einstellungs-Panel im Spiel, Einstieg „Tutorial starten" im Murdoku-Menü.
  Auto-Opfer, Timer, Stats und Gelöst-Stempel bleiben im Tutorial unangetastet.
- **D2 Level-Editor (WP36) — ERLEDIGT**
  Neuer Editor unter `logic/murdoku/editor/` + `ui/EditorScreen.kt`/`EditorBoard.kt`:
  - `EditorModel`: vier Ebenen (Räume/Boden/Objekte/Global), **kantenweise** Fenster/Türen
    (kanonische Kanten, `toggleWallEdgeAt`; Umrechnung in die zellweisen Engine-Flags
    zweiseitig wie Referenz `buildEdges`), `pruneWallEdges` beim Raum-Neuzeichnen,
    `toBundledLevel`/`editorStateFromLevel` (Opfer = Person `size`).
  - Objekte begehbar/blockiert pro Level über `MurdokuObject.walkable` (Top überdeckt Boden,
    Teppich als Ground); Palette gruppiert begehbar/blockierend + Wände-Gruppe.
  - `EditorClues`: flacher Clue-Builder (Condition/ClueGroup, UND/ODER, NICHT) mit
    Roundtrip zu `MurdokuClue` (alle 13 Bedingungsarten), Live-Textvorschau via `asText`.
  - Verdächtigen-Editor mit Merkmalen (Geschlecht/Bart/Brille/Glatze/Haarfarbe →
    `MurdokuTraits.pack`), Opfer-Karte, globale Brett-Clues (countOnObject/emptyRooms/
    everyRoomCount).
  - `EditorCheck`: "Prüfen" mit Eindeutigkeitssuche (`MurdokuSolver`, Knoten-Budget
    500.000, aborted/none/multi/ok), Täter via `MurdokuRules.culprit`, pure vs.
    contradiction via `HumanSolver`, Startabdeckung via `startCoverage` (WP15/16).
  - Export/Import eigener Level: `CustomLevelStore` (JSON-Dateien, kompletter Editor-Stand,
    verlustfreies „Im Editor öffnen“), Share-Sheet-Export, Datei-Import (SAF),
    Editor-Entwurf persistiert (`murdoku_editor_draft`), eigene Level in der
    Level-Liste mit Löschen/Export/Bearbeiten. Einstieg: Murdoku-Menü „Level-Editor“.
  - Tests: `EditorModelTest`, `EditorCluesTest`, `EditorCheckTest`, `CustomLevelStoreTest`
    (32 Tests); Gesamt: 586 Tests grün, `assembleDebug` grün.
- **D3 Englische Lokalisierung (WP37)** – `values-en/`, Sprachumschalter, generierte
  Clue-Texte zweisprachig; Referenz rendert Clues aus sprachneutralen Erklärungen.
  > Empfohlenes Modell: GLM 5.3 Hoch – Feature-Arbeit über viele Dateien (alle String-Ressourcen duplizieren, Sprachumschalter UI, Clue-Generierung anpassen). Klar strukturiert, aber hoher Umfang.

### Gruppe E – Bewusste Reste (dokumentiert, kein Termin)

- **E1 Solver ohne Bitset-Optimierung — ERLEDIGT (WP38)**
  `MurdokuSolver` propagiert jetzt wie die Referenz `SearchSolver` über Bitsets:
  Domänen als Bitsets mit forbid-Masken (Zeile/Spalte) und Clone-on-Write-
  Forward-Checking, MRV per popcount, relationale Clue-Verengung in beide
  Richtungen beim Platzieren, Raum-Streichung für Allein-/Merkmal-Restriktoren
  (ALONE_IN_AREA, ROOM_ATTRIBUTE none, ROOM_COMPANION). Jede Propagation
  streicht nur über `MurdokuClueEval.violated` definitiv verletzte Zellen,
  Blatt- und Ennummerierungs-Semantik unverändert (funktional parität).
  `nodes`/`aborted` werden pro Suche zurückgesetzt wie in der Referenz.
  Verifiziert: `testDebugUnitTest` gesamt grün (509 Murdoku-Tests).
- **E2 Rechteckige Bretter + Void-Zellen — ERLEDIGT (WP39)**
  Board-Modell wie Referenz `Board.ts`/`VOID_ROOM`: `MurdokuState`/`BundledMurdokuLevel`
  führen `width`/`height` (Default quadratisch = `size`); `size` bleibt die PERSONENZAHL
  (Asset-Level: `min(width, height)`, verifiziert an allen 4 rechteckigen murdoku.com-
  Leveln 9×10/11×9/12×14). Void-Zellen = `regions[i] == VOID_REGION` (-1): nie betretbar
  (isBlocked/blockedCells/Solver/walkableCellsOf), kein Raum für Clues, Rendering wie
  Referenz (kein Fill, kein Innen-Grid, keine Umrandung, Außenrahmen nur entlang echter
  Räume). Parser liest `grid_h` (Default `grid_w`), `w×h`-Zellen und Bounds; die 4
  rechteckigen Asset-Level laden jetzt (vorher still übersprungen). Alle Geometrie-
  Stellen (EvalContext/Predicates, ClueSemantics, MurdokuInstances, Geometry, Rules,
  CandidateSets, Solver, Deduction-Regeln, Hint-Engine/-Actions, InvestigationHelp,
  ViewModel/Board/Screen/Editor/Persistenz) laufen mit Breite `width`, Zeilen `height`.
  Editor bekommt ein „Kein Raum“-Malwerkzeug (Referenz editor.roomEmpty), bleibt sonst
  quadratisch wie die Referenz („Im Editor öffnen“ rechteckiger Level scheitert sauber).
  Persistenz: `SavedMurdokuGame.width/height` (-1 = alter quadratischer Stand).
  Tests: `MurdokuRectangularBoardTest` (Parser 4 rechteckige Level, conflicts/auto-
  Kreuz/Notizen rechteckig, Solver 4×6 mit eigenen Zeilen/Spalten, Void blockiert,
  Editor-Void-Roundtrip, Spielstand-Roundtrip inkl. Legacy); Gesamt 595 grün.
- **E3 Ground+Top-Layer — ERLEDIGT (WP40)**
  Tile-Modell wie Referenz `Tile {ground, top}`: `MurdokuState`/`BundledMurdokuLevel`
  führen `ground` (Boden-Ebene, praktisch nur CARPET) neben `objects` (Top-Ebene);
  Begehbarkeit entscheidet das OBERSTE Objekt (Referenz Tile.occupiable: Top vor
  Boden, leerer Boden begehbar), `walkableCellsOf(objects, ground, regions)` neu.
  Parser: `room_objects` → Top, `carpet_objects` → Boden – der Teppich unter einem
  Objekt wird nicht mehr verworfen (vorher z. B. in Book Club verloren; „on a
  carpet“-Clues existieren real in Asset-Leveln). Clue-Auswertung über BEIDE
  Ebenen (Referenz Tile.hasObjectType): EvalContext.ground + hasObjectType durch
  alle Predicates/Semantics/Instances, Solver/HumanSolver/DeductionState/
  HintEngine/Validator/Diagnostics/EditorCheck parametrisiert (Default leer =
  altes Verhalten). Editor baut/zurücklädt zweischichtig (toBundledLevel/
  editorStateFromLevel), Generator legt carpetCells als eigene Boden-Ebene
  (GeneratedMurdokuLevel.toBundled), Rendering zeichnet Teppich-Gruppen aus der
  Boden-Ebene (auch unter Stuhl/Bett). Persistenz: `SavedMurdokuGame.ground`,
  Legacy-Spielstände migrieren per `splitGroundLayer` (CARPET aus objects).
  Tests: `MurdokuGroundTopLayerTest` (11: Parser-Split Book Club/24h Delivery,
  Begehbarkeit oberstes Objekt, on-carpet-Clue über beide Ebenen, walkableCellsOf,
  Legacy-Migration + Roundtrip, Editor- und Generator-Roundtrip);
  Gesamt 606 grün, `assembleDebug` grün.
- **E4 Referenz-Extras ohne lokales Pendant — ERLEDIGT (WP41)**
  - Ctrl+B-Deduktions-Dump (Referenz game/debugSolve.ts logSolution): `MurdokuDeductionDump`
    (rein, getestet) erzeugt denselben Dump wie die Konsole der Referenz — Verdächtige mit
    Clue-Texten, Deduktionsweg (HumanSolver), Eindeutigkeitsprüfung mit Budget 500.000,
    Mörder, Monospace-Lösungsraster. Ctrl/Cmd+B im Spiel öffnet ihn als „Dev-Dump“-Dialog
    (lokal statt Konsolenausgabe) und schreibt ihn zusätzlich ins Logcat (Tag `MurdokuDump`).
    `MurdokuClue.asTextWith` (nicht-Composable-Variante von `asText`) für die Ressourcen-
    Auflösung im Coroutine-Kontext.
  - Deep-Links (Referenz App.tsx URL-Hash): `MurdokuDeepLinks.parse` (rein, getestet)
    für `murdoku://game/<levelId>` / `//tutorial` / `//generate` / `//editor` plus die
    Web-Hash-Formate `#game=…` usw.; Manifest-intent-filter, MainActivity hält den Link
    als State (auch onNewIntent), SudokuApp wertet ihn nach dem Level-Laden aus.
  - Geheim-Autor-Toggle (Referenz LevelSelect.onSecretTap): `BundledMurdokuLevel.author`
    aus der JSON (`author` in PROPERTIES oder root), `MurdokuLevelCatalog.HIDDEN_AUTHOR`
    („Manuel Garand“) + `authorVisibleLevels`; DataStore `murdoku_show_hidden_author`
    (Standard aus) via ViewModel-Flow; fünf Tips innerhalb 2 s auf den Listentitel
    schalten um, Toast „Manuel Garand: sichtbar/versteckt“.
  - n/p-Tastaturnavigation (Referenz GameScreen-Keymap): `MurdokuLevelCatalog.nextEntry/
    prevEntry` (Umschlag am Listenende/-anfang, getestet); n = nächstes, p = vorheriges
    Level (Hardware-Tastatur, ohne Modifikatoren, nicht im Tutorial) — dieselbe
    Nachbarschaft (Filter + Gelöst-Stempel + Geheim-Autor) wie die Level-Liste
    (`findNeighborLevel`), die auch der Gewinn-Dialog nutzt (Umschlag wie Referenz).
    Tests: MurdokuDeductionDumpTest, MurdokuDeepLinkTest, MurdokuLevelCatalogTest (E4-Teile);
    Gesamt: `testDebugUnitTest` + `assembleDebug` grün.
- **E5** Level-Kanon bleibt murdoku.com-Originalformat (73/75 Level, keine gemeinsamen
  IDs mit den 148 Referenz-Leveln) — bewusst, da 1:1-Optik und player hints gewollt sind.
  > Empfohlenes Modell: Nicht nötig – Dokumentierter, bewusster Design-Entscheid. Kein Arbeitsaufwand geplant.

## Vorgeschlagene Reihenfolge

A1 (WP25) → A2 (WP26) → B5 (WP32, kleiner Fix) → B2 (WP29) → B1 (WP28) → B4 (WP31) →
B3 (WP30) → C1 (WP33) → C2 (WP34) → A3 (WP27) → D1–D3.
Jeder Schritt: Implementierung + Unit-Tests + `./gradlew testDebugUnitTest` grün +
Commit (deutsch, Vibe-Trailer). Referenz-Quellen für A/B: `src/screens/GameScreen.tsx`,
`src/game/useGameSession.ts`, `src/game/helpMarks.ts`, `src/game/storage.ts`,
`src/game/levels.ts`, `src/components/Toolbar.tsx`, `src/game/backHandler.ts`.
