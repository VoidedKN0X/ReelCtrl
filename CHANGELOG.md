# Changelog

What changed in each ReelCtrl release. Every release on the [Releases page](https://github.com/VoidedKN0X/ReelCtrl/releases) also lists the exact changes in that build.

To publish a new version: bump `versionCode` and `versionName` in `app/build.gradle.kts`, add a section here, and push to `main`. Pushes without a version bump only build; they don't make a release.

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
