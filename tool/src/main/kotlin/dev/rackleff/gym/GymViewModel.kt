package dev.rackleff.gym

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import com.thelightphone.sdk.LightViewModel
import dev.rackleff.gym.core.Workout
import dev.rackleff.gym.core.WorkoutBook
import dev.rackleff.gym.core.recentExercises
import java.io.File
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.launch

/** Owned by the initial LightScreen. Child screens always read the latest saved workout. */
class GymViewModel(private val filesDir: File) : LightViewModel<Unit>() {
    var workouts by mutableStateOf<List<Workout>>(emptyList())
        private set
    var current by mutableStateOf(Workout())
        private set
    var busy by mutableStateOf(false)
        private set
    var ready by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    init {
        viewModelScope.launch {
            GymStorage.workouts.collect { workouts = it }
        }
        load()
    }

    fun load() {
        if (busy || ready) return
        busy = true
        viewModelScope.launch {
            try {
                val unreadable = GymStorage.access(filesDir) { it.unreadable }
                ready = true
                if (unreadable > 0) {
                    error = "Some workouts couldn't be opened. Their files are unchanged."
                }
            } catch (_: IOException) {
                error = "Couldn't open your workouts."
            } finally {
                busy = false
            }
        }
    }

    fun dismissError() { error = null }

    fun open(workout: Workout, show: () -> Unit) {
        if (!ready || busy) return
        current = workout
        show()
    }

    fun recent() = workouts.recentExercises(current)

    fun duplicate(workout: Workout, then: (Workout) -> Unit) {
        val copy = workout.duplicateOn(LocalDate.now())
        write({ then(current) }) { it.save(copy) }
    }

    fun save(workout: Workout, then: () -> Unit = {}) {
        // A date alone is still a draft. Backing out shouldn't create a blank note.
        if (workout.id == 0L && workout.title.isBlank() && workout.note.isBlank() && workout.exercises.isEmpty()) {
            current = workout
            return
        }
        write(then) { it.save(workout) }
    }

    fun delete(workout: Workout, then: () -> Unit) {
        write(then) {
            it.delete(workout)
            Workout()
        }
    }

    private fun write(then: () -> Unit, operation: (WorkoutBook) -> Workout) {
        if (!ready || busy) return
        busy = true
        viewModelScope.launch {
            try {
                current = GymStorage.access(filesDir, operation)
            } catch (_: IOException) {
                error = "Couldn't save this change. Your previous workout is unchanged."
                return@launch
            } finally {
                busy = false
            }
            then()
        }
    }
}
