package dev.rackleff.gym

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightFullscreenModal
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightScrollView
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextField
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import dev.rackleff.gym.core.Lift
import dev.rackleff.gym.core.LoadUnit
import dev.rackleff.gym.core.formatDuration
import dev.rackleff.gym.core.parseLift

internal sealed interface SetChange {
    data class Save(val lift: Lift) : SetChange
    data object Delete : SetChange
}

internal class SetEditorScreen(
    activity: SealedLightActivity,
    private val number: Int,
    initial: Lift?,
    defaultUnit: LoadUnit,
) : SimpleLightScreen<SetChange>(activity) {
    // The SDK's embedded keyboard pushes a screen. Keep this draft across its navigation.
    private var unit by mutableStateOf(initial?.unit ?: defaultUnit)
    private var weight by mutableStateOf(initial?.weight.orEmpty())
    private var reps by mutableStateOf(initial?.reps?.toString().orEmpty())
    private var durationSeconds by mutableStateOf(initial?.durationSeconds)
    private val isNew = initial == null
    private val completed = initial?.completed == true
    private var error by mutableStateOf<String?>(null)

    private fun editNumber(title: String, value: String, update: (String) -> Unit) {
        editText(
            title = title,
            text = value,
            singleLine = true,
            autoCapitalize = false,
            submitLabel = "DONE",
        ) { result ->
            if (result is LightTextEditResult.Submitted) update(result.text.trim())
        }
    }

    private fun editDuration() {
        navigateTo({ DurationEditorScreen(it, durationSeconds) }) { durationSeconds = it.durationSeconds }
    }

    private fun save() {
        val lift = parseLift(weight, unit, reps, completed, durationSeconds)
        if (lift != null) {
            goBack(SetChange.Save(lift))
        } else if (parseLift(weight, unit, "1", completed) == null) {
            error = "Enter a positive weight below 10,000 with up to three decimal places."
        } else if (reps.isBlank()) {
            error = "Enter reps or set a time."
        } else {
            error = "Enter a whole number of reps from 1 to 9,999."
        }
    }

    @Composable
    override fun Content() {
        val colors by LightThemeController.colors.collectAsState()
        LightTheme(colors = colors) {
            error?.let {
                LightFullscreenModal(message = it, onClose = { error = null })
                return@LightTheme
            }
            Column(Modifier.fillMaxSize().background(LightThemeTokens.colors.background)) {
                LightTopBar(
                    leftButton = LightBarButton.LightIcon(LightIcons.BACK, onClick = { goBack() }),
                    center = LightTopBarCenter.Text("Set $number"),
                    modifier = Modifier.padding(bottom = 1f.gridUnitsAsDp()),
                )
                LightScrollView(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(start = 1f.gridUnitsAsDp()),
                ) {
                    // Keep all three fields above SAVE on a weighted set.
                    val labelSpacing = Modifier.padding(top = 0.5f.gridUnitsAsDp())
                    // The Units selector uses the same tap-to-cycle row as Weather settings.
                    Column(
                        Modifier.fillMaxWidth()
                            .lightClickable { unit = LoadUnit.entries[(unit.ordinal + 1) % LoadUnit.entries.size] }
                            .padding(vertical = 0.75f.gridUnitsAsDp()),
                    ) {
                        LightText(text = "Units", variant = LightTextVariant.Detail)
                        LightText(
                            text = if (unit == LoadUnit.BW) "Bodyweight" else unit.label,
                            variant = LightTextVariant.Heading,
                        )
                    }
                    if (unit != LoadUnit.BW) {
                        LightTextField(
                            label = "Weight",
                            labelModifier = labelSpacing,
                            value = weight,
                            placeholder = "",
                            onClick = { editNumber("Weight (${unit.label})", weight) { weight = it } },
                        )
                    }
                    LightTextField(
                        label = "Reps",
                        labelModifier = labelSpacing,
                        value = reps,
                        placeholder = "",
                        onClick = { editNumber("Reps", reps) { reps = it } },
                    )
                    LightTextField(
                        label = "Time",
                        labelModifier = labelSpacing,
                        value = durationSeconds?.let(::formatDuration).orEmpty(),
                        placeholder = "",
                        onClick = ::editDuration,
                    )
                }
                val submit = LightBarButton.Text(text = "SAVE", onClick = ::save)
                LightBottomBar(
                    items = if (isNew) listOf(submit) else listOf(
                        null,
                        submit,
                        LightBarButton.LightIcon(
                            icon = LightIcons.DELETE,
                            onClick = { goBack(SetChange.Delete) },
                            contentDescription = "Delete set",
                        ),
                    ),
                )
            }
        }
    }
}
