package dev.rackleff.gym

import com.thelightphone.sdk.EntryPoint
import com.thelightphone.sdk.LightEntryPoint
import com.thelightphone.sdk.LightJob
import com.thelightphone.sdk.LightJobHandler
import com.thelightphone.sdk.LightJobResult
import com.thelightphone.toolmanager.ClientLeafNode
import com.thelightphone.toolmanager.ClientToolManifest
import com.thelightphone.toolmanager.FileBrowserSpec
import com.thelightphone.toolmanager.JobSpec
import dev.rackleff.gym.core.WorkoutArchive
import dev.rackleff.gym.core.WorkoutTransfer
import java.io.IOException
import kotlinx.coroutines.CancellationException

private const val EXPORT = "export"
private const val RESTORE = "restore"
private const val DOWNLOADS = "downloads"
private const val UPLOADS = "uploads"

private fun workoutCount(count: Int) = if (count == 1) "1 workout" else "$count workouts"

@EntryPoint
object GymTransfers : LightEntryPoint {
    // Only transfer folders are visible to Tool Manager. The live workout directory stays private.
    override fun getToolManagerManifest() = ClientToolManifest(
        title = "Gym",
        roots = listOf(
            ClientLeafNode(JobSpec(
                label = "Create backup", path = EXPORT,
                headerText = "Create a ZIP of all workouts and notes, replacing the previous export. " +
                    "Then open Download backup. The ZIP is unencrypted, so keep it private.",
                buttonText = "Create backup",
            )),
            ClientLeafNode(FileBrowserSpec(
                label = "Download backup", path = DOWNLOADS,
                headerText = "Run Create backup first. Select only ${WorkoutTransfer.BACKUP_NAME} and download it. " +
                    "Keep the ZIP as downloaded, even if its name starts with files_.",
            )),
            ClientLeafNode(FileBrowserSpec(
                label = "Upload backup", path = UPLOADS,
                headerText = "Remove previous uploads. Upload one ZIP exactly as downloaded. " +
                    "Then choose Restore workouts.",
            )),
            ClientLeafNode(JobSpec(
                label = "Restore workouts", path = RESTORE,
                headerText = "Import the ZIP from Upload backup. Gym adds missing workouts and " +
                    "keeps existing entries, including any local edits.",
                buttonText = "Restore workouts",
            )),
        ),
    )
}

@LightJob(EXPORT)
val exportWorkouts: LightJobHandler = { context, _ ->
    try {
        GymStorage.access(context.filesDir) { book ->
            when {
                book.unreadable != 0 -> LightJobResult.Error("Some workouts are unreadable. No new backup was made.")
                book.workouts.isEmpty() -> LightJobResult.Error("There are no workouts to back up.")
                else -> {
                    context.fileShare.writeStream("$DOWNLOADS/${WorkoutTransfer.BACKUP_NAME}") {
                        WorkoutArchive.write(book.workouts, it)
                    }
                    LightJobResult.Success(
                        outputFilePath = null,
                        message = "Saved ${workoutCount(book.workouts.size)}. Open Download backup to get the ZIP.",
                    )
                }
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: IllegalArgumentException) {
        LightJobResult.Error("The log exceeds the backup limits. No new backup was made.")
    } catch (_: IOException) {
        LightJobResult.Error("Unable to create the backup. Check available space and try again.")
    }
}

@LightJob(RESTORE)
val restoreWorkouts: LightJobHandler = { context, _ ->
    try {
        GymStorage.access(context.filesDir) { book ->
            val share = context.fileShare
            val name = share.list(UPLOADS).singleOrNull { file ->
                file.isFile && !file.name.startsWith('.') && file.name.endsWith(".zip", ignoreCase = true)
            }?.name ?: return@access LightJobResult.Error("Leave exactly one Gym ZIP in Upload backup.")
            val records = share.readStream("$UPLOADS/$name") {
                WorkoutTransfer.readUpload(it, context.filesDir)
            } ?: return@access LightJobResult.Error("Upload a Gym backup first.")
            val result = book.restore(records)
            val message = buildString {
                append("Added ${workoutCount(result.added)}.")
                if (result.identical > 0) append(" Skipped ${workoutCount(result.identical)} already on this phone.")
                if (result.conflicts > 0) append(" Kept local changes for ${workoutCount(result.conflicts)}.")
                append(" You can now remove the uploaded ZIP.")
            }
            LightJobResult.Success(outputFilePath = null, message = message)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: WorkoutTransfer.InvalidBackup) {
        LightJobResult.Error("This Gym backup is invalid, incomplete or too large. No workouts changed.")
    } catch (_: IOException) {
        LightJobResult.Error("Restore interrupted. Check available space and retry. Existing workouts are safe.")
    }
}
