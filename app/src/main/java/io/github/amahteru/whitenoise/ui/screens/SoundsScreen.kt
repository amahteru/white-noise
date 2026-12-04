package io.github.amahteru.whitenoise.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.github.amahteru.whitenoise.domain.NoiseType
import io.github.amahteru.whitenoise.ui.NoiseCategory
import io.github.amahteru.whitenoise.ui.components.NoiseCard
import io.github.amahteru.whitenoise.ui.style
import io.github.amahteru.whitenoise.ui.theme.WhiteNoiseTheme
import io.github.amahteru.whitenoise.ui.theme.spacing

@Composable
fun SoundsScreen(
    innerPadding: PaddingValues,
    currentType: NoiseType,
    noises: List<NoiseType>,
    onTypeSelected: (NoiseType) -> Unit,
) {
    LazyColumn(
        contentPadding =
            PaddingValues(
                start = MaterialTheme.spacing.medium,
                end = MaterialTheme.spacing.medium,
                top = innerPadding.calculateTopPadding() + MaterialTheme.spacing.medium,
                bottom = innerPadding.calculateBottomPadding() + MaterialTheme.spacing.medium,
            ),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(noises) { type ->
            NoiseCard(
                style = type.style,
                isSelected = type == currentType,
                onClick = { onTypeSelected(type) },
            )
        }
    }
}

@Preview(name = "Light", showBackground = true)
@Preview(name = "Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SoundsScreenPreview() {
    WhiteNoiseTheme {
        Surface {
            SoundsScreen(
                innerPadding = PaddingValues(),
                currentType = NoiseType.PINK,
                noises = NoiseCategory.COLOR.types,
                onTypeSelected = {},
            )
        }
    }
}
