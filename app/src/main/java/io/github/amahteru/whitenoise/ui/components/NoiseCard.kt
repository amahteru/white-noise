package io.github.amahteru.whitenoise.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import io.github.amahteru.whitenoise.R
import io.github.amahteru.whitenoise.ui.NoiseStyle

@Composable
fun NoiseCard(style: NoiseStyle, isSelected: Boolean, onClick: () -> Unit) {
    ListItem(
        selected = isSelected,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        leadingContent = {
            Icon(
                painter = painterResource(style.icon),
                contentDescription = null,
                tint =
                    style.tint
                        ?: if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        trailingContent = {
            if (isSelected) {
                Icon(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = stringResource(R.string.noise_selected),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        },
    ) {
        Text(stringResource(style.label))
    }
}
