package io.github.vogeljakob.turnus

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import io.github.vogeljakob.turnus.ui.TurnusScreen
import io.github.vogeljakob.turnus.ui.TurnusTheme
import io.github.vogeljakob.turnus.ui.TurnusViewModel
import io.github.vogeljakob.turnus.widget.WidgetUpdateWorker

class MainActivity : ComponentActivity() {

    private val viewModel: TurnusViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WidgetUpdateWorker.schedule(this)
        setContent {
            TurnusTheme {
                TurnusScreen(viewModel)
            }
        }
    }
}
