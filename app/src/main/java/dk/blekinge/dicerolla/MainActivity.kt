// MainActivity.kt
package dk.blekinge.dicerolla

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.activity.ComponentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // From Android 15 an app this recent is laid out edge to edge: its window
        // reaches under the status bar and the on-screen buttons (back / home /
        // recents). Say so out loud, and let the Scaffold below keep the content
        // clear of them.
        enableEdgeToEdge()
        setContent {
            DiceApp()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiceApp() {
    val navController = rememberNavController()
    Scaffold(
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_title)) }) },
        // The content is padded by the system bars, so nothing lands behind the
        // status bar or behind the on-screen navigation buttons at the bottom, and
        // by the keyboard, which is shown automatically while the dice pool field
        // has focus. Union rather than both added: the keyboard inset already
        // reaches past the navigation buttons, so the taller of the two wins.
        contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.ime)
    ) { padding ->
        Navigation(
            navController = navController,
            modifier = Modifier.padding(padding)
        )
    }
}

@Composable
fun Navigation(
    navController: NavHostController,
    modifier: Modifier
) {
    // One ViewModel shared by both screens, so the roll survives the navigation.
    val diceViewModel: DiceViewModel = viewModel()

    NavHost(
        navController = navController,
        startDestination = "home",
        modifier = modifier
    ) {
        composable("home") {
            HomeScreen(
                viewModel = diceViewModel,
                navController = navController
            )
        }
        composable("results") {
            ResultsScreen(
                viewModel = diceViewModel,
                navController = navController
            )
        }
    }
}