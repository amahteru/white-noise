package io.github.amahteru.whitenoise.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import io.github.amahteru.whitenoise.ui.theme.spacing

@Composable
fun SliderSettingRow(
    @DrawableRes icon: Int,
    title: String,
    value: Float,
    onValueCommitted: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit = {},
    labels: List<String> = emptyList(),
    steps: Int = 0
) {
    var draft by remember(value) { mutableFloatStateOf(value) }
    ListItem(
        headlineContent = { Text(title) },
        leadingContent = { Icon(painter = painterResource(icon), contentDescription = null) },
        supportingContent = {
            Column(modifier = Modifier.padding(top = MaterialTheme.spacing.small)) {
                Slider(
                    value = draft,
                    onValueChange = {
                        draft = it
                        onValueChange(it)
                    },
                    onValueChangeFinished = { onValueCommitted(draft) },
                    valueRange = valueRange,
                    steps = steps,
                    modifier = Modifier.fillMaxWidth()
                )
                if (labels.isNotEmpty()) {
                    Row(
                        modifier =
                            Modifier.fillMaxWidth()
                                .padding(horizontal = MaterialTheme.spacing.small)
                    ) {
                        labels.forEachIndexed { index, label ->
                            Text(
                                text = label,
                                modifier = Modifier.weight(1f),
                                textAlign =
                                    when (index) {
                                        0 -> TextAlign.Start
                                        labels.lastIndex -> TextAlign.End
                                        else -> TextAlign.Center
                                    },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    )
}
