package com.msi.music.ui.component.compose

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.msi.music.ui.theme.MSiMotion

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ButtonGroup(
    onSelected: (T) -> Unit,
    buttonItems: List<T>,
    buttonStateResolver: (T) -> Boolean,
    modifier: Modifier = Modifier,
    buttonIconResolver: @Composable (T, Boolean) -> Painter? = { _, _ -> null },
    buttonTextResolver: @Composable (T) -> String = { it.toString() },
    buttonContentPadding: PaddingValues = ButtonDefaults.contentPaddingFor(ButtonDefaults.MinHeight),
    enabled: Boolean = true
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        buttonItems.forEachIndexed { index, item ->
            val isChecked = buttonStateResolver(item)
            val buttonWeight by animateFloatAsState(
                targetValue = if (isChecked) 1.5f else 1f,
                animationSpec = MSiMotion.spatialFast(),
                label = "button_group_weight_$index"
            )
            FilledTonalToggleButton(
                enabled = enabled,
                checked = isChecked,
                onCheckedChange = { onSelected(item) },
                contentPadding = buttonContentPadding,
                modifier = Modifier
                    .weight(buttonWeight)
                    .semantics { role = Role.RadioButton },
                shapes =
                    when (index) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        buttonItems.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
            ) {
                buttonIconResolver(item, isChecked)?.let {
                    Icon(
                        painter = it,
                        contentDescription = null,
                        modifier = Modifier.size(ButtonDefaults.IconSize),
                    )
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                }
                Text(
                    text = buttonTextResolver(item),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}