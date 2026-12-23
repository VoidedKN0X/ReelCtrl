# Changelog

What changed in each ReelCtrl release. Every release on the [Releases page](https://github.com/VoidedKN0X/ReelCtrl/releases) also lists the exact changes in that build.

To publish a new version: bump `versionCode` and `versionName` in `app/build.gradle.kts`, add a section here, and push to `main`. Pushes without a version bump only build; they don't make a release.

## v0.1.5 (2026-12-23)

Checked before this release was published, with test builds on a Samsung Galaxy S9 without a screen lock and a made-up video: updating from 0.1.4 with the app lock on keeps a playlist; after "Delete everything and reset" on the second question, with the app closed half a second later, nothing is left and ReelCtrl starts fresh. Only checked in the code: going to the top (the test phone had too few videos to scroll) and Cancel on the second question. Not tried: confirming a reset with the phone's own screen lock.

### Changed
- **"Forgot PIN?" asks twice before it erases.** One tap on Continue was enough until now; a second question says that it can't be undone.

### Fixed
- **Tap the tab you're on to go back to the top** of its page, in the bar at the bottom and in the side rail in landscape. Until now that did nothing.

## v0.1.4 (2026-12-23)

Checked before this release was published: on a Samsung Galaxy S9 without a screen lock, with a made-up file in the app's storage: a reset with the app closed right after confirming, a reset that was cut off earlier, and updating from 0.1.3 with the app lock on. Not tried: confirming with a phone's screen lock, and a reset with a history or playlists.

### Fixed
- **"Forgot PIN?" now lets Android erase ReelCtrl's storage in one go**: history, positions, playlists, settings and the lock together. Before, they were deleted one after another, partly in the background, so closing the app at that moment could leave something behind without a lock. A reset that was cut off is finished at the next start. ReelCtrl closes when it's done; your videos and music aren't touched.

## v0.1.3 (2026-12-23)

### Fixed
- The line under a video you started now clearly shows how far you got: a white part on a dark line. Before, a video you had barely started looked watched to the end.
- The pictures under Continue watching line up with the videos below them.

## v0.1.2 (2026-12-18)

### Security
- A newly typed stream address that carries a user name and password over plain `http://` to the internet is refused with an explanation: they could be read on the way. Streams you opened before keep working, and so do addresses on your own network. Plain http radio and video without a login is unchanged.
- The list of recent streams no longer shows a password that is part of an address.
- The keyboard is asked not to learn from what you type in ReelCtrl. Words it already knows are still suggested.
- A library used for playback (Guava) is updated to a release without a known flaw; ReelCtrl was not affected by it.
- Releases are signed with APK Signature Scheme v3 as well as v2, with the same key: updates install as before.

### Fixed
- The screen also stays on while a stream stalls and loads on, not only while it plays.
- A stream that can't be opened says why in plain words (the server's answer, or that it can't be reached) instead of a technical code.
- The current tab always shows its name when there is room for it.
- A switch's explanation is never cut short; tiles next to each other are the same height; sideways, the tab names keep clear of the screen's edge; single-line texts end in an ellipsis or shrink instead of being cut off.

## v0.1.1 (2026-12-15)

### Fixed
- **Files and streams opened from another app now always play**, also when Android had closed ReelCtrl in the background (it used to come back without playing them).
- **Stop** in the mini player now lets go of the media notification and the background service, so Android can put ReelCtrl away like any other app.
- A quick double tap on Back (or Back while a screen is still closing) no longer leaves an empty screen.
- **Sideways**, the screens keep clear of the navigation buttons and the camera cutout.
- With large text or display size, the tab bar no longer squeezes a tab out of sight; the label of the current tab gives way instead.

### Changed
- The floating tab bar sits 16 dp lower, closer to the bottom edge, as in every Ctrl app.
- TalkBack reads whether shuffle and repeat are on, and the mini player's play button always says what it does.

## v0.1.0 (2026-12-15)

The first Android version of ReelCtrl, the Ctrl series' video and music player (until now only on Linux phones).

### New
- **Videos** on the phone and in folders you add, as a grid, a list or by folder, sorted by name, date, length or size, with search, thumbnails, how far you got, played marks and **Continue watching**.
- **Music** by artist, album, song or genre with tags and album art, artist, album and genre pages, Shuffle all, albums without gaps.
- **Background playback** with the media notification, lock-screen controls and headset buttons; the mini player and **Now playing** with shuffle, repeat, the queue and the equalizer.
- **The player:** gestures for brightness, volume (up to 200 %), seeking, double-tap jumps and pinch to zoom; locked controls, aspect ratios, speed with the pitch kept, A-B repeat, jump to time, chapters, sleep timer, screenshots, Play as audio and picture-in-picture.
- **Subtitles and audio:** embedded tracks and subtitle files (also loaded by themselves beside videos in added folders), size, colour, subtitle and audio delay, preferred languages.
- **Equalizer** with 10 bands, 18 presets and a preamp.
- Resume where you left off (videos, and audio of 10 minutes or more), with Start over; **History**.
- **Network streams:** http, https, HLS, DASH, RTSP and internet radio, with recent streams.
- **Browse** the phone's folders and the folders you add; open files and M3U/PLS playlists from anywhere, or from other apps.
- **Playlists:** make, import, edit, save as M3U; save the queue as a playlist.
- The hardware decoder with a software fallback and a watchdog; optional playback diagnostics.
- **Settings backup** in the same format as ReelCtrl for Linux, the **app lock** with PIN and fingerprint, **Hide in screenshots** and **Hide in recent apps**.
- English, Dutch, French and German.
