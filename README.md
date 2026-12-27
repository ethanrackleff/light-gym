# Gym for Light Phone III

Gym is an offline workout notebook for the Light Phone III. Write down a routine once, copy it the next time you lift, and check off each set as you go. Log weights, reps and timed holds alongside your notes.

**0.5.3** · Independent community tool · [Build and install](#build-and-install) · [Back up your workouts](#back-up-your-workouts)

## Screenshots

Captured on a Light Phone III. Select an image to see it at full size.

| Workout | Set editor | Calendar |
| :---: | :---: | :---: |
| [![Upper Body workout with bench press checked off, chest fly remaining and a note about form][workout]][workout] | [![Set 4 with 20 lb, five reps and a blank time field][set]][set] | [![December calendar with completed days filled and unfinished days outlined][calendar]][calendar] |
| **Workout list** | **Date picker** | **New workout** |
| [![Workouts listed by date with the number of sets completed][list]][list] | [![January 12 selected between two dots, with Save below the month][date]][date] | [![A new workout with a date and an option to add the first exercise][new]][new] |

[workout]: docs/screenshots/01-workout.jpg
[set]: docs/screenshots/02-set-editor.jpg
[calendar]: docs/screenshots/03-calendar.jpg
[list]: docs/screenshots/04-workout-list.jpg
[date]: docs/screenshots/05-date-picker.jpg
[new]: docs/screenshots/06-new-workout.jpg

## Log a workout

1. Tap **＋** on the Gym screen. Tap the title to name the workout or the date to move it to another day.
2. Tap **＋** in the workout. Enter an exercise name or pick one you've used before. The first set starts blank.
3. Choose **lb**, **kg** or **BW**. Enter a weight unless you chose bodyweight. Add reps, a time, or both and tap **SAVE**. Changing units keeps the number you typed.
4. Tap the circle next to a set as you finish it. Tap the circle beside an exercise to check or clear all of its sets. Tap the set itself to edit it.
5. Use the pencil button to add a workout or exercise note. **Last time** shows completed sets from an earlier session.

A summary like **45 lb × 10, 8, 8** means three sets with the same weight. It stays visible as you check off sets.

### Log a timed set

Tap the line under **Time**. Tap or hold the arrows to adjust **MIN** and **SEC**, up to **99:59**. Tap **SET TIME** to apply the change, then **SAVE** the set. The back chevron returns to the set without applying changes. There is no countdown or alert.

- For a one-minute plank, choose **BW** and set **1 MIN** and **0 SEC**. Leave reps blank.
- For a weighted hang, enter **25 lb** and set **30 SEC**. The set reads **25 lb × 00:30**.
- For reps with a duration, enter both. **8 (00:30)** means eight reps in thirty seconds.

To remove a duration, set both numbers to zero and tap **SET TIME**. Keep a rep count when saving an untimed set.

### Repeat a routine

Tap **EDIT** on a list. The overlapping squares copy a workout, exercise or set. Copies keep the plan and clear the checkmarks. A copied workout goes under today's date, leaving the original in your history. The circled **×** asks you to confirm deletion. Tap **DONE** to leave edit mode.

### Change a workout date

Tap the date in a workout to open its month. Use the arrows below the calendar to change months. Tap a day to select it. Two dots mark your choice and the full date appears at the top. Tap **SAVE** below the month to move the workout, or use the back chevron to cancel.

### Read the calendar

Tap the calendar on the Gym screen, then choose a day to see its workouts. Use the bottom arrows to move between months or days and the top-left chevron to go back.

| Date | Meaning |
| --- | --- |
| Plain | No workout logged |
| Outlined | A workout is planned or partially complete |
| Filled | All workouts for the day have exercises and every set is checked |

## Back up your workouts

Gym keeps one file per workout in its private storage on the phone. You can use it offline without an account. Gym has no cloud sync or analytics. **Uninstalling Gym or clearing its storage can erase your log.** Save a backup before switching installations.

Connect the phone by USB, open **Settings → Developer → Tool Manager** and pair in Chrome. Open **Gym** in Tool Manager.

- **Export** — Choose **Create backup**, then **Download backup**. Select only `Gym-workouts.zip` and keep the downloaded ZIP as is. Tool Manager may give it a name like `files_2026-12-25_12-00-00.zip`. A new export replaces the previous export on the phone.
- **Restore** — In **Upload backup**, leave only the downloaded ZIP. Gym accepts the direct backup or a Tool Manager ZIP containing just that backup. Choose **Restore workouts** and check the result. Gym adds missing workouts, skips duplicates and keeps local edits if a record differs.

If you are still using Gym 0.4.0, open the outer ZIP whose name starts with `files_` once and upload the still-zipped `Gym-workouts.zip` inside. If the log has not changed, adding zero workouts and skipping all existing entries is a successful restore.

Gym 0.5.3 reads older backups. Backups containing timed sets need Gym 0.5.0 or later. The ZIP includes your notes and is **unencrypted**. Keep it private. After checking the backup, you can remove the transfer copies from Tool Manager without changing the live log.

## Build and install

Gym uses [Light SDK 0.4.8](https://github.com/lightphone/light-sdk/tree/18f7a348894666d300b413fdd96f77cf19b5e508). This repository includes the SDK modules, Gradle plugin and lint rules. Gym's Kotlin code lives in [tool](tool/src/main/kotlin/dev/rackleff/gym). The [tool configuration](tool/lighttool.toml) declares the Tool Manager provider for manual backups.

Open the repository root in Android Studio with JDK 17 and Android SDK Platform 36 installed. Allow Gradle to download dependencies, including the Light keyboard and Tool Manager client from JitPack. Build the developer APK from the repository root.

```sh
./gradlew :tool:assembleDebug
```

1. Find `tool/build/outputs/apk/debug/tool-debug.apk`. A fresh checkout uses your local Android debug signing key.
2. Follow [Light's sideloading guide](https://github.com/lightphone/light-sdk/blob/main/docs/sideloading/README.md) to enable Developer Mode, connect the phone and trust your **public signing fingerprint**. Keep the private keystore on your computer.
3. Choose **Upload Tools** in Tool Manager, select the APK and wait for confirmation. Exit Tool Manager and open **Gym** in the Toolbox.

**Updating an existing installation?** Keep the same package ID (`dev.rackleff.gym`) and signing key. A build signed on another computer may use a different key. If an update is rejected, back up and verify your log before considering a reinstall.

### Development

Run the workout, calendar, storage and migration tests with Java and the Kotlin CLI. The script also looks for Android Studio's bundled compiler on macOS.

```sh
./scripts/test.sh
./gradlew :tool:lintRelease :tool:assembleRelease -DlightSdk.unsigned=true -DlightSdk.abiFilters=arm64-v8a
```

The release task produces an unsigned APK. Use the signed developer build for sideloading. The [0.5.3 build log](https://github.com/ethanrackleff/light-gym/actions/runs/52119265487) shows the release checks for this version. [GitHub Actions](.github/workflows/release-checks.yml) runs them again when the tool metadata or workflow changes on `main`.

To check backup behavior on a device, export a sample workout with one checked set, import the ZIP twice and verify that the log contains one copy with the same checkmarks.

Gym uses Light's controls, typography, keyboard and navigation. The calendar, copy icon and circled checkmarks are custom drawings using the SDK theme and grid. The SDK libraries contribute Android permission declarations, including camera and Internet. Gym does not request camera access at runtime or send your log to a server.

## License

[Gym](LICENSE) and the [Light SDK](LICENSE-light-sdk) are distributed under their respective MIT licenses. Additional notices are in [the app's license directory](tool/src/main/assets/licenses).
