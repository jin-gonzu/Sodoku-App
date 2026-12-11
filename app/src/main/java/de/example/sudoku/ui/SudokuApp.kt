package de.example.sudoku.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import de.example.sudoku.MurdokuViewModel
import de.example.sudoku.R
import de.example.sudoku.SudokuViewModel
import de.example.sudoku.data.GameRepository
import de.example.sudoku.logic.murdoku.BundledMurdokuLevel
import de.example.sudoku.logic.murdoku.levelId
import de.example.sudoku.logic.murdoku.MurdokuLevelCatalog
import de.example.sudoku.logic.murdoku.MurdokuDeepLink
import de.example.sudoku.logic.murdoku.MurdokuDeepLinks
import de.example.sudoku.logic.murdoku.murdokuFilterFromMap
import de.example.sudoku.logic.murdoku.MurdokuLevelJson
import de.example.sudoku.logic.murdoku.editor.CustomLevelStore
import de.example.sudoku.logic.murdoku.generator.GeneratedLevelStore
import de.example.sudoku.model.GameMode
import de.example.sudoku.model.personLabel
import de.example.sudoku.update.UpdateManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private enum class AppScreen {
    HOME, GAME, MURDOKU_LEVELS, MURDOKU_LEVELS_LIST,
    STATS, SETTINGS, MURDOKU_DEBUG, MURDOKU_OBJECT_DEBUG, MURDOKU_EDITOR
}

/** Welches Spiel in der App läuft: Sudoku oder Murdoku. */
private enum class GameKind { SUDOKU, MURDOKU }

/** Löst die umschließende Activity auf (auch durch gewrappte Contexte hindurch). */
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun SudokuApp(
    vm: SudokuViewModel,
    murdokuVm: MurdokuViewModel,
    updateManager: UpdateManager,
    /** Deep-Link der Activity (E4): murdoku://game/<id>, //tutorial, //generate, //editor. */
    deepLink: String? = null
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val murdokuState by murdokuVm.state.collectAsStateWithLifecycle()
    val stats by vm.stats.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val colors = LocalSudokuColors.current
    val context = LocalContext.current
    // Murdoku-Level (Layout/Optik) per JSON-Import aus den Assets – Startziel der Level-Liste und
    // Debug-Ansichten. Asynchron auf Dispatchers.Default laden (parallel pro Datei), damit der
    // App-Start nicht blockiert; bis dahin zeigen die Murdoku-Screens eine Ladeanzeige.
    var murdokuLevels by remember { mutableStateOf<List<BundledMurdokuLevel>>(emptyList()) }
    var murdokuLevelsVersion by rememberSaveable { mutableStateOf(0) }
    var murdokuFilter by remember { mutableStateOf(MurdokuLevelCatalog.Filter()) }
    LaunchedEffect(context, murdokuLevelsVersion) {
        murdokuLevels = withContext(Dispatchers.Default) {
            // Mitgelieferte Level aus den Assets plus bereits generierte (JSON im App-Speicher)
            // und eigene Editor-Level (WP36).
            MurdokuLevelJson.loadFromAssetsAsync(context) +
                GeneratedLevelStore.loadAll(context).map { it.toBundled() } +
                CustomLevelStore.loadAll(context).map { it.toBundled() }
        }
    }

    // Die App startet immer auf dem Home-Screen; dort wählt der Nutzer das Spiel.
    var currentScreen by rememberSaveable { mutableStateOf(AppScreen.HOME) }
    var gameKind by rememberSaveable { mutableStateOf(GameKind.SUDOKU) }
    var showNewGameDialog by rememberSaveable { mutableStateOf(false) }
    var showMurdokuGenerateDialog by rememberSaveable { mutableStateOf(false) }
    var murdokuSchemeIndex by rememberSaveable { mutableStateOf(0) }
    var murdokuGenSize by rememberSaveable { mutableStateOf(7) }
    var murdokuGenThemeId by rememberSaveable { mutableStateOf<String?>(null) }
    var noteMode by rememberSaveable { mutableStateOf(false) }
    var murdokuTool by rememberSaveable { mutableStateOf(MurdokuTool.PLACE) }
    /** Tutorial-Phase (WP35): 0 = aus, 1 = Demo 4×4, 2 = Tutorial Wohnung 6×6. */
    var tutorialPhase by rememberSaveable { mutableStateOf(0) }
    var murdokuDebugLevel by rememberSaveable { mutableStateOf(-1) }
    /** Level, das im Editor geöffnet werden soll („Im Editor öffnen“), null = Entwurf/neu. */
    var editorInitialLevel by remember { mutableStateOf<BundledMurdokuLevel?>(null) }
    var winDismissed by rememberSaveable { mutableStateOf(false) }
    /** Anstehender Modus-Wechsel mit Bestätigungsfrage (Issue #37), null = kein Dialog. */
    var pendingModeSwitch by rememberSaveable { mutableStateOf<String?>(null) }

    /**
     * Nachbar-Level des aktuellen Levels in der (sortierten, gefilterten) Liste —
     * dieselbe Liste, die die Level-Auswahl anbietet: Gelöst-Stempel, persistierter
     * Filter, Geheim-Autor-Toggle (E4). Umschlag am Listenende/-anfang wie Referenz
     * nextLevel/prevLevel; null ohne weiteres Level. Genutzt vom Gewinn-Dialog
     * („Nächstes Level“) und den n/p-Tastenkürzeln.
     */
    fun findNeighborLevel(currentLevelId: String, forward: Boolean): BundledMurdokuLevel? {
        if (murdokuLevels.isEmpty()) return null
        val universe = MurdokuLevelCatalog.authorVisibleLevels(
            murdokuLevels, murdokuVm.showHiddenAuthor.value
        )
        val entries = MurdokuLevelCatalog.buildEntries(
            universe, murdokuVm.solvedLevels.value, murdokuVm.bestHints.value
        )
        val filtered = MurdokuLevelCatalog.filterEntries(entries, murdokuFilter)
        val current = filtered.firstOrNull { it.levelId == currentLevelId } ?: return null
        return if (forward) MurdokuLevelCatalog.nextEntry(current, filtered)?.level
        else MurdokuLevelCatalog.prevEntry(current, filtered)?.level
    }

    /** Sudoku-Modus starten; gilt der laufende Stand als angefangen, vorher fragen (Issue #37). */
    fun switchSudokuMode(target: GameMode) {
        val runningGame = !state.finished && state.values != state.puzzle
        if (state.mode != target && runningGame) {
            pendingModeSwitch = target.name
        } else {
            gameKind = GameKind.SUDOKU
            if (state.mode != target) vm.newGame(target, state.difficulty)
            vm.setLastKind(GameKind.SUDOKU.name)
            currentScreen = AppScreen.GAME
        }
    }

    /** Level aus einer Liste starten: als neuen Murdoku-Fall laden und ins Spiel wechseln. */
    fun startMurdokuLevel(level: BundledMurdokuLevel) {
        gameKind = GameKind.MURDOKU
        vm.setLastKind(GameKind.MURDOKU.name)
        murdokuVm.loadLevel(level)
        noteMode = false
        murdokuTool = MurdokuTool.PLACE
        currentScreen = AppScreen.GAME
    }

    /** Tutorial-Phase starten (WP35): eigenes Level mit eigenem Save-Slot („tutorial:…“). */
    fun startTutorial(phase: Int) {
        gameKind = GameKind.MURDOKU
        vm.setLastKind(GameKind.MURDOKU.name)
        tutorialPhase = phase
        murdokuVm.startTutorial(phase)
        noteMode = false
        murdokuTool = MurdokuTool.PLACE
        currentScreen = AppScreen.GAME
    }

    /** Tutorial verlassen: Flow beenden und zurück zum Murdoku-Menü. */
    fun exitTutorial() {
        murdokuVm.endTutorial()
        tutorialPhase = 0
        currentScreen = AppScreen.MURDOKU_LEVELS
    }

    // Deep-Link-Auswertung (E4, Referenz App.tsx initialScreen): Ziel-Screen direkt
    // öffnen statt Home. Game wartet auf die geladenen Level (Suche nach levelId);
    // jeder Link wird nur einmal ausgewertet.
    var handledDeepLink by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(deepLink, murdokuLevels.size) {
        val link = deepLink ?: return@LaunchedEffect
        if (handledDeepLink == link) return@LaunchedEffect
        when (val route = MurdokuDeepLinks.parse(link)) {
            is MurdokuDeepLink.Game -> {
                val targetId = route.levelId
                if (murdokuLevels.isNotEmpty()) {
                    handledDeepLink = link
                    murdokuLevels.firstOrNull { it.levelId() == targetId }
                        ?.let { startMurdokuLevel(it) }
                }
            }
            MurdokuDeepLink.Tutorial -> {
                handledDeepLink = link
                startTutorial(1)
            }
            MurdokuDeepLink.Generate -> {
                handledDeepLink = link
                gameKind = GameKind.MURDOKU
                showMurdokuGenerateDialog = true
            }
            MurdokuDeepLink.Editor -> {
                handledDeepLink = link
                editorInitialLevel = null
                currentScreen = AppScreen.MURDOKU_EDITOR
            }
            null -> handledDeepLink = link
        }
    }

    // Timer: läuft nur, solange die App im Vordergrund ist und weder Statistik/Einstellungen
    // noch ein Dialog offen ist. Nur das AKTIVE Spiel wird getickt (Issue #33) – sonst liefe
    // die Uhr des inaktiven Spiels im Hintergrund weiter und verfälschte Bestzeiten.
    val timerPaused = currentScreen != AppScreen.GAME || showNewGameDialog || showMurdokuGenerateDialog
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, timerPaused, gameKind) {
        if (!timerPaused) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    delay(1000)
                    if (gameKind == GameKind.MURDOKU) murdokuVm.tick() else vm.tick()
                }
            }
        }
    }
    LaunchedEffect(state.finished, murdokuState.finished) {
        if (!state.finished && !murdokuState.finished) winDismissed = false
    }

    // Im Murdoku-Spiel: keine äußere Scroll-Fläche – MurdokuScreen verwaltet sein
    // eigenes Layout (Grid fix, Hinweisliste scrollbar, Buttons unten fixiert).
    val isMurdokuGame = currentScreen == AppScreen.GAME && gameKind == GameKind.MURDOKU
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier.fillMaxSize()
            .safeDrawingPadding()
            .let { if (isMurdokuGame) it else it.verticalScroll(scrollState) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                .let { if (isMurdokuGame) it.fillMaxSize() else it }
        ) {
            // Im Murdoku-Spiel zeigt MurdokuScreen eine eigene Top-Bar im Original-Stil;
            // die globale Kopfzeile (App-Titel, Home/Zahnrad) ist dort ausgeblendet.
            if (!isMurdokuGame) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.app_title),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.title,
                    modifier = Modifier.weight(1f)
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (currentScreen == AppScreen.STATS) {
                        OutlinedButton(onClick = { currentScreen = AppScreen.GAME }) {
                            Text(stringResource(R.string.btn_game))
                        }
                    }
                    if (currentScreen != AppScreen.HOME) {
                        IconButton(onClick = { currentScreen = AppScreen.HOME }) {
                            Icon(
                                imageVector = Icons.Default.Home,
                                contentDescription = stringResource(R.string.cd_home),
                                tint = colors.title
                            )
                        }
                    }
                    IconButton(onClick = {
                        currentScreen = if (currentScreen == AppScreen.SETTINGS) AppScreen.GAME else AppScreen.SETTINGS
                    }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = stringResource(R.string.cd_settings),
                            tint = if (currentScreen == AppScreen.SETTINGS) colors.entered else colors.title
                        )
                    }
                }
                }
            }
            Spacer(Modifier.height(14.dp))

            when (currentScreen) {
                AppScreen.HOME -> {
                    HomeScreen(
                        onSudoku = { switchSudokuMode(GameMode.NORMAL) },
                        onKiller = { switchSudokuMode(GameMode.KILLER) },
                        onMurdoku = { currentScreen = AppScreen.MURDOKU_LEVELS }
                    )
                }
                AppScreen.MURDOKU_LEVELS -> {
                    if (murdokuLevels.isEmpty()) {
                        MurdokuLevelsLoading()
                    } else MurdokuModeMenu(
                        onLevels = { currentScreen = AppScreen.MURDOKU_LEVELS_LIST },
                        onDebugClick = { murdokuDebugLevel = -1; currentScreen = AppScreen.MURDOKU_DEBUG },
                        onObjectDebugClick = { currentScreen = AppScreen.MURDOKU_OBJECT_DEBUG },
                        onTutorial = { startTutorial(1) },
                        onEditor = { editorInitialLevel = null; currentScreen = AppScreen.MURDOKU_EDITOR }
                    )
                }
                AppScreen.MURDOKU_LEVELS_LIST -> {
                    if (murdokuLevels.isEmpty()) {
                        MurdokuLevelsLoading()
                    } else {
                        val currentSolved by murdokuVm.solvedLevels.collectAsStateWithLifecycle()
                        val currentBestHints by murdokuVm.bestHints.collectAsStateWithLifecycle()
                        // Lade persistierten Filter (WP34)
                        var initialFilter by remember { mutableStateOf(MurdokuLevelCatalog.Filter()) }
                        // Lade persistierten Filter (WP34)
                        val repository = remember { GameRepository.from(context) }
                        LaunchedEffect(Unit) {
                            val savedFilter = withContext(Dispatchers.IO) {
                                runCatching { repository.loadMurdokuFilter() }.getOrNull()
                            }
                            savedFilter?.let { map ->
                                initialFilter = murdokuFilterFromMap(map)
                                murdokuFilter = initialFilter
                            }
                        }
                        // Speichere Filter-Änderungen
                        LaunchedEffect(murdokuFilter) {
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    repository.saveMurdokuFilter(
                                        murdokuFilter.difficulty,
                                        murdokuFilter.size,
                                        murdokuFilter.status.name
                                    )
                                }
                            }
                        }
                        MurdokuLevelsPage(
                            levels = murdokuLevels,
                            solved = currentSolved,
                            bestHints = currentBestHints,
                            onLevelClick = { level -> startMurdokuLevel(level) },
                            onGenerateClick = {
                                gameKind = GameKind.MURDOKU
                                showMurdokuGenerateDialog = true
                            },
                            onDeleteLevel = { level ->
                                if (level.customLevelId.startsWith("custom:")) {
                                    // Eigenes Editor-Level (WP36)
                                    CustomLevelStore.delete(context, level.customLevelId.removePrefix("custom:"))
                                    murdokuLevelsVersion++
                                } else if (level.generatedSeed >= 0) {
                                    GeneratedLevelStore.delete(context, level.generatedSeed, level.size)
                                    murdokuLevelsVersion++
                                }
                            },
                            onExportLevel = { level -> shareLevelJson(context, level) },
                            onEditLevel = { level ->
                                editorInitialLevel = level
                                currentScreen = AppScreen.MURDOKU_EDITOR
                            },
                            onBack = { currentScreen = AppScreen.MURDOKU_LEVELS },
                            onFilterChange = { newFilter -> murdokuFilter = newFilter },
                            initialFilter = initialFilter,
                            showHiddenAuthor = murdokuVm.showHiddenAuthor.collectAsStateWithLifecycle().value,
                            onToggleShowHiddenAuthor = { murdokuVm.toggleShowHiddenAuthor() }
                        )
                    }
                }
                AppScreen.MURDOKU_DEBUG -> {
                    if (murdokuLevels.isEmpty()) {
                        MurdokuLevelsLoading()
                    } else MurdokuDebugScreen(
                        levels = murdokuLevels,
                        initialLevel = murdokuDebugLevel,
                        onExportLevel = { level -> shareLevelJson(context, level) },
                        onBack = { currentScreen = AppScreen.MURDOKU_LEVELS }
                    )
                }
                AppScreen.MURDOKU_OBJECT_DEBUG -> {
                    if (murdokuLevels.isEmpty()) {
                        MurdokuLevelsLoading()
                    } else MurdokuObjectDebugScreen(
                        levels = murdokuLevels,
                        onBack = { currentScreen = AppScreen.MURDOKU_LEVELS }
                    )
                }
                AppScreen.MURDOKU_EDITOR -> {
                    // Level-Editor (WP36): Entwurf bzw. „Im Editor öffnen“, eigene Level in der Liste
                    EditorScreen(
                        onBack = { currentScreen = AppScreen.MURDOKU_LEVELS },
                        onPlay = { level -> startMurdokuLevel(level) },
                        initialLevel = editorInitialLevel,
                        onLevelsChanged = { murdokuLevelsVersion++ }
                    )
                }
                AppScreen.GAME -> {
                    if (gameKind == GameKind.MURDOKU) {
                        MurdokuContent(
                            vm = murdokuVm,
                            showErrors = settings.showErrors,
                            tool = murdokuTool,
                            onToolChange = { murdokuTool = it },
                            onBack = {
                                if (tutorialPhase != 0) exitTutorial() else currentScreen = AppScreen.MURDOKU_LEVELS
                            },
                            onNextLevel = {
                                if (tutorialPhase != 0) {
                                    exitTutorial()
                                } else {
                                    val currentLevelId = murdokuState.levelId
                                    val nextLevel = findNeighborLevel(currentLevelId, forward = true)
                                    if (nextLevel != null) {
                                        startMurdokuLevel(nextLevel)
                                    } else {
                                        // Kein nächstes Level: zurück zur Level-Liste
                                        currentScreen = AppScreen.MURDOKU_LEVELS_LIST
                                    }
                                }
                            },
                            // n/p-Tastaturnavigation (E4): nur außerhalb des Tutorials.
                            onPrevLevel = {
                                if (tutorialPhase == 0) {
                                    findNeighborLevel(murdokuState.levelId, forward = false)
                                        ?.let { startMurdokuLevel(it) }
                                }
                            },
                            // Tutorial (WP35): Verdict „Weiter“ lädt Phase 2
                            onTutorialAdvance = { startTutorial(2) },
                            onTutorialExit = { exitTutorial() }
                        )
                    } else {
                        GameContent(
                            vm = vm,
                            s = state,
                            showErrors = settings.showErrors,
                            autoCandidates = settings.autoCandidates,
                            noteMode = noteMode,
                            onNoteModeChange = { noteMode = it },
                            onAutoCandidatesChange = vm::setAutoCandidates,
                            onNewGameClick = { showNewGameDialog = true }
                        )
                    }
                }
                AppScreen.STATS -> {
                    StatsScreen(
                        state = state,
                        stats = stats
                    )
                }
                AppScreen.SETTINGS -> {
                    SettingsScreen(
                        showErrors = settings.showErrors,
                        currentTheme = settings.theme,
                        onShowErrorsChange = { enabled ->
                            vm.setShowErrors(enabled)
                            murdokuVm.setShowErrors(enabled)
                        },
                        onThemeChange = vm::setTheme,
                        helpMode = settings.helpMode,
                        onHelpModeChange = { mode ->
                            vm.setHelpMode(mode)
                            murdokuVm.setHelpMode(mode)
                        },
                        language = settings.language,
                        onLanguageChange = { lang ->
                            vm.setLanguage(lang)
                            // Locale wirkt über attachBaseContext – Activity neu aufbauen
                            context.findActivity()?.recreate()
                        },
                        onOpenStats = { currentScreen = AppScreen.STATS },
                        updateManager = updateManager
                    )
                }
            }
        }
    }

    if (showMurdokuGenerateDialog) {
        MurdokuGenerateDialog(
            initialDifficulty = murdokuState.difficulty,
            initialSchemeIndex = murdokuSchemeIndex,
            initialSize = murdokuGenSize,
            initialThemeId = murdokuGenThemeId,
            onConfirm = { difficulty, schemeIndex, size, themeId ->
                murdokuSchemeIndex = schemeIndex
                murdokuGenSize = size
                murdokuGenThemeId = themeId
                murdokuVm.newGame(difficulty, schemeIndex, size, themeId)
                gameKind = GameKind.MURDOKU
                vm.setLastKind(GameKind.MURDOKU.name)
                noteMode = false
                murdokuTool = MurdokuTool.PLACE
                showMurdokuGenerateDialog = false
                currentScreen = AppScreen.GAME
            },
            onDismiss = {
                showMurdokuGenerateDialog = false
                // Läuft noch eine Generierung (z. B. über Neues Spiel im Spiel),
                // bricht der Dialog sie jetzt ab – vorher lief sie unbeabsichtigt weiter.
                murdokuVm.cancelGeneration()
            }
        )
    }

    if (showNewGameDialog) {
        NewGameDialog(
            initialMode = if (gameKind == GameKind.MURDOKU) GameMode.MURDOKU else state.mode,
            initialDifficulty = if (gameKind == GameKind.MURDOKU) murdokuState.difficulty else state.difficulty,
            onConfirm = { mode, difficulty ->
                if (mode == GameMode.MURDOKU) {
                    murdokuVm.newGame(difficulty)
                    gameKind = GameKind.MURDOKU
                    vm.setLastKind(GameKind.MURDOKU.name)
                } else {
                    vm.newGame(mode, difficulty)
                    gameKind = GameKind.SUDOKU
                    vm.setLastKind(GameKind.SUDOKU.name)
                }
                noteMode = false
                murdokuTool = MurdokuTool.PLACE
                showNewGameDialog = false
                currentScreen = AppScreen.GAME
            },
            onDismiss = { showNewGameDialog = false }
        )
    }

    // Issue #37: Modus-Wechsel vom Home-Screen vernichtet einen angefangenen
    // Sudoku/Killer-Spielstand (beide teilen sich denselben Slot) – vorher fragen.
    pendingModeSwitch?.let { modeName ->
        val target = GameMode.entries.first { it.name == modeName }
        AlertDialog(
            onDismissRequest = { pendingModeSwitch = null },
            title = { Text(stringResource(R.string.discard_game_title)) },
            text = { Text(stringResource(R.string.discard_game_text)) },
            confirmButton = {
                TextButton(onClick = {
                    val discard = target // Reihenfolge: erst Dialog zu, dann neues Spiel
                    pendingModeSwitch = null
                    gameKind = GameKind.SUDOKU
                    vm.newGame(discard, state.difficulty)
                    vm.setLastKind(GameKind.SUDOKU.name)
                    currentScreen = AppScreen.GAME
                }) { Text(stringResource(R.string.discard_game_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingModeSwitch = null }) { Text(stringResource(R.string.dialog_cancel)) }
            }
        )
    }

    if (state.finished && !winDismissed && currentScreen == AppScreen.GAME && gameKind == GameKind.SUDOKU) {
        val elapsed = vm.elapsed.collectAsStateWithLifecycle().value
        WinDialog(
            elapsedSeconds = elapsed,
            mistakes = state.mistakes,
            hints = state.hints,
            onNewGame = { winDismissed = true; showNewGameDialog = true },
            onClose = { winDismissed = true }
        )
    }

    // Murdoku: kein automatischer Erfolgsdialog – der Stand wird erst auf expliziten
    // „Hinweise prüfen“-Klick angezeigt (MurdokuViewModel.checkClues).
}

/**
 * Teilt das JSON eines generierten Levels über das Android-Share-Sheet – der einfachste
 * Weg, ein fehlerhaftes Level als Fehlerbericht herauszuschicken (Seed, Lösung und
 * Clues sind enthalten). Nicht-generierte Level haben kein JSON im App-Speicher.
 */
private fun shareLevelJson(context: Context, level: BundledMurdokuLevel) {
    // Eigenes Editor-Level (WP36): komplettes Editor-JSON aus dem Custom-Store
    if (level.customLevelId.startsWith("custom:")) {
        val json = CustomLevelStore.readJson(context, level.customLevelId.removePrefix("custom:")) ?: return
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_SUBJECT, level.title)
            putExtra(Intent.EXTRA_TEXT, json)
        }
        context.startActivity(Intent.createChooser(send, null))
        return
    }
    if (level.generatedSeed < 0) return
    val json = GeneratedLevelStore.readJson(context, level.generatedSeed, level.size) ?: return
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, level.title)
        putExtra(Intent.EXTRA_TEXT, json)
    }
    context.startActivity(Intent.createChooser(send, null))
}

/** Ladeanzeige, solange die Murdoku-Level aus den Assets parst werden. */
@Composable
private fun MurdokuLevelsLoading() {
    val colors = LocalSudokuColors.current
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        CircularProgressIndicator()
        Text(stringResource(R.string.murdoku_levels_loading), color = colors.info)
    }
}
