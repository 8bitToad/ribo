package app.ribo.foodtracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.viewmodel.compose.viewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: TrackerViewModel = viewModel()
            val appearance by vm.appearance.collectAsState()
            RiboTheme(appearance) {
                val tokens=LocalTokens.current
                SideEffect {
                    val bar=tokens.background.toArgb()
                    enableEdgeToEdge(
                        statusBarStyle=if(tokens.prefs.dark)SystemBarStyle.dark(bar)else SystemBarStyle.light(bar,bar),
                        navigationBarStyle=if(tokens.prefs.dark)SystemBarStyle.dark(bar)else SystemBarStyle.light(bar,bar)
                    )
                }
                TrackerApp(vm)
            }
        }
    }
}
