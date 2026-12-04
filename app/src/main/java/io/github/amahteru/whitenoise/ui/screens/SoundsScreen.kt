package io.github.amahteru.whitenoise.ui.screens

import android.content.res.Configuration
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.github.amahteru.whitenoise.domain.NoiseType
import io.github.amahteru.whitenoise.ui.NoiseCategory
import io.github.amahteru.whitenoise.ui.components.NoiseCard
import io.github.amahteru.whitenoise.ui.style
import io.github.amahteru.whitenoise.ui.theme.AppSpacing
import io.github.amahteru.whitenoise.ui.theme.WhiteNoiseTheme

@Composable
fun SoundsScreen(
    innerPadding: PaddingValues,
    currentType: NoiseType,
    noises: List<NoiseType>,
    onTypeSelected: (NoiseType) -> Unit,
    listState: LazyListState = rememberLazyListState(),
) {
    LazyColumn(
        state = listState,
        contentPadding =
            PaddingValues(
                start = AppSpacing.lg,
                end = AppSpacing.lg,
                top = innerPadding.calculateTopPadding() + AppSpacing.lg,
                bottom = innerPadding.calculateBottomPadding() + AppSpacing.lg,
            ),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.lg),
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
