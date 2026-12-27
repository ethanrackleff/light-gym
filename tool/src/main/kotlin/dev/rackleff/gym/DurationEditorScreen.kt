package dev.rackleff.gym

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightIcon
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import dev.rackleff.gym.core.DurationEntry

/** The Light Phone III Timer's setting layout, with only minutes and seconds. */
internal class DurationEditorScreen(activity: SealedLightActivity, initial: Int?) :
    SimpleLightScreen<DurationEntry>(activity) {
    private var draft by mutableStateOf(DurationEntry(initial ?: 0))

    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            Column(Modifier.fillMaxSize().background(LightThemeTokens.colors.background)) {
                LightTopBar(
                    leftButton = LightBarButton.LightIcon(LightIcons.BACK, onClick = { goBack() }),
                )
                Column(Modifier.weight(1f).fillMaxWidth().padding(vertical = 2f.gridUnitsAsDp())) {
                    TimeRow("MIN", "minutes", draft.minutes, Modifier.weight(1f)) {
                        draft = draft.stepMinutes(it)
                    }
                    TimeRow("SEC", "seconds", draft.seconds, Modifier.weight(1f)) {
                        draft = draft.stepSeconds(it)
                    }
                }
                LightBottomBar(items = listOf(LightBarButton.Text("SET TIME") { goBack(draft) }))
            }
        }
    }
}

@Composable
private fun TimeRow(label: String, unit: String, value: Int, modifier: Modifier, step: (Int) -> Unit) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TimeArrow(false, unit) { step(-1) }
        LightText(
            value.toString(), LightTextVariant.Title, modifier = Modifier.weight(1f),
            align = TextAlign.End, monospace = true, maxLines = 1,
        )
        LightText(
            label, LightTextVariant.Fine, modifier = Modifier.weight(1f).padding(start = 1.25f.gridUnitsAsDp()),
        )
        TimeArrow(true, unit) { step(1) }
    }
}

@Composable
private fun TimeArrow(up: Boolean, unit: String, step: () -> Unit) {
    val currentStep by rememberUpdatedState(step)
    Box(
        modifier = Modifier.width(6f.gridUnitsAsDp()).height(7f.gridUnitsAsDp())
            .pointerInput(Unit) {
                // Keep the SDK tap and haptics. A held arrow repeats until release,
                // consuming that release so the tap handler doesn't add a final step.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var held = false
                    while (true) {
                        val finished = withTimeoutOrNull(if (held) 100L else viewConfiguration.longPressTimeoutMillis) {
                            val upEvent = waitForUpOrCancellation(PointerEventPass.Initial)
                            if (held) upEvent?.consume()
                            true
                        }
                        if (finished == true) break
                        held = true
                        currentStep()
                    }
                }
            }
            .lightClickable(role = Role.Button, onClick = step),
        contentAlignment = Alignment.Center,
    ) {
        // The SDK chevron paths occupy opposite halves of their icon boxes.
        LightIcon(
            if (up) LightIcons.UP else LightIcons.DOWN,
            size = 2.5f,
            modifier = Modifier.offset(y = (if (up) 0.45f else -0.45f).gridUnitsAsDp()),
            contentDescription = if (up) "Increase $unit" else "Decrease $unit",
        )
    }
}
