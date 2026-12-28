package de.example.sudoku.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.example.sudoku.MurdokuViewModel
import de.example.sudoku.logic.murdoku.InvestigationHelp
import de.example.sudoku.logic.murdoku.MurdokuDeductionDump
import de.example.sudoku.logic.murdoku.MurdokuHintActionKind
import de.example.sudoku.logic.murdoku.MurdokuHintActions
import de.example.sudoku.logic.murdoku.MurdokuHintFamily
import de.example.sudoku.logic.murdoku.MurdokuRules
import de.example.sudoku.logic.murdoku.TutorialStep
import de.example.sudoku.logic.murdoku.TutorialStepKind
import de.example.sudoku.logic.murdoku.clues.EvalContext
import de.example.sudoku.model.HelpMode
import de.example.sudoku.logic.murdoku.generator.GenerationPhase
import de.example.sudoku.R
import de.example.sudoku.model.MurdokuTraits
import de.example.sudoku.model.personLabel
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import kotlinx.coroutines.launch

/** Aktives Werkzeug der Murdoku-Aktionsleiste: Button wählen, dann Feld antippen. */
enum class MurdokuTool {
    /** Suspect gewählt: kurzer Tap = Notiz, LongPress = platzieren. */
    PLACE,
    /** X-Markierungen setzen (beliebig viele, bis anderer Button gedrückt wird). */
    MARK,
    /** Radierer: Feld antippen löscht Person + alle X-Markierungen + Notizen. */
    ERASE
}

@Composable
fun MurdokuContent(
    vm: MurdokuViewModel,
    showErrors: Boolean,
    tool: MurdokuTool,
    onToolChange: (MurdokuTool) -> Unit,
    onBack: () -> Unit = {},
    onNextLevel: () -> Unit = {},
    /** n/p-Tastaturnavigation (E4, Desktop): vorheriges Level. */
    onPrevLevel: () -> Unit = {},
    /** Tutorial (WP35): „Weiter“ auf dem Verdict-Schritt der Phase 1 lädt Phase 2. */
    onTutorialAdvance: () -> Unit = {},
    /** Tutorial verlassen (Zurück/Beenden). */
    onTutorialExit: () -> Unit = {}
) {
    val s by vm.state.collectAsStateWithLifecycle()
    val clueCheck by vm.clueCheck.collectAsStateWithLifecycle()
    val clueCheckPersons by vm.clueCheckPersons.collectAsStateWithLifecycle()
    val helpMode by vm.helpMode.collectAsStateWithLifecycle()
    // Tutorial-Flow (null = normales Spiel); tutActive = Coach-Karte sichtbar.
    val tut by vm.tutorial.collectAsStateWithLifecycle()
    val tutActive = tut?.active == true
    /** Spotlight-Ziele der Coach-Karte (Board, Karten, Leiste, Buttons). */
    val tutTargets = remember { TutorialTargets() }
    /** Einstellungs-Panel im Tutorial (Phase-2-Schritt „Einstellungen öffnen“). */
    var tutSettingsOpen by remember { mutableStateOf(false) }
    /** Sperr-Hinweis auf dem Verdict (Phase 1): Zurück/Neustart würden Teil 2 überspringen. */
    var tutNote by remember { mutableStateOf<String?>(null) }
    val lockBackText = stringResource(R.string.tutorial_lock_back)
    val settingsDesc = stringResource(R.string.btn_settings)
    // Gewinn-Dialog (Referenz ResultDialog): Mörder mit Name/Raum, Tippzahl/Solo
    // Urteil weglegen/zurückholen: Dialog kann geschlossen und später wieder geöffnet werden
    var winShownFor by remember { mutableStateOf(-1) }
    var winDialogVisible by remember { mutableStateOf(false) }
    LaunchedEffect(s.finished) { if (!s.finished) winShownFor = -1 }
    // Dialog öffnen, wenn das Spiel fertiggestellt ist und noch nicht für dieses Level angezeigt wurde
    LaunchedEffect(s.finished, s.levelTitle, s.size) {
        if (s.finished) {
            val key = s.levelTitle.hashCode() * 31 + s.size
            if (winShownFor != key) {
                winDialogVisible = true
            }
        } else {
            winDialogVisible = false
        }
    }
    LaunchedEffect(tutNote) {
        if (tutNote != null) {
            kotlinx.coroutines.delay(4200)
            tutNote = null
        }
    }
    // Settings-Panel folgt der Tutorial-Phase (Referenz settingsPhase: open/forced-closed)
    LaunchedEffect(tut?.settingsPhase) {
        when (tut?.settingsPhase) {
            "open" -> tutSettingsOpen = true
            null -> if (tut != null) tutSettingsOpen = false
            else -> Unit
        }
    }
    // Fokus-Person während note/place-Schritten automatisch auswählen (Referenz useEffect),
    // damit Board-Eingaben (Tap/Drag) die richtige Person meinen.
    LaunchedEffect(tut?.index, tut?.active) {
        val f = tut
        if (f?.active == true &&
            (f.step.kind == TutorialStepKind.NOTE || f.step.kind == TutorialStepKind.PLACE) &&
            f.step.who != 0
        ) {
            vm.selectPerson(f.step.who)
        }
    }

    // Ermittlungshilfe (Referenz settings.helpMode): FULL = Kandidaten-Schnittmenge
    // blau, REDUCED = nur Clue-Referenzen gestrichelt, related cards pulsieren.
    val helpCtx = remember(s.size, s.regions, s.objects, s.ground, s.traitsArray, s.boardFeatures) {
        EvalContext(
            values = IntArray(s.cellCount), size = s.size, regions = s.regions.toIntArray(),
            victimCell = -1, objects = s.objects.toIntArray(), attributes = s.traitsArray,
            personCell = null, victimPerson = 0, features = s.boardFeatures,
            ground = s.ground.toIntArray()
        )
    }
    val selectionCells = remember(s.selectedPerson, helpMode, helpCtx, s.clues) {
        if (helpMode == HelpMode.FULL && s.selectedPerson in 1..s.size)
            InvestigationHelp.candidateHighlight(s.selectedPerson, s.clues, helpCtx) ?: emptySet()
        else emptySet()
    }
    val helpMarks = remember(s.selectedPerson, helpMode, helpCtx, s.clues) {
        if (helpMode == HelpMode.REDUCED && s.selectedPerson in 1..s.size)
            InvestigationHelp.helpMarks(s.clues, s.selectedPerson, helpCtx).takeUnless { it.isEmpty() }
        else null
    }
    val relatedPersons = remember(s.selectedPerson, s.clues, s.traitsArray, s.victimPerson) {
        if (s.selectedPerson in 1..s.size)
            InvestigationHelp.relatedSuspects(s.clues, s.selectedPerson, s.size, s.traitsArray, s.victimPerson)
        else emptySet()
    }
    val context = LocalContext.current
    val personNames = stringArrayResource(R.array.murdoku_names)
    val areaNames = stringArrayResource(R.array.murdoku_area_names)
    // Theme-Raumnamen: deutscher Freitext-Key → lokalisierte Anzeige (WP37 D3)
    val themeRoomKeys = stringArrayResource(R.array.murdoku_theme_room_keys)
    val themeRoomLabels = stringArrayResource(R.array.murdoku_theme_room_labels)
    val regionLabels = remember(s.regionNames, s.roomNames, areaNames, themeRoomKeys, themeRoomLabels) {
        val maxRegion = s.regions.maxOrNull()?.plus(1) ?: 0
        when {
            // JSON-Level bringen eigene Raum-Namen mit (Index = Raum-ID).
            // Theme-Freitext ist der sprachneutrale Key → lokalisiert auflösen (WP37 D3).
            s.roomNames.isNotEmpty() -> localizeThemeRoomNames(
                List(maxRegion) { s.roomNames.getOrElse(it) { "" } },
                themeRoomKeys, themeRoomLabels
            )
            s.regionNames.isEmpty() -> emptyList()
            else -> List(maxRegion) { idx ->
                areaNames.getOrElse(s.regionNames.getOrElse(idx) { -1 }) { "?" }
            }
        }
    }

    fun nameOf(person: Int): String {
        // JSON-Level bringen eigene Personen-Namen mit (Index person-1)
        s.personNames.getOrNull(person - 1)?.takeIf { it.isNotBlank() }?.let { return it }
        val idx = s.names.getOrElse(person - 1) { -1 }
        return if (idx >= 0) personNames.getOrElse(idx) { personLabel(person, s.victimPerson) }
        else personLabel(person, s.victimPerson)
    }

    // Merkmals-Texte pro Person (Referenz: sichtbare Looks), vorab aufgeloest.
    // Das Opfer zeigt KEINE Merkmale – seine Looks bleiben versteckt (usableTrait).
    val traitTexts = remember(s.attributes) {
        s.attributes.mapIndexed { i, packed ->
            MurdokuTraits.describeRes(packed).map { context.getString(it) }
        }
    }

    fun traitTextsOf(person: Int): List<String> =
        if (person == s.victimPerson) emptyList() else traitTexts.getOrElse(person - 1) { emptyList() }

    // Bei festen Levels (z. B. 1:1 von murdoku.com) die Original-Notiz anzeigen, sonst die strukturierten Clues.
    @Composable
    fun clueTextsOf(person: Int): List<String> {
        val custom = s.customClueTexts.getOrElse(person - 1) { "" }
        return if (custom.isNotBlank()) listOf(custom)
        else s.clues.filter { it.suspect == person }.map { it.asText(s.size, s.victimPerson, s.objects, regionLabels, width = s.width) }
    }

    // Brett-Clues (Referenz: boardClues) gelten brettweit – eigenes Panel über den
    // Verdächtigen-Karten, sie gehören zu keinem Verdächtigen.
    @Composable
    fun boardClueTexts(): List<String> =
        s.clues.filter { it.isBoardClue }.map { it.asText(s.size, s.victimPerson, s.objects, regionLabels, width = s.width) }

    var showSolutionHints by rememberSaveable { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }

    // Ctrl/Cmd+B (Referenz game/debugSolve.ts useDebugSolveKey): Deduktions-Dump des
    // laufenden Levels — lokal als „Dev-Dump“-Dialog statt Konsolenausgabe, zusätzlich
    // ins Logcat (Tag MurdokuDump). Solver-Läufe auf Dispatchers.Default.
    val dumpScope = rememberCoroutineScope()
    var devDumpText by remember { mutableStateOf<String?>(null) }
    var devDumpLoading by remember { mutableStateOf(false) }

    Box(
        Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                // n/p: nächstes/vorheriges Level (Referenz GameScreen-Keymap) — nur
                // ohne Modifikatoren und nicht im Tutorial, nie während Ctrl+B.
                if (!event.isCtrlPressed && !event.isMetaPressed && !event.isAltPressed && !tutActive) {
                    when (event.key) {
                        Key.N -> { onNextLevel(); return@onPreviewKeyEvent true }
                        Key.P -> { onPrevLevel(); return@onPreviewKeyEvent true }
                        else -> return@onPreviewKeyEvent false
                    }
                }
                if ((event.isCtrlPressed || event.isMetaPressed) && event.key == Key.B) {
                    if (!devDumpLoading && !tutActive) {
                        devDumpLoading = true
                        dumpScope.launch {
                            val st = vm.state.value
                            // Clue-Texte wie clueTextsOf: Original-Notiz vor strukturiertem Clue.
                            // asTextWith statt asText: Ressourcen ohne Composable-Kontext.
                            val clueTexts = buildMap {
                                for (person in 1..st.size) {
                                    val custom = st.customClueTexts.getOrElse(person - 1) { "" }
                                    this[person] = if (custom.isNotBlank()) listOf(custom)
                                    else st.clues.filter { it.suspect == person }
                                        .map {
                                            it.asTextWith(
                                                { res, args -> context.resources.getString(res, *args) },
                                                st.size, st.victimPerson, st.objects, regionLabels, width = st.width
                                            )
                                        }
                                }
                            }
                            val names = List(st.size) { p -> nameOf(p + 1) }
                            val text = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                MurdokuDeductionDump.dump(st, clueTexts, names)
                            }
                            text.split("\n").forEach { android.util.Log.d("MurdokuDump", it) }
                            devDumpText = text
                            devDumpLoading = false
                        }
                    }
                    true
                } else {
                    false
                }
            }
    ) {
    Column(Modifier.fillMaxSize()) {
        // Top-Bar im Original-Stil (murdoku.com): Zurück-Pfeil, Falltitel fett, Timer, Hilfe
        // Farben bewusst fest (nicht aus dem App-Theme), damit der Farbmodus nichts ändert.
        val inkTopBar = Color(0xFF1F1F1F)
        val backDesc = stringResource(R.string.murdoku_cd_back)
        val helpDesc = stringResource(R.string.murdoku_cd_help)
        // Kompakte Top-Bar wie das Original: schmale Zeile (~1/4 Grid-Höhe),
        // kleine Touch-Flächen statt großer 48dp-IconButtons.
        Row(
            Modifier
                .fillMaxWidth()
                .height(28.dp)
                .background(Color(0xFFECECE6))
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable {
                        // Tutorial Phase 1 am Verdict: Zurück ist gesperrt (sonst verpasst man Teil 2)
                        if (tutActive && tut!!.overDialog) {
                            tutNote = lockBackText
                        } else if (tut != null) {
                            onTutorialExit()
                        } else {
                            onBack()
                        }
                    }
                    .semantics { contentDescription = backDesc },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = null,
                    tint = inkTopBar,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                if (s.levelTitle.isNotEmpty()) localizedLevelTitle(s.levelTitle)
                else stringResource(R.string.label_mode_murdoku_diff, stringResource(s.difficulty.labelRes), s.size),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = inkTopBar
            )
            // Timer direkt hinter dem Titel wie im Original (kein rechter Rand)
            Spacer(Modifier.width(2.dp))
            val elapsedSeconds by vm.elapsed.collectAsStateWithLifecycle()
            Text(
                formatTime(elapsedSeconds),
                fontSize = 11.sp,
                color = inkTopBar
            )
            // Nur das "?" liegt ganz rechts
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .clickable { showHelp = true }
                    .semantics { contentDescription = helpDesc },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "?",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = inkTopBar
                )
            }
            // Zahnrad: nur im Tutorial (Einstellungs-Schritt der Phase 2)
            if (tut != null) {
                Box(
                    Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .clickable {
                            tutSettingsOpen = true
                            vm.tutorialSettingsOpen()
                        }
                        .semantics { contentDescription = settingsDesc }
                        .let { if (tut!!.step.target == TutorialStep.T_SETTINGS_BTN) tutTargets.modifier(TutorialStep.T_SETTINGS_BTN) else it },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = null,
                        tint = inkTopBar,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
        MurdokuStatusMessage(
            message = s.message,
            victimPerson = s.victimPerson,
            personName = { nameOf(it) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
        )
        Spacer(Modifier.height(4.dp))

        if (showHelp) {
            AlertDialog(
                onDismissRequest = { showHelp = false },
                title = { Text(stringResource(R.string.murdoku_help_title)) },
                text = { Text(stringResource(R.string.murdoku_help_text)) },
                confirmButton = {
                    Button(onClick = { showHelp = false }) {
                        Text(stringResource(android.R.string.ok))
                    }
                }
            )
        }

        // Ergebnis des "Hinweise prüfen"-Buttons: alles OK oder verletzter Clue (mit Verursacher).
        // Theme-unabhängig feste Farben wie der Rest der Murdoku-Ansicht; zum Schließen
        // genügen außerhalb tippen, Zurück-Taste, "Schließen" oder "OK".
        clueCheck?.let { result ->
            AlertDialog(
                onDismissRequest = { vm.dismissClueCheck() },
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (!result.isError) {
                            Image(
                                painter = painterResource(R.drawable.ic_crown),
                                contentDescription = null,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                        Text(
                            stringResource(
                                if (result.isError) R.string.murdoku_check_fail_title
                                else R.string.murdoku_check_success_title
                            ),
                            color = Color(0xFF1F1F1F),
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                text = {
                    Text(
                        result.asString(s.victimPerson) { nameOf(it) },
                        color = if (result.isError) Color(0xFFB3261E) else Color(0xFF444442)
                    )
                },
                confirmButton = {
                    Button(onClick = { vm.dismissClueCheck() }) {
                        Text(stringResource(android.R.string.ok))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { vm.dismissClueCheck() }) {
                        Text(stringResource(R.string.murdoku_dialog_close))
                    }
                },
                containerColor = Color(0xFFFBFAF4),
                shape = RoundedCornerShape(16.dp)
            )
        }

            // Zoom/Pan fürs Board (große Level): Pinch = zoomen (1x-4x), Drag = verschieben,
            // Doppel-Tipp = zurücksetzen. Taps/LongPress auf Zellen bleiben erhalten.
            var zoom by remember { mutableStateOf(1f) }
            var pan by remember { mutableStateOf(Offset.Zero) }
            LaunchedEffect(s.levelTitle, s.size) { zoom = 1f; pan = Offset.Zero }
            // Drag-Paint (Referenz markPaintRef/paintRef): im Platzier-Modus malt ein Drag
            // Notizen der gewählten Person, im X-Modus Kreuze. Der Modus (setzen/löschen)
            // entscheidet die START-Zelle und bleibt konstant. Nur bei zoom == 1 (sonst
            // Pan); vor den Transform-Gesten eingehängt, damit der Drag hier konsumiert wird.
            // Tutorial: X-Werkzeug ist während CROSS-Schritten fest aktiv (Referenz tut.xTool)
            val tutCrossArmed = tutActive && tut!!.xToolArmed
            val paintMode = when {
                s.isLoading || s.finished -> null
                tutCrossArmed -> "cross"
                tool == MurdokuTool.PLACE && s.selectedPerson in 1..s.size -> "note"
                tool == MurdokuTool.MARK -> "cross"
                else -> null
            }
            Box(
                Modifier
                    .graphicsLayer(
                        scaleX = zoom, scaleY = zoom,
                        translationX = pan.x, translationY = pan.y
                    )
                    .let { if (tutActive && tut!!.step.target == TutorialStep.T_BOARD) tutTargets.modifier(TutorialStep.T_BOARD) else it }
                    .pointerInput(paintMode, zoom, s.selectedPerson, tutActive) {
                        if (paintMode != null && zoom == 1f) {
                            var paintOn = true
                            detectDragGestures(
                                onDragStart = { offset ->
                                    val n = s.width
                                    val m = s.height
                                    val cellW = size.width / n.toFloat()
                                    val row = (offset.y / (size.height / m.toFloat())).toInt().coerceIn(0, m - 1)
                                    val col = (offset.x / cellW).toInt().coerceIn(0, n - 1)
                                    val idx = row * n + col
                                    vm.beginPaint()
                                    paintOn = if (paintMode == "note")
                                        !s.isNoted(idx, s.selectedPerson)
                                    else
                                        !MurdokuRules.isCrossedCell(s.marks, idx, n)
                                    if (tutActive) {
                                        if (paintMode == "note") vm.tutorialPaintNote(idx, paintOn)
                                        else vm.tutorialPaintCross(idx, paintOn)
                                    } else if (paintMode == "note") vm.paintNote(idx, paintOn)
                                    else vm.paintCross(idx, paintOn)
                                },
                                onDrag = { change, _ ->
                                    val n = s.width
                                    val m = s.height
                                    val cellW = size.width / n.toFloat()
                                    val row = (change.position.y / (size.height / m.toFloat())).toInt().coerceIn(0, m - 1)
                                    val col = (change.position.x / cellW).toInt().coerceIn(0, n - 1)
                                    val idx = row * n + col
                                    if (tutActive) {
                                        if (paintMode == "note") vm.tutorialPaintNote(idx, paintOn)
                                        else vm.tutorialPaintCross(idx, paintOn)
                                    } else if (paintMode == "note") vm.paintNote(idx, paintOn)
                                    else vm.paintCross(idx, paintOn)
                                }
                            )
                        }
                    }
                    // Issue #53: Zwei getrennte pointerInput-Blöcke – detectTapGestures
                    // ist eine suspendierende Endlosschleife; im selben Block würde der
                    // detectTransformGestures-Aufruf darunter NIE erreicht und Pinch-Zoom/
                    // Panning bliebe tot. Nur der Doppel-Tipp-Reset lief vorher.
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = { zoom = 1f; pan = Offset.Zero })
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, panChange, zoomChange, _ ->
                            zoom = (zoom * zoomChange).coerceIn(1f, 4f)
                            pan = if (zoom == 1f) Offset.Zero else pan + panChange
                        }
                    }
            ) {
                MurdokuBoard(
                    state = s,
                    showErrors = showErrors,
                    // Werkzeug-Modell: Button wählen (X/Radierer/Suspect), dann Feld antippen.
                    // X/Radierer wirken pro Tap auf das Feld; Suspect: kurzer Tap = Notiz, LongPress = platzieren.
                    // Tutorial: alle Eingaben laufen über den Flow (gezielte Fehlermeldungen).
                    onSelect = {
                        if (tutActive) {
                            vm.tutorialCellTap(it)
                        } else {
                            when (tool) {
                                MurdokuTool.MARK -> vm.onCellTapMark(it)
                                MurdokuTool.ERASE -> vm.clearCell(it)
                                MurdokuTool.PLACE -> vm.onCellTap(it)
                            }
                        }
                    },
                    // LongPress (Figur platzieren) nur im Platzier-Modus
                    onLongSelect = when {
                        tutActive -> vm::tutorialCellLongPress
                        tool == MurdokuTool.PLACE -> vm::onCellLongPress
                        else -> null
                    },
                    regionLabels = regionLabels,
                    violatedPersons = clueCheckPersons,
                    // Aktiver Hinweis: Fokus-Zellen (noch nicht erledigte) schwarz hervorheben.
                    // Tutorial: der Flow besitzt beide Ebenen (schwarz = auszuxende Zellen,
                    // blau = Kandidaten darunter bzw. bei note/place-Schritten allein).
                    hintCells = when {
                        tutActive && tut!!.highlightIsCross -> tut!!.highlight
                        !tutActive -> s.activeHint?.let { a ->
                            MurdokuHintActions.focusCells(a, s.values.toIntArray(), s.marks, s.notes, s.size)
                        } ?: emptySet()
                        else -> emptySet()
                    },
                    selectionCells = when {
                        tutActive && tut!!.highlightIsCross -> tut!!.highlight2
                        tutActive -> tut!!.highlight
                        else -> selectionCells
                    },
                    helpMarks = if (tutActive) null else helpMarks
                )
                if (s.isLoading) {
                    val genProgress by vm.generationProgress.collectAsStateWithLifecycle()
                    Box(
                        Modifier.matchParentSize().background(Color.White.copy(alpha = 0.7f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Card(
                            Modifier.padding(24.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xFFDDDDD8))
                        ) {
                            val p = genProgress
                            val quips = stringArrayResource(R.array.murdoku_gen_quips)
                            Column(
                                Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val phaseText = when (p?.phase) {
                                    GenerationPhase.PLACE_SOLUTION -> stringResource(R.string.murdoku_gen_phase_place)
                                    GenerationPhase.FURNISH -> stringResource(R.string.murdoku_gen_phase_furnish)
                                    GenerationPhase.COLLECT_CLUES -> stringResource(R.string.murdoku_gen_phase_clues)
                                    GenerationPhase.TIGHTEN -> stringResource(R.string.murdoku_gen_phase_tighten)
                                    GenerationPhase.LOOSEN -> stringResource(R.string.murdoku_gen_phase_loosen)
                                    GenerationPhase.VERIFY -> stringResource(R.string.murdoku_gen_phase_verify)
                                    null -> stringResource(R.string.msg_generating)
                                }
                                Text(phaseText, fontWeight = FontWeight.SemiBold, color = Color(0xFF1F1F1F))
                                if (p != null) {
                                    LinearProgressIndicator(
                                        progress = { p.fraction },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text(
                                        stringResource(R.string.murdoku_gen_attempt, p.attempt + 1, p.maxAttempts),
                                        fontSize = 12.sp,
                                        color = Color(0xFF6B6B66)
                                    )
                                    Text(
                                        quips[((p.elapsedMs / 2500).toInt()).mod(quips.size)],
                                        fontSize = 12.sp,
                                        color = Color(0xFF6B6B66)
                                    )
                                } else {
                                    CircularProgressIndicator()
                                }
                                // Abbrechen (16x16 kann pro Versuch Minuten dauern):
                                // stoppt die Generierung sofort, alter Fall bleibt spielbar.
                                TextButton(onClick = vm::cancelGeneration) {
                                    Text(stringResource(R.string.dialog_cancel))
                                }
                            }
                        }
                    }
                }
            }

            // Scrollbarer Mittelteil im Original-Stil: Top-Bar, Grid und Aktionsleiste
            // bleiben fixiert, Meldung + Verdächtigen-Liste scrollen dazwischen.
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .let { if (tutActive && tut!!.step.target == TutorialStep.T_CLUES) tutTargets.modifier(TutorialStep.T_CLUES) else it }
            ) {
            // Originale Lösungsschritte (z. B. player hints von murdoku.com), aufklappbar
            // (der Umschalt-Button mit „?“ sitzt unten in der Aktionsleiste neben PRÜFEN)
            if (s.solutionHints.isNotEmpty() && showSolutionHints) {
                Spacer(Modifier.height(6.dp))
                    Card(Modifier.fillMaxWidth(), border = BorderStroke(1.dp, Color(0xFFDDDDD8))) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(
                                stringResource(R.string.murdoku_solution_hints_title),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF1F1F1F)
                            )
                            s.solutionHints.forEachIndexed { idx, hint ->
                                Text("${idx + 1}. $hint", fontSize = 12.5.sp, color = Color(0xFF444442))
                            }
                        }
                    }
                Spacer(Modifier.height(12.dp))
            }

        // Opfer-Karte
        if (s.size > 0) {
            Text(
                stringResource(R.string.murdoku_suspects_title),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1F1F1F)
            )
            Spacer(Modifier.height(4.dp))
            // Brett-weite Fall-Notizen (Referenz: boardClues) über den Verdächtigen-Karten.
            val boardTexts = boardClueTexts()
            if (boardTexts.isNotEmpty()) {
                Text(
                    stringResource(R.string.murdoku_board_clues_title),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF1F1F1F)
                )
                Spacer(Modifier.height(2.dp))
                for (text in boardTexts) {
                    Text(
                        text,
                        fontSize = 12.sp,
                        color = Color(0xFF3F3F3F),
                        lineHeight = 15.sp
                    )
                    Spacer(Modifier.height(2.dp))
                }
                Spacer(Modifier.height(6.dp))
            }
            // Verdächtigen-Karten: alphabetisch nach Name sortiert; Klick wählt die Person aus
            s.suspects.sortedBy { nameOf(it) }.forEach { person ->
                val placed = s.values.contains(person)
                Box(
                    if (tutActive) tutTargets.modifier(TutorialStep.suspectTarget(person)) else Modifier
                ) {
                    SuspectCard(
                        label = personLabel(person, s.victimPerson),
                        name = nameOf(person),
                        isVictim = false,
                        isSelected = person == s.selectedPerson,
                        isPlaced = s.values.contains(person),
                        isRelated = person in relatedPersons,
                        clueTexts = clueTextsOf(person),
                        traits = traitTextsOf(person),
                        onClick = {
                            if (tutActive) vm.tutorialSelect(person)
                            else {
                                vm.selectPerson(person)
                                onToolChange(MurdokuTool.PLACE) // Suspect-Klick -> Platzier-Modus
                            }
                        }
                    )
                }
                Spacer(Modifier.height(6.dp))
            }
            // Opfer-Karte steht unten (nach den alphabetisch sortierten Verdächtigen).
            // Opfer-Person ist bekannt (Karte mit „V“); ob sie schon positioniert ist,
            // zeigt der Brett-Zustand. Klick wählt das Opfer zum Platzieren aus (Issue #57).
            if (s.victimPerson in 1..s.size) {
                Spacer(Modifier.height(8.dp))
                Box(
                    if (tutActive) tutTargets.modifier(TutorialStep.suspectTarget(s.victimPerson)) else Modifier
                ) {
                    SuspectCard(
                        label = personLabel(s.victimPerson, s.victimPerson),
                        name = nameOf(s.victimPerson),
                        isVictim = true,
                        isSelected = s.victimPerson == s.selectedPerson,
                        isPlaced = s.values.contains(s.victimPerson),
                        isRelated = s.victimPerson in relatedPersons,
                        clueTexts = clueTextsOf(s.victimPerson).ifEmpty {
                            listOf(stringResource(R.string.murdoku_victim_card, personLabel(s.victimPerson, s.victimPerson), nameOf(s.victimPerson)))
                        },
                        onClick = {
                            if (tutActive) vm.tutorialSelect(s.victimPerson)
                            else {
                                vm.selectPerson(s.victimPerson)
                                onToolChange(MurdokuTool.PLACE) // Suspect-Klick -> Platzier-Modus
                            }
                        }
                    )
                }
            }
        }
            } // Ende scrollbarer Mittelteil

            // Aktionsleiste im Original-Stil (murdoku.com): ganz unten fixiert.
            // ✕ gelb (Markiermodus), Radierer blau (Löschen), ↺ grau (Undo),
            // ? grau (Hinweis), PRÜFEN; seltene Aktionen im ⋮-Menü.
            val actionEnabled = !s.isLoading && !s.finished
            // Jede andere Aktion beendet den Markier-Modus (X-Button ist sticky)
            fun runOther(block: () -> Unit) {
                if (tool != MurdokuTool.PLACE) onToolChange(MurdokuTool.PLACE)
                block()
            }
            // Aktiver Hinweis (Referenz CluePanel hintBox): Aktions-Label je Typ +
            // Familien-Badge (fam.*) + Warum-Text, solange der Hinweis nicht erledigt
            // und nicht durch eine Platzierungs-Änderung invalidiert ist.
            s.activeHint?.let { a ->
                val fam = MurdokuHintActions.familyOf(a.step.ruleId)
                val famLabel = when (fam) {
                    MurdokuHintFamily.LINE -> stringResource(R.string.murdoku_fam_line)
                    MurdokuHintFamily.ROOM -> stringResource(R.string.murdoku_fam_room)
                    MurdokuHintFamily.NEAR -> stringResource(R.string.murdoku_fam_near)
                    MurdokuHintFamily.SOCIAL -> stringResource(R.string.murdoku_fam_social)
                    MurdokuHintFamily.MURDER -> stringResource(R.string.murdoku_fam_murder)
                    MurdokuHintFamily.IF -> stringResource(R.string.murdoku_fam_if)
                    null -> null
                }
                // Referenz --fam-*: Pille in der Familienfarbe (12 % Fläche, Farbtext).
                val famColor = when (fam) {
                    MurdokuHintFamily.LINE -> Color(0xFF6F93B8)
                    MurdokuHintFamily.ROOM -> Color(0xFF6BA07F)
                    MurdokuHintFamily.NEAR -> Color(0xFF8A86C2)
                    MurdokuHintFamily.SOCIAL -> Color(0xFFB07FA0)
                    MurdokuHintFamily.MURDER -> Color(0xFFC26A62)
                    MurdokuHintFamily.IF -> Color(0xFFC2954F)
                    null -> Color.Gray
                }
                val actLabel = when (a.kind) {
                    MurdokuHintActionKind.PLACE -> stringResource(R.string.murdoku_hint_act_place)
                    MurdokuHintActionKind.CROSS -> stringResource(R.string.murdoku_hint_act_cross)
                    MurdokuHintActionKind.UNMARK -> stringResource(R.string.murdoku_hint_act_unmark)
                    MurdokuHintActionKind.UNPLACE -> stringResource(R.string.murdoku_hint_act_unplace)
                    MurdokuHintActionKind.UNCROSS -> stringResource(R.string.murdoku_hint_act_uncross)
                }
                // Issue #56: Zellen als Zeile/Spalte auflösen (vgl. Stufe 4).
                val cellsText = a.cells.joinToString(", ") { c ->
                    "Z" + (c / s.width + 1) + "/S" + (c % s.width + 1)
                }
                Card(
                    Modifier
                        .fillMaxWidth()
                        .let { if (tutActive && tut!!.step.target == TutorialStep.T_HINT_BAR) tutTargets.modifier(TutorialStep.T_HINT_BAR) else it },
                    border = BorderStroke(1.dp, Color(0xFFDDDDD8)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (famLabel != null) {
                                Text(
                                    famLabel,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = famColor,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(famColor.copy(alpha = 0.12f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                actLabel,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1F1F1F)
                            )
                            Text(cellsText, fontSize = 11.sp, color = Color(0xFF6B6B66))
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(MurdokuHintActions.whyText(a), fontSize = 12.5.sp, color = Color(0xFF444442))
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            // Gestufter Hinweis (Stufe 1..5, Konzept §8.1) – Text aus dem DeductionStep der Engine
            s.stagedHint?.let { h ->
                val hintText = when (h.stage) {
                    1 -> stringResource(R.string.murdoku_hint_stage1, nameOf(h.person))
                    2 -> buildString {
                        appendLine(stringResource(R.string.murdoku_hint_stage2))
                        h.clueIndices.mapNotNull { s.clues.getOrNull(it) }
                            .forEach { appendLine("• " + it.asText(s.size, s.victimPerson, s.objects, regionLabels, width = s.width)) }
                    }
                    3 -> h.explanation
                    // Issue #56: Zellen als Zeile/Spalte auflösen – rohe Indizes sind
                    // auf dem Brett nicht auffindbar (vgl. RxCy-Notation im Sudoku-Teil).
                    4 -> stringResource(R.string.murdoku_hint_stage4) + " " +
                        h.cells.joinToString(", ") { c ->
                            "Z" + (c / s.width + 1) + "/S" + (c % s.width + 1)
                        }
                    else -> stringResource(R.string.murdoku_hint_stage5, h.ruleId, h.difficultyWeight) +
                        "\n" + h.explanation
                }
                Text(hintText, fontSize = 12.5.sp, color = Color(0xFF444442))
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .let { if (tutActive && tut!!.step.target == TutorialStep.T_TOOLS) tutTargets.modifier(TutorialStep.T_TOOLS) else it },
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // X-Werkzeug: im Tutorial vom Flow armiert (CROSS-Schritte), Tap meldet den Flow
                val xArmed = tutCrossArmed || tool == MurdokuTool.MARK
                MurdokuActionButton(
                    container = if (xArmed) Color(0xFFFFC107) else Color(0xFFFFE082),
                    contentColor = Color(0xFF1F1F1F),
                    enabled = actionEnabled,
                    contentDescription = stringResource(if (xArmed) R.string.btn_marks_on else R.string.btn_marks),
                    onClick = {
                        if (tutActive) vm.tutorialToggleX()
                        else onToolChange(if (tool == MurdokuTool.MARK) MurdokuTool.PLACE else MurdokuTool.MARK)
                    },
                    modifier = if (tutActive && tut!!.step.target == TutorialStep.T_X_TOOL) tutTargets.modifier(TutorialStep.T_X_TOOL) else Modifier
                ) {
                    Image(
                        painter = painterResource(R.drawable.obj_x),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                }
                MurdokuActionButton(
                    container = if (tool == MurdokuTool.ERASE) Color(0xFF1976D2) else Color(0xFF2196F3),
                    contentColor = Color.White,
                    enabled = actionEnabled && !tutActive,
                    contentDescription = stringResource(R.string.btn_erase),
                    onClick = { onToolChange(if (tool == MurdokuTool.ERASE) MurdokuTool.PLACE else MurdokuTool.ERASE) }
                ) {
                    Image(
                        painter = painterResource(R.drawable.obj_eraser),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                }
                // Reset als Halte-Button (Referenz Toolbar.tsx: 700 ms mit Fortschrittsring)
                // Tutorial: deaktiviert (Referenz: onReset = NOOP im Tutorial)
                HoldToResetButton(
                    enabled = actionEnabled && !tutActive,
                    onReset = { runOther(vm::reset) },
                    contentDescription = stringResource(R.string.btn_reset)
                )
                MurdokuActionButton(
                    container = Color(0xFFBDBDBD),
                    contentColor = Color(0xFF1F1F1F),
                    enabled = s.undoDepth > 0 && actionEnabled && !tutActive,
                    contentDescription = stringResource(R.string.btn_undo),
                    onClick = { runOther(vm::undo) }
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = Color(0xFF1F1F1F))
                }
                OutlinedButton(
                    onClick = { runOther(vm::checkClues) },
                    // Erst prüfbar, wenn alle Personen platziert sind.
                    enabled = !s.isLoading && s.allPlaced,
                    border = BorderStroke(1.dp, Color(0xFF1F1F1F)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color(0xFF1F1F1F)
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(stringResource(R.string.btn_check_clues), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    // Tutorial: Tipp feuert nur im hintPhase wirklich (Referenz GameScreen)
                    onClick = { if (tutActive) vm.tutorialHint() else runOther(vm::requestHint) },
                    enabled = actionEnabled,
                    border = BorderStroke(1.dp, Color(0xFF1F1F1F)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color(0xFF1F1F1F)
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = if (tutActive && tut!!.step.target == TutorialStep.T_HINT_BTN) tutTargets.modifier(TutorialStep.T_HINT_BTN) else Modifier
                ) {
                    Text(
                        stringResource(R.string.btn_hint) + (s.stagedHint?.let { " ${it.stage}/5" } ?: ""),
                        fontSize = 13.sp, fontWeight = FontWeight.Bold
                    )
                }
                if (s.solutionHints.isNotEmpty()) {
                    MurdokuActionButton(
                        container = if (showSolutionHints) Color(0xFF9E9E9E) else Color(0xFFE0E0E0),
                        contentColor = Color(0xFF1F1F1F),
                        enabled = actionEnabled,
                        contentDescription = stringResource(if (showSolutionHints) R.string.murdoku_solution_hints_hide else R.string.murdoku_solution_hints_show),
                        onClick = { runOther { showSolutionHints = !showSolutionHints } }
                    ) {
                        // Fragezeichen als Text – das neue PNG-Set enthält kein obj_question.
                        Text("?", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

    }

    // Tutorial (WP35): Overlays (Einstellungs-Panel, Sperr-Hinweis, Coach-Karte)
            // Tutorial (WP35): Einstellungs-Panel als In-Composition-Overlay
            // (Schritt „Einstellungen öffnen“, Referenz settingsPhase „open“).
            if (tut != null && tutSettingsOpen) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.4f))
                        .let { if (tutActive && tut!!.step.target == TutorialStep.T_SETTINGS) tutTargets.modifier(TutorialStep.T_SETTINGS) else it },
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFBFAF4)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    stringResource(R.string.btn_settings),
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1F1F1F),
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { tutSettingsOpen = false }) {
                                    Text(stringResource(R.string.murdoku_dialog_close))
                                }
                            }
                            Text(
                                stringResource(R.string.murdoku_help_mode_title),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF1F1F1F)
                            )
                            HelpMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = helpMode == mode,
                                    onClick = { vm.setHelpMode(mode) },
                                    label = { Text(stringResource(mode.labelRes), fontSize = 13.sp) }
                                )
                            }
                        }
                    }
                }
            }

            // Sperr-Hinweis (Referenz mk-coachnote): z. B. Zurück am Phase-1-Verdict gesperrt
            tutNote?.let { note ->
                Box(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        note,
                        fontSize = 12.5.sp,
                        color = Color.White,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFB3261E).copy(alpha = 0.92f))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

        if (winDialogVisible) {
            val key = s.levelTitle.hashCode() * 31 + s.size
            val win = MurdokuRules.winSummary(
                s.values.toIntArray(), s.size, s.regions.toIntArray(),
                s.victimCell, s.victimPerson, s.hints
            )
            // Tutorial: Urteil als In-Composition-Overlay (die Coach-Karte liegt darüber,
            // Referenz overDialog) – Phase 1 nur „OK“ (Weiter kommt von der Coach-Karte),
            // Phase 2 zusätzlich „Tutorial beenden“.
            if (tut != null && win != null) {
                val room = s.victimCell.let { c ->
                    if (c in s.regions.indices) regionLabels.getOrNull(s.regions[c]) ?: ""
                    else ""
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.4f))
                        .let { if (tutActive && tut!!.overDialog) tutTargets.modifier(TutorialStep.T_DIALOG) else it }
                        .clickable(enabled = false) { },
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFBFAF4)),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Image(
                                painter = painterResource(R.drawable.ic_crown),
                                contentDescription = null,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                stringResource(R.string.murdoku_win_title),
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF1F1F1F)
                            )
                            Text(
                                stringResource(
                                    R.string.murdoku_win_murderer,
                                    nameOf(win.murderer),
                                    personLabel(win.murderer, s.victimPerson),
                                    room
                                ),
                                color = Color(0xFF444442)
                            )
                            Text(
                                if (win.solo) stringResource(R.string.murdoku_win_solo)
                                else stringResource(R.string.murdoku_win_hints, win.hints),
                                color = Color(0xFF444442)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { winDialogVisible = false }) {
                                    Text(stringResource(R.string.murdoku_win_close))
                                }
                                if (tut!!.phase == 2) {
                                    Button(onClick = {
                                        winShownFor = key
                                        winDialogVisible = false
                                        onTutorialExit()
                                    }) {
                                        Text(stringResource(R.string.murdoku_tutorial_done))
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (win != null) {
                AlertDialog(
                    onDismissRequest = { winDialogVisible = false },
                    title = { Text(stringResource(R.string.murdoku_win_title), fontWeight = FontWeight.Bold) },
                    text = {
                        Column {
                            val room = s.victimCell.let { c ->
                                if (c in s.regions.indices) regionLabels.getOrNull(s.regions[c]) ?: ""
                                else ""
                            }
                            Text(
                                stringResource(
                                    R.string.murdoku_win_murderer,
                                    nameOf(win.murderer),
                                    personLabel(win.murderer, s.victimPerson),
                                    room
                                )
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                if (win.solo) stringResource(R.string.murdoku_win_solo)
                                else stringResource(R.string.murdoku_win_hints, win.hints)
                            )
                        }
                    },
                    confirmButton = {
                        // "Urteil weglegen" = Dialog schließen (kann später wieder geöffnet werden)
                        TextButton(onClick = { winDialogVisible = false }) {
                            Text(stringResource(R.string.murdoku_win_close))
                        }
                    },
                    dismissButton = {
                        // "Nächstes Level"-Navigation
                        Button(onClick = {
                            winShownFor = key
                            winDialogVisible = false
                            onNextLevel()
                        }) {
                            Text(stringResource(R.string.murdoku_win_next_level))
                        }
                    },
                    containerColor = Color(0xFFFBFAF4),
                    shape = RoundedCornerShape(16.dp)
                )
            }
        }

    // Dev-Dump-Dialog (Ctrl/Cmd+B): vollständiger Deduktions-Dump, scrollbar + kopierbar
    devDumpText?.let { dump ->
        AlertDialog(
            onDismissRequest = { devDumpText = null },
            title = { Text(stringResource(R.string.murdoku_dev_dump_title), fontWeight = FontWeight.Bold) },
            text = {
                SelectionContainer {
                    Text(
                        dump,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier
                            .heightIn(max = 480.dp)
                            .verticalScroll(rememberScrollState())
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { devDumpText = null }) {
                    Text(stringResource(R.string.murdoku_dialog_close))
                }
            },
            containerColor = Color(0xFFFBFAF4),
            shape = RoundedCornerShape(16.dp)
        )
    }

    // Tutorial (WP35): Coach-Karte mit Spotlight/Dimming als oberstes Element
    tut?.let { f ->
        TutorialCoachOverlay(
            flow = f,
            targets = tutTargets,
            nameOf = { p -> nameOf(p) },
            onNext = {
                if (f.step.kind == TutorialStepKind.DIALOG) onTutorialAdvance()
                else vm.tutorialNext()
            },
            onSkip = { vm.tutorialSkip() }
        )
    }
    }
}
