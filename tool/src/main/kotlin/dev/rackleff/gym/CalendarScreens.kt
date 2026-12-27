package dev.rackleff.gym

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import com.thelightphone.sdk.SealedLightActivity
import com.thelightphone.sdk.SimpleLightScreen
import com.thelightphone.sdk.ui.LightBarButton
import com.thelightphone.sdk.ui.LightIcons
import com.thelightphone.sdk.ui.LightText
import com.thelightphone.sdk.ui.LightTextVariant
import com.thelightphone.sdk.ui.LightThemeController
import com.thelightphone.sdk.ui.LightThemeTokens
import com.thelightphone.sdk.ui.LightTopBar
import com.thelightphone.sdk.ui.LightTopBarCenter
import com.thelightphone.sdk.ui.gridUnitsAsDp
import com.thelightphone.sdk.ui.lightClickable
import dev.rackleff.gym.core.DayProgress
import dev.rackleff.gym.core.Workout
import dev.rackleff.gym.core.WorkoutMonth
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val monthFormat = DateTimeFormatter.ofPattern("MMMM uuuu", Locale.US)

@Composable
internal fun calendarButton(open: () -> Unit): LightBarButton {
    val colors by LightThemeController.colors.collectAsState()
    return LightBarButton.Icon(
        painter = remember(colors.content) { CalendarPainter(colors.content) },
        contentDescription = "Workout calendar",
        onClick = open,
    )
}

// Light SDK 0.4.8 has no calendar drawable. Keep the full 2-unit SDK slot,
// with the approved 1.7-unit outline centered inside it.
private class CalendarPainter(private val ink: Color) : Painter() {
    override val intrinsicSize = Size.Unspecified

    override fun DrawScope.onDraw() {
        val u = size.minDimension / 20f
        val stroke = 1.2f * u
        drawRoundRect(
            color = ink,
            topLeft = Offset(2.1f * u, 3.7f * u),
            size = Size(15.8f * u, 14.2f * u),
            cornerRadius = CornerRadius(1.75f * u),
            style = Stroke(stroke),
        )
        drawLine(ink, Offset(2.1f * u, 7.7f * u), Offset(17.9f * u, 7.7f * u), stroke)
        for (x in listOf(6.5f * u, 13.5f * u)) {
            drawLine(ink, Offset(x, 2.1f * u), Offset(x, 5.3f * u), stroke, StrokeCap.Round)
        }
    }
}

internal class CalendarScreen(activity: SealedLightActivity, model: GymViewModel) :
    DetailScreen(activity, model) {
    private var month by mutableStateOf(YearMonth.now())

    private fun open(day: LocalDate) {
        navigateTo(screenFactory = { activity ->
            DayScreen(activity, model, day) { month = YearMonth.from(it) }
        })
    }

    @Composable
    override fun Content() {
        Page("", model = model, back = { goBack() }) {
            MonthCalendar(month, model.workouts, onMonthChange = { month = it }, onDay = ::open)
        }
    }
}

internal class DateEditorScreen(activity: SealedLightActivity, private val model: GymViewModel) :
    SimpleLightScreen<LocalDate>(activity) {
    // Browsing another month must never change the date that SAVE will return.
    private var selectedDay by mutableStateOf(model.current.day)
    private var month by mutableStateOf(YearMonth.from(selectedDay))

    @Composable
    override fun Content() {
        Page(
            title = selectedDay.format(dateFormat),
            model = model,
            back = { goBack() },
            bottom = listOf(LightBarButton.Text("SAVE") { goBack(selectedDay) }),
        ) {
            MonthCalendar(
                month, model.workouts, selectedDay,
                onMonthChange = { month = it },
                onDay = { selectedDay = it },
            )
        }
    }
}

@Composable
private fun ColumnScope.MonthCalendar(
    month: YearMonth,
    workouts: List<Workout>,
    selectedDay: LocalDate? = null,
    onMonthChange: (YearMonth) -> Unit,
    onDay: (LocalDate) -> Unit,
) {
    val calendar = remember(month, workouts) { WorkoutMonth(month, workouts) }
    val today = LocalDate.now()
    val gutter = 0.9f.gridUnitsAsDp()
    Column(
        Modifier.weight(1f).fillMaxWidth().padding(
            start = gutter, end = gutter, top = 0.64f.gridUnitsAsDp(), bottom = 0.38f.gridUnitsAsDp(),
        ),
    ) {
        Row(Modifier.fillMaxWidth().weight(1f)) {
            for (letter in "SMTWTFS") {
                Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    LightText(letter.toString(), LightTextVariant.Fine)
                }
            }
        }
        // Reserve six weeks so dates stay in place when paging through months.
        repeat(6) { week ->
            Row(Modifier.fillMaxWidth().weight(1f)) {
                repeat(7) { column ->
                    val day = calendar.dayAt(week, column)
                    val cell = Modifier.weight(1f).fillMaxHeight()
                    if (day == null) {
                        Spacer(cell)
                    } else {
                        DateCell(
                            day, day == today, calendar.progressOn(day), cell,
                            selectedDay = selectedDay, onDay = onDay,
                        )
                    }
                }
            }
        }
    }
    DateBar(month.atDay(1), monthly = true) { onMonthChange(YearMonth.from(it)) }
}

@Composable
private fun DateCell(
    date: LocalDate,
    today: Boolean,
    progress: DayProgress,
    modifier: Modifier,
    selectedDay: LocalDate?,
    onDay: (LocalDate) -> Unit,
) {
    val colors = LightThemeTokens.colors
    val status = when (progress) {
        DayProgress.EMPTY -> "no workouts"
        DayProgress.PLANNED -> "workout incomplete"
        DayProgress.COMPLETE -> "all workouts complete"
    }
    Box(
        modifier.lightClickable(role = Role.Button) { onDay(date) }
            .clearAndSetSemantics {
                contentDescription = "${date.format(dateFormat)}, $status"
                if (selectedDay != null) selected = date == selectedDay
            },
        contentAlignment = Alignment.Center,
    ) {
        // The picker shares its height with SAVE. Keep full-cell taps and separate the six rows.
        val square = Modifier.size((if (selectedDay == null) 2.84f else 2.28f).gridUnitsAsDp())
        if (date == selectedDay) {
            // Mark the choice independently of today's underline and workout progress.
            val dot = Modifier.size(0.32f.gridUnitsAsDp()).background(colors.content, CircleShape)
            val inset = Modifier.padding(horizontal = 0.16f.gridUnitsAsDp())
            Spacer(Modifier.align(Alignment.CenterStart).then(inset).then(dot))
            Spacer(Modifier.align(Alignment.CenterEnd).then(inset).then(dot))
        }
        Box(
            modifier = when (progress) {
                DayProgress.EMPTY -> square
                DayProgress.PLANNED -> square.border(0.13f.gridUnitsAsDp(), colors.content)
                DayProgress.COMPLETE -> square.background(colors.content)
            },
            contentAlignment = Alignment.Center,
        ) {
            LightText(
                date.dayOfMonth.toString(), LightTextVariant.Fine,
                monospace = true, underline = today,
                color = if (progress == DayProgress.COMPLETE) colors.background else colors.content,
            )
        }
    }
}

private class DayScreen(
    activity: SealedLightActivity,
    model: GymViewModel,
    initialDay: LocalDate,
    private val updateMonth: (LocalDate) -> Unit,
) : DetailScreen(activity, model) {
    private var day by mutableStateOf(initialDay)
    private var scroll = ScrollState(0)

    @Composable
    override fun Content() {
        Page("", model = model, back = { goBack() }) {
            val workouts = model.workouts.filter { it.day == day }
            if (workouts.isEmpty()) {
                Message("no workouts added")
            } else {
                key(day) {
                    Entries(scroll) {
                        workouts.forEach { workout ->
                            Entry(workout.preview) {
                                model.open(workout) { navigateTo(screenFactory = { WorkoutScreen(it, model) }) }
                            }
                        }
                    }
                }
            }
            DateBar(day, monthly = false) {
                day = it
                scroll = ScrollState(0)
                updateMonth(it)
            }
        }
    }
}

@Composable
private fun DateBar(date: LocalDate, monthly: Boolean, move: (LocalDate) -> Unit) {
    val unit = if (monthly) "month" else "day"
    val previous = if (monthly) date.minusMonths(1) else date.minusDays(1)
    val next = if (monthly) date.plusMonths(1) else date.plusDays(1)
    // Use Light's centered Fine date label at the bottom bar's 4-unit height and 2-unit inset.
    LightTopBar(
        leftButton = if (previous.year < 1) null else
            LightBarButton.LightIcon(LightIcons.BACK, { move(previous) }, "Previous $unit"),
        center = LightTopBarCenter.Text(date.format(if (monthly) monthFormat else dateFormat)),
        rightButton = if (next.year > 9999) null else
            LightBarButton.LightIcon(LightIcons.ARROW_RIGHT, { move(next) }, "Next $unit"),
        modifier = Modifier.padding(horizontal = 1f.gridUnitsAsDp(), vertical = 0.5f.gridUnitsAsDp()),
    )
}
