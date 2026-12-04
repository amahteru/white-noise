package io.github.amahteru.whitenoise.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource

@Composable
fun SwitchSettingRow(
    @DrawableRes icon: Int,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    summary: String? = null,
) {
    ListItem(
        checked = checked,
        onCheckedChange = onCheckedChange,
        supportingContent = summary?.let { { Text(it) } },
        leadingContent = { Icon(painterResource(icon), contentDescription = null) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        colors = unhighlightedColors(),
    ) {
        Text(title)
    }
}

@Composable
private fun unhighlightedColors(): ListItemColors {
    val colors = ListItemDefaults.colors()
    return colors.copy(
        selectedContainerColor = colors.containerColor,
        selectedContentColor = colors.contentColor,
        selectedLeadingContentColor = colors.leadingContentColor,
        selectedTrailingContentColor = colors.trailingContentColor,
        selectedOverlineContentColor = colors.overlineContentColor,
        selectedSupportingContentColor = colors.supportingContentColor,
    )
}
