package com.opentune.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import com.opentune.ui.theme.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The button at the top of a tab's page that opens Settings. */
@Composable
fun AccountButton(
    onClick: () -> Unit,
    /** Inside a glass pill of its own (with other buttons beside it): no glass of its own. */
    plain: Boolean = false,
) {
    if (plain) {
        androidx.compose.foundation.layout.Box(
            Modifier.size(44.dp).clip(CircleShape).clickable(onClickLabel = "Settings", role = androidx.compose.ui.semantics.Role.Button, onClick = onClick),
            contentAlignment = androidx.compose.ui.Alignment.Center,
        ) {
            Icon(Icons.Rounded.Settings, "Settings", Modifier.size(24.dp))
        }
        return
    }
    GlassIconButton(Icons.Rounded.Settings, "Settings", onClick)
}
