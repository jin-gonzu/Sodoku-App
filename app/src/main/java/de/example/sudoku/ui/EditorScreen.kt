package de.example.sudoku.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.example.sudoku.R
import de.example.sudoku.data.GameRepository
import de.example.sudoku.logic.murdoku.BundledMurdokuLevel
import de.example.sudoku.logic.murdoku.editor.CondContext
import de.example.sudoku.logic.murdoku.editor.CondKind
import de.example.sudoku.logic.murdoku.editor.Connector
import de.example.sudoku.logic.murdoku.editor.CustomLevelJson
import de.example.sudoku.logic.murdoku.editor.CustomLevelStore
import de.example.sudoku.logic.murdoku.editor.EditorCheckKind
import de.example.sudoku.logic.murdoku.editor.EditorCheckResult
import de.example.sudoku.logic.murdoku.editor.EditorMode
import de.example.sudoku.logic.murdoku.editor.EditorState
import de.example.sudoku.logic.murdoku.editor.EditorSuspect
import de.example.sudoku.logic.murdoku.editor.EDITOR_LAYERS
import de.example.sudoku.logic.murdoku.editor.EDITOR_MAX_SIZE
import de.example.sudoku.logic.murdoku.editor.EDITOR_MIN_SIZE
import de.example.sudoku.logic.murdoku.editor.EditorVictim
import de.example.sudoku.logic.murdoku.editor.EDITOR_CHECK_BUDGET
import de.example.sudoku.logic.murdoku.editor.ROOM_COLORS
import de.example.sudoku.logic.murdoku.editor.ROOM_SLOTS
import de.example.sudoku.logic.murdoku.editor.allObjectTypes
import de.example.sudoku.logic.murdoku.editor.attrValues
import de.example.sudoku.logic.murdoku.editor.checkEditorLevel
import de.example.sudoku.logic.murdoku.editor.condToClue
import de.example.sudoku.logic.murdoku.editor.defaultCondition
import de.example.sudoku.logic.murdoku.editor.editorBoardReady
import de.example.sudoku.logic.murdoku.editor.editorStateFromLevel
import de.example.sudoku.logic.murdoku.editor.emptyEditorState
import de.example.sudoku.logic.murdoku.editor.groundObjectTypes
import de.example.sudoku.logic.murdoku.editor.occupiableObjectTypes
import de.example.sudoku.logic.murdoku.editor.pruneWallEdges
import de.example.sudoku.logic.murdoku.editor.presentObjectTypes
import de.example.sudoku.logic.murdoku.editor.setCellInt
import de.example.sudoku.logic.murdoku.editor.toBundledLevel
import de.example.sudoku.logic.murdoku.editor.toggleWallEdgeAt
import de.example.sudoku.logic.murdoku.editor.usedRegions
import de.example.sudoku.logic.murdoku.editor.ATTR_ANY
import de.example.sudoku.logic.murdoku.editor.ATTR_KINDS
import de.example.sudoku.logic.murdoku.editor.COND_KINDS
import de.example.sudoku.logic.murdoku.editor.Condition
import de.example.sudoku.logic.murdoku.editor.ClueGroup
import de.example.sudoku.logic.murdoku.editor.DIR_TARGET_ATTR
import de.example.sudoku.logic.murdoku.editor.DIR_TARGET_OBJECT
import de.example.sudoku.logic.murdoku.editor.DIR_TARGET_PERSON
import de.example.sudoku.logic.murdoku.editor.OBJ_TARGET_ATTR
import de.example.sudoku.logic.murdoku.editor.OBJ_TARGET_ANY
import de.example.sudoku.logic.murdoku.editor.OBJ_TARGET_PERSON
import de.example.sudoku.logic.murdoku.editor.QUANT_ALL
import de.example.sudoku.logic.murdoku.editor.QUANT_NONE
import de.example.sudoku.logic.murdoku.editor.QUANT_SOME
import de.example.sudoku.logic.murdoku.editor.REL_CORNER
import de.example.sudoku.logic.murdoku.editor.REL_DOOR
import de.example.sudoku.logic.murdoku.editor.REL_NEAR
import de.example.sudoku.logic.murdoku.editor.REL_ON
import de.example.sudoku.logic.murdoku.editor.REL_WALL
import de.example.sudoku.logic.murdoku.editor.REL_WINDOW
import de.example.sudoku.logic.murdoku.editor.ROOM_MODE_ALONE
import de.example.sudoku.logic.murdoku.editor.ROOM_MODE_IN
import de.example.sudoku.logic.murdoku.editor.ROOM_MODE_ON_OBJECT
import de.example.sudoku.logic.murdoku.editor.ROOM_MODE_WITH
import de.example.sudoku.logic.murdoku.editor.TARGET_ANYONE
import de.example.sudoku.logic.murdoku.editor.TARGET_ATTR
import de.example.sudoku.logic.murdoku.editor.TARGET_OBJECT
import de.example.sudoku.logic.murdoku.editor.TARGET_PERSON
import de.example.sudoku.logic.murdoku.generator.MurdokuThemes
import de.example.sudoku.logic.murdoku.toState
import de.example.sudoku.model.MurdokuClue
import de.example.sudoku.model.MurdokuClueType
import de.example.sudoku.model.MurdokuObject
import de.example.sudoku.model.MurdokuTraits
import de.example.sudoku.model.VOID_REGION
import de.example.sudoku.model.personLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** Ergebnis-Banner des Editors (Referenz: Result-Toast, selbst-verblendend nach 4 s). */
private sealed interface EditorBanner
private data class CheckBanner(val result: EditorCheckResult) : EditorBanner
private data class TextBanner(val text: String) : EditorBanner

private const val BANNER_MS = 4000L

/** Level-Editor (WP36, Referenz: EditorScreen.tsx) – Räume/Boden/Objekte/Global, Kanten-Editor, Verdächtige, Clue-Builder, Prüfen, Speichern/Export/Import. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditorScreen(
    onBack: () -> Unit,
    onPlay: (BundledMurdokuLevel) -> Unit,
    initialLevel: BundledMurdokuLevel? = null,
    onLevelsChanged: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember { GameRepository.from(context) }
    val json = remember { Json { ignoreUnknownKeys = true; encodeDefaults = true } }

    var state by remember { mutableStateOf<EditorState?>(null) }
    var name by remember { mutableStateOf("") }
    var difficulty by remember { mutableStateOf("medium") }
    var themeId by remember { mutableStateOf(MurdokuThemes.DEFAULT.id) }
    var mode by remember { mutableStateOf(EditorMode.ROOMS) }
    var paintRoom by remember { mutableStateOf(0) }
    var paintObj by remember { mutableStateOf(0) } // 0 = Radiergummi
    var banner by remember { mutableStateOf<EditorBanner?>(null) }
    var showSave by remember { mutableStateOf(false) }
    var saveWarn by remember { mutableStateOf<EditorCheckKind?>(null) }
    var selectedPerson by remember { mutableStateOf(1) }
    val sessionId = remember { "editor-${System.currentTimeMillis()}" }

    // Init: initialLevel > gespeicherter Entwurf > frischer Zustand
    LaunchedEffect(Unit) {
        if (state != null) return@LaunchedEffect
        val fromLevel = initialLevel?.let { runCatching { editorStateFromLevel(it) }.getOrNull() }
        if (fromLevel != null && initialLevel != null) {
            state = fromLevel
            name = initialLevel.title
            difficulty = initialLevel.difficulty
        } else {
            val draftText = withContext(Dispatchers.IO) { runCatching { repository.loadEditorDraft() }.getOrNull() }
            val draft = draftText?.let { runCatching { json.decodeFromString<CustomLevelJson>(it) }.getOrNull() }
            if (draft != null) {
                state = draft.state
                name = draft.title
                difficulty = draft.difficulty
                themeId = MurdokuThemes.ALL.firstOrNull { t ->
                    t.rooms.zip(draft.state.roomNames).all { (a, b) -> a == b }
                }?.id ?: themeId
            } else {
                state = emptyEditorState(8, MurdokuThemes.byId(themeId).rooms)
            }
        }
    }

    // Entwurf bei jeder Änderung persistieren (Referenz: saveEditorDraft)
    LaunchedEffect(state, name, difficulty) {
        val s = state ?: return@LaunchedEffect
        withContext(Dispatchers.IO) {
            runCatching {
                repository.saveEditorDraft(
                    json.encodeToString(
                        CustomLevelJson.serializer(),
                        CustomLevelJson(id = "draft", title = name, difficulty = difficulty, state = s)
                    )
                )
            }
        }
    }

    // Banner nach 4 s ausblenden
    LaunchedEffect(banner) {
        if (banner != null) {
            delay(BANNER_MS)
            banner = null
        }
    }

    val s = state ?: return
    val colors = LocalSudokuColors.current

    fun update(f: (EditorState) -> EditorState) { state = state?.let(f) }

    fun levelId(): String {
        val slug = name.trim().lowercase().replace(Regex("[^\\w-]+"), "-").trim('-')
        return if (slug.isNotEmpty()) "editor-$slug" else sessionId
    }

    fun build(id: String): BundledMurdokuLevel =
        toBundledLevel(s, id, name.trim().ifBlank { "Eigenes Level" }, difficulty)

    fun paint(cell: Int) {
        val row = cell / s.size; val col = cell % s.size
        when (mode) {
            EditorMode.ROOMS -> update { st ->
                val regions = setCellInt(st.regions, st.size, row, col, paintRoom)
                val (w, d) = pruneWallEdges(regions, st.size, st.windows, st.doors)
                st.copy(regions = regions, windows = w, doors = d)
            }
            EditorMode.GROUND -> update { st ->
                val cur = st.ground.getOrElse(cell) { 0 }
                val next = if (paintObj != 0 && cur == paintObj) 0 else paintObj
                st.copy(ground = setCellInt(st.ground, st.size, row, col, next))
            }
            EditorMode.TOP -> update { st ->
                val cur = st.top.getOrElse(cell) { 0 }
                val next = if (paintObj != 0 && cur == paintObj) 0 else paintObj
                st.copy(top = setCellInt(st.top, st.size, row, col, next))
            }
            else -> {}
        }
    }

    fun paintEdge(cell: Int, fx: Float, fy: Float) {
        val row = cell / s.size; val col = cell % s.size
        when (mode) {
            EditorMode.WINDOW -> update { it.copy(windows = toggleWallEdgeAt(it.windows, row, col, fx, fy)) }
            EditorMode.DOOR -> update { it.copy(doors = toggleWallEdgeAt(it.doors, row, col, fx, fy)) }
            else -> {}
        }
    }

    val boardReady = remember(s) { editorBoardReady(s) }

    fun runCheck() {
        if (!boardReady) {
            banner = TextBanner(context.getString(R.string.murdoku_editor_need_board))
            return
        }
        scope.launch {
            val r = withContext(Dispatchers.Default) {
                runCatching { checkEditorLevel(build("editor-check"), EDITOR_CHECK_BUDGET) }.getOrNull()
            }
            banner = if (r != null) CheckBanner(r)
            else TextBanner(context.getString(R.string.murdoku_editor_result_error))
        }
    }

    fun play() {
        val level = runCatching { build(levelId()) }.getOrNull()
        if (level == null || runCatching { level.toState() }.isFailure) {
            banner = TextBanner(context.getString(R.string.murdoku_editor_result_error))
            return
        }
        onPlay(level)
    }

    fun openSave() {
        if (!boardReady) {
            banner = TextBanner(context.getString(R.string.murdoku_editor_need_board))
            return
        }
        scope.launch {
            val warn = withContext(Dispatchers.Default) {
                runCatching { checkEditorLevel(build("editor-check"), EDITOR_CHECK_BUDGET).kind }.getOrNull()
            }
            saveWarn = warn
            showSave = true
        }
    }

    fun keep() {
        val custom = CustomLevelJson(id = levelId().removePrefix("editor-"), title = name.trim().ifBlank { "Eigenes Level" }, difficulty = difficulty, state = s)
        CustomLevelStore.save(context, custom)
        showSave = false
        onLevelsChanged()
        banner = TextBanner(context.getString(R.string.murdoku_editor_result_saved))
    }

    fun export() {
        val custom = CustomLevelJson(id = levelId().removePrefix("editor-"), title = name.trim().ifBlank { "Eigenes Level" }, difficulty = difficulty, state = s)
        val text = json.encodeToString(CustomLevelJson.serializer(), custom)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_SUBJECT, custom.title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(send, null))
        showSave = false
        banner = TextBanner(context.getString(R.string.murdoku_editor_result_exported))
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.use { it.bufferedReader().readText() } }.getOrNull()
            }
            val parsed = text?.let { runCatching { CustomLevelStore.parse(it) }.getOrNull() }
            if (parsed != null) {
                state = parsed.state
                name = parsed.title
                difficulty = parsed.difficulty
                banner = TextBanner(context.getString(R.string.murdoku_editor_result_loaded))
            } else {
                banner = TextBanner(context.getString(R.string.murdoku_editor_result_error))
            }
        }
    }

    val activeLayer = if (mode == EditorMode.WINDOW || mode == EditorMode.DOOR) EditorMode.TOP else mode

    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Kopf: Zurück + Titel + Import
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.murdoku_back), tint = colors.title)
            }
            Text(
                stringResource(R.string.murdoku_editor_title),
                fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = colors.title,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json")) }) {
                Text(stringResource(R.string.murdoku_editor_load), fontSize = 12.sp)
            }
        }

        // Banner
        when (val b = banner) {
            is CheckBanner -> EditorCheckBanner(b.result)
            is TextBanner -> BannerText(b.text)
            null -> {}
        }

        // Felder: Name, Setting, Schwierigkeit, Größe
        OutlinedTextField(
            value = name, onValueChange = { name = it.take(40) },
            label = { Text(stringResource(R.string.murdoku_editor_name)) },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            EditorDropdown(
                label = stringResource(R.string.murdoku_editor_theme),
                value = themeId,
                options = MurdokuThemes.ALL.map { it.id to themeTitle(it.id, it.displayName) },
                onSelect = { id ->
                    themeId = id
                    val theme = MurdokuThemes.byId(id)
                    update { st -> st.copy(
                        roomNames = List(ROOM_SLOTS) { i -> theme.rooms.getOrElse(i) { st.roomNames.getOrElse(i) { "Raum ${i + 1}" } } },
                        outdoorSlots = theme.rooms.withIndex().filter { (_, rn) -> rn in theme.outdoor }.map { it.index }.toSet()
                    ) }
                },
                modifier = Modifier.weight(1f)
            )
            EditorDropdown(
                label = stringResource(R.string.dialog_difficulty),
                value = difficulty,
                options = listOf("easy" to stringResource(R.string.diff_easy), "medium" to stringResource(R.string.diff_medium), "hard" to stringResource(R.string.diff_hard)),
                onSelect = { difficulty = it },
                modifier = Modifier.weight(1f)
            )
            EditorDropdown(
                label = stringResource(R.string.murdoku_editor_size),
                value = s.size,
                options = (EDITOR_MIN_SIZE..EDITOR_MAX_SIZE).map { it to "${it}×$it" },
                onSelect = { size ->
                    val theme = MurdokuThemes.byId(themeId)
                    state = emptyEditorState(size, theme.rooms).copy(
                        outdoorSlots = theme.rooms.withIndex().filter { (_, rn) -> rn in theme.outdoor }.map { it.index }.toSet()
                    )
                },
                modifier = Modifier.weight(1f)
            )
        }

        // Ebenen-Tabs
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            EDITOR_LAYERS.forEach { layer ->
                FilterChip(
                    selected = activeLayer == layer,
                    onClick = {
                        mode = layer
                        if (layer == EditorMode.GROUND && paintObj == 0) paintObj = groundObjectTypes().first()
                        if (layer == EditorMode.TOP && paintObj == 0) paintObj = occupiableObjectTypes().firstOrNull() ?: 0
                    },
                    label = { Text(stringResource(editorLayerLabel(layer)), fontSize = 13.sp) }
                )
            }
        }
        if (mode == EditorMode.WINDOW) Text(stringResource(R.string.murdoku_editor_window_hint), fontSize = 12.sp, color = colors.info)
        if (mode == EditorMode.DOOR) Text(stringResource(R.string.murdoku_editor_door_hint), fontSize = 12.sp, color = colors.info)

        // Brett
        EditorBoard(
            state = s,
            mode = mode,
            onPaintCell = ::paint,
            onToggleEdge = ::paintEdge
        )

        // Palette zur aktiven Ebene
        EditorPalette(
            state = s,
            activeLayer = activeLayer,
            mode = mode,
            paintRoom = paintRoom,
            paintObj = paintObj,
            onPaintRoom = { paintRoom = it },
            onPaintObj = { paintObj = it },
            onMode = { mode = it },
            onBoardClues = { update { st -> st.copy(boardClues = it) } }
        )

        // Verdächtige + Opfer
        EditorPeople(
            state = s,
            selectedPerson = selectedPerson,
            onSelect = { selectedPerson = it },
            onChange = { person, sus -> update { st -> st.copy(suspects = st.suspects.map { if (it.person == person) sus else it }) } },
            onVictim = { v -> update { it.copy(victim = v) } }
        )

        // Aktionen
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = ::runCheck, enabled = boardReady, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.murdoku_editor_check), fontSize = 13.sp)
            }
            OutlinedButton(onClick = ::play, enabled = boardReady, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.murdoku_editor_play), fontSize = 13.sp)
            }
            Button(onClick = ::openSave, enabled = boardReady, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.murdoku_editor_save), fontSize = 13.sp)
            }
        }
    }

    if (showSave) {
        SaveDialog(
            name = name,
            onName = { name = it },
            difficulty = difficulty,
            onDifficulty = { difficulty = it },
            warn = saveWarn,
            onKeep = ::keep,
            onExport = ::export,
            onDismiss = { showSave = false }
        )
    }
}

@Composable
private fun BannerText(text: String) {
    val colors = LocalSudokuColors.current
    Text(text, fontSize = 13.sp, color = colors.info, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp))
}

@Composable
private fun EditorCheckBanner(result: EditorCheckResult) {
    val colors = LocalSudokuColors.current
    val text = when (result.kind) {
        EditorCheckKind.OK -> {
            val base = if (result.culpritPerson >= 0) stringResource(R.string.murdoku_editor_result_ok, result.culpritName)
            else stringResource(R.string.murdoku_editor_result_ok_nomurderer)
            val logic = if (result.pure == true) stringResource(R.string.murdoku_editor_logic_pure)
            else stringResource(R.string.murdoku_editor_logic_contradiction)
            val cov = stringResource(R.string.murdoku_editor_coverage, result.coveragePercent, result.breadthPercent)
            "$base · $logic · $cov"
        }
        EditorCheckKind.MULTI -> stringResource(R.string.murdoku_editor_result_multi)
        EditorCheckKind.NONE -> stringResource(R.string.murdoku_editor_result_none)
        EditorCheckKind.ABORTED -> stringResource(R.string.murdoku_editor_result_aborted)
        EditorCheckKind.ERROR -> stringResource(R.string.murdoku_editor_result_error)
    }
    Text(text, fontSize = 13.sp, color = colors.info, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SaveDialog(
    name: String,
    onName: (String) -> Unit,
    difficulty: String,
    onDifficulty: (String) -> Unit,
    warn: EditorCheckKind?,
    onKeep: () -> Unit,
    onExport: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.murdoku_editor_save_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { onName(it.take(40)) },
                    label = { Text(stringResource(R.string.murdoku_editor_name)) },
                    singleLine = true, modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("easy" to R.string.diff_easy, "medium" to R.string.diff_medium, "hard" to R.string.diff_hard).forEach { (d, res) ->
                        FilterChip(selected = difficulty == d, onClick = { onDifficulty(d) }, label = { Text(stringResource(res), fontSize = 12.sp) })
                    }
                }
                Text(stringResource(R.string.murdoku_editor_save_hint), fontSize = 12.sp)
                if (warn != null && warn != EditorCheckKind.OK) {
                    val warnText = when (warn) {
                        EditorCheckKind.MULTI -> stringResource(R.string.murdoku_editor_result_multi)
                        EditorCheckKind.NONE -> stringResource(R.string.murdoku_editor_result_none)
                        EditorCheckKind.ABORTED -> stringResource(R.string.murdoku_editor_result_aborted)
                        else -> stringResource(R.string.murdoku_editor_result_error)
                    }
                    Text("⚠ $warnText", fontSize = 12.sp, color = Color(0xFFCF463C))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onKeep) { Text(stringResource(R.string.murdoku_editor_save_keep)) }
        },
        dismissButton = {
            Column {
                TextButton(onClick = onExport) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.murdoku_editor_save_export))
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.murdoku_dialog_close)) }
            }
        }
    )
}

/* ---------- Palette ---------- */

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorPalette(
    state: EditorState,
    activeLayer: EditorMode,
    mode: EditorMode,
    paintRoom: Int,
    paintObj: Int,
    onPaintRoom: (Int) -> Unit,
    onPaintObj: (Int) -> Unit,
    onMode: (EditorMode) -> Unit,
    onBoardClues: (List<MurdokuClue>) -> Unit
) {
    val colors = LocalSudokuColors.current
    when (activeLayer) {
        EditorMode.ROOMS -> {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(ROOM_SLOTS) { i ->
                    FilterChip(
                        selected = paintRoom == i,
                        onClick = { onPaintRoom(i) },
                        label = { Text(localizedRoomName(state.roomNames.getOrElse(i) { "Raum ${i + 1}" }), fontSize = 12.sp) },
                        leadingIcon = {
                            Box(Modifier.size(14.dp).background(Color(ROOM_COLORS[i % ROOM_COLORS.size])))
                        }
                    )
                }
                // Void malen (Referenz: editor.roomEmpty / VOID_ROOM): Zelle ohne Raum.
                FilterChip(
                    selected = paintRoom == VOID_REGION,
                    onClick = { onPaintRoom(VOID_REGION) },
                    label = { Text(stringResource(R.string.murdoku_editor_room_void), fontSize = 12.sp) },
                    leadingIcon = {
                        Box(Modifier.size(14.dp).background(Color(0xFF191722)))
                    }
                )
            }
        }
        EditorMode.GROUND -> {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                groundObjectTypes().forEach { t ->
                    ObjectChip(type = t, selected = paintObj == t, onClick = { onPaintObj(t) })
                }
                FilterChip(selected = paintObj == 0, onClick = { onPaintObj(0) }, label = { Text(stringResource(R.string.murdoku_editor_erase), fontSize = 12.sp) })
            }
        }
        EditorMode.TOP -> {
            val walkable = occupiableObjectTypes()
            val all = allObjectTypes()
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.murdoku_editor_group_walkable), fontSize = 12.sp, color = colors.info)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    all.filter { it in walkable }.forEach { t -> ObjectChip(t, mode == EditorMode.TOP && paintObj == t) { onPaintObj(t); onMode(EditorMode.TOP) } }
                }
                Text(stringResource(R.string.murdoku_editor_group_blocking), fontSize = 12.sp, color = colors.info)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    all.filter { it !in walkable }.forEach { t -> ObjectChip(t, mode == EditorMode.TOP && paintObj == t) { onPaintObj(t); onMode(EditorMode.TOP) } }
                    FilterChip(selected = mode == EditorMode.TOP && paintObj == 0, onClick = { onPaintObj(0); onMode(EditorMode.TOP) },
                        label = { Text(stringResource(R.string.murdoku_editor_erase), fontSize = 12.sp) })
                }
                Text(stringResource(R.string.murdoku_editor_walls), fontSize = 12.sp, color = colors.info)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = mode == EditorMode.WINDOW, onClick = { onMode(EditorMode.WINDOW) },
                        label = { Text(stringResource(R.string.murdoku_obj_window), fontSize = 12.sp) })
                    FilterChip(selected = mode == EditorMode.DOOR, onClick = { onMode(EditorMode.DOOR) },
                        label = { Text(stringResource(R.string.murdoku_obj_door), fontSize = 12.sp) })
                }
            }
        }
        EditorMode.GLOBAL -> BoardClueEditor(state, onBoardClues)
        else -> {}
    }
}

@Composable
private fun ObjectChip(type: Int, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(stringResource(MurdokuObject.entries[type - 1].labelRes), fontSize = 12.sp) }
    )
}

private val BOARD_CLUE_TYPES = listOf(
    MurdokuClueType.PERSONS_ON_OBJECT to R.string.murdoku_editor_bc_count_on_object,
    MurdokuClueType.EMPTY_AREAS to R.string.murdoku_editor_bc_empty_rooms,
    MurdokuClueType.EVERY_AREA_COUNT to R.string.murdoku_editor_bc_every_room
)

@Composable
private fun BoardClueEditor(state: EditorState, onChange: (List<MurdokuClue>) -> Unit) {
    val colors = LocalSudokuColors.current
    val objects = presentObjectTypes(state)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        state.boardClues.forEachIndexed { i, bc ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                EditorDropdown(
                    label = stringResource(R.string.murdoku_editor_clue),
                    value = bc.type,
                    options = BOARD_CLUE_TYPES.map { (t, res) -> t to stringResource(res) },
                    onSelect = { t ->
                        onChange(state.boardClues.mapIndexed { j, c ->
                            if (j != i) c else MurdokuClue(0, t, other = if (t == MurdokuClueType.PERSONS_ON_OBJECT) (objects.firstOrNull() ?: MurdokuObject.TABLE.ordinal + 1) else 0, value = c.value)
                        })
                    },
                    modifier = Modifier.weight(1.2f)
                )
                if (bc.type == MurdokuClueType.PERSONS_ON_OBJECT) {
                    EditorDropdown(
                        label = stringResource(R.string.murdoku_editor_field_object),
                        value = bc.other,
                        options = objects.map { t -> t to stringResource(MurdokuObject.entries[t - 1].labelRes) },
                        onSelect = { t -> onChange(state.boardClues.mapIndexed { j, c -> if (j == i) c.copy(other = t) else c }) },
                        modifier = Modifier.weight(1f)
                    )
                }
                EditorDropdown(
                    label = stringResource(R.string.murdoku_editor_board_clue_count),
                    value = bc.value,
                    options = (0..state.size).map { it to it.toString() },
                    onSelect = { v -> onChange(state.boardClues.mapIndexed { j, c -> if (j == i) c.copy(value = v) else c }) },
                    modifier = Modifier.weight(0.7f)
                )
                IconButton(onClick = { onChange(state.boardClues.filterIndexed { j, _ -> j != i }) }) {
                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.murdoku_editor_remove), tint = colors.info)
                }
            }
        }
        OutlinedButton(onClick = {
            onChange(state.boardClues + MurdokuClue(0, MurdokuClueType.PERSONS_ON_OBJECT, other = objects.firstOrNull() ?: MurdokuObject.TABLE.ordinal + 1, value = 1))
        }) {
            Text(stringResource(R.string.murdoku_editor_add_board_clue), fontSize = 12.sp)
        }
    }
}

/* ---------- Verdächtige & Opfer ---------- */

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorPeople(
    state: EditorState,
    selectedPerson: Int,
    onSelect: (Int) -> Unit,
    onChange: (Int, EditorSuspect) -> Unit,
    onVictim: (EditorVictim) -> Unit
) {
    val colors = LocalSudokuColors.current
    val victimPerson = state.victimPerson
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.murdoku_editor_suspects), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = colors.title)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..state.size).forEach { p ->
                val label = personLabel(p, victimPerson)
                val nm = if (p == victimPerson) state.victim.name else state.suspects.firstOrNull { it.person == p }?.name.orEmpty()
                FilterChip(
                    selected = selectedPerson == p,
                    onClick = { onSelect(p) },
                    label = { Text(if (nm.isNotBlank()) "$label · $nm" else label, fontSize = 12.sp) }
                )
            }
        }
        if (selectedPerson == victimPerson) {
            VictimEditor(state.victim, onVictim)
        } else {
            state.suspects.firstOrNull { it.person == selectedPerson }?.let { sus ->
                SuspectEditor(sus, state, onChange)
            }
        }
    }
}

@Composable
private fun VictimEditor(victim: EditorVictim, onChange: (EditorVictim) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.murdoku_editor_victim), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            value = victim.name, onValueChange = { onChange(victim.copy(name = it.take(40))) },
            label = { Text(stringResource(R.string.murdoku_editor_name_hint)) },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        GenderRow(victim.male) { male -> onChange(victim.copy(male = male)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GenderRow(male: Boolean, onChange: (Boolean) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(selected = male, onClick = { onChange(true) }, label = { Text(stringResource(R.string.murdoku_editor_male), fontSize = 12.sp) })
        FilterChip(selected = !male, onClick = { onChange(false) }, label = { Text(stringResource(R.string.murdoku_editor_female), fontSize = 12.sp) })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SuspectEditor(sus: EditorSuspect, state: EditorState, onChange: (Int, EditorSuspect) -> Unit) {
    val colors = LocalSudokuColors.current
    fun upd(f: (EditorSuspect) -> EditorSuspect) = onChange(sus.person, f(sus))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = sus.name, onValueChange = { v -> upd { x -> x.copy(name = v.take(40)) } },
            label = { Text(stringResource(R.string.murdoku_editor_name_hint)) },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        GenderRow(sus.male) { male -> upd { it.copy(male = male) } }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TraitCheckbox(stringResource(R.string.murdoku_trait_beard), sus.beard) { upd { it.copy(beard = !sus.beard) } }
            TraitCheckbox(stringResource(R.string.murdoku_trait_glasses), sus.glasses) { upd { it.copy(glasses = !sus.glasses) } }
            TraitCheckbox(stringResource(R.string.murdoku_trait_bald), sus.bald) { upd { it.copy(bald = !sus.bald) } }
        }
        EditorDropdown(
            label = stringResource(R.string.murdoku_editor_hair),
            value = sus.hair,
            options = (listOf(0 to stringResource(R.string.murdoku_editor_hair_none)) +
                (1..MurdokuTraits.HAIR_COUNT).map { it to stringResource(hairLabelRes(it)) }),
            onSelect = { v -> upd { x -> x.copy(hair = v) } },
            modifier = Modifier.fillMaxWidth()
        )
        ClueBuilderEditor(sus, state, onChange)
    }
}

@Composable
private fun TraitCheckbox(label: String, checked: Boolean, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = { onClick() })
        Text(label, fontSize = 13.sp)
    }
}

private fun hairLabelRes(hair: Int): Int = when (hair) {
    MurdokuTraits.HAIR_BLOND -> R.string.murdoku_trait_hair_1
    MurdokuTraits.HAIR_BROWN -> R.string.murdoku_trait_hair_2
    MurdokuTraits.HAIR_BLACK -> R.string.murdoku_trait_hair_3
    MurdokuTraits.HAIR_RED -> R.string.murdoku_trait_hair_4
    MurdokuTraits.HAIR_GREY -> R.string.murdoku_trait_hair_5
    else -> R.string.murdoku_trait_hair_6
}

/* ---------- Clue-Builder ---------- */

@Composable
private fun ClueBuilderEditor(sus: EditorSuspect, state: EditorState, onChange: (Int, EditorSuspect) -> Unit) {
    val colors = LocalSudokuColors.current
    val victimPerson = state.victimPerson
    val rooms = usedRegions(state)
    val objects = presentObjectTypes(state)
    val others = (1..state.size).filter { it != sus.person && it != victimPerson }
    val ctx = CondContext(
        rooms = rooms, objects = objects, others = others,
        hasWindows = state.windows.isNotEmpty(), hasDoors = state.doors.isNotEmpty()
    )
    val group = sus.clue
    fun updGroup(g: ClueGroup) = onChange(sus.person, sus.copy(clue = g))

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.murdoku_editor_clue), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = colors.title)
            FilterChip(selected = group.connector == Connector.AND, onClick = { updGroup(group.copy(connector = Connector.AND)) },
                label = { Text(stringResource(R.string.murdoku_editor_connector_and), fontSize = 12.sp) })
            FilterChip(selected = group.connector == Connector.OR, onClick = { updGroup(group.copy(connector = Connector.OR)) },
                label = { Text(stringResource(R.string.murdoku_editor_connector_or), fontSize = 12.sp) })
        }
        group.conditions.forEachIndexed { i, cond ->
            ConditionCard(
                cond = cond,
                ctx = ctx,
                size = state.size,
                victimPerson = victimPerson,
                objects = objects,
                regionLabels = localizedEditorRoomNames(state.roomNames),
                suspect = sus.person,
                onChange = { updGroup(group.copy(conditions = group.conditions.mapIndexed { j, c -> if (j == i) it else c })) },
                onRemove = { updGroup(group.copy(conditions = group.conditions.filterIndexed { j, _ -> j != i })) }
            )
        }
        var addKind by remember { mutableStateOf<CondKind?>(null) }
        EditorDropdown(
            label = stringResource(R.string.murdoku_editor_add_condition),
            value = addKind,
            options = COND_KINDS.map { it to stringResource(condKindLabel(it)) },
            onSelect = { k ->
                updGroup(group.copy(conditions = group.conditions + defaultCondition(k, ctx)))
                addKind = null
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ConditionCard(
    cond: Condition,
    ctx: CondContext,
    size: Int,
    victimPerson: Int,
    objects: List<Int>,
    regionLabels: List<String>,
    suspect: Int,
    onChange: (Condition) -> Unit,
    onRemove: () -> Unit
) {
    val roomNames = regionLabels
    val colors = LocalSudokuColors.current
    var kindMenu by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().background(colors.boardBackground.copy(alpha = 0.4f)).padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            EditorDropdown(
                label = stringResource(R.string.murdoku_editor_clue),
                value = cond.kind,
                options = COND_KINDS.map { it to stringResource(condKindLabel(it)) },
                onSelect = { onChange(cond.copy(kind = it)) },
                modifier = Modifier.weight(1f)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = cond.not, onCheckedChange = { onChange(cond.copy(not = !cond.not)) })
                Text(stringResource(R.string.murdoku_editor_not), fontSize = 12.sp)
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.murdoku_editor_remove), tint = colors.info)
            }
        }
        ConditionFields(cond, ctx, size, victimPerson, regionLabels, onChange)
        // Live-Vorschau des entstehenden Clue-Texts
        condToClue(cond, suspect)?.let { clue ->
            Text(
                stringResource(R.string.murdoku_editor_preview) + " " + clue.asText(size, victimPerson, objects, regionLabels),
                fontSize = 12.sp, color = colors.info
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConditionFields(cond: Condition, ctx: CondContext, size: Int, victimPerson: Int, roomNames: List<String>, onChange: (Condition) -> Unit) {
    val roomOptions = ctx.rooms.map { it to localizedRoomName(roomNames.getOrElse(it) { "Raum ${it + 1}" }) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        when (cond.kind) {
            CondKind.ROOM -> {
                EditorDropdown(stringResource(R.string.murdoku_editor_room_mode), cond.roomMode,
                    listOf(ROOM_MODE_IN to R.string.murdoku_editor_roommode_in, ROOM_MODE_ALONE to R.string.murdoku_editor_roommode_alone,
                        ROOM_MODE_WITH to R.string.murdoku_editor_roommode_with, ROOM_MODE_ON_OBJECT to R.string.murdoku_editor_roommode_on_object)
                        .map { (v, r) -> v to stringResource(r) },
                    { onChange(cond.copy(roomMode = it)) }, Modifier.weight(1f))
                if (cond.roomMode == ROOM_MODE_IN) {
                    EditorDropdown(stringResource(R.string.murdoku_editor_field_room), cond.room, roomOptions, { onChange(cond.copy(room = it)) }, Modifier.weight(1f))
                    CheckChip(stringResource(R.string.murdoku_editor_alone), cond.alone) { onChange(cond.copy(alone = !cond.alone)) }
                }
                if (cond.roomMode == ROOM_MODE_WITH) {
                    EditorDropdown(stringResource(R.string.murdoku_editor_target), cond.roomTarget,
                        listOf(TARGET_PERSON to R.string.murdoku_editor_target_person, TARGET_OBJECT to R.string.murdoku_editor_target_object,
                            TARGET_ATTR to R.string.murdoku_editor_target_attr, TARGET_ANYONE to R.string.murdoku_editor_target_anyone)
                            .map { (v, r) -> v to stringResource(r) },
                        { onChange(cond.copy(roomTarget = it)) }, Modifier.weight(1f))
                    if (cond.roomTarget == TARGET_PERSON) {
                        PersonDropdown(ctx, cond.other, victimPerson, { onChange(cond.copy(other = it)) }, Modifier.weight(1f))
                        CheckChip(stringResource(R.string.murdoku_editor_alone), cond.alone) { onChange(cond.copy(alone = !cond.alone)) }
                    }
                    if (cond.roomTarget == TARGET_OBJECT) {
                        ObjectDropdown(ctx, cond.objectType, { onChange(cond.copy(objectType = it)) }, Modifier.weight(1f))
                        CheckChip(stringResource(R.string.murdoku_editor_alone), cond.alone) { onChange(cond.copy(alone = !cond.alone)) }
                    }
                    if (cond.roomTarget == TARGET_ATTR) {
                        AttrDropdown(cond.attribute, { onChange(cond.copy(attribute = it)) }, Modifier.weight(1f))
                        if (cond.attribute != ATTR_ANY) AttrValueDropdown(cond, { v -> onChange(cond.copy(attrValue = v)) }, Modifier.weight(1f))
                        EditorDropdown(stringResource(R.string.murdoku_editor_quantifier), cond.quantifier,
                            listOf(QUANT_NONE to R.string.murdoku_editor_quant_none, QUANT_SOME to R.string.murdoku_editor_quant_some, QUANT_ALL to R.string.murdoku_editor_quant_all)
                                .map { (v, r) -> v to stringResource(r) },
                            { onChange(cond.copy(quantifier = it)) }, Modifier.weight(1f))
                        if (cond.quantifier == QUANT_SOME) {
                            IntDropdown(stringResource(R.string.murdoku_editor_count), cond.count, 1..3, { onChange(cond.copy(count = it)) }, Modifier.weight(1f))
                            CheckChip(stringResource(R.string.murdoku_editor_exact), cond.exact) { onChange(cond.copy(exact = !cond.exact)) }
                            CheckChip(stringResource(R.string.murdoku_editor_alone), cond.alone) { onChange(cond.copy(alone = !cond.alone)) }
                        }
                    }
                }
                if (cond.roomMode == ROOM_MODE_ON_OBJECT) {
                    EditorDropdown(stringResource(R.string.murdoku_editor_rel), cond.objRel,
                        listOf(REL_ON to R.string.murdoku_editor_rel_on, REL_NEAR to R.string.murdoku_editor_rel_near, REL_CORNER to R.string.murdoku_editor_rel_corner,
                            REL_WALL to R.string.murdoku_editor_rel_wall, REL_WINDOW to R.string.murdoku_editor_rel_window, REL_DOOR to R.string.murdoku_editor_rel_door)
                            .map { (v, r) -> v to stringResource(r) },
                        { onChange(cond.copy(objRel = it)) }, Modifier.weight(1f))
                    if (cond.objRel == REL_ON || cond.objRel == REL_NEAR) {
                        ObjectDropdown(ctx, cond.objectType, { onChange(cond.copy(objectType = it)) }, Modifier.weight(1f))
                    }
                    EditorDropdown(stringResource(R.string.murdoku_editor_target), cond.roomTarget,
                        listOf(TARGET_ANYONE to R.string.murdoku_editor_target_anyone, TARGET_PERSON to R.string.murdoku_editor_target_person, TARGET_ATTR to R.string.murdoku_editor_target_attr)
                            .map { (v, r) -> v to stringResource(r) },
                        { onChange(cond.copy(roomTarget = it)) }, Modifier.weight(1f))
                    if (cond.roomTarget == TARGET_PERSON) PersonDropdown(ctx, cond.other, victimPerson, { onChange(cond.copy(other = it)) }, Modifier.weight(1f))
                    if (cond.roomTarget == TARGET_ATTR) {
                        AttrDropdown(cond.attribute, { onChange(cond.copy(attribute = it)) }, Modifier.weight(1f))
                        if (cond.attribute != ATTR_ANY) AttrValueDropdown(cond, { v -> onChange(cond.copy(attrValue = v)) }, Modifier.weight(1f))
                    }
                }
            }
            CondKind.ALONE_WITH -> {
                PersonDropdown(ctx, cond.other, victimPerson, { onChange(cond.copy(other = it)) }, Modifier.weight(1f))
                AttrDropdown(cond.attribute, { onChange(cond.copy(attribute = it)) }, Modifier.weight(1f))
                if (cond.attribute != ATTR_ANY) AttrValueDropdown(cond, { v -> onChange(cond.copy(attrValue = v)) }, Modifier.weight(1f))
                IntDropdown(stringResource(R.string.murdoku_editor_extras), cond.extraCount, 0..3, { onChange(cond.copy(extraCount = it)) }, Modifier.weight(1f))
                DirDropdown(stringResource(R.string.murdoku_editor_alone_dir), cond.aloneDir, cardinalsOnly = true, { onChange(cond.copy(aloneDir = it)) }, Modifier.weight(1f))
            }
            CondKind.ON_OBJECT -> {
                ObjectDropdown(ctx, cond.objectType, { onChange(cond.copy(objectType = it)) }, Modifier.weight(1f))
                CheckChip(stringResource(R.string.murdoku_editor_unique), cond.unique) { onChange(cond.copy(unique = !cond.unique)) }
            }
            CondKind.NEAR_OBJECT -> {
                ObjectDropdown(ctx, if (cond.objectTypes.isNotEmpty()) cond.objectTypes.first() else cond.objectType, { t ->
                    val list = if (cond.objectTypes.isNotEmpty()) cond.objectTypes else emptyList()
                    onChange(cond.copy(objectType = t, objectTypes = (list + t).distinct()))
                }, Modifier.weight(1f))
                if (cond.objectTypes.size > 1) {
                    val typeNames = cond.objectTypes.map { t -> stringResource(MurdokuObject.entries[t - 1].labelRes) }
                    Text(typeNames.joinToString(", "), fontSize = 11.sp)
                }
                CheckChip(stringResource(R.string.murdoku_editor_unique), cond.unique) { onChange(cond.copy(unique = !cond.unique)) }
            }
            CondKind.SAME_OBJECT -> {
                ObjectDropdown(ctx, cond.objectType, { onChange(cond.copy(objectType = it)) }, Modifier.weight(1f))
                EditorDropdown(stringResource(R.string.murdoku_editor_objtarget), cond.objTarget,
                    listOf(OBJ_TARGET_ANY to R.string.murdoku_editor_objtarget_any, OBJ_TARGET_PERSON to R.string.murdoku_editor_objtarget_person, OBJ_TARGET_ATTR to R.string.murdoku_editor_objtarget_attr)
                        .map { (v, r) -> v to stringResource(r) },
                    { onChange(cond.copy(objTarget = it)) }, Modifier.weight(1f))
                if (cond.objTarget == OBJ_TARGET_PERSON) PersonDropdown(ctx, cond.other, victimPerson, { onChange(cond.copy(other = it)) }, Modifier.weight(1f))
                if (cond.objTarget == OBJ_TARGET_ATTR) {
                    AttrDropdown(cond.attribute, { onChange(cond.copy(attribute = it)) }, Modifier.weight(1f))
                    if (cond.attribute != ATTR_ANY) AttrValueDropdown(cond, { v -> onChange(cond.copy(attrValue = v)) }, Modifier.weight(1f))
                }
                DirDropdown(stringResource(R.string.murdoku_editor_dir), cond.objDir, cardinalsOnly = false, { onChange(cond.copy(objDir = it)) }, Modifier.weight(1f))
            }
            CondKind.SAME_LINE_AS_OBJECT -> {
                ObjectDropdown(ctx, cond.objectType, { onChange(cond.copy(objectType = it)) }, Modifier.weight(1f))
                EditorDropdown(stringResource(R.string.murdoku_editor_line), cond.line,
                    listOf(1 to R.string.murdoku_editor_line_col, 2 to R.string.murdoku_editor_line_row, 3 to R.string.murdoku_editor_line_either)
                        .map { (v, r) -> v to stringResource(r) },
                    { onChange(cond.copy(line = it)) }, Modifier.weight(1f))
                EditorDropdown(stringResource(R.string.murdoku_editor_roomrel), cond.roomRel,
                    listOf(0 to R.string.murdoku_editor_roomrel_any, 1 to R.string.murdoku_editor_roomrel_same, 2 to R.string.murdoku_editor_roomrel_other)
                        .map { (v, r) -> v to stringResource(r) },
                    { onChange(cond.copy(roomRel = it)) }, Modifier.weight(1f))
            }
            CondKind.INOUT -> {
                EditorDropdown(stringResource(R.string.murdoku_editor_side), cond.side,
                    listOf(0 to R.string.murdoku_editor_side_inside, 1 to R.string.murdoku_editor_side_outside).map { (v, r) -> v to stringResource(r) },
                    { onChange(cond.copy(side = it)) }, Modifier.weight(1f))
                CheckChip(stringResource(R.string.murdoku_editor_unique), cond.unique) { onChange(cond.copy(unique = !cond.unique)) }
            }
            CondKind.PORTAL -> {
                EditorDropdown(stringResource(R.string.murdoku_editor_portal), cond.portal,
                    listOf(0 to R.string.murdoku_editor_portal_window, 1 to R.string.murdoku_editor_portal_door).map { (v, r) -> v to stringResource(r) },
                    { onChange(cond.copy(portal = it)) }, Modifier.weight(1f))
                CheckChip(stringResource(R.string.murdoku_editor_unique), cond.unique) { onChange(cond.copy(unique = !cond.unique)) }
            }
            CondKind.LINE -> {
                EditorDropdown(stringResource(R.string.murdoku_editor_axis), cond.axis,
                    listOf(0 to R.string.murdoku_editor_axis_row, 1 to R.string.murdoku_editor_axis_col).map { (v, r) -> v to stringResource(r) },
                    { onChange(cond.copy(axis = it)) }, Modifier.weight(1f))
                IntDropdown(stringResource(R.string.murdoku_editor_count), cond.lineIndex, 0 until size, { onChange(cond.copy(lineIndex = it)) }, Modifier.weight(1f))
            }
            CondKind.BOARD_POS -> {
                EditorDropdown(stringResource(R.string.murdoku_editor_pos), cond.pos,
                    listOf(0 to R.string.murdoku_editor_pos_corner, 1 to R.string.murdoku_editor_pos_wall).map { (v, r) -> v to stringResource(r) },
                    { onChange(cond.copy(pos = it)) }, Modifier.weight(1f))
            }
            CondKind.DIRECTION -> {
                EditorDropdown(stringResource(R.string.murdoku_editor_dirtarget), cond.dirTarget,
                    listOf(DIR_TARGET_PERSON to R.string.murdoku_editor_dirtarget_person, DIR_TARGET_OBJECT to R.string.murdoku_editor_dirtarget_object, DIR_TARGET_ATTR to R.string.murdoku_editor_dirtarget_attr)
                        .map { (v, r) -> v to stringResource(r) },
                    { onChange(cond.copy(dirTarget = it)) }, Modifier.weight(1f))
                DirDropdown(stringResource(R.string.murdoku_editor_dir), cond.dir, cardinalsOnly = cond.kind == CondKind.OFFSET, { onChange(cond.copy(dir = it)) }, Modifier.weight(1f))
                if (cond.dirTarget == DIR_TARGET_PERSON) PersonDropdown(ctx, cond.other, victimPerson, { onChange(cond.copy(other = it)) }, Modifier.weight(1f))
                if (cond.dirTarget == DIR_TARGET_OBJECT) {
                    ObjectDropdown(ctx, cond.objectType, { onChange(cond.copy(objectType = it)) }, Modifier.weight(1f))
                    EditorDropdown(stringResource(R.string.murdoku_editor_roomrel), cond.roomRel,
                        listOf(0 to R.string.murdoku_editor_roomrel_any, 1 to R.string.murdoku_editor_roomrel_same, 2 to R.string.murdoku_editor_roomrel_other)
                            .map { (v, r) -> v to stringResource(r) },
                        { onChange(cond.copy(roomRel = it)) }, Modifier.weight(1f))
                    EditorDropdown(stringResource(R.string.murdoku_editor_quantifier), cond.quantifier,
                        listOf(QUANT_SOME to R.string.murdoku_editor_quant_some, QUANT_ALL to R.string.murdoku_editor_quant_all).map { (v, r) -> v to stringResource(r) },
                        { onChange(cond.copy(quantifier = it)) }, Modifier.weight(1f))
                }
                if (cond.dirTarget == DIR_TARGET_ATTR) {
                    AttrDropdown(cond.attribute, { onChange(cond.copy(attribute = it)) }, Modifier.weight(1f))
                    if (cond.attribute != ATTR_ANY) AttrValueDropdown(cond, { v -> onChange(cond.copy(attrValue = v)) }, Modifier.weight(1f))
                    EditorDropdown(stringResource(R.string.murdoku_editor_quantifier), cond.quantifier,
                        listOf(QUANT_SOME to R.string.murdoku_editor_quant_some, QUANT_ALL to R.string.murdoku_editor_quant_all).map { (v, r) -> v to stringResource(r) },
                        { onChange(cond.copy(quantifier = it)) }, Modifier.weight(1f))
                }
            }
            CondKind.OFFSET -> {
                PersonDropdown(ctx, cond.other, victimPerson, { onChange(cond.copy(other = it)) }, Modifier.weight(1f))
                DirDropdown(stringResource(R.string.murdoku_editor_dir), cond.dir, cardinalsOnly = true, { onChange(cond.copy(dir = it)) }, Modifier.weight(1f))
                IntDropdown(stringResource(R.string.murdoku_editor_dist), cond.dist, 1..3, { onChange(cond.copy(dist = it)) }, Modifier.weight(1f))
            }
            CondKind.INSIDE_XOR -> PersonDropdown(ctx, cond.other, victimPerson, { onChange(cond.copy(other = it)) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun PersonDropdown(ctx: CondContext, value: Int, victimPerson: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    EditorDropdown(
        label = stringResource(R.string.murdoku_editor_field_person),
        value = value,
        options = ctx.others.map { it to personLabel(it, victimPerson) },
        onSelect = onSelect,
        modifier = modifier
    )
}

@Composable
private fun ObjectDropdown(ctx: CondContext, value: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    EditorDropdown(
        label = stringResource(R.string.murdoku_editor_field_object),
        value = value,
        options = ctx.objects.map { it to stringResource(MurdokuObject.entries[it - 1].labelRes) },
        onSelect = onSelect,
        modifier = modifier
    )
}

@Composable
private fun AttrDropdown(value: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    EditorDropdown(
        label = stringResource(R.string.murdoku_editor_field_attr),
        value = value,
        options = listOf(ATTR_ANY to stringResource(R.string.murdoku_editor_target_anyone)) +
            ATTR_KINDS.map { it to attrLabel(it) },
        onSelect = onSelect,
        modifier = modifier
    )
}

@Composable
private fun attrLabel(attr: Int): String = when (attr) {
    MurdokuTraits.ATTR_GENDER -> stringResource(R.string.murdoku_editor_attr_gender)
    MurdokuTraits.ATTR_BEARD -> stringResource(R.string.murdoku_trait_beard)
    MurdokuTraits.ATTR_GLASSES -> stringResource(R.string.murdoku_trait_glasses)
    MurdokuTraits.ATTR_BALD -> stringResource(R.string.murdoku_trait_bald)
    else -> stringResource(R.string.murdoku_editor_hair)
}

@Composable
private fun AttrValueDropdown(cond: Condition, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val values = attrValues(cond.attribute)
    if (values.size <= 1) return
    EditorDropdown(
        label = stringResource(R.string.murdoku_editor_field_value),
        value = cond.attrValue,
        options = values.map { v ->
            v to if (cond.attribute == MurdokuTraits.ATTR_GENDER) {
                stringResource(if (v == MurdokuTraits.GENDER_M) R.string.murdoku_editor_male else R.string.murdoku_editor_female)
            } else {
                stringResource(hairLabelRes(v))
            }
        },
        onSelect = onSelect,
        modifier = modifier
    )
}

private val DIR_LABELS = listOf(
    R.string.murdoku_dir_north, R.string.murdoku_dir_east, R.string.murdoku_dir_south, R.string.murdoku_dir_west,
    R.string.murdoku_dir_northeast, R.string.murdoku_dir_southeast, R.string.murdoku_dir_southwest, R.string.murdoku_dir_northwest
)

@Composable
private fun DirDropdown(label: String, value: Int, cardinalsOnly: Boolean, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val dirs = if (cardinalsOnly) listOf(-1) + (0..3) else listOf(-1) + (0..7)
    EditorDropdown(
        label = label,
        value = value,
        options = dirs.map { d ->
            d to (if (d < 0) stringResource(R.string.murdoku_editor_dir_none) else stringResource(DIR_LABELS[d]))
        },
        onSelect = onSelect,
        modifier = modifier
    )
}

@Composable
private fun IntDropdown(label: String, value: Int, range: IntRange, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    EditorDropdown(
        label = label,
        value = value,
        options = range.map { it to (it + 1).toString() },
        onSelect = onSelect,
        modifier = modifier
    )
}

@Composable
private fun CheckChip(label: String, checked: Boolean, onClick: () -> Unit) {
    FilterChip(selected = checked, onClick = onClick, label = { Text(label, fontSize = 12.sp) })
}

/* ---------- Dropdown & Labels ---------- */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> EditorDropdown(
    label: String,
    value: T?,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val current = options.firstOrNull { it.first == value }?.second ?: options.firstOrNull()?.second ?: ""
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }, modifier = modifier) {
        OutlinedTextField(
            value = current,
            onValueChange = {},
            readOnly = true,
            label = { Text(label, fontSize = 11.sp) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 12.sp),
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, true).fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (v, l) ->
                DropdownMenuItem(
                    text = { Text(l, fontSize = 13.sp) },
                    onClick = { onSelect(v); expanded = false }
                )
            }
        }
    }
}

private fun editorLayerLabel(layer: EditorMode): Int = when (layer) {
    EditorMode.ROOMS -> R.string.murdoku_editor_mode_rooms
    EditorMode.GROUND -> R.string.murdoku_editor_mode_ground
    EditorMode.TOP -> R.string.murdoku_editor_mode_top
    EditorMode.GLOBAL -> R.string.murdoku_editor_mode_global
    EditorMode.WINDOW -> R.string.murdoku_obj_window
    EditorMode.DOOR -> R.string.murdoku_obj_door
}

private fun condKindLabel(kind: CondKind): Int = when (kind) {
    CondKind.ROOM -> R.string.murdoku_editor_cond_room
    CondKind.ALONE_WITH -> R.string.murdoku_editor_cond_alone_with
    CondKind.ON_OBJECT -> R.string.murdoku_editor_cond_on_object
    CondKind.NEAR_OBJECT -> R.string.murdoku_editor_cond_near_object
    CondKind.SAME_OBJECT -> R.string.murdoku_editor_cond_same_object
    CondKind.SAME_LINE_AS_OBJECT -> R.string.murdoku_editor_cond_same_line
    CondKind.INOUT -> R.string.murdoku_editor_cond_inout
    CondKind.PORTAL -> R.string.murdoku_editor_cond_portal
    CondKind.LINE -> R.string.murdoku_editor_cond_line
    CondKind.BOARD_POS -> R.string.murdoku_editor_cond_board_pos
    CondKind.DIRECTION -> R.string.murdoku_editor_cond_direction
    CondKind.OFFSET -> R.string.murdoku_editor_cond_offset
    CondKind.INSIDE_XOR -> R.string.murdoku_editor_cond_inside_xor
}
