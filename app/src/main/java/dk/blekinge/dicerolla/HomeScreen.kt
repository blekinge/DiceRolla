package dk.blekinge.dicerolla

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController

const val DICE_POOL_FIELD_TAG = "dicePoolField"

@Composable
fun HomeScreen(
    viewModel: DiceViewModel = viewModel(),
    navController: NavHostController
) {
    fun roll() {
        val bucket = Bucket.create(dicepool = viewModel.dicePool)
        viewModel.rollBucket(bucket)
        navController.navigate("results")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("Enter Dice Pool Size", style = MaterialTheme.typography.headlineSmall)
        Spacer(modifier = Modifier.height(16.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = viewModel.dicePool.toString(),
                onValueChange = { viewModel.dicePool = it.toIntOrNull() ?: 0 },
                label = { Text("Dice Pool") },
                singleLine = true,
                modifier = Modifier.testTag(DICE_POOL_FIELD_TAG),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                ),
                keyboardActions = KeyboardActions(onDone = { roll() })
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(stringResource(R.string.D6_label), style = MaterialTheme.typography.titleMedium)
        }
        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = { roll() },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.xD6_button))
        }
    }
}
