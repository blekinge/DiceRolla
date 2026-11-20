// MainActivity.kt
package dk.blekinge.dicerolla

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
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
        topBar = { TopAppBar(title = { Text(stringResource(R.string.app_title)) }) }
    ) { padding ->
        Navigation(
            navController = navController,
            // imePadding() keeps content above the on-screen keyboard, which is
            // shown automatically while the dice pool field has focus.
            modifier = Modifier
                .padding(padding)
                .imePadding()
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