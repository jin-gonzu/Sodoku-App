package de.example.sudoku.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import de.example.sudoku.logic.murdoku.MurdokuLevelJson
import de.example.sudoku.model.GameMode
import de.example.sudoku.model.GameState
import de.example.sudoku.model.personLabel
import de.example.sudoku.update.UpdateManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow

private enum class AppScreen { HOME, GAME, MURDOKU_LEVELS, STATS, SETTINGS, MURDOKU_DEBUG, MURDOKU_OBJECT_DEBUG }

/** Welches Spiel in der App läuft: Sudoku oder Murdoku. */
private enum class GameKind { SUDOKU, MURDOKU }

@Composable
fun SudokuApp(vm: SudokuViewModel, murdokuVm: MurdokuViewModel, updateManager: UpdateManager) {
    val state by vm.state.collectAsStateWithLifecycle()
    val murdokuState by murdokuVm.state.collectAsStateWithLifecycle()
    val stats by vm.stats.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val colors = LocalSudokuColors.current
    val context = LocalContext.current
    // Murdoku-Level (Layout/Optik) per JSON-Import aus den Assets – nur für die Debug-Ansichten.
    val murdokuLevels = remember { MurdokuLevelJson.loadFromAssets(context) }

    // Die App startet immer auf dem Home-Screen; dort wählt der Nutzer das Spiel.
    var currentScreen by rememberSaveable { mutableStateOf(AppScreen.HOME) }
    var gameKind by rememberSaveable { mutableStateOf(GameKind.SUDOKU) }
    var showNewGameDialog by rememberSaveable { mutableStateOf(false) }
    var noteMode by rememberSaveable { mutableStateOf(false) }
    var murdokuTool by rememberSaveable { mutableStateOf(MurdokuTool.PLACE) }
    var murdokuDebugLevel by rememberSaveable { mutableStateOf(-1) }
    var winDismissed by rememberSaveable { mutableStateOf(false) }

    // Timer: läuft nur, solange die App im Vordergrund ist und weder Statistik/Einstellungen noch Dialog offen sind.
    val timerPaused = currentScreen != AppScreen.GAME || showNewGameDialog
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, timerPaused) {
        if (!timerPaused) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    delay(1000)
                    vm.tick()
                    murdokuVm.tick()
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
                        onSudoku = {
                            gameKind = GameKind.SUDOKU
                            if (state.mode != GameMode.NORMAL) vm.newGame(GameMode.NORMAL, state.difficulty)
                            vm.setLastKind(GameKind.SUDOKU.name)
                            currentScreen = AppScreen.GAME
                        },
                        onKiller = {
                            gameKind = GameKind.SUDOKU
                            if (state.mode != GameMode.KILLER) vm.newGame(GameMode.KILLER, state.difficulty)
                            vm.setLastKind(GameKind.SUDOKU.name)
                            currentScreen = AppScreen.GAME
                        },
                        onMurdoku = { currentScreen = AppScreen.MURDOKU_LEVELS }
                    )
                }
                AppScreen.MURDOKU_LEVELS -> {
                    MurdokuLevelSelect(
                        levels = murdokuLevels,
                        onLevelClick = { level ->
                            // JSON-Level sind reine Layout-/Optik-Daten: Brett in der Debug-Ansicht öffnen.
                            murdokuDebugLevel = murdokuLevels.indexOf(level)
                            currentScreen = AppScreen.MURDOKU_DEBUG
                        },
                        onGenerateClick = {
                            gameKind = GameKind.MURDOKU
                            showNewGameDialog = true
                        },
                        onDebugClick = { murdokuDebugLevel = -1; currentScreen = AppScreen.MURDOKU_DEBUG },
                        onObjectDebugClick = { currentScreen = AppScreen.MURDOKU_OBJECT_DEBUG }
                    )
                }
                AppScreen.MURDOKU_DEBUG -> {
                    MurdokuDebugScreen(
                        levels = murdokuLevels,
                        initialLevel = murdokuDebugLevel,
                        onBack = { currentScreen = AppScreen.MURDOKU_LEVELS }
                    )
                }
                AppScreen.MURDOKU_OBJECT_DEBUG -> {
                    MurdokuObjectDebugScreen(
                        levels = murdokuLevels,
                        onBack = { currentScreen = AppScreen.MURDOKU_LEVELS }
                    )
                }
                AppScreen.GAME -> {
                    if (gameKind == GameKind.MURDOKU) {
                        MurdokuContent(
                            vm = murdokuVm,
                            showErrors = settings.showErrors,
                            tool = murdokuTool,
                            onToolChange = { murdokuTool = it },
                            onBack = { currentScreen = AppScreen.MURDOKU_LEVELS }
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
                        onOpenStats = { currentScreen = AppScreen.STATS },
                        updateManager = updateManager
                    )
                }
            }
        }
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

    if (murdokuState.finished && !winDismissed && currentScreen == AppScreen.GAME && gameKind == GameKind.MURDOKU) {
        val elapsed = murdokuVm.elapsed.collectAsStateWithLifecycle().value
        val personNames = stringArrayResource(R.array.murdoku_names)
        val areaNames = stringArrayResource(R.array.murdoku_area_names)
        val culprit = murdokuState.culprit
        val culpritName = personNames.getOrElse(murdokuState.names.getOrElse(culprit - 1) { -1 }) { "?" }
        val culpritArea = areaNames.getOrElse(murdokuState.regionNames.getOrElse(murdokuState.victimRegion) { -1 }) { "?" }
        MurdokuWinDialog(
            elapsedSeconds = elapsed,
            mistakes = murdokuState.mistakes,
            hints = murdokuState.hints,
            culpritLabel = personLabel(culprit, murdokuState.victimPerson),
            culpritName = culpritName,
            culpritArea = culpritArea,
            onNewGame = { winDismissed = true; showNewGameDialog = true },
            onClose = { winDismissed = true }
        )
    }
}

@Composable
private fun GameContent(
    vm: SudokuViewModel,
    s: GameState,
    showErrors: Boolean,
    autoCandidates: Boolean,
    noteMode: Boolean,
    onNoteModeChange: (Boolean) -> Unit,
    onAutoCandidatesChange: (Boolean) -> Unit,
    onNewGameClick: () -> Unit
) {
    val colors = LocalSudokuColors.current

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            if (s.mode == GameMode.KILLER) stringResource(R.string.label_mode_killer)
            else stringResource(R.string.label_difficulty, stringResource(s.difficulty.labelRes)),
            fontSize = 14.sp,
            color = colors.info
        )
        FilterChip(
            selected = noteMode,
            onClick = { onNoteModeChange(!noteMode) },
            label = { Text(stringResource(if (noteMode) R.string.btn_notes_on else R.string.btn_notes)) }
        )
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TimerStat(vm.elapsed)
        SmallStat(stringResource(R.string.stat_mistakes), s.mistakes.toString())
        SmallStat(stringResource(R.string.stat_hints), s.hints.toString())
    }
    Spacer(Modifier.height(10.dp))

    Box {
        SudokuBoard(state = s, showErrors = showErrors, showAutoNotes = autoCandidates, onSelect = vm::selectCell)
        if (s.isLoading) {
            Box(
                Modifier.matchParentSize().background(colors.boardBackground.copy(alpha = 0.7f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
    }

    Spacer(Modifier.height(12.dp))
    NumberPad(
        digitCounts = s.digitCounts,
        noteMode = noteMode,
        enabled = !s.isLoading && !s.finished,
        onNumber = { n -> if (noteMode) vm.toggleNote(n) else vm.enterNumber(n) },
        onErase = { if (noteMode) vm.clearNotes() else vm.clearCell() }
    )
    Spacer(Modifier.height(10.dp))

    val hintBtnText = when (val ah = s.activeHint) {
        null -> stringResource(R.string.btn_hint)
        else -> when (ah.level) {
            1 -> stringResource(R.string.btn_hint_more, ah.level + 1)
            2 -> stringResource(R.string.btn_hint_next, ah.level + 1)
            3 -> stringResource(R.string.btn_hint_solution, ah.level + 1)
            else -> stringResource(R.string.btn_hint_apply)
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(
            onClick = vm::undo,
            enabled = s.undoDepth > 0 && !s.isLoading && !s.finished,
            modifier = Modifier.weight(1f)
        ) { Text(stringResource(R.string.btn_undo)) }
        OutlinedButton(
            onClick = vm::hint,
            enabled = !s.isLoading,
            modifier = Modifier.weight(1.1f)
        ) { Text(hintBtnText) }
        Button(onClick = onNewGameClick, modifier = Modifier.weight(1.2f)) {
            Text(stringResource(R.string.btn_new_game))
        }
    }
    Spacer(Modifier.height(8.dp))
    Text(
        s.message.asString(),
        color = if (s.message.isError) colors.error else colors.info,
        fontSize = 13.sp
    )
    Spacer(Modifier.height(10.dp))

    // Auto-Candidate-Modus: Checkbox bewusst unten platziert (siehe Issue #1)
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable(enabled = !s.isLoading && !s.finished) { onAutoCandidatesChange(!autoCandidates) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = autoCandidates,
            onCheckedChange = { onAutoCandidatesChange(it) },
            enabled = !s.isLoading && !s.finished
        )
        Text(stringResource(R.string.btn_auto_candidates), fontSize = 13.sp, color = colors.info)
    }
}

/** Eigene Composable, die den Flow selbst sammelt – nur dieses Textfeld wird jede Sekunde neu gezeichnet. */
@Composable
internal fun TimerStat(elapsed: StateFlow<Int>) {
    val seconds by elapsed.collectAsStateWithLifecycle()
    SmallStat(stringResource(R.string.stat_time), formatTime(seconds))
}

@Composable
internal fun SmallStat(label: String, value: String) {
    val colors = LocalSudokuColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 10.sp, color = colors.statLabel, fontWeight = FontWeight.SemiBold)
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = colors.statValue)
    }
}
