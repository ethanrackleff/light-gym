# Gym for Light Phone III

Gym is an offline workout notebook for the Light Phone III. Write down a routine once, copy it the next time you lift, and check off each set as you go. Your previous weights and reps stay close at hand.

**0.4.0** · Independent community tool · [Build and install](#build-and-install) · [Back up your workouts](#back-up-your-workouts)

## Log a workout

1. Tap **＋** on the Gym screen. Tap the title to name the workout or the date to move it to another day.
2. Tap **＋** in the workout. Enter an exercise name or pick one you've used before. The first set starts blank.
3. Choose **lb**, **kg** or **BW**. Enter the weight and reps, then tap **SAVE**. Bodyweight sets only need reps. Changing units keeps the number you typed.
4. Tap the circle next to a set as you finish it. Tap the circle beside an exercise to check or clear all of its sets. Tap the set itself to edit it.
5. Use the pencil button to add a workout or exercise note. **Last time** shows completed sets from an earlier session.

A summary like **45 lb × 10, 8, 8** means three sets with the same weight. It stays visible as you check off sets.

### Repeat a routine

Tap **EDIT** on a list. The overlapping squares copy a workout, exercise or set. Copies keep the plan and clear the checkmarks. A copied workout goes under today's date, leaving the original in your history. The circled **×** asks you to confirm deletion. Tap **DONE** to leave edit mode.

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

- **Export** — Choose **Create backup**, then **Download backup**. Save `Gym-workouts.zip` to your computer. A new export replaces the previous export on the phone.
- **Restore** — In **Upload backup**, leave just one Gym ZIP. Choose **Restore workouts** and check the result. Gym adds missing workouts, skips duplicates and keeps local edits if a record differs.

The ZIP includes your notes and is **unencrypted**. Keep it private. After checking the backup, you can remove the transfer copies from Tool Manager without changing the live log.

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
./gradlew :tool:lintRelease :tool:assembleRelease -DlightSdk.abiFilters=arm64-v8a
```

The release task produces an unsigned APK. Use the signed developer build for sideloading. To check backup behavior on a device, export a sample workout with one checked set, import the ZIP twice and verify that the log contains one copy with the same checkmarks.

Gym uses Light's controls, typography, keyboard and navigation. The calendar, copy icon and circled checkmarks are custom drawings using the SDK theme and grid. The SDK libraries contribute Android permission declarations, including camera and Internet. Gym does not request camera access at runtime or send your log to a server.

## License

[Gym](LICENSE) and the [Light SDK](LICENSE-light-sdk) are distributed under their respective MIT licenses. Additional notices are in [the app's license directory](tool/src/main/assets/licenses).
