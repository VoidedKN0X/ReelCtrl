# ReelCtrl

Video and music player (local files via MediaStore and SAF folders, network streams) in the VKNXWorks Ctrl series. The Android port of ReelCtrl-Linux (Rust/GTK/GStreamer, `~/ReelCtrl-Linux` on the dev PC): same features, strings and settings file format where Android allows. Kotlin, Jetpack Compose, Material 3, manual DI (`AppContainer`), AndroidX Media3 (ExoPlayer + MediaSessionService, as JellyCtrl and NaviCtrl). Template: DocCtrl.

## Layout

- `data/settings/`: `Settings` (the Linux settings.json fields and names, plus Android's folders, lock timeout, hide switches; one JSON string in DataStore), `SettingsBackup` (`reelctrl-settings` v1 exactly as Linux's backup.rs: settings under "settings", lockTimeout by name; privacy only stricter).
- `data/store/`: `SealedStore` (JSON sealed with the data key), progress records (resume.rs), playlists with M3U/PLS (playlists.rs), recent streams.
- `data/media/`: `Mime`, `titleFromUri`, `Media` + `LibraryLogic` (library.rs grouping/sorting/search), `Chapters` (Matroska and MP4 chpl, pure), `Times`, `LibraryRepository` (MediaStore videos/audio with READ_MEDIA_VIDEO/AUDIO, plus SAF trees walked with tags from MediaMetadataRetriever, subtitle files beside videos, folder covers), `Art` (thumbnails/album art, memory only).
- `player/`: `Playback` (the one ExoPlayer on the main thread: queue, resume/history, sleep, A-B, delays, tracks, HW decoder with software fallback, watchdog), `SoundProcessor` (Media3 AudioProcessor: 10-band EQ, preamp, boost, audio delay by inserting/dropping frames), `SubtitleShift` (subtitle delay: cue times moved at parse time; the text track is reloaded), `PlaybackService` (MediaSessionService; only the app and system controllers), `Diagnostics`.
- `ui/`: tabs Videos, Audio, Browse, Playlists (`ui/library`, `ui/browse`, `ui/playlists`); `ui/player` (PlayerScreen with gestures on a SurfaceView, sheets, Now playing, queue, equalizer, mini player); `ui/settings` (You, Settings, History, Backup). The player is a route in MainActivity; PiP is MainActivity's.

## Hard rules

- INTERNET only for streams the user opens. Media permissions: READ_MEDIA_VIDEO/AUDIO only (asked in the tabs, optional). No POST_NOTIFICATIONS (media notifications are exempt).
- Keep the composition tree stable around the NavHost (AppRoot): moving it disposes PlayerScreen, which pauses the video.
- `GroupRow(...) { }` binds the trailing slot: always pass `onClick =` by name.
- Google-free (Guava only via Media3), telemetry-free (`setUsePlatformDiagnostics(false)`). arm64-v8a only (`-Pctrl.emulatorAbi=x86_64` for local emulator tests).
- Every string in en/nl/fr/de: add to `~/ctrl-android-tools/reelctrl-strings.py`, run `android-strings.py` then `android-plurals.py` (fix `%` → `%%` in translated formatted strings).

## Tests

`./gradlew testDebugUnitTest`: the Linux tests ported (settings, backup incl. a Linux file, progress, playlists, library logic, titles, times), chapters from ffmpeg-made fixtures (`sh scripts/make-test-media.sh fixtures`), the sound processor. `sh scripts/make-test-media.sh <dir>` makes the emulator test set.

## Build, signing, releasing

As DocCtrl: AGP 9.5.1, Gradle 9.9.2, Kotlin 2.4.21, Compose BOM 2026.09.00, Media3 1.8.0, compileSdk 37, minSdk 35, targetSdk 36; `gradle/verification-metadata.xml`; `build.yml` unsigned build job + separate sign job checking `EXPECTED_CERT_SHA256` (must match README.md and SECURITY.md); a release only when `versionName` changes, with a CHANGELOG section.
