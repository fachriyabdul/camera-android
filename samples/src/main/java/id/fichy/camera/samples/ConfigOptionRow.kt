package id.fichy.camera.samples

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun Option(title: String, chips: @Composable () -> Unit) {
    Column {
        Text(title, style = MaterialTheme.typography.labelMedium)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) { chips() }
    }
}

@Composable
internal fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected = selected, onClick = onClick, label = { Text(label) })
}

@Composable
internal fun <T> ChoiceOption(
    title: String,
    choices: List<Pair<String, T>>,
    selected: (T) -> Boolean,
    onSelect: (T) -> Unit,
) {
    Option(title) {
        choices.forEach { (label, value) ->
            Chip(label, selected(value)) { onSelect(value) }
        }
    }
}
