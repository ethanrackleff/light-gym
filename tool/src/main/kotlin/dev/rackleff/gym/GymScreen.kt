package dev.rackleff.gym

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.thelightphone.sdk.InitialScreen
import com.thelightphone.sdk.LightScreen
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.textentry.LightTextEditResult
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightBottomBar
import com.thelightphone.sdk.ui.LightFullscreenModal
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightScrollView
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightTheme
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import dev.rackleff.gym.core.Exercise
import dev.rackleff.gym.core.LoadUnit
import dev.rackleff.gym.core.Workout
import dev.rackleff.gym.core.cleanExerciseName
import dev.rackleff.gym.core.exerciseNameKey
import dev.rackleff.gym.core.exerciseNames
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val dateFormat = DateTimeFormatter.ofPattern("EEE, MMM d, uuuu", Locale.US)

@InitialScreen
class GymScreen(activity: SealedLightActivity) : LightScreen<Unit, GymViewModel>(activity) {
    override val viewModelClass = GymViewModel::class.java
    override fun createViewModel() = GymViewModel(lightContext.filesDir)
    private val scroll = ScrollState(0)

    private val editor = RowEditor()

    private fun open(workout: Workout) = viewModel.open(workout) {
        navigateTo(screenFactory = { WorkoutScreen(it, viewModel) })
    }

    @Composable
    override fun Content() {
        val model = viewModel
        val buttons = if (model.ready) {
            editor.actions(
                left = calendarButton { navigateTo(screenFactory = { CalendarScreen(it, model) }) },
                right = LightBarButton.LightIcon(LightIcons.ADD, { open(Workout()) }, "Add workout"),
                canEdit = model.workouts.isNotEmpty(),
            )
        } else listOf(LightBarButton.Text("RETRY", enabled = !model.busy, onClick = model::load))
        Page("Gym", model = model, bottom = buttons) {
            when {
                !model.ready -> Message(if (model.busy) "Loading…" else "workouts unavailable")
                model.workouts.isEmpty() -> Message("no workouts added")
                else -> Entries(scroll) {
                    model.workouts.forEach { workout ->
                        val sets = workout.exercises.flatMap { it.sets }
                        val progress = if (sets.isEmpty()) "" else "  (${sets.count { it.completed }}/${sets.size})"
                        val date = workout.day.format(dateFormat)
                        if (editor.editing) {
                            editor.EditRow(
                                workout.id, workout.preview, date + progress, "workout ${workout.preview} on $date",
                                remove = {
                                    confirm(workout.preview, "workout") {
                                        model.delete(workout) {
                                            if (model.workouts.isEmpty()) editor.finish()
                                        }
                                    }
                                },
                                duplicate = { model.duplicate(workout) { editor.copied(it.id) } },
                            )
                        } else Entry(workout.preview, date + progress) { open(workout) }
                    }
                }
            }
        }
    }
}

// The phone's Back button can pop a screen while a file is being saved.
internal abstract class DetailScreen(activity: SealedLightActivity, protected val model: GymViewModel) :
    SimpleLightScreen<Unit>(activity) {
    // The embedded SDK keyboard delivers text just before it pops itself.
    // A hidden screen is still a valid destination until it is destroyed.
    protected var active = true
        private set

    override fun onScreenDestroy() { active = false }

    protected fun appendExercise(raw: String, onSaved: () -> Unit) {
        val name = raw.cleanExerciseName()
        if (name.isBlank() || !active || model.busy) return
        val workout = model.current
        model.save(workout.withExercise(workout.exercises.size, Exercise(name))) {
            if (active) onSaved()
        }
    }
}

internal class WorkoutScreen(activity: SealedLightActivity, model: GymViewModel) : DetailScreen(activity, model) {
    private val scroll = ScrollState(0)
    private val editor = RowEditor()

    private fun title() = edit("Workout title", model.current.title) {
        model.save(model.current.copy(title = it))
    }

    private fun date() {
        navigateTo({ DateEditorScreen(it, model) }) { day ->
            val workout = model.current
            if (day != workout.day) model.save(workout.copy(day = day))
        }
    }

    private fun note() = edit("Workout note", model.current.note, multiline = true) {
        model.save(model.current.copy(note = it))
    }

    private fun exercise(index: Int, firstSet: Boolean = false) {
        // Push both destinations in the same event. The empty exercise must never
        // be drawn for a frame on the way to the first set editor.
        lateinit var detail: ExerciseScreen
        navigateTo(screenFactory = { ExerciseScreen(it, model, index).also { screen -> detail = screen } })
        if (firstSet) detail.addSet()
    }

    private fun addExercise() {
        fun firstSet() = exercise(model.current.exercises.lastIndex, firstSet = true)
        val recent = model.workouts.exerciseNames()
        if (recent.isEmpty()) {
            edit("New exercise", "") { appendExercise(it, ::firstSet) }
        } else {
            navigateTo({ ExercisePicker(it, model, recent) }) { firstSet() }
        }
    }

    @Composable
    override fun Content() {
        val workout = model.current
        val name = workout.title.ifBlank { if (workout.id == 0L) "New workout" else "Workout" }
        Page(
            title = name, model = model,
            back = { if (editor.editing) editor.finish() else goBack() },
            editTitle = if (editor.editing) null else ::title,
            bottom = editor.actions(
                left = LightBarButton.LightIcon(LightIcons.COMPOSE_MESSAGE, ::note, "Workout note"),
                right = LightBarButton.LightIcon(LightIcons.ADD, ::addExercise, "Add exercise"),
                canEdit = workout.exercises.isNotEmpty(),
            ),
        ) {
            Entries(scroll) {
                val dateLabel = workout.day.format(dateFormat)
                if (editor.editing) RowLabel(dateLabel, "", Modifier.fillMaxWidth())
                else Entry(dateLabel, onClick = ::date)
                workout.exercises.forEachIndexed { index, item ->
                    val detail = if (item.sets.isEmpty()) "Add set" else item.summary
                    if (editor.editing) {
                        editor.EditRow(
                            index.toLong(), item.name, detail, "exercise ${item.name}",
                            remove = {
                                confirm(item.name, "exercise") {
                                    model.save(workout.withExercise(index, null))
                                }
                            },
                            duplicate = {
                                model.save(workout.duplicateExercise(index)) { editor.copied(index + 1L) }
                            },
                        )
                    } else {
                        Entry(
                            item.name, detail, checked = if (item.sets.isEmpty()) null else item.completed,
                            checkLabel = "Check all sets for ${item.name}",
                            toggle = {
                                model.save(workout.withExercise(index, item.withCompleted(!item.completed)))
                            },
                        ) { exercise(index) }
                    }
                }
                if (!editor.editing) {
                    if (workout.exercises.isEmpty()) Entry("Add exercise", onClick = ::addExercise)
                    if (workout.note.isNotBlank()) Note(workout.note, ::note)
                }
            }
        }
    }
}

private class ExerciseScreen(
    activity: SealedLightActivity,
    model: GymViewModel,
    private val index: Int,
) : DetailScreen(activity, model) {
    private val scroll = ScrollState(0)
    private val editor = RowEditor()
    private val exercise get() = model.current.exercises[index]

    private fun save(item: Exercise, then: () -> Unit = {}) =
        model.save(model.current.withExercise(index, item), then)

    private fun rename() = edit("Exercise", exercise.name) {
        val name = it.cleanExerciseName()
        if (active && name.isNotBlank()) save(exercise.copy(name = name))
    }

    private fun note() = edit("Exercise note", exercise.note, multiline = true) {
        if (active) save(exercise.copy(note = it))
    }

    fun addSet() = editSet(exercise.sets.size)

    private fun removeSet(position: Int) = confirm(exercise.name, "set") {
        save(exercise.withSet(position, null))
    }

    private fun editSet(position: Int) {
        val sets = exercise.sets
        val unit = sets.lastOrNull()?.unit ?: model.current.lastWeightUnit()
            ?: model.workouts.firstNotNullOfOrNull { it.lastWeightUnit() } ?: LoadUnit.LB
        navigateTo({ SetEditorScreen(it, position + 1, sets.getOrNull(position), unit) }) { change ->
            when (change) {
                is SetChange.Save -> save(exercise.withSet(position, change.lift))
                SetChange.Delete -> removeSet(position)
            }
        }
    }

    @Composable
    override fun Content() {
        val item = model.current.exercises.getOrNull(index) ?: return
        val last = remember(item.name, model.current.day, model.workouts) {
            val key = item.name.exerciseNameKey()
            model.recent().firstOrNull { it.exercise.name.exerciseNameKey() == key }
        }
        Page(
            title = item.name, model = model,
            back = { if (editor.editing) editor.finish() else goBack() },
            editTitle = if (editor.editing) null else ::rename,
            bottom = editor.actions(
                left = LightBarButton.LightIcon(LightIcons.COMPOSE_MESSAGE, ::note, "Exercise note"),
                right = LightBarButton.LightIcon(LightIcons.ADD, ::addSet, "Add set"),
            ),
        ) {
            if (editor.editing && item.sets.isEmpty()) {
                Message("no sets added")
                return@Page
            }
            Entries(scroll) {
                item.sets.forEachIndexed { position, lift ->
                    if (editor.editing) {
                        editor.EditRow(
                            position.toLong(), lift.description, label = "set ${position + 1}",
                            titleLines = 2,
                            remove = { removeSet(position) },
                            duplicate = {
                                save(item.duplicateSet(position)) { editor.copied(position + 1L) }
                            },
                        )
                    } else {
                        Entry(
                            lift.description, checked = lift.completed, checkLabel = "Check set ${position + 1}",
                            titleLines = 2,
                            toggle = { save(item.withSet(position, lift.copy(completed = !lift.completed))) },
                        ) { editSet(position) }
                    }
                }
                if (!editor.editing) {
                    if (item.sets.isEmpty()) Entry("Add set", onClick = ::addSet)
                    if (item.note.isNotBlank()) Note(item.note, ::note)
                    last?.let {
                        LightText(
                            "Last time, ${it.day.format(dateFormat)}", LightTextVariant.Detail,
                            modifier = Modifier.padding(top = 1f.gridUnitsAsDp()),
                        )
                        LightText(it.exercise.summary, LightTextVariant.Copy)
                    }
                }
            }
        }
    }
}

private class ExercisePicker(
    activity: SealedLightActivity,
    model: GymViewModel,
    private val recent: List<String>,
) : DetailScreen(activity, model) {
    private val scroll = ScrollState(0)

    // Keep the picker visible during the write. Light delivers the result synchronously,
    // so dismissing the picker and opening Set 1 happen within the same frame.
    private fun select(name: String) = appendExercise(name) { goBack(Unit) }

    private fun newName() = edit("New exercise", "", save = ::select)

    @Composable
    override fun Content() {
        Page("Add exercise", model = model, back = { goBack() }, bottom = listOf(
            LightBarButton.Text("ADD NEW", onClick = ::newName),
        )) {
            Entries(scroll) {
                recent.forEach { name ->
                    Entry(name) { select(name) }
                }
            }
        }
    }
}

private class ConfirmScreen(activity: SealedLightActivity, private val title: String, private val item: String) :
    SimpleLightScreen<Boolean>(activity) {
    @Composable
    override fun Content() {
        Page(title, back = { goBack(false) }, bottom = listOf(
            LightBarButton.Text("CONFIRM", onClick = { goBack(true) }),
        )) {
            Message("Are you sure you'd like to delete this $item?")
        }
    }
}

private fun SimpleLightScreen<*>.confirm(title: String, item: String, remove: () -> Unit) {
    navigateTo({ ConfirmScreen(it, title, item) }) { confirmed -> if (confirmed) remove() }
}

private fun SimpleLightScreen<*>.edit(
    title: String,
    value: String,
    multiline: Boolean = false,
    save: (String) -> Unit,
) {
    editText(title = title, text = value, singleLine = !multiline, submitLabel = "SAVE") { result ->
        if (result is LightTextEditResult.Submitted) save(if (multiline) result.text else result.text.trim())
    }
}

// Light's Authenticator layout, including its bar spacing, scroll gutter and empty state.
@Composable
internal fun Page(
    title: String,
    model: GymViewModel? = null,
    back: (() -> Unit)? = null,
    editTitle: (() -> Unit)? = null,
    bottom: List<LightBarButton?> = emptyList(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors by LightThemeController.colors.collectAsState()
    LightTheme(colors = colors) {
        model?.error?.let {
            LightFullscreenModal(message = it, onClose = model::dismissError)
            return@LightTheme
        }
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().background(LightThemeTokens.colors.background)) {
                LightTopBar(
                    leftButton = back?.let { LightBarButton.LightIcon(LightIcons.BACK, it) },
                    center = if (title.isBlank()) null else LightTopBarCenter.Text(title, onClick = editTitle),
                    modifier = Modifier.padding(bottom = 1f.gridUnitsAsDp()),
                )
                content()
                if (bottom.isNotEmpty()) LightBottomBar(items = bottom)
            }
            if (model?.busy == true) Box(Modifier.fillMaxSize().lightClickable(hapticsEnabled = false) {})
        }
    }
}

@Composable
internal fun ColumnScope.Message(text: String) {
    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        LightText(
            text, LightTextVariant.Copy, align = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 1f.gridUnitsAsDp()),
        )
    }
}

@Composable
internal fun ColumnScope.Entries(scroll: ScrollState, content: @Composable ColumnScope.() -> Unit) {
    LightScrollView(
        modifier = Modifier.weight(1f).fillMaxWidth().padding(start = 1f.gridUnitsAsDp()),
        scrollState = scroll,
        content = content,
    )
}

@Composable
private fun Note(text: String, edit: () -> Unit) {
    LightText(
        text, LightTextVariant.Copy,
        modifier = Modifier.fillMaxWidth().lightClickable(onClick = edit).padding(vertical = 0.75f.gridUnitsAsDp()),
    )
}

@Composable
internal fun Entry(
    title: String,
    detail: String = "",
    checked: Boolean? = null,
    checkLabel: String = title,
    toggle: (() -> Unit)? = null,
    titleLines: Int = 1,
    onClick: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        RowLabel(title, detail, Modifier.weight(1f).lightClickable(onClick = onClick), titleLines)
        if (checked != null && toggle != null) CompletionButton(checkLabel, checked, toggle)
    }
}
