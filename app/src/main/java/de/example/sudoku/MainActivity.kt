package de.example.sudoku

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewModelScope
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.random.Random

private val android.content.Context.dataStore by preferencesDataStore(name = "sudoku_store")

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        SudokuAppContextHolder.context = applicationContext
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Color(0xFF236B5B),
                    secondary = Color(0xFF6C8F84),
                    background = Color(0xFFF6F8F7),
                    surface = Color.White
                )
            ) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    SudokuApp()
                }
            }
        }
    }
}

enum class Difficulty(val label: String, val clues: Int) {
    EASY("Leicht", 40), MEDIUM("Mittel", 32), HARD("Schwer", 27)
}

data class GameState(
    val puzzle: List<Int> = List(81) { 0 },
    val solution: List<Int> = List(81) { 0 },
    val values: List<Int> = List(81) { 0 },
    val selected: Int = 40,
    val difficulty: Difficulty = Difficulty.EASY,
    val mistakes: Int = 0,
    val hints: Int = 0,
    val elapsedSeconds: Int = 0,
    val completed: Int = 0,
    val totalPlayed: Int = 0,
    val bestSeconds: Int = 0,
    val message: String = "Wähle ein Feld und tippe eine Zahl."
) {
    val finished: Boolean get() = values.indices.all { values[it] == solution[it] }
}

class SudokuViewModel : ViewModel() {
    var state by mutableStateOf(GameState())
        private set

    private val keyGame = stringPreferencesKey("game_json")
    private val keyCompleted = intPreferencesKey("completed")
    private val keyPlayed = intPreferencesKey("played")
    private val keyBest = intPreferencesKey("best")
    private var loaded = false

    init {
        viewModelScope.launch {
            val prefs = SudokuAppContextHolder.context?.dataStore?.data?.first()
            if (prefs != null) {
                val saved = prefs[keyGame]
                state = state.copy(
                    completed = prefs[keyCompleted] ?: 0,
                    totalPlayed = prefs[keyPlayed] ?: 0,
                    bestSeconds = prefs[keyBest] ?: 0
                )
                if (!saved.isNullOrBlank()) {
                    runCatching { decodeGame(saved) }.getOrNull()?.let { state = it.copy(
                        completed = state.completed, totalPlayed = state.totalPlayed,
                        bestSeconds = state.bestSeconds
                    ) }
                } else newGame(Difficulty.EASY, countPlay = false)
            } else newGame(Difficulty.EASY, countPlay = false)
            loaded = true
        }
        viewModelScope.launch {
            while (true) {
                kotlinx.coroutines.delay(1000)
                if (loaded && !state.finished) {
                    state = state.copy(elapsedSeconds = state.elapsedSeconds + 1)
                    save()
                }
            }
        }
    }

    fun newGame(difficulty: Difficulty = state.difficulty, countPlay: Boolean = true) {
        val generated = SudokuGenerator.generate(difficulty.clues)
        state = state.copy(
            puzzle = generated.first,
            solution = generated.second,
            values = generated.first,
            selected = generated.first.indexOfFirst { it == 0 }.let { if (it < 0) 0 else it },
            difficulty = difficulty,
            mistakes = 0, hints = 0, elapsedSeconds = 0,
            totalPlayed = state.totalPlayed + if (countPlay) 1 else 0,
            message = "Neues Rätsel: ${difficulty.label}"
        )
        save()
    }

    fun selectCell(index: Int) {
        state = state.copy(selected = index)
    }

    fun enterNumber(number: Int) {
        val s = state
        val i = s.selected
        if (i !in 0..80 || s.puzzle[i] != 0 || s.finished) return
        val values = s.values.toMutableList()
        values[i] = number
        val wrong = number != 0 && number != s.solution[i]
        val completedNow = values.indices.all { values[it] == s.solution[it] }
        state = s.copy(
            values = values,
            mistakes = s.mistakes + if (wrong) 1 else 0,
            completed = s.completed + if (completedNow && !s.finished) 1 else 0,
            bestSeconds = if (completedNow && (s.bestSeconds == 0 || s.elapsedSeconds < s.bestSeconds))
                s.elapsedSeconds else s.bestSeconds,
            message = when {
                completedNow -> "Geschafft! Sudoku gelöst 🎉"
                wrong -> "Diese Zahl passt nicht zur Lösung."
                else -> "Gut! Weiter so."
            }
        )
        save()
    }

    fun hint() {
        val s = state
        val i = s.selected
        if (i !in 0..80 || s.puzzle[i] != 0 || s.finished) {
            state = s.copy(message = "Wähle zuerst ein leeres Feld.")
            return
        }
        val values = s.values.toMutableList()
        values[i] = s.solution[i]
        val complete = values.indices.all { values[it] == s.solution[it] }
        state = s.copy(
            values = values,
            hints = s.hints + 1,
            completed = s.completed + if (complete && !s.finished) 1 else 0,
            bestSeconds = if (complete && (s.bestSeconds == 0 || s.elapsedSeconds < s.bestSeconds))
                s.elapsedSeconds else s.bestSeconds,
            message = if (complete) "Geschafft! Sudoku gelöst 🎉" else "Hinweis eingesetzt."
        )
        save()
    }

    fun clearCell() = enterNumber(0)

    private fun save() {
        viewModelScope.launch {
            val context = SudokuAppContextHolder.context ?: return@launch
            context.dataStore.edit { p ->
                p[keyGame] = encodeGame(state)
                p[keyCompleted] = state.completed
                p[keyPlayed] = state.totalPlayed
                p[keyBest] = state.bestSeconds
            }
        }
    }

    private fun encodeGame(s: GameState): String = JSONObject().apply {
        put("puzzle", s.puzzle.joinToString(","))
        put("solution", s.solution.joinToString(","))
        put("values", s.values.joinToString(","))
        put("selected", s.selected)
        put("difficulty", s.difficulty.name)
        put("mistakes", s.mistakes)
        put("hints", s.hints)
        put("elapsed", s.elapsedSeconds)
        put("message", s.message)
    }.toString()

    private fun decodeGame(raw: String): GameState {
        val j = JSONObject(raw)
        fun list(k: String) = j.getString(k).split(",").map { it.toInt() }
        return state.copy(
            puzzle = list("puzzle"), solution = list("solution"), values = list("values"),
            selected = j.optInt("selected", 40),
            difficulty = runCatching { Difficulty.valueOf(j.optString("difficulty", "EASY")) }.getOrDefault(Difficulty.EASY),
            mistakes = j.optInt("mistakes"), hints = j.optInt("hints"),
            elapsedSeconds = j.optInt("elapsed"), message = j.optString("message", "")
        )
    }
}

/** Application context holder avoids passing Activity instances into the ViewModel. */
internal object SudokuAppContextHolder {
    var context: android.content.Context? = null
}

@Composable
fun SudokuApp(vm: SudokuViewModel = viewModel()) {
    val s = vm.state
    val context = androidx.compose.ui.platform.LocalContext.current
    SideEffect { SudokuAppContextHolder.context = context.applicationContext }

    var showStats by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Sudoku", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Color(0xFF183D35))
                Text("Ein Moment Ruhe für deinen Kopf", fontSize = 13.sp, color = Color(0xFF66756F))
            }
            OutlinedButton(onClick = { showStats = !showStats }) {
                Text(if (showStats) "Spiel" else "Statistik")
            }
        }

        Spacer(Modifier.height(14.dp))

        if (showStats) {
            StatsPanel(s)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Difficulty.entries.forEach { d ->
                    FilterChip(
                        selected = s.difficulty == d,
                        onClick = { if (s.difficulty != d) vm.newGame(d) },
                        label = { Text(d.label) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                SmallStat("ZEIT", formatTime(s.elapsedSeconds))
                SmallStat("FEHLER", s.mistakes.toString())
                SmallStat("HINWEISE", s.hints.toString())
            }
            Spacer(Modifier.height(10.dp))
            SudokuBoard(s, vm::selectCell)
            Spacer(Modifier.height(12.dp))
            NumberPad(onNumber = vm::enterNumber, onErase = vm::clearCell)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = vm::hint, modifier = Modifier.weight(1f)) {
                    Text("✦ Hinweis")
                }
                Button(onClick = { vm.newGame() }, modifier = Modifier.weight(1f)) {
                    Text("Neues Spiel")
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(s.message, color = if (s.message.contains("nicht")) Color(0xFFB5473C) else Color(0xFF47665C), fontSize = 13.sp)
        }
    }
}

@Composable
private fun SmallStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 10.sp, color = Color(0xFF718079), fontWeight = FontWeight.SemiBold)
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color(0xFF203B33))
    }
}

@Composable
private fun SudokuBoard(s: GameState, onSelect: (Int) -> Unit) {
    val thinColor = Color(0xFF9DB3AA)
    val thickColor = Color(0xFF263A34)

    Box(
        Modifier.fillMaxWidth().aspectRatio(1f)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White)
    ) {
        // Ebene 1: Felder und Zahlen
        Column(Modifier.fillMaxSize()) {
            for (r in 0..8) {
                Row(Modifier.weight(1f)) {
                    for (c in 0..8) {
                        val i = r * 9 + c
                        val selected = i == s.selected
                        val related = i / 9 == s.selected / 9 || i % 9 == s.selected % 9 ||
                            (i / 27 == s.selected / 27 && i % 9 / 3 == s.selected % 9 / 3)
                        val sameNumber = s.values[i] != 0 && s.values[i] == s.values[s.selected]
                        val bg = when {
                            selected -> Color(0xFFBBDCD1)
                            sameNumber -> Color(0xFFCDE8DE)
                            related -> Color(0xFFF0F6F3)
                            else -> Color.White
                        }
                        Box(
                            Modifier.weight(1f).fillMaxHeight()
                                .background(bg)
                                .clickable { onSelect(i) },
                            contentAlignment = Alignment.Center
                        ) {
                            if (s.values[i] != 0) {
                                val isGiven = s.puzzle[i] != 0
                                val wrong = !isGiven && s.values[i] != s.solution[i]
                                Text(
                                    s.values[i].toString(),
                                    fontSize = 19.sp,
                                    fontWeight = if (isGiven) FontWeight.Bold else FontWeight.Medium,
                                    color = when {
                                        wrong -> Color(0xFFB5473C)
                                        isGiven -> Color(0xFF263A34)
                                        else -> Color(0xFF236B5B)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Ebene 2: Gitterlinien (fängt keine Berührungen ab)
        Canvas(Modifier.fillMaxSize()) {
            val thinPx = 1.dp.toPx()
            val thickPx = 2.5.dp.toPx()
            val cell = size.width / 9f

            // Dünne Linien zwischen allen Feldern
            for (k in 1..8) {
                if (k % 3 == 0) continue
                val pos = k * cell
                drawLine(thinColor, Offset(pos, 0f), Offset(pos, size.height), strokeWidth = thinPx)
                drawLine(thinColor, Offset(0f, pos), Offset(size.width, pos), strokeWidth = thinPx)
            }
            // Dicke Linien um die 3x3-Blöcke inkl. Außenrahmen
            for (k in 0..3) {
                val pos = (k * 3 * cell).coerceIn(thickPx / 2, size.width - thickPx / 2)
                drawLine(thickColor, Offset(pos, 0f), Offset(pos, size.height), strokeWidth = thickPx)
                drawLine(thickColor, Offset(0f, pos), Offset(size.width, pos), strokeWidth = thickPx)
            }
        }
    }
}

@Composable
private fun NumberPad(onNumber: (Int) -> Unit, onErase: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        for (row in 0..1) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                for (col in 1..5) {
                    val n = row * 5 + col
                    if (n <= 9) {
                        OutlinedButton(
                            onClick = { onNumber(n) },
                            modifier = Modifier.weight(1f).height(46.dp),
                            contentPadding = PaddingValues(0.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFFD8E4DE))
                        ) { Text(n.toString(), fontSize = 20.sp, fontWeight = FontWeight.SemiBold) }
                    } else {
                        OutlinedButton(
                            onClick = onErase,
                            modifier = Modifier.weight(1f).height(46.dp),
                            contentPadding = PaddingValues(0.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, Color(0xFFD8E4DE))
                        ) { Text("⌫", fontSize = 20.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsPanel(s: GameState) {
    Column(
        Modifier.fillMaxWidth().padding(top = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Deine Statistik", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("Gespielt", s.totalPlayed.toString(), Modifier.weight(1f))
            StatCard("Gelöst", s.completed.toString(), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("Bestzeit", if (s.bestSeconds == 0) "–" else formatTime(s.bestSeconds), Modifier.weight(1f))
            StatCard("Aktuelle Fehler", s.mistakes.toString(), Modifier.weight(1f))
        }
        Text("Die Statistiken werden lokal auf diesem Gerät gespeichert.", color = Color.Gray, fontSize = 13.sp)
    }
}

@Composable
private fun StatCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier, colors = CardDefaults.cardColors(containerColor = Color.White)) {
        Column(Modifier.padding(16.dp)) {
            Text(title, color = Color.Gray, fontSize = 12.sp)
            Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color(0xFF236B5B))
        }
    }
}

private fun formatTime(seconds: Int): String =
    "%02d:%02d".format(seconds / 60, seconds % 60)

private object SudokuGenerator {
    fun generate(clues: Int): Pair<List<Int>, List<Int>> {
        val grid = IntArray(81)
        fill(grid, 0)
        val solution = grid.toList()
        val puzzle = grid.copyOf()
        val indices = (0..80).shuffled()
        var removed = 0
        for (i in indices) {
            if (81 - removed <= clues) break
            val old = puzzle[i]
            puzzle[i] = 0
            if (countSolutions(puzzle.copyOf(), 2) != 1) puzzle[i] = old else removed++
        }
        return puzzle.toList() to solution
    }

    private fun fill(g: IntArray, index: Int): Boolean {
        if (index == 81) return true
        if (g[index] != 0) return fill(g, index + 1)
        val nums = (1..9).shuffled()
        for (n in nums) {
            if (valid(g, index, n)) {
                g[index] = n
                if (fill(g, index + 1)) return true
                g[index] = 0
            }
        }
        return false
    }

    private fun valid(g: IntArray, i: Int, n: Int): Boolean {
        val r = i / 9
        val c = i % 9
        for (k in 0..8) {
            if (g[r * 9 + k] == n || g[k * 9 + c] == n) return false
        }
        val br = r / 3 * 3
        val bc = c / 3 * 3
        for (rr in br until br + 3) for (cc in bc until bc + 3) {
            if (g[rr * 9 + cc] == n) return false
        }
        return true
    }

    private fun countSolutions(g: IntArray, limit: Int): Int {
        var best = -1
        var bestCandidates: List<Int> = emptyList()
        for (i in 0..80) if (g[i] == 0) {
            val candidates = (1..9).filter { valid(g, i, it) }
            if (candidates.isEmpty()) return 0
            if (best == -1 || candidates.size < bestCandidates.size) {
                best = i
                bestCandidates = candidates
                if (candidates.size == 1) break
            }
        }
        if (best == -1) return 1
        var count = 0
        for (n in bestCandidates) {
            g[best] = n
            count += countSolutions(g, limit - count)
            g[best] = 0
            if (count >= limit) return count
        }
        return count
    }
}
