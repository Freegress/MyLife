package com.mylife.efficiency.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.mylife.efficiency.R
import com.mylife.efficiency.ui.theme.EfficiencyTheme
import com.mylife.efficiency.ui.theme.Ink
import com.mylife.efficiency.ui.theme.LocalHighlight
import com.mylife.efficiency.ui.theme.Paper
import com.mylife.efficiency.ui.theme.Sizes

@Composable
fun AddFab(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = SoftIcons.Add,
    container: Color = LocalHighlight.current,
    content: Color = Ink,
) {
    Box(
        modifier = modifier
            .size(Sizes.fabSize)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(lerp(container, Paper, 0.38f), container),
                ),
            )
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(Sizes.fabSize * 0.46f),
            tint = content,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun AddFabPreview() {
    EfficiencyTheme {
        AddFab(onClick = {}, contentDescription = stringResource(R.string.action_add))
    }
}
