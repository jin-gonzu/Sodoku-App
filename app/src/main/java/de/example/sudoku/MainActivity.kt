package de.example.sudoku

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.example.sudoku.ui.SudokuApp
import de.example.sudoku.ui.SudokuTheme

class MainActivity : ComponentActivity() {

    private val viewModel: SudokuViewModel by viewModels { SudokuViewModel.factory(applicationContext) }
    private val murdokuViewModel: MurdokuViewModel by viewModels { MurdokuViewModel.factory(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            SudokuTheme(theme = settings.theme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    SudokuApp(viewModel, murdokuViewModel)
                }
            }
        }
    }

    override fun onStop() {
        // Blockierend: der Write muss durch sein, bevor der Prozess (Swipe away, Herunterfahren) sterben kann.
        viewModel.saveNowBlocking()
        murdokuViewModel.saveNowBlocking()
        super.onStop()
    }
}
