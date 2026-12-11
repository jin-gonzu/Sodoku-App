package de.example.sudoku

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import de.example.sudoku.BuildConfig
import de.example.sudoku.data.GameRepository
import de.example.sudoku.model.AppLanguage
import de.example.sudoku.ui.SudokuApp
import de.example.sudoku.ui.SudokuTheme
import de.example.sudoku.ui.UpdateDialogs
import de.example.sudoku.update.UpdateManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {

    private val viewModel: SudokuViewModel by viewModels { SudokuViewModel.factory(applicationContext) }
    private val murdokuViewModel: MurdokuViewModel by viewModels { MurdokuViewModel.factory(applicationContext) }
    private val updateManager by lazy { UpdateManager(applicationContext, lifecycleScope) }

    /**
     * Deep-Link der Activity (E4, Referenz URL-Hash-Navigation): `murdoku://game/<id>`,
     * `murdoku://tutorial`, `murdoku://generate`, `murdoku://editor`. Als State gehalten,
     * damit SudokuApp ihn (auch bei onNewIntent im laufenden Betrieb) auswerten kann.
     */
    private val deepLink = mutableStateOf<String?>(null)

    private fun readDeepLink(): String? = intent?.data?.toString()

    /**
     * App-Sprache (WP37, D3): eingestellte Sprache als Context-Locale anwenden,
     * bevor irgendwelche Ressourcen aufgelöst werden. Der einmalige blockierende
     * DataStore-Read beim Activity-Start ist bewusst klein gehalten
     * (nur die Spracheinstellung); Umschalten im Betrieb passiert über recreate().
     */
    override fun attachBaseContext(base: Context) {
        val language = runCatching {
            runBlocking { GameRepository.from(base).load().settings.language }
        }.getOrNull() ?: AppLanguage.SYSTEM
        super.attachBaseContext(applyAppLocale(base, language))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        deepLink.value = readDeepLink()
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val updateState by updateManager.state.collectAsStateWithLifecycle()
            // Debug-Builds fragen nicht automatisch nach Updates (manueller Check in den Settings bleibt möglich).
            LaunchedEffect(Unit) { if (!BuildConfig.DEBUG) updateManager.checkForUpdate() }
            SudokuTheme(theme = settings.theme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    SudokuApp(
                        viewModel,
                        murdokuViewModel,
                        updateManager,
                        deepLink = deepLink.value
                    )
                    UpdateDialogs(
                        state = updateState,
                        onDownload = { updateManager.startDownload(it) },
                        onInstall = { updateManager.install(it) },
                        onRetry = { updateManager.checkForUpdate() },
                        onDismiss = { updateManager.dismiss() }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        deepLink.value = readDeepLink()
    }

    override fun onResume() {
        super.onResume()
        // Nach Rückkehr aus den "Unbekannte Quellen"-Settings ggf. Installation anstoßen.
        updateManager.tryInstallPending()
    }

    override fun onStop() {
        // Blockierend: der Write muss durch sein, bevor der Prozess (Swipe away, Herunterfahren)
        // sterben kann. Beide Saves PARALLEL und mit reduziertem Timeout (Issue #40) –
        // Worst Case ~1 s statt ~4 s blockierter Main-Thread.
        // launch auf Dispatchers.IO: saveNowBlocking blockiert seinen Thread
        // (inneres runBlocking). Ohne eigenen Dispatcher würden beide Saves auf
        // dem single-threaded Event-Loop von runBlocking doch sequenziell laufen.
        runBlocking {
            launch(Dispatchers.IO) { viewModel.saveNowBlocking() }
            launch(Dispatchers.IO) { murdokuViewModel.saveNowBlocking() }
        }
        super.onStop()
    }
}
