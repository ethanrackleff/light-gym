package dev.rackleff.gym

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextOverflow
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcon
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable

/** Owned by the screen so confirmation and keyboard navigation preserve its mode. */
internal class RowEditor {
    var editing by mutableStateOf(false)
        private set
    private var reveal by mutableStateOf<Long?>(null)

    fun finish() {
        editing = false
        reveal = null
    }

    fun copied(key: Long) { reveal = key }

    fun actions(
        left: LightBarButton,
        right: LightBarButton,
        canEdit: Boolean = true,
    ): List<LightBarButton?> {
        if (editing) return listOf(LightBarButton.Text("DONE", onClick = ::finish))
        val edit = if (canEdit) LightBarButton.Text("EDIT", onClick = { editing = true }) else null
        return listOf(left, edit, right)
    }

    @Composable
    fun EditRow(
        rowKey: Long,
        title: String,
        detail: String = "",
        label: String,
        remove: () -> Unit,
        duplicate: () -> Unit,
        titleLines: Int = 1,
    ) {
        val requester = remember { BringIntoViewRequester() }
        if (reveal == rowKey) {
            LaunchedEffect(rowKey) {
                withFrameNanos { }
                requester.bringIntoView()
                if (reveal == rowKey) reveal = null
            }
        }
        Row(
            Modifier.fillMaxWidth().bringIntoViewRequester(requester),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(3.5f.gridUnitsAsDp()).lightClickable(role = Role.Button, onClick = remove),
                contentAlignment = Alignment.CenterStart,
            ) {
                LightIcon(LightIcons.DELETE, contentDescription = "Delete $label")
            }
            RowLabel(title, detail, Modifier.weight(1f), titleLines)
            Box(
                Modifier.size(3.5f.gridUnitsAsDp()).semantics { contentDescription = "Copy $label" }
                    .lightClickable(role = Role.Button, onClick = duplicate),
                contentAlignment = Alignment.CenterEnd,
            ) {
                CopyIcon()
            }
        }
    }
}

@Composable
internal fun RowLabel(title: String, detail: String, modifier: Modifier, titleLines: Int = 1) {
    Column(modifier.padding(vertical = 0.75f.gridUnitsAsDp())) {
        LightText(title, LightTextVariant.Copy, maxLines = titleLines, overflow = TextOverflow.Ellipsis)
        if (detail.isNotBlank()) LightText(detail, LightTextVariant.Detail)
    }
}

@Composable
internal fun CompletionButton(label: String, checked: Boolean, toggle: () -> Unit) {
    val ink = LightThemeTokens.colors.content
    Box(
        Modifier.size(3.5f.gridUnitsAsDp())
            .semantics { contentDescription = label; toggleableState = ToggleableState(checked) }
            .lightClickable(role = Role.Checkbox, onClick = toggle),
        contentAlignment = Alignment.Center,
    ) {
        LightIcon(LightIcons.SELECT_OFF, contentDescription = null)
        if (checked) Canvas(Modifier.size(2f.gridUnitsAsDp())) {
            val u = size.width
            val joint = Offset(u * .43f, u * .65f)
            drawLine(ink, Offset(u * .28f, u * .49f), joint, u * .085f, StrokeCap.Round)
            drawLine(ink, joint, Offset(u * .72f, u * .35f), u * .085f, StrokeCap.Round)
        }
    }
}

// Light SDK 0.4.8 has no duplicate glyph. Use the same two sheets as the preview.
@Composable
private fun CopyIcon() {
    val colors = LightThemeTokens.colors
    Canvas(Modifier.size(2f.gridUnitsAsDp())) {
        val u = size.width
        val sheet = Size(u * .585f, u * .585f)
        val radius = CornerRadius(u * .09f)
        val stroke = Stroke(u * .07f)
        val front = Offset(u * .33f, u * .33f)
        drawRoundRect(colors.content, Offset(u * .08f, u * .08f), sheet, radius, style = stroke)
        drawRoundRect(colors.background, front, sheet, radius)
        drawRoundRect(colors.content, front, sheet, radius, style = stroke)
    }
}
