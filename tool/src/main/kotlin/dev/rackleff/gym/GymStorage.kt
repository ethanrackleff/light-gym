package dev.rackleff.gym

import dev.rackleff.gym.core.Workout
import dev.rackleff.gym.core.WorkoutBook
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Serialize writes from the phone and Tool Manager, including cold-start background jobs. */
internal object GymStorage {
    private val lock = Mutex()
    private var book: WorkoutBook? = null
    private val rows = MutableStateFlow<List<Workout>>(emptyList())
    val workouts = rows.asStateFlow()

    suspend fun <T> access(filesDir: File, action: (WorkoutBook) -> T): T = withContext(Dispatchers.IO) {
        lock.withLock {
            val log = book ?: WorkoutBook(File(filesDir, "workouts")).also { book = it }
            try {
                val result = action(log)
                rows.value = log.workouts
                result
            } catch (failure: IOException) {
                // A failed disk operation may have left a committed restore to finish.
                book = null
                throw failure
            }
        }
    }
}
