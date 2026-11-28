package xyz.martelle.poincon.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import xyz.martelle.poincon.R
import xyz.martelle.poincon.settings.AccentPreset

private val PRESET_NAMES = mapOf(
    AccentPreset.TerTeal to R.string.accent_ter_teal,
    AccentPreset.Blue to R.string.accent_blue,
    AccentPreset.Violet to R.string.accent_violet,
    AccentPreset.Raspberry to R.string.accent_raspberry,
    AccentPreset.Orange to R.string.accent_orange,
    AccentPreset.Green to R.string.accent_green,
)

/**
 * The accent, applied as soon as a swatch is tapped so the app behind shows the result.
 * Each swatch shows the color the scheme actually uses as primary, not the raw seed.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccentDialog(current: Int?, onPick: (Int?) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val systemPrimary = (if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)).primary
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.accent_title)) },
        text = {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Swatch(systemPrimary, stringResource(R.string.accent_system), selected = current == null) { onPick(null) }
                AccentPreset.entries.forEach { preset ->
                    Swatch(seededColorScheme(preset.seed, dark).primary, stringResource(PRESET_NAMES.getValue(preset)), selected = current == preset.seed) {
                        onPick(preset.seed)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_done)) } },
    )
}

@Composable
private fun Swatch(color: Color, name: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .width(72.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .size(44.dp)
                .then(if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                .padding(if (selected) 5.dp else 0.dp)
                .clip(CircleShape)
                .background(color),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Text(name, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 2)
    }
}
