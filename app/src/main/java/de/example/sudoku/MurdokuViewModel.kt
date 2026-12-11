package de.example.sudoku

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import de.example.sudoku.data.GameRepository
import de.example.sudoku.data.SavedMurdokuGame
import de.example.sudoku.data.SavedMurdokuUndo
import de.example.sudoku.logic.murdoku.BundledMurdokuLevel
import de.example.sudoku.logic.murdoku.MurdokuRules
import de.example.sudoku.logic.murdoku.MurdokuSolver
import de.example.sudoku.logic.murdoku.SavedTutorialProgress
import de.example.sudoku.logic.murdoku.TutorialFlow
import de.example.sudoku.logic.murdoku.TutorialLevels
import de.example.sudoku.logic.murdoku.TutorialStepKind
import de.example.sudoku.logic.murdoku.generator.GeneratedLevelStore
import de.example.sudoku.logic.murdoku.MurdokuHintActions
import de.example.sudoku.logic.murdoku.StagedHintBuilder
import de.example.sudoku.logic.murdoku.generator.GenerationProgress
import de.example.sudoku.logic.murdoku.generator.MurdokuGenerator
import de.example.sudoku.logic.murdoku.toState
import de.example.sudoku.model.Difficulty
import de.example.sudoku.model.HelpMode
import de.example.sudoku.model.GameMode
import de.example.sudoku.model.MurdokuMessage
import de.example.sudoku.model.MurdokuState
import de.example.sudoku.model.StatEntry
import de.example.sudoku.model.Stats
import de.example.sudoku.model.personLabel
import de.example.sudoku.model.statKey
import kotlinx.serialization.json.Json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Nur das Brett samt Auswahl, Markierungen und Opfer – Zeit und Fehler sind bewusst NICHT Teil des Undo. */
private typealias MurdokuSnapshot = SavedMurdokuUndo

/**
 * ViewModel für den Murdoku-Modus (eigenes Spiel neben dem Sudoku):
 * Platzieren/Verschieben von Personen auf einem n×n-Gitter, ✕-Markierungen,
 * Regelprüfung, Undo, Reset, erklärende Hinweise, Sieg-Erkennung mit Täter.
 */
class MurdokuViewModel(
    private val repository: GameRepository,
    private val appContext: Context
) : ViewModel() {

    private val _state = MutableStateFlow(MurdokuState())
    val state: StateFlow<MurdokuState> = _state.asStateFlow()

    /** Fortschritt der Level-Generierung (null = keine Generierung aktiv) – für den Ladebalken. */
    private val _generationProgress = MutableStateFlow<GenerationProgress?>(null)
    val generationProgress: StateFlow<GenerationProgress?> = _generationProgress.asStateFlow()

    /** Eigener Flow: die Sekunden-Ticks sollen nicht das ganze Brett neu zeichnen. */
    private val _elapsed = MutableStateFlow(0)
    val elapsed: StateFlow<Int> = _elapsed.asStateFlow()

    private val _stats = MutableStateFlow(Stats())
    val stats: StateFlow<Stats> = _stats.asStateFlow()

    private val _showErrors = MutableStateFlow(false)
    val showErrors: StateFlow<Boolean> = _showErrors.asStateFlow()

    private val _helpMode = MutableStateFlow(HelpMode.FULL)
    /** Ermittlungshilfe beim Auswählen (Referenz settings.helpMode: FULL/REDUCED/NONE). */
    val helpMode: StateFlow<HelpMode> = _helpMode.asStateFlow()

    private val _solvedLevels = MutableStateFlow<Set<String>>(emptySet())
    /** Gelöste Level-IDs (Referenz: solved-set, für Gelöst-Stempel in der Level-Liste). */
    val solvedLevels: StateFlow<Set<String>> = _solvedLevels.asStateFlow()
    private val _bestHints = MutableStateFlow<Map<String, Int>>(emptyMap())
    /** Beste Tippzahl pro Level-ID (Referenz: best hints, Solo-Medaille bei 0). */
    val bestHints: StateFlow<Map<String, Int>> = _bestHints.asStateFlow()

    private val _showHiddenAuthor = MutableStateFlow(false)
    /** Geheim-Autor-Toggle (Referenz showHiddenAuthor): Level des versteckten Autors sichtbar. */
    val showHiddenAuthor: StateFlow<Boolean> = _showHiddenAuthor.asStateFlow()

    /** Schaltet den Geheim-Autor um und persistiert die Auswahl. */
    fun toggleShowHiddenAuthor() {
        val next = !_showHiddenAuthor.value
        _showHiddenAuthor.value = next
        viewModelScope.launch { runCatching { repository.saveMurdokuShowHiddenAuthor(next) } }
    }

    /** Ergebnis des "Hinweise prüfen"-Dialogs; null = Dialog geschlossen. */
    private val _clueCheck = MutableStateFlow<MurdokuMessage?>(null)
    val clueCheck: StateFlow<MurdokuMessage?> = _clueCheck.asStateFlow()

    /** Personen mit verletztem Hinweis laut letzter "Hinweise prüfen"-Prüfung (Ring auf dem Board). Leer, bis geprüft wurde. */
    private val _clueCheckPersons = MutableStateFlow<Set<Int>>(emptySet())
    val clueCheckPersons: StateFlow<Set<Int>> = _clueCheckPersons.asStateFlow()

    /**
     * Tutorial-Flow (WP35, Referenz useTutorialFlow.ts): null = normales Spiel.
     * Zweiphasig (1 = Demo 4×4, 2 = „Tutorial Wohnung“ 6×6) mit Coach-Karte,
     * Schritt-Zähler, Skip und gezielten Fehlermeldungen; eigener Save-Slot
     * („tutorial:…“ als levelId + murdoku_tutorial_progress für den Schritt).
     */
    private val _tutorial = MutableStateFlow<TutorialFlow?>(null)
    val tutorial: StateFlow<TutorialFlow?> = _tutorial.asStateFlow()
    /** Vorab berechneter Lösungsschlüssel – nur fürs Tutorial zum Steuern (Referenz firstSolution). */
    private var tutorialSolution: IntArray? = null

    /** Referenz: Undo ist UNBEGrenzt und wird mit dem Spielstand persistiert. */
    private val undoStack = ArrayDeque<SavedMurdokuUndo>()
    private var loaded = false
    private var generationJob: Job? = null

    /** Eigener Scope: blockierende Saves in onStop() dürfen den Writer nicht blockieren. */
    private val saveScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Serialisiert asynchrone/blockierende Saves des Spielstands (neuester Stand gewinnt). */
    private val saveQueue = SaveQueue<SavedMurdokuGame>(saveScope, write = { game -> repository.saveMurdokuGame(game.levelId, game) })

    init {
        viewModelScope.launch {
            val persisted = repository.load()
            _stats.value = persisted.stats
            _showErrors.value = persisted.settings.showErrors
            _helpMode.value = persisted.settings.helpMode
            loaded = true

            _solvedLevels.value = repository.loadMurdokuSolved()
            _bestHints.value = repository.loadMurdokuBestHints()
            _showHiddenAuthor.value = repository.loadMurdokuShowHiddenAuthor()
            // Pro-Level-Spielstand (WP33): zuletzt gespieltes Level wieder aufnehmen,
            // sonst alter globaler Slot (Migration), sonst neuer Fall.
            // Tutorial-Level („tutorial:…“) nie als Hauptspielstand wieder aufnehmen.
            val lastId = repository.loadLastMurdokuLevel()?.takeUnless { it.startsWith(TUTORIAL_ID_PREFIX) }
            val saved = repository.loadMurdokuGame(lastId ?: "")
                ?: repository.loadMurdokuGame("") // alter globaler Slot
            val restored = saved?.let { runCatching { it.toState() }.getOrNull() }
            if (restored != null) {
                _elapsed.value = saved.elapsed
                undoStack.clear()
                undoStack.addAll(saved.undo)
                _state.value = restored.copy(undoDepth = saved.undo.size)
                if (restored.levelId.isNotEmpty()) {
                    viewModelScope.launch { runCatching { repository.saveLastMurdokuLevel(restored.levelId) } }
                }
            } else {
                // Kein oder beschädigter Spielstand: neuer Fall statt leerem Brett.
                startNewGame(Difficulty.EASY, size = MurdokuGenerator.DEFAULT_SIZE)
            }
        }
    }

    // ---------------------------------------------------------------- Spielablauf

    /**
     * Bricht eine laufende Level-Generierung ab (Abbrechen-Button/Dialog-Dismiss).
     * Der bisherige Fall bleibt unangetastet spielbar – die Generierung hat ihn
     * noch nicht ersetzt (das passiert erst nach Erfolg).
     */
    fun cancelGeneration() {
        generationJob?.cancel()
        _generationProgress.value = null
        _state.update {
            if (it.isLoading) it.copy(isLoading = false, message = MurdokuMessage.Resumed) else it
        }
    }

    fun newGame(
        difficulty: Difficulty,
        colorSchemeIndex: Int = 0,
        size: Int = MurdokuGenerator.DEFAULT_SIZE,
        themeId: String? = null
    ) = startNewGame(difficulty, colorSchemeIndex, size, themeId)

    /** Lädt ein fest mitgeliefertes Level (z. B. 1:1 von murdoku.com) als neuen Fall. */
    fun loadLevel(level: BundledMurdokuLevel) {
        generationJob?.cancel()
        endTutorial()
        // Vorherigen Stand unter seiner Level-ID sichern (Referenz: pro Level persistiert)
        save()
        val previous = _state.value
        // Ein angefangener, aber abgebrochener Fall beendet die Serie.
        if (!previous.isLoading && !previous.finished && previous.size > 0 && previous.values != previous.givens) {
            updateStats(statKey(GameMode.MURDOKU, previous.difficulty)) { it.copy(streak = 0) }
        }
        undoStack.clear()
        _elapsed.value = 0
        _clueCheckPersons.value = emptySet()
        val fresh = level.toState()
        viewModelScope.launch {
            // Gespeicherten Fortschritt dieses Levels wieder aufnehmen (falls vorhanden)
            val saved = repository.loadMurdokuGame(fresh.levelId)
            val restored = saved?.let { runCatching { it.toState() }.getOrNull() }
            val state = if (restored != null) {
                _elapsed.value = saved.elapsed
                undoStack.clear()
                undoStack.addAll(saved.undo)
                restored.copy(
                    difficulty = fresh.difficulty,
                    isLoading = false,
                    message = MurdokuMessage.Resumed,
                    undoDepth = saved.undo.size
                )
            } else fresh
            _state.value = state
            updateStats(statKey(GameMode.MURDOKU, state.difficulty)) { it.copy(played = it.played + 1) }
            runCatching { repository.saveLastMurdokuLevel(state.levelId) }
            save()
        }
    }

    private fun startNewGame(
        difficulty: Difficulty,
        colorSchemeIndex: Int = 0,
        size: Int = MurdokuGenerator.DEFAULT_SIZE,
        themeId: String? = null
    ) {
        generationJob?.cancel()
        endTutorial()
        _clueCheckPersons.value = emptySet()
        val previous = _state.value
        // Ein angefangener, aber abgebrochener Fall beendet die Serie.
        if (!previous.isLoading && !previous.finished && previous.size > 0 && previous.values != previous.givens) {
            updateStats(statKey(GameMode.MURDOKU, previous.difficulty)) { it.copy(streak = 0) }
        }
        _state.update { it.copy(isLoading = true, message = MurdokuMessage.Generating, activeHint = null) }
        _generationProgress.value = null

        generationJob = viewModelScope.launch {
            val seed = System.nanoTime()
            val generated = withContext(Dispatchers.Default) {
                runCatching {
                    MurdokuGenerator.generate(
                        size, difficulty, seed,
                        colorSchemeIndex = colorSchemeIndex, themeId = themeId,
                        onProgress = { _generationProgress.value = it },
                        // Abbruch-Check über den Job: cancelGeneration() stoppt auch
                        // mitten in einem langen Versuch (16x16 kann Minuten dauern).
                        cancelled = { !coroutineContext.isActive }
                    )
                }.onFailure {
                    // Abbruch durchreichen statt ihn als "fehlgeschlagen" zu melden
                    if (it is kotlinx.coroutines.CancellationException) throw it
                    Log.e(TAG, "Murdoku-Generierung fehlgeschlagen (size=$size, $difficulty)", it)
                }.getOrNull()
            }
            _generationProgress.value = null
            if (generated == null) {
                // Issue #36: Kein falsches "Neues Spiel" melden – der alte Fall bleibt
                // unangetastet auf dem Brett, eigene Fehlermeldung statt Erfolgsnachricht.
                _state.update { it.copy(isLoading = false, message = MurdokuMessage.GenerationFailed) }
                return@launch
            }
            // Generiertes Level als JSON sichern, damit es später wieder spielbar ist.
            GeneratedLevelStore.save(appContext, generated)
            val state = generated.toBundled().toState()
                .copy(difficulty = difficulty, isLoading = false)
            updateStats(statKey(GameMode.MURDOKU, difficulty)) { it.copy(played = it.played + 1) }
            _state.value = state
            save()
        }
    }

    /** Wird von der UI jede Sekunde aufgerufen, solange die App sichtbar und das Spiel aktiv ist. */
    fun tick() {
        val s = _state.value
        // Tutorial: Uhr bleibt wie in der Referenz auf 0 (tutorial ? 0 : elapsed).
        if (!loaded || s.isLoading || s.finished || _tutorial.value != null) return
        _elapsed.value += 1
    }

    fun setShowErrors(enabled: Boolean) {
        _showErrors.value = enabled
        viewModelScope.launch { runCatching { repository.saveShowErrors(enabled) } }
    }

    fun setHelpMode(mode: HelpMode) {
        _helpMode.value = mode
        viewModelScope.launch { runCatching { repository.saveHelpMode(mode) } }
    }

    // ---------------------------------------------------------------- Eingaben

    /** Merkt sich die ausgewählte Person (Karte/Pad). */
    fun selectPerson(person: Int) {
        val s = _state.value
        // auch das Opfer ist wählbar (zum Positionieren bei versteckter Opfer-Karte)
        if (s.isLoading || s.size == 0 || person !in 1..s.size) return
        _state.update { it.copy(selectedPerson = person) }
    }

    /**
     * Kurzer Tap auf ein Feld: Notiz umschalten – kleiner Buchstabe der ausgewählten
     * Person auf dem Feld (Bit in [MurdokuState.notes]). Platziert wird per Long-Press.
     */
    fun onCellTap(index: Int) {
        val s = _state.value
        if (s.isLoading || s.finished || s.size == 0) return
        val i = index.coerceIn(0, s.cellCount - 1)
        when (MurdokuRules.gestureAction(s.values[i] != 0, s.canEdit(i), s.canNote(i), longPress = false)) {
            // Referenz: kurzer Tap auf eine stehende Figur selektiert diese Person
            MurdokuRules.CellGesture.SELECT_OCCUPANT -> {
                _state.update { it.copy(selectedCell = i, selectedPerson = s.values[i]) }
                return
            }
            MurdokuRules.CellGesture.NOTE_TOGGLE -> Unit // s. u.
            else -> {
                _state.update { it.copy(selectedCell = i) }
                return
            }
        }
        pushUndo(s)
        val wasNoted = s.isNoted(i, s.selectedPerson)
        val notes = MurdokuRules.toggleMark(s.notes, i, s.selectedPerson, s.cellCount)
        _state.value = s.copy(
            notes = notes,
            selectedCell = i,
            undoDepth = undoStack.size,
            message = if (wasNoted) MurdokuMessage.NoteRemoved(s.selectedPerson)
            else MurdokuMessage.NoteSet(s.selectedPerson)
        ).withHintSettled()
        save()
    }

    private var paintUndoPushed = false

    /** Beginn einer Drag-Paint-Geste: ein Undo-Eintrag pro Geste (Referenz apply()). */
    fun beginPaint() {
        paintUndoPushed = false
    }

    /** Drag-Paint Notiz (Referenz markPaintRef): setzt die Notiz auf [on], toggelt nicht. */
    fun paintNote(index: Int, on: Boolean) {
        val s = _state.value
        if (s.isLoading || s.finished || s.size == 0) return
        val i = index.coerceIn(0, s.cellCount - 1)
        if (!s.canNote(i) || s.isNoted(i, s.selectedPerson) == on) return
        if (!paintUndoPushed) {
            pushUndo(s)
            paintUndoPushed = true
        }
        _state.value = s.copy(
            notes = MurdokuRules.toggleMark(s.notes, i, s.selectedPerson, s.cellCount),
            selectedCell = i,
            undoDepth = undoStack.size
        ).withHintSettled()
        save()
    }

    /** Drag-Paint Kreuz (Referenz paintRef): setzt das ✕ auf [value]. */
    fun paintCross(index: Int, value: Boolean) {
        val s = _state.value
        if (s.isLoading || s.finished || s.size == 0) return
        val i = index.coerceIn(0, s.cellCount - 1)
        if (!s.canMark(i) || MurdokuRules.isCrossedCell(s.marks, i, s.size) == value) return
        if (!paintUndoPushed) {
            pushUndo(s)
            paintUndoPushed = true
        }
        val marks = MurdokuRules.toggleCross(s.marks, i, s.size, s.cellCount)
        // Kreuz gesetzt: ALLE Notizen des Felds entfernen (Referenz: marks.delete)
        val notes = s.notes.toMutableList().also { it[i] = 0 }
        _state.value = s.copy(
            marks = marks,
            notes = notes,
            selectedCell = i,
            undoDepth = undoStack.size
        ).withHintSettled()
        save()
    }

    /**
     * Long-Press auf ein Feld: platziert die ausgewählte Person dort (und setzt damit
     * bei versteckter Opfer-Karte ggf. die Opfer-Zelle). Ist das Feld nicht bearbeitbar,
     * wird es nur ausgewählt.
     */
    fun onCellLongPress(index: Int) {
        val s = _state.value
        if (s.isLoading || s.finished || s.size == 0) return
        val i = index.coerceIn(0, s.cellCount - 1)
        when (MurdokuRules.gestureAction(s.values[i] != 0, s.canEdit(i), s.canNote(i), longPress = true)) {
            // Referenz: Long-Press auf stehende Figur entfernt sie
            MurdokuRules.CellGesture.REMOVE -> removeAt(i)
            MurdokuRules.CellGesture.SELECT_OCCUPANT ->
                _state.update { it.copy(selectedCell = i, selectedPerson = s.values[i]) }
            MurdokuRules.CellGesture.PLACE -> placeAt(i, s.selectedPerson)
            else -> _state.update { it.copy(selectedCell = i) }
        }
    }

    /**
     * Tippen auf ein Feld im Markiermodus: zellbasiertes ✕ umschalten (Referenz
     * manualCrosses) – die Zelle ist fuer JEDE Person ausgeschlossen. Beim Setzen
     * entfallen alle Notizen des Felds; automatisch (durch Platzierung) gezogene
     * Kreuze verschwinden wieder, sobald die Figur entfernt wird.
     */
    fun onCellTapMark(index: Int) {
        val s = _state.value
        if (s.isLoading || s.finished || s.size == 0) return
        val i = index.coerceIn(0, s.cellCount - 1)
        if (!s.canMark(i)) {
            _state.update { it.copy(selectedCell = i) }
            return
        }
        pushUndo(s)
        val wasCrossed = MurdokuRules.isCrossedCell(s.marks, i, s.size)
        val marks = MurdokuRules.toggleCross(s.marks, i, s.size, s.cellCount)
        // Kreuz gesetzt: ALLE Notizen des Felds entfernen (Referenz: Notizen
        // verschwinden beim Kreuzen).
        val notes = if (wasCrossed) s.notes
            else s.notes.toMutableList().also { it[i] = 0 }
        var finalValues = s.values
        var finalVictimCell = s.victimCell
        if (!wasCrossed) {
            // Referenz: Kreuzen kann die letzte freie Zelle fuer das Opfer freigeben
            val auto = MurdokuRules.autoVictimCell(s.values, marks, s.size, s.walkable.toSet(), s.victimPerson)
            if (auto >= 0) {
                finalValues = s.values.toMutableList().also { it[auto] = s.victimPerson }
                finalVictimCell = auto
            }
        }
        _state.value = s.copy(
            values = finalValues,
            marks = marks,
            notes = notes,
            selectedCell = i,
            victimCell = finalVictimCell,
            undoDepth = undoStack.size,
            message = if (wasCrossed) MurdokuMessage.Uncrossed else MurdokuMessage.Crossed
        ).withHintSettled()
        save()
    }

    /** Radierer auf das ausgewählte Feld. */
    fun clearSelectedCell() {
        val s = _state.value
        if (s.selectedCell >= 0) clearCell(s.selectedCell)
    }

    /** Radierer: löscht im Feld [index] die Person (falls editierbar) sowie ALLE
     *  X-Markierungen und Notizen des Felds. */
    fun clearCell(index: Int) {
        val s = _state.value
        val i = index.coerceIn(0, s.cellCount - 1)
        if (s.values[i] == 0 && s.marks.getOrElse(i) { 0 } == 0 && s.notes.getOrElse(i) { 0 } == 0) {
            _state.update { it.copy(selectedCell = i) }
            return
        }
        pushUndo(s)
        val removedFigure = s.canEdit(i) && s.values[i] != 0
        _state.value = s.copy(
            values = s.values.toMutableList().also { if (s.canEdit(i)) it[i] = 0 },
            marks = s.marks.toMutableList().also { it[i] = 0 },
            notes = s.notes.toMutableList().also { it[i] = 0 },
            selectedCell = i,
            victimCell = if (s.canEdit(i) && s.values[i] == s.victimPerson) -1 else s.victimCell,
            undoDepth = undoStack.size,
            // Referenz: Platzierungs-Aenderung invalidiert den Hint; nur X/Notiz
            // entfernen laesst ihn stehen (erledigt wird er ueber withHintSettled).
            activeHint = if (removedFigure) null else s.activeHint,
            message = MurdokuMessage.Removed
        ).let { st -> if (removedFigure) st else st.withHintSettled() }
        save()
    }

    private fun placeAt(i: Int, person: Int, autoVictim: Boolean = true) {
        val s = _state.value
        if (!s.canEdit(i) || s.values[i] == person) return
        _clueCheckPersons.value = emptySet()
        // Eine als Vorgabe platzierte Person darf nicht verschoben werden.
        val oldCell = s.values.indexOf(person)
        if (oldCell >= 0 && s.givens.getOrElse(oldCell) { 0 } != 0) {
            _state.update { it.copy(selectedCell = i) }
            return
        }
        pushUndo(s)
        val wasPlacedElsewhere = oldCell >= 0
        // Verschieben: die Person verschwindet von ihrer alten Zelle (keine Dopplung).
        val newValues = MurdokuRules.applyPlacement(s.values, i, person)
        // Referenz place: die Platzierung kreuzt automatisch Zeile+Spalte und
        // loescht dort ALLE Notizen; zusaetzlich entfallen die Notizen der Person.
        val newNotes = MurdokuRules.notesClearedAround(
            MurdokuRules.removeNotesForPerson(s.notes, person, s.cellCount),
            i, s.width, s.cellCount
        )
        // Referenz autoPlaceVictim: genau eine freie begehbare Zelle übrig ->
        // Opfer automatisch dort platzieren (mit derselben Undo-Stufe).
        var finalValues = newValues
        var finalVictimCell = if (person == s.victimPerson) i else s.victimCell
        // Tutorial (Referenz autoVictim = !tutorial): das Opfer wird vom Spieler selbst gesetzt.
        if (autoVictim && person != s.victimPerson) {
            val auto = MurdokuRules.autoVictimCell(newValues, s.marks, s.size, s.walkable.toSet(), s.victimPerson)
            if (auto >= 0) {
                finalValues = newValues.toMutableList().also { it[auto] = s.victimPerson }
                finalVictimCell = auto
            }
        }
        val placed = s.copy(
            values = finalValues,
            notes = newNotes,
            selectedCell = i,
            // Platzieren der Opfer-Person = Positionieren des Opfers
            victimCell = finalVictimCell,
            undoDepth = undoStack.size,
            activeHint = null
        )
        val conflict = i in placed.conflicts
        val wrong = _showErrors.value && s.hasSolution && s.isSolutionMismatch(i, person)
        val next = placed.copy(
            mistakes = s.mistakes + if (conflict || wrong) 1 else 0,
            message = when {
                placed.finished -> MurdokuMessage.Solved
                // Endverifikation: alle Personen platziert, aber Clues oder Regeln nicht erfuellt.
                placed.allPlaced -> when {
                    placed.conflicts.isNotEmpty() -> MurdokuMessage.CheckConflict
                    else -> placed.firstViolation()?.let { (_, offender) -> MurdokuMessage.CheckClue(offender) }
                        ?: MurdokuMessage.CheckOk
                }
                conflict -> MurdokuMessage.Conflict
                wrong -> MurdokuMessage.WrongPerson
                person == s.victimPerson -> MurdokuMessage.VictimSet(person)
                wasPlacedElsewhere -> MurdokuMessage.Moved(person)
                else -> MurdokuMessage.Placed(person)
            }
        )
        _state.value = next
        if (next.finished) onSolved(next)
        save()
    }

    private fun removeAt(i: Int) {
        val s = _state.value
        if (!s.canEdit(i) || s.values[i] == 0) return
        _clueCheckPersons.value = emptySet()
        pushUndo(s)
        _state.value = s.copy(
            values = s.values.toMutableList().also { it[i] = 0 },
            selectedCell = i,
            // Opfer entfernt: Position wieder unbekannt
            victimCell = if (s.values[i] == s.victimPerson) -1 else s.victimCell,
            undoDepth = undoStack.size,
            activeHint = null,
            message = MurdokuMessage.Removed
        )
        save()
    }

    /** Setzt das Brett auf die Vorgaben zurück (Markierungen inklusive); ist per Undo rückgängig. */
    fun reset() {
        val s = _state.value
        if (s.isLoading || s.finished || s.size == 0) return
        _clueCheckPersons.value = emptySet()
        if (s.values == s.givens && s.marks.all { it == 0 } && s.notes.all { it == 0 }) {
            _state.value = s.copy(message = MurdokuMessage.ResetDone)
            return
        }
        pushUndo(s)
        _state.value = s.copy(
            values = s.givens,
            marks = List(s.cellCount) { 0 },
            notes = List(s.cellCount) { 0 },
            // Das Opfer ist zu Spielbeginn nicht platziert – der Spieler setzt es selbst.
            victimCell = -1,
            undoDepth = undoStack.size,
            activeHint = null,
            // Referenz: Reset startet den Tippzaehler neu („fresh attempt“)
            hints = 0,
            message = MurdokuMessage.ResetDone
        )
        save()
    }

    /** Prüft das aktuelle Brett: Konflikte und verletzte Clues. */
    fun check() {
        val s = _state.value
        if (s.isLoading || s.size == 0) return
        val message = when {
            s.conflicts.isNotEmpty() -> MurdokuMessage.CheckConflict
            else -> s.firstViolation()?.let { (_, offender) -> MurdokuMessage.CheckClue(offender) }
                ?: MurdokuMessage.CheckOk
        }
        _state.value = s.copy(message = message)
    }

    /** "Hinweise prüfen": öffnet den Dialog mit OK oder den verletzten Clues. Nur möglich, wenn alle Personen platziert sind. */
    fun checkClues() {
        val s = _state.value
        if (s.isLoading || s.size == 0 || !s.allPlaced) return
        val offenders = s.violations().map { (_, offender) -> offender }.distinct()
        _clueCheckPersons.value = offenders.toSet()
        _clueCheck.value = when {
            s.conflicts.isNotEmpty() -> MurdokuMessage.CheckConflict
            else -> if (offenders.isEmpty()) MurdokuMessage.CheckOk else MurdokuMessage.CheckViolations(offenders)
        }
    }

    fun dismissClueCheck() {
        _clueCheck.value = null
    }

    /**
     * Nächster Hinweis als Spieler-Aktion (Referenz DeductionEngine.nextHint /
     * GameScreen.showHint): Korrekturen zuerst, dann die erste noch nicht
     * ausgeführte Aktion des Ableitungslaufs vom Spieler-Brett – nie aus der
     * gespeicherten Lösung. Der aktive Hinweis bleibt mit seinem Board-Highlight
     * stehen, bis er erledigt ist ([MurdokuHintActions.isDone]) oder sich eine
     * Platzierung ändert. Die gestufte Anzeige (Konzept §8.1) schaltet pro Klick
     * eine Stufe weiter.
     *
     * Zählung wie Referenz: JEDE Anfrage, die einen Hinweis liefert, zählt
     * (auch das Wiederholen desselben Hinweises); ohne Hinweis wird nicht gezählt.
     */
    fun requestHint() {
        val s = _state.value
        if (s.isLoading || s.finished || s.size == 0) return
        val action = MurdokuHintActions.nextAction(
            values = s.values.toIntArray(),
            size = s.size,
            regions = s.regions.toIntArray(),
            victimCell = s.victimCell,
            givens = s.givens.toIntArray(),
            clues = s.clues,
            notes = s.notes,
            marks = s.marks,
            objects = s.objects.toIntArray(),
            walkable = s.walkable.toSet(),
            victimPerson = s.victimPerson,
            attributes = s.traitsArray,
            features = s.boardFeatures,
            width = s.width,
            height = s.height,
            ground = s.ground.toIntArray()
        )
        if (action == null) {
            _state.update { it.copy(activeHint = null, stagedHint = null, message = MurdokuMessage.NoHint) }
            return
        }
        val stage = ((s.stagedHint?.stage ?: 0) % 5) + 1
        _state.update {
            it.copy(
                activeHint = action,
                stagedHint = StagedHintBuilder.build(action.step, stage),
                hints = MurdokuHintActions.nextHintCount(it.hints, action),
                message = MurdokuMessage.Select
            )
        }
    }

    /**
     * Referenz GameScreen hintDone: ein aktiver Hinweis, dessen Fokus-Zellen alle
     * erledigt sind (alle Kreuze gesetzt, Notizen/Kreuze entfernt, Figur gesetzt),
     * wird abgeleitet auf null gesetzt – nach X-/Notiz-Aktionen des Spielers.
     */
    private fun MurdokuState.withHintSettled(): MurdokuState {
        val settled = MurdokuHintActions.settled(
            activeHint, values.toIntArray(), marks, notes, size
        )
        return if (settled == null && activeHint != null) copy(activeHint = null) else this
    }

    // ---------------------------------------------------------------- Tutorial (WP35)

    /** Tutorial-Env: liest den aktuellen Brettzustand für den Flow (Snapshot pro Zugriff). */
    private val tutorialEnv = object : TutorialFlow.Env {
        override val size: Int get() = _state.value.size
        override val clues get() = _state.value.clues
        override val values get() = _state.value.values
        override val marks get() = _state.value.marks
        override val notes get() = _state.value.notes
        override val walkable get() = _state.value.walkableSet
        override val victimPerson get() = _state.value.victimPerson
        override val regions get() = _state.value.regions
        override val objects get() = _state.value.objects
        override val ground get() = _state.value.ground
        override val features get() = _state.value.boardFeatures
        override val finished get() = _state.value.finished
        override fun solutionCellOf(person: Int): Int = tutorialSolution?.indexOf(person) ?: -1
        override fun nameOf(person: Int): String {
            val s = _state.value
            return s.personNames.getOrNull(person - 1)?.takeIf { it.isNotBlank() }
                ?: personLabel(person, s.victimPerson)
        }
    }

    /**
     * Startet die Tutorial-Phase (1 = Demo 4×4, 2 = „Tutorial Wohnung“ 6×6).
     * Eigenes Level mit eigener levelId („tutorial:…“) → eigener Save-Slot; der
     * Fortschritt (Phase/Schritt/aktiv) liegt im Slot „murdoku_tutorial_progress“.
     */
    fun startTutorial(phase: Int) {
        generationJob?.cancel()
        save() // laufenden normalen Stand sichern
        endTutorial()
        val level = TutorialLevels.level(phase)
        undoStack.clear()
        _elapsed.value = 0
        _clueCheckPersons.value = emptySet()
        val fresh = level.toState()
        // Lösungsschlüssel nur fürs Tutorial (Referenz: SearchSolver.firstSolution nur zum Steuern).
        tutorialSolution = runCatching {
            MurdokuSolver(
                size = fresh.size,
                regions = fresh.regions.toIntArray(),
                victimCell = -1,
                givens = fresh.givens.toIntArray(),
                clues = fresh.clues,
                objects = fresh.objects.toIntArray(),
                walkable = fresh.walkable.toSet(),
                victimPerson = fresh.victimPerson,
                features = fresh.boardFeatures,
                ground = fresh.ground.toIntArray()
            ).firstSolution()
        }.getOrNull()
        val flow = TutorialFlow(phase, TutorialFlow.steps(phase), env = tutorialEnv)
        flow.onSelectPerson = { p -> selectPerson(p) }
        flow.doPlaceMark = { cell, p -> tutToggleNote(cell, p) }
        flow.doCommit = { cell, p -> tutCommit(cell, p) }
        flow.doSetCross = { cell, v -> tutSetCross(cell, v) }
        flow.doSetMark = { cell, p, on -> tutSetMark(cell, p, on) }
        viewModelScope.launch {
            // Tutorial-Fortschritt wieder aufnehmen (eigener Save-Slot)
            val saved = runCatching {
                repository.loadTutorialProgress()
                    ?.let { tutorialJson.decodeFromString(SavedTutorialProgress.serializer(), it) }
            }.getOrNull()
            if (saved != null && saved.phase == phase && saved.active) {
                flow.restore(saved.step, saved.active)
            }
            _tutorial.value = flow
            _state.value = fresh
            save()
            persistTutorialProgress()
        }
    }

    /** Beendet den Tutorial-Modus (normales Spielen im selben Level oder ailleurs). */
    fun endTutorial() {
        _tutorial.value = null
        tutorialSolution = null
    }

    /** Persistiert Phase/Schritt/aktiv des Flows (nur while aktiv; Skip räumt den Slot ab). */
    private fun persistTutorialProgress() {
        val f = _tutorial.value ?: return
        viewModelScope.launch {
            runCatching {
                if (f.active) {
                    repository.saveTutorialProgress(
                        tutorialJson.encodeToString(SavedTutorialProgress.serializer(), SavedTutorialProgress(f.phase, f.index, f.active))
                    )
                } else {
                    repository.clearTutorialProgress()
                }
            }
        }
    }

    /** Nach jeder Tutorial-Mutation: Flow-Advance prüfen + Fortschritt/Spielstand sichern. */
    private fun afterTutorialChange() {
        _tutorial.value?.onStateChanged()
        persistTutorialProgress()
        save()
    }

    /** Notiz der [person] auf [cell] toggeln (Tutorial-Tap, Referenz placeMark). */
    private fun tutToggleNote(cell: Int, person: Int) {
        val s = _state.value
        if (s.isLoading || s.finished || s.size == 0) return
        val i = cell.coerceIn(0, s.cellCount - 1)
        if (!s.canNote(i) || person !in 1..s.size) return
        pushUndo(s)
        _state.value = s.copy(
            notes = MurdokuRules.toggleMark(s.notes, i, person, s.cellCount),
            selectedCell = i,
            selectedPerson = person,
            undoDepth = undoStack.size
        ).withHintSettled()
        afterTutorialChange()
    }

    /** Figur setzen (Tutorial-LongPress, Referenz commit) – ohne Auto-Opfer im Tutorial. */
    private fun tutCommit(cell: Int, person: Int) {
        val s = _state.value
        if (s.isLoading || s.finished || s.size == 0) return
        val i = cell.coerceIn(0, s.cellCount - 1)
        _state.update { it.copy(selectedPerson = person) }
        placeAt(i, person, autoVictim = false)
        afterTutorialChange()
    }

    /** ✕ setzen/löschen (Tutorial, Referenz setCross) – ohne Auto-Opfer im Tutorial. */
    private fun tutSetCross(cell: Int, value: Boolean) {
        val s = _state.value
        if (s.isLoading || s.finished || s.size == 0) return
        val i = cell.coerceIn(0, s.cellCount - 1)
        if (!s.canMark(i)) return
        if (MurdokuRules.isCrossedCell(s.marks, i, s.size) == value) return
        pushUndo(s)
        val marks = MurdokuRules.toggleCross(s.marks, i, s.size, s.cellCount)
        // Kreuz gesetzt: ALLE Notizen des Felds entfernen (Referenz: marks.delete)
        val notes = if (value) s.notes.toMutableList().also { it[i] = 0 } else s.notes
        _state.value = s.copy(
            marks = marks,
            notes = notes,
            selectedCell = i,
            undoDepth = undoStack.size
        ).withHintSettled()
        afterTutorialChange()
    }

    /** Notiz per Drag-Paint setzen/löschen (Referenz setMark; ein Undo pro Geste). */
    private fun tutSetMark(cell: Int, person: Int, on: Boolean) {
        val s = _state.value
        if (s.isLoading || s.finished || s.size == 0) return
        val i = cell.coerceIn(0, s.cellCount - 1)
        if (!s.canNote(i) || person !in 1..s.size || s.isNoted(i, person) == on) return
        if (!paintUndoPushed) {
            pushUndo(s)
            paintUndoPushed = true
        }
        _state.value = s.copy(
            notes = MurdokuRules.toggleMark(s.notes, i, person, s.cellCount),
            selectedCell = i,
            selectedPerson = person,
            undoDepth = undoStack.size
        ).withHintSettled()
        afterTutorialChange()
    }

    // --- Tutorial-Einstiegspunkte für die UI ---

    /** Tap auf eine Verdächtigen-Karte im Tutorial (Referenz tut.onSelect). */
    fun tutorialSelect(person: Int) {
        _tutorial.value?.onSelect(person)
        persistTutorialProgress()
    }

    /** Kurzer Tap auf ein Feld: im CROSS-Schritt ✕ toggeln, sonst Notiz (Referenz onPlaceMark). */
    fun tutorialCellTap(cell: Int) {
        val f = _tutorial.value ?: return
        val s = _state.value
        if (s.isLoading || s.finished || s.size == 0) return
        val i = cell.coerceIn(0, s.cellCount - 1)
        if (f.xToolArmed) {
            f.onSetCross(i, !MurdokuRules.isCrossedCell(s.marks, i, s.size))
        } else {
            f.onPlaceMark(i, s.selectedPerson)
        }
        persistTutorialProgress()
    }

    /** Long-Press auf ein Feld (Referenz onCommit). */
    fun tutorialCellLongPress(cell: Int) {
        val f = _tutorial.value ?: return
        val s = _state.value
        if (s.isLoading || s.finished || s.size == 0) return
        f.onCommit(cell.coerceIn(0, s.cellCount - 1), s.selectedPerson)
        persistTutorialProgress()
    }

    /** Drag-Paint Notiz (Referenz onSetMark). */
    fun tutorialPaintNote(cell: Int, on: Boolean) {
        val f = _tutorial.value ?: return
        val s = _state.value
        if (s.isLoading || s.finished || s.size == 0) return
        f.onSetMark(cell.coerceIn(0, s.cellCount - 1), s.selectedPerson, on)
        persistTutorialProgress()
    }

    /** Drag-Paint Kreuz (Referenz onSetCross). */
    fun tutorialPaintCross(cell: Int, on: Boolean) {
        val f = _tutorial.value ?: return
        val s = _state.value
        if (s.isLoading || s.finished || s.size == 0) return
        f.onSetCross(cell.coerceIn(0, s.cellCount - 1), on)
        persistTutorialProgress()
    }

    /** Tap auf das X-Werkzeug (Referenz onToggleX). */
    fun tutorialToggleX() {
        _tutorial.value?.onToggleX()
        persistTutorialProgress()
    }

    /** Tap auf den Tipp-Knopf: feuert nur im hintPhase wirklich (Referenz GameScreen). */
    fun tutorialHint() {
        val f = _tutorial.value ?: return
        if (f.hintPhase) {
            requestHint()
            f.onHint()
        }
        persistTutorialProgress()
    }

    /** Tap auf das Zahnrad (Referenz onSettingsOpen). */
    fun tutorialSettingsOpen() {
        _tutorial.value?.onSettingsOpen()
        persistTutorialProgress()
    }

    /** „Weiter“ auf der Coach-Karte (DIALOG-Schritt wird von der UI auf Phasen-Wechsel geroutet). */
    fun tutorialNext() {
        _tutorial.value?.next()
        persistTutorialProgress()
    }

    /** „Tutorial überspringen“ (Referenz onSkip). */
    fun tutorialSkip() {
        _tutorial.value?.skip()
        persistTutorialProgress()
    }

    // ---------------------------------------------------------------- Undo

    fun undo() {
        val s = _state.value
        if (s.isLoading || s.finished) return
        _clueCheckPersons.value = emptySet()
        val snapshot = undoStack.removeLastOrNull()
        if (snapshot == null) {
            _state.value = s.copy(message = MurdokuMessage.NothingToUndo)
            return
        }
        // Nur das Brett wird zurückgesetzt; Zeit und Fehler bleiben unangetastet.
        _state.value = s.copy(
            values = snapshot.values,
            marks = snapshot.marks,
            notes = snapshot.notes,
            selectedCell = snapshot.selectedCell,
            selectedPerson = snapshot.selectedPerson,
            victimCell = snapshot.victimCell,
            victimPerson = snapshot.victimPerson,
            undoDepth = undoStack.size,
            activeHint = null,
            message = MurdokuMessage.UndoDone
        )
        save()
    }

    // ---------------------------------------------------------------- Persistenz

    override fun onCleared() {
        // ViewModel wird weggeräumt (Activity beendet): letzten Stand sicher schreiben.
        saveNowBlocking()
        saveScope.cancel()
        super.onCleared()
    }

    /** Schreibt den Spielstand blockierend auf die Platte – aus Activity.onStop(), bevor der Prozess sterben kann. */
    fun saveNowBlocking() {
        val s = _state.value
        if (!loaded || s.isLoading || s.size == 0) return
        if (s.levelId.isNotEmpty()) {
            saveQueue.saveNow(SavedMurdokuGame.from(s, _elapsed.value, undoStack.toList()))
        }
    }

    private fun save() {
        val s = _state.value
        if (!loaded || s.isLoading || s.size == 0 || s.levelId.isEmpty()) return
        saveQueue.enqueue(SavedMurdokuGame.from(s, _elapsed.value, undoStack.toList()))
        // Tutorial-Level nicht als „zuletzt gespielt“ merken – sonst würde der App-Start
        // das Tutorial als Hauptspielstand laden.
        if (!s.levelId.startsWith(TUTORIAL_ID_PREFIX)) {
            viewModelScope.launch { runCatching { repository.saveLastMurdokuLevel(s.levelId) } }
        }
    }

    // ---------------------------------------------------------------- Hilfsfunktionen

    private fun pushUndo(s: MurdokuState) {
        undoStack.addLast(
            SavedMurdokuUndo(s.values, s.marks, s.notes, s.selectedCell, s.selectedPerson, s.victimCell, s.victimPerson)
        )
    }

    private fun onSolved(s: MurdokuState) {
        // Tutorial: weder Gelöst-Stempel noch Statistik beschmutzen (Referenz: eigener Slot).
        if (_tutorial.value != null) return
        // Referenz storage: solved-set + beste Tippzahl pro Level persistieren
        if (s.levelId.isNotEmpty()) {
            viewModelScope.launch {
                runCatching {
                    val solved = repository.loadMurdokuSolved() + s.levelId
                    repository.saveMurdokuSolved(solved)
                    _solvedLevels.value = solved
                    val best = repository.loadMurdokuBestHints().toMutableMap()
                    val cur = best[s.levelId]
                    if (cur == null || s.hints < cur) {
                        best[s.levelId] = s.hints
                        repository.saveMurdokuBestHints(best)
                        _bestHints.value = best
                    }
                }
            }
        }
        val time = _elapsed.value
        updateStats(statKey(GameMode.MURDOKU, s.difficulty)) { e ->
            val streak = e.streak + 1
            // Issue #42: Bestzeiten nur ohne Hinweise zählen – wie im Sudoku-Teil,
            // damit die Statistik nicht zwei Spielstile mischt.
            val best = if (s.hints == 0 && (e.bestSeconds == 0 || time < e.bestSeconds)) time else e.bestSeconds
            e.copy(solved = e.solved + 1, bestSeconds = best, streak = streak, bestStreak = maxOf(e.bestStreak, streak))
        }
    }

    /**
     * Read-Modify-Write direkt am Repository: beide ViewModels teilen sich die
     * Statistik, deshalb wird der frische Stand gelesen, bevor geschrieben wird.
     */
    private fun updateStats(key: String, transform: (StatEntry) -> StatEntry) {
        viewModelScope.launch {
            // Atomares Read-Modify-Write im Repository (Issue #35): serialisiert gegen
            // parallele Updates des anderen ViewModels – kein Lost-Update mehr.
            val updated = runCatching {
                repository.updateStats { it.update(key, transform) }
            }.getOrDefault(_stats.value)
            _stats.value = updated
        }
    }

    companion object {

        private const val TAG = "MurdokuViewModel"

        /** Level-ID-Präfix der Tutorial-Level (eigener Save-Slot, WP35). */
        const val TUTORIAL_ID_PREFIX = "tutorial:"

        private val tutorialJson = Json { ignoreUnknownKeys = true }

        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return viewModelFactory {
                initializer { MurdokuViewModel(GameRepository.from(appContext), appContext) }
            }
        }
    }
}
