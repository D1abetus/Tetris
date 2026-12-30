# Tetris (Android)

Falling blocks in Java, in Finnish and English: Classic (gets faster), 40 lines (against the clock) and
2 minutes (for points). No ads. The network is used only when the user checks for updates in settings.
Android 8.0 or later. The look and the way of updating follow the Pasianssi game.

In `app/src/main/java/fi/tetris/peli/`:

- `Engine.java` rules, scoring and saving, no Android code
- `GameScreen.java`, `BoardView.java` a game on the screen: control buttons, gestures, drawing and the clock
- `HomeScreen.java`, `Sheets.java` the home page, and the windows for pause, settings, statistics and updates
- `Theme.java`, `Texts.java` colours and texts
- `Store.java` settings, records and unfinished games
- `Updater.java` finds the newest GitHub release and installs its APK

Test: `./gradlew testDebugUnitTest`. With `SHOTS=/some/folder` the tests also save a picture of each window.

Build a signed APK: `KEYSTORE=tetris.jks KEYSTORE_PASS_FILE=password.txt ./gradlew assembleRelease`

The app looks for updates only when the button in settings is pressed. It finds a published release (not a draft)
whose tag is the version number, such as `1.0`, and which has the APK attached. The repository has to be public.

To publish a version: raise `versionCode` and `versionName` in `app/build.gradle`, build and sign it, copy the APK to
`release/Tetris.apk` and push to `main`. `.github/workflows/release.yml` then checks the version and the signature
and makes the GitHub release.

Updates install over the old version only when signed with the same key (kept outside this repository) and
when `versionCode` has gone up. Keep the key private.
