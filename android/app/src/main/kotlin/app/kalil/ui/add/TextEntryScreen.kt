package app.kalil.ui.add

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.kalil.R
import app.kalil.core.model.MealSlot

/** "2 eggs and a slice of bread" → AI analysis → review (FR-002). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextEntryScreen(initialSlot: MealSlot?, onBack: () -> Unit, onAnalyze: (String, MealSlot?) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var slot by rememberSaveable { mutableStateOf(initialSlot) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.capture_text)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.cd_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SlotChips(slot, { slot = it })
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(MAX_TEXT) },
                label = { Text(stringResource(R.string.text_hint)) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
            Button(
                onClick = { onAnalyze(text, slot) },
                enabled = text.isNotBlank(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.text_analyze)) }
        }
    }
}

private const val MAX_TEXT = 500
