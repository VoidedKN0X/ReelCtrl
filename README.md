# ReelCtrl

**A video and music player for the files on your phone and network streams.**

[![Latest release](https://img.shields.io/github/v/release/VoidedKN0X/ReelCtrl?label=download)](https://github.com/VoidedKN0X/ReelCtrl/releases/latest) ![Android 15+](https://img.shields.io/badge/Android-15%2B-3DDC84?logo=android&logoColor=white) [![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-blue)](LICENSE) ![Telemetry-free](https://img.shields.io/badge/telemetry-none-brightgreen) [![Sponsor](https://img.shields.io/badge/sponsor-GitHub-ea4aaa?logo=githubsponsors&logoColor=white)](https://github.com/sponsors/VoidedKN0X)

ReelCtrl plays your videos and music, and network streams, with the gestures, subtitles, equalizer and background playback you know from VLC. It has no accounts and no analytics, and only goes online for the streams you open.

Part of the [Ctrl series](#the-ctrl-series) by VKNXWorks. It's the Android version of [ReelCtrl for Linux phones](https://github.com/VoidedKN0X/ReelCtrl-Linux), with the same features where Android allows, and the same settings file.

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/VoidedKN0X/ReelCtrl"><img src=".github/assets/badge_obtainium.png" alt="Get it on Obtainium" height="80"></a> <a href="https://voidedkn0x.github.io/CtrlF-Droid/"><img src=".github/assets/badge_ctrlf-droid.png" alt="Get it from our F-Droid repo" height="80"></a>

## Screenshots

<p>
<img src=".github/assets/screenshots/1-videos.png" width="200" alt="Videos">
<img src=".github/assets/screenshots/2-albums.png" width="200" alt="Albums">
<img src=".github/assets/screenshots/3-playing-an-album.png" width="200" alt="Playing an album">
<img src=".github/assets/screenshots/4-browse.png" width="200" alt="Browse">
</p>

## Features

**Videos**
- Every video on the phone and in the folders you add, as a **grid of thumbnails or a list, or grouped by folder**; sorted by name, date, length or size (either way round); search
- Each thumbnail with its length, a bar of how far you got and a mark once watched; **Continue watching** at the top, and **resume where you left off** (with **Start over** for a moment after it resumed). Mark as played or unplayed
- Each video's menu: play, play from the start, play as audio, play next, add to the queue or a playlist, information, move to Android's wastebasket

**Music**
- Your music **by artist, album, song or genre**, with the tags and **album art** (embedded, or cover.jpg / folder.png in folders you add); search, sort songs, **Shuffle all**
- Artist, album and genre pages with Play and Shuffle; albums play in track order, without gaps
- **Background playback** with the **media notification, lock-screen controls** and headset and Bluetooth buttons; the mini player floats above the tabs; **Now playing** with art, seek bar, shuffle, previous/next, repeat (off/all/one), queue, equalizer and options
- Long audio (audio books, podcasts of 10 minutes or more) resumes where you left off

**The player**
- Full screen and always dark. **Gestures:** swipe up and down on the left for **brightness** (this screen only, put back when you leave), on the right for **volume** (up to 200 % when you allow it), sideways to **seek**, **double-tap** a side to jump 5/10/20/30 s, double-tap the middle to pause, **pinch to zoom** and move with two fingers. Every gesture can be turned off
- **Lock the controls**, **aspect ratio** (best fit, fill, stretch, 16:9, 4:3, 2.35:1, 1:1, original size), **speed** 0.25× to 4× with the pitch kept, **A-B repeat**, **jump to a time**, **chapters** (Matroska and MP4), **sleep timer** (minutes, or at the end of this item), repeat and shuffle
- **Subtitles:** embedded tracks and subtitle files (SRT, ASS/SSA, VTT, TTML), loaded by themselves when they sit next to the video with the same name (in folders you add), or added from anywhere; size, colour and **subtitle delay**. **Audio track** choice and **audio delay**. Preferred subtitle and audio languages
- **Equalizer:** 10 bands with 18 presets and a preamp, for everything ReelCtrl plays
- **Screenshot** of the picture into Pictures/ReelCtrl
- **Play as audio:** a video carries on with the sound only, with the notification and lock-screen controls; optionally whenever you leave the player. **Picture-in-picture** when you leave the player while a video plays
- Keeps the screen on while a video plays. The phone's **hardware decoder** with a **software fallback** when it fails or gets stuck, and a **watchdog** that never leaves an endless spinner. With **Save playback diagnostics** on (off by default) a small technical log (no names, addresses or titles) is kept to save and attach to a bug report

**Streams and files**
- **Open a network stream:** http and https files, **HLS** (.m3u8), **DASH** (.mpd), **RTSP**, internet radio; recent streams to tap again
- **Browse:** every folder on the phone with videos or music, the folders you added (also USB sticks, SD cards and storage apps that offer folders); tapping a file plays its folder from there
- **Open a file** (or several) from anywhere, including M3U/M3U8 and PLS playlists. Other apps can open videos, music, playlists and stream links in ReelCtrl ("Open with"); launcher shortcuts for a network stream, music and history

**Playlists and queue**
- Playlists made here, from the queue (**Save as playlist**) or imported from M3U/PLS; play or shuffle, move and remove items, rename, delete, **save as an M3U file**
- The queue: tap to play, move up or down, play next, remove
- **History** of what you played, with positions; clear it or turn it off

**Ctrl series**
- **App lock** with its own PIN and optional fingerprint unlock (music keeps playing while it's locked), **Hide in screenshots** and **Hide in recent apps**
- **Settings backup:** save and restore ReelCtrl's settings as a file, in the same format as ReelCtrl for Linux (never the PIN, history, positions or playlists; privacy settings only get stricter)
- **English, Dutch, French and German**, following your phone's language
- **Ctrl look**: dark and light, following your phone's dark theme setting, ReelCtrl's fuchsia or your wallpaper's colour, Reduce transparency, the floating tab bar; landscape, tablet and foldable layouts
- **Short vibrations** when you switch tabs, flip a switch or type your PIN; a firmer one after a wrong PIN. They are Android's own touch feedback, which has its setting in Android

## Requirements

- Android 15 or newer, on a 64-bit ARM phone (nearly every phone from the last several years)
- **Google-free and de-Googled:** no Google Play services, Firebase or ML Kit, and the app never contacts Google. Playback is AndroidX Media3 (open source, Apache-2.0, part of Android's own project). It works the same on de-Googled phones (GrapheneOS, CalyxOS, /e/OS, LineageOS without Google apps).

## Install

1. Open the [latest release](https://github.com/VoidedKN0X/ReelCtrl/releases/latest) on your phone, scroll down to **Assets** and tap the file that ends in `.apk` (for example `ReelCtrl-v0.1.0.apk`). The "Source code" zip and tar.gz files are not the app; you don't need them.
2. Open it on your phone. Android may ask you to allow installing apps from your browser or file manager.
3. Updates install over the old version. Your history, playlists and settings are kept.

**Automatic updates:** on your phone, tap one of the buttons above.

- **Obtainium:** install [Obtainium](https://github.com/ImranR98/Obtainium) first. The button adds ReelCtrl and installs every new release for you.
- **F-Droid:** adds the [CtrlF-Droid repo](https://voidedkn0x.github.io/CtrlF-Droid/) to F-Droid, Droid-ify or Neo Store, with every Ctrl app and automatic updates.

If the Obtainium button doesn't open the app, add `https://github.com/VoidedKN0X/ReelCtrl` in Obtainium by hand.

**Make it your video and music player:** open a video or song from your file manager or a download, choose ReelCtrl and tap **Always**. To change it later, open your phone's Settings > Apps > Default apps (or the other player's **Open by default** page) and clear its defaults.

## Is it safe to install?

- **Open source.** All of ReelCtrl's code is in this repo, under the GPL-3.0 licence. Anyone can read it.
- **Built by GitHub, not on a personal computer.** Every release on the Releases page is built by [the build workflow](.github/workflows/build.yml) on GitHub Actions, straight from the code in this repo. Each build also runs the unit tests and checks that the app has no Google libraries and no permissions it doesn't need. The signing key is kept away from the build: one job builds the APK without any secrets, and a separate job that runs no code from this repo signs it and checks the signature against the fingerprint below.
- **Always signed with the same key.** Android refuses to install an update signed with a different key over ReelCtrl, and the CtrlF-Droid repo only accepts APKs signed with this key. The SHA-256 fingerprint of ReelCtrl's signing certificate is:

  ```
  40:2D:CE:C8:2C:A0:FD:C1:A9:58:5A:11:38:4B:6B:D6:90:D0:58:6D:01:0A:2E:49:25:DC:3E:AC:24:63:1F:6E
  ```

  Advanced users can check it with [AppVerifier](https://github.com/soupslurpr/AppVerifier).

**Check a download.** Every release is built and published by GitHub Actions, never on a personal computer:

- The release notes end with the APK's **SHA-256** checksum. Compare it with `sha256sum ReelCtrl-vX.Y.Z.apk` (or `Get-FileHash` on Windows).
- Each release APK has a signed **build provenance attestation**. With the [GitHub CLI](https://cli.github.com/), `gh attestation verify ReelCtrl-vX.Y.Z.apk -R VoidedKN0X/ReelCtrl` proves it was built by this repo's workflow from the tagged commit.
- The signing-certificate fingerprint above stays the same for every release.

**Permissions.** ReelCtrl asks for only this:

| Permission | What ReelCtrl uses it for |
| --- | --- |
| Full network access | Only the network streams you open (http, https, HLS, DASH, RTSP). Nothing else goes online. |
| Read video files (asked for) | The Videos tab: the videos on the phone. Only videos; you can refuse and add folders instead. |
| Read audio files (asked for) | The Audio tab: the music, audio books and podcasts on the phone. Only audio; you can refuse and add folders instead. |
| Run foreground service (media playback) | Playing on in the background, with the media notification and the lock screen's controls. |
| Prevent phone from sleeping | Keeps the phone awake while something plays, so the sound doesn't stop. |
| Use biometric hardware | Optional fingerprint unlock for the app lock. |
| Hide other apps' floating windows over the PIN screen | While the lock or PIN screen, or a confirmation, is showing, other apps' floating windows are hidden over it. Never over the video. No prompt. |
| App-internal broadcasts (`com.vknxworks.reelctrl.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`) | Added by AndroidX so that only ReelCtrl itself can send to its own internal receivers. It isn't something you grant and gives no access to anything. |

No camera, microphone, photos, location or contacts permission. Screenshots go into Pictures/ReelCtrl without a storage permission (Android lets apps add their own pictures). The media notification needs no notification permission.

See [Privacy](#privacy) for what happens to your data.

## Getting started

- **Videos** and **Audio** ask once whether ReelCtrl may see the videos (or music) on the phone. You can refuse and add folders instead in Settings > Library.
- Tap a video to play it; the ⋮ button (or a long press) opens its menu. Tap a song to play it with the rest of the list; the mini player above the tabs opens **Now playing**.
- In the player, tap to show the controls, swipe and double-tap as above. The subtitles button has the audio and subtitle tracks, subtitle files, size, colour and both delays; ⋮ has speed, the sleep timer, A-B repeat, jump to time, chapters, repeat, shuffle, the equalizer, screenshot, play as audio, aspect ratio, add to playlist and information.
- **Browse** has the phone's folders, the folders you added, **Open a file** and **Open a network stream**.

Settings, History and About are behind your profile picture at the top right of every tab.

## App lock

Turn it on under **Settings > Privacy and security > App lock** (tap your profile picture at the top right, then **Settings**). It's off until you turn it on.

- **Its own app PIN** of at least 6 digits, separate from your phone's screen lock. Very obvious PINs such as 111111 or 123456 are refused.
- **Unlock with fingerprint** (optional) only accepts strong biometrics, checked by the phone's secure hardware. The PIN is still needed after the phone restarts and at least every 72 hours.
- **The PIN is never stored.** It's stretched with 600,000 rounds of PBKDF2 and mixed with a key held in the phone's secure hardware.
- **Wrong PINs:** after 5 tries you wait 30 seconds, doubling up to 15 minutes. Restarting the app or the phone, or changing the clock, doesn't skip the wait.
- **Lock again:** as soon as you leave the app (the default), after 1, 5 or 15 minutes or 1 hour away, or only when the app restarts. Music keeps playing while ReelCtrl is locked; picture-in-picture keeps showing the video and the lock screen shows when you open it full screen.
- **Forgot your PIN?** It can't be recovered. The lock screen offers to forget your history, positions and playlists (what the lock protects), reset the settings and turn the lock off; your videos and music are never touched. If your phone has a screen lock, it asks for that first.

**Hide in screenshots** and **Hide in recent apps** (both off by default): the first keeps ReelCtrl out of screenshots and screen recordings, the second shows a blank card in the recent-apps view while screenshots still work. With the app lock on, the recent-apps view always shows a blank card.

## Privacy

**Telemetry-free.** ReelCtrl has no analytics, crash reporting, usage stats or tracking of any kind, and no accounts. It only goes online for the network streams you open; Media3's playback metrics to Android are switched off.

- Your history, positions, playlists and recent streams are stored encrypted on the phone (AES-256-GCM, with a key protected by the phone's secure hardware). Settings are an ordinary file: they hold nothing about what you play.
- Nothing is uploaded, scanned or indexed outside the phone. Album art and thumbnails come from the phone itself and are kept in memory only.
- Streams over plain http are allowed (internet radio and many home servers use it); https streams are checked against the phone's own certificate authorities only.
- Only the system's own media controls (notification, lock screen, Bluetooth and car controls built into the phone) can control playback, and only ReelCtrl itself can add to the queue.
- ReelCtrl is left out of Android's cloud backup and its phone-to-phone transfer.
- The Support, Report a bug, Source code and Licence links on the You page open in your browser, only when you tap them.

## Security

Found a security problem? Please don't open a public issue: [report it privately](https://github.com/VoidedKN0X/ReelCtrl/security/advisories/new). [SECURITY.md](SECURITY.md) says what counts, which versions get fixes and how releases are built and protected.

## What ReelCtrl can't do on Android

- **Network places** (Windows shares, WebDAV, SFTP, FTP, NFS): on Linux GVfs opens them; Android has no such service built in. Storage apps that offer their folders to Android's file picker (for example a file manager with SMB or WebDAV) work with **Add a folder** and **Open a file**; links to http(s) files and streams open directly.
- **RTMP streams:** Media3 needs a native library for RTMP, which ReelCtrl doesn't ship. http, https, HLS, DASH and RTSP work.
- **Subtitle files next to videos** load by themselves only for videos in **folders you add**: Android doesn't let an app with the video permission see other files (such as .srt) beside them. Add the folder, or add the subtitle file from the player.
- **Codecs Android doesn't have:** ReelCtrl plays what the phone's decoders and Media3 handle (H.264, HEVC, VP8/VP9, AV1 where the phone supports it, MPEG-4, AAC, MP3, FLAC, Opus, Vorbis, WAV and more). Old or rare formats such as WMV, RealMedia, MPEG-2 in some containers, AC-3/DTS on phones without those decoders, APE, WavPack and tracker modules don't play; ASS subtitles show without their fancy styling.
- **Default apps from inside ReelCtrl:** Android only lets you choose the default player yourself (Always, when you open a video); see Install.
- **Your phone's system volume above 100 %:** the volume swipe sets the phone's media volume, and with **Volume up to 200 %** ReelCtrl boosts its own sound above that.
- **Theme choice:** like every Ctrl app on Android, ReelCtrl follows the phone's dark theme setting (there is no Light/Dark/Pure black switch as on Linux).

## How ReelCtrl is made

ReelCtrl is a one-person project by VoidedKN0X (VKNXWorks). Much of the code is written with the help of AI (Claude, by Anthropic). I decide what the app does, review the changes and use the app myself. Every change is listed in the [changelog](CHANGELOG.md), and you can read every line of code here.

## Build from source

You need [Android Studio](https://developer.android.com/studio), or JDK 17 and the Android SDK.

1. Clone the repo:
   ```bash
   git clone https://github.com/VoidedKN0X/ReelCtrl.git
   cd ReelCtrl
   ```
2. Build the app and run the unit tests:
   ```bash
   ./gradlew assembleDebug testDebugUnitTest
   ```
   On Windows, use `gradlew.bat assembleDebug`.
3. The APK is in `app/build/outputs/apk/debug/`. Copy it to your phone and install it.

Synthetic test media (ffmpeg tone and colour-bar clips with chapters, subtitles and two audio tracks, tagged songs, an HLS stream): `sh scripts/make-test-media.sh <folder>`.

**Dependency verification.** Every library and build plugin download is checked against the sha256 checksums in `gradle/verification-metadata.xml`, and the build fails on any mismatch. When you change a dependency, a plugin or the Gradle version, run the **Dependency verification metadata** workflow (Actions tab, *Run workflow*), check the diff of the file it prints and commit it in the same push.

## Support the project

ReelCtrl is free and open source. If it's useful to you, you can support development on [GitHub Sponsors](https://github.com/sponsors/VoidedKN0X). In the app, tap your profile picture: **About** at the bottom of the You page has **Support ReelCtrl** and **Report a bug**, which opens the [issue tracker](https://github.com/VoidedKN0X/ReelCtrl/issues). Please report bugs and ideas with the [bug report and feature request forms](https://github.com/VoidedKN0X/ReelCtrl/issues/new/choose). Starring the repo helps too.

## The Ctrl series

Native apps for self-hosted services and everyday tools, all with the same design. Most of them exist for Android and for Linux phones (postmarketOS / Phosh). The Android apps install from their Releases page or the [CtrlF-Droid](https://github.com/VoidedKN0X/CtrlF-Droid) F-Droid repo, the Linux apps with apk from the [Ctrl apk repository](https://github.com/VoidedKN0X/ctrl-apk).

| App | What it's for | Android | Linux |
| --- | --- | --- | --- |
| AdCtrl | Control your AdGuard Home DNS server | [AdCtrl](https://github.com/VoidedKN0X/AdCtrl) | [AdCtrl-Linux](https://github.com/VoidedKN0X/AdCtrl-Linux) |
| ArrCtrl | Radarr, Sonarr, Prowlarr, Bazarr, qBittorrent, autobrr and Cleanuparr in one app | [ArrCtrl](https://github.com/VoidedKN0X/ArrCtrl) | [ArrCtrl-Linux](https://github.com/VoidedKN0X/ArrCtrl-Linux) |
| AskCtrl | Chat with Claude, OpenAI and your own AI servers, with your own keys | [AskCtrl](https://github.com/VoidedKN0X/AskCtrl) | [AskCtrl-Linux](https://github.com/VoidedKN0X/AskCtrl-Linux) |
| AuthCtrl | Offline two-factor authenticator with an encrypted vault | [AuthCtrl](https://github.com/VoidedKN0X/AuthCtrl) | [AuthCtrl-Linux](https://github.com/VoidedKN0X/AuthCtrl-Linux) |
| BeamCtrl | TV remote for phones with an IR blaster | [BeamCtrl](https://github.com/VoidedKN0X/BeamCtrl) | – |
| BinCtrl | Waste collection calendar for Belgium, with reminders | [BinCtrl](https://github.com/VoidedKN0X/BinCtrl) | [BinCtrl-Linux](https://github.com/VoidedKN0X/BinCtrl-Linux) |
| CallCtrl | Phone app: dialer, call history and in-call screen | [CallCtrl](https://github.com/VoidedKN0X/CallCtrl) | – |
| CameraCtrl | Private camera with RAW (DNG) on every lens | [CameraCtrl](https://github.com/VoidedKN0X/CameraCtrl) | [CameraCtrl-Linux](https://github.com/VoidedKN0X/CameraCtrl-Linux) |
| ChatCtrl | Matrix chat client for matrix.org and self-hosted Synapse | [ChatCtrl](https://github.com/VoidedKN0X/ChatCtrl) | [ChatCtrl-Linux](https://github.com/VoidedKN0X/ChatCtrl-Linux) |
| ClockCtrl | Alarms, timers, stopwatch and world clock | [ClockCtrl](https://github.com/VoidedKN0X/ClockCtrl) | [ClockCtrl-Linux](https://github.com/VoidedKN0X/ClockCtrl-Linux) |
| ContactCtrl | Contacts: browse, edit, import and export | [ContactCtrl](https://github.com/VoidedKN0X/ContactCtrl) | – |
| CordCtrl | Unofficial, native Discord client | [CordCtrl](https://github.com/VoidedKN0X/CordCtrl) | [CordCtrl-Linux](https://github.com/VoidedKN0X/CordCtrl-Linux) |
| CraftyCtrl | Manage Minecraft servers on Crafty Controller | [CraftyCtrl](https://github.com/VoidedKN0X/CraftyCtrl) | [CraftyCtrl-Linux](https://github.com/VoidedKN0X/CraftyCtrl-Linux) |
| DateCtrl | Calendar for the calendars on your phone and your accounts | [DateCtrl](https://github.com/VoidedKN0X/DateCtrl) | [DateCtrl-Linux](https://github.com/VoidedKN0X/DateCtrl-Linux) |
| DiagCtrl | Offline phone tests and reports | [DiagCtrl](https://github.com/VoidedKN0X/DiagCtrl) | – |
| DocCtrl | Private, offline viewer for PDFs, e-books and comics | [DocCtrl](https://github.com/VoidedKN0X/DocCtrl) | [DocCtrl-Linux](https://github.com/VoidedKN0X/DocCtrl-Linux) |
| FilesCtrl | File manager with NFS, SMB, SFTP, FTP and WebDAV | [FilesCtrl](https://github.com/VoidedKN0X/FilesCtrl) | [FilesCtrl-Linux](https://github.com/VoidedKN0X/FilesCtrl-Linux) |
| FluxCtrl | Native Fluxer chat client with voice and video calls | [FluxCtrl](https://github.com/VoidedKN0X/FluxCtrl) | [FluxCtrl-Linux](https://github.com/VoidedKN0X/FluxCtrl-Linux) |
| FrigateCtrl | Watch and review your Frigate NVR cameras | [FrigateCtrl](https://github.com/VoidedKN0X/FrigateCtrl) | [FrigateCtrl-Linux](https://github.com/VoidedKN0X/FrigateCtrl-Linux) |
| GalleryCtrl | Private, offline gallery with an encrypted vault | [GalleryCtrl](https://github.com/VoidedKN0X/GalleryCtrl) | [GalleryCtrl-Linux](https://github.com/VoidedKN0X/GalleryCtrl-Linux) |
| HomeCtrl | Native app for your Home Assistant | [HomeCtrl](https://github.com/VoidedKN0X/HomeCtrl) | [HomeCtrl-Linux](https://github.com/VoidedKN0X/HomeCtrl-Linux) |
| ImmichCtrl | Photos and backup for your Immich server | [ImmichCtrl](https://github.com/VoidedKN0X/ImmichCtrl) | [ImmichCtrl-Linux](https://github.com/VoidedKN0X/ImmichCtrl-Linux) |
| JellyCtrl | Movies, shows, music and Live TV from Jellyfin | [JellyCtrl](https://github.com/VoidedKN0X/JellyCtrl) | [JellyCtrl-Linux](https://github.com/VoidedKN0X/JellyCtrl-Linux) |
| LijnCtrl | Live De Lijn bus and tram departures | [LijnCtrl](https://github.com/VoidedKN0X/LijnCtrl) | [LijnCtrl-Linux](https://github.com/VoidedKN0X/LijnCtrl-Linux) |
| LinkCtrl | Connect your phone and computer (KDE Connect) | [LinkCtrl](https://github.com/VoidedKN0X/LinkCtrl) | [LinkCtrl-Linux](https://github.com/VoidedKN0X/LinkCtrl-Linux) |
| LumenCtrl | Private, offline photo and video editor | [LumenCtrl](https://github.com/VoidedKN0X/LumenCtrl) | [LumenCtrl-Linux](https://github.com/VoidedKN0X/LumenCtrl-Linux) |
| MailCtrl | Email for Gmail and Proton Mail | [MailCtrl](https://github.com/VoidedKN0X/MailCtrl) | [MailCtrl-Linux](https://github.com/VoidedKN0X/MailCtrl-Linux) |
| MapsCtrl | Private, offline maps and navigation | [MapsCtrl](https://github.com/VoidedKN0X/MapsCtrl) | [MapsCtrl-Linux](https://github.com/VoidedKN0X/MapsCtrl-Linux) |
| MemoCtrl | Notes on your Memos server | [MemoCtrl](https://github.com/VoidedKN0X/MemoCtrl) | [MemoCtrl-Linux](https://github.com/VoidedKN0X/MemoCtrl-Linux) |
| NaviCtrl | Music player for Navidrome servers | [NaviCtrl](https://github.com/VoidedKN0X/NaviCtrl) | [NaviCtrl-Linux](https://github.com/VoidedKN0X/NaviCtrl-Linux) |
| NtfyCtrl | Shared ntfy push service for the Ctrl apps, with topics and history | – | [NtfyCtrl-Linux](https://github.com/VoidedKN0X/NtfyCtrl-Linux) |
| PaperCtrl | Scan and browse documents on Paperless-ngx | [PaperCtrl](https://github.com/VoidedKN0X/PaperCtrl) | [PaperCtrl-Linux](https://github.com/VoidedKN0X/PaperCtrl-Linux) |
| PrintCtrl | Bambu Lab printers through Bambuddy, and Spoolman spools | [PrintCtrl](https://github.com/VoidedKN0X/PrintCtrl) | [PrintCtrl-Linux](https://github.com/VoidedKN0X/PrintCtrl-Linux) |
| ProxCtrl | Manage your Proxmox VE server | [ProxCtrl](https://github.com/VoidedKN0X/ProxCtrl) | [ProxCtrl-Linux](https://github.com/VoidedKN0X/ProxCtrl-Linux) |
| RecorderCtrl | Private, offline voice recorder | [RecorderCtrl](https://github.com/VoidedKN0X/RecorderCtrl) | [RecorderCtrl-Linux](https://github.com/VoidedKN0X/RecorderCtrl-Linux) |
| **ReelCtrl** (this app) | Video and music player for the files on your phone and network streams | [ReelCtrl](https://github.com/VoidedKN0X/ReelCtrl) | [ReelCtrl-Linux](https://github.com/VoidedKN0X/ReelCtrl-Linux) |
| RideCtrl | Offline maintenance, fuel and mod log for your vehicles | [RideCtrl](https://github.com/VoidedKN0X/RideCtrl) | [RideCtrl-Linux](https://github.com/VoidedKN0X/RideCtrl-Linux) |
| SeerrCtrl | Request movies and shows on Seerr / Jellyseerr | [SeerrCtrl](https://github.com/VoidedKN0X/SeerrCtrl) | [SeerrCtrl-Linux](https://github.com/VoidedKN0X/SeerrCtrl-Linux) |
| SendCtrl | Send files and text to nearby devices with LocalSend | [SendCtrl](https://github.com/VoidedKN0X/SendCtrl) | [SendCtrl-Linux](https://github.com/VoidedKN0X/SendCtrl-Linux) |
| ShutterCtrl | Remote control and photo transfer for Canon cameras | [ShutterCtrl](https://github.com/VoidedKN0X/ShutterCtrl) | – |
| SkyCtrl | Weather, air quality, pollen and warnings for your places | [SkyCtrl](https://github.com/VoidedKN0X/SkyCtrl) | [SkyCtrl-Linux](https://github.com/VoidedKN0X/SkyCtrl-Linux) |
| SoundCtrl | JBL headphones and speakers, without the account | [SoundCtrl](https://github.com/VoidedKN0X/SoundCtrl) | – |
| SumCtrl | Offline calculator, unit converter and work tools | [SumCtrl](https://github.com/VoidedKN0X/SumCtrl) | [SumCtrl-Linux](https://github.com/VoidedKN0X/SumCtrl-Linux) |
| SynapseCtrl | Administer your Matrix Synapse server | [SynapseCtrl](https://github.com/VoidedKN0X/SynapseCtrl) | [SynapseCtrl-Linux](https://github.com/VoidedKN0X/SynapseCtrl-Linux) |
| TalkCtrl | Cardo intercom settings, radio and updates | [TalkCtrl](https://github.com/VoidedKN0X/TalkCtrl) | – |
| TapoCtrl | Tapo plugs, bulbs and cameras on your home network | [TapoCtrl](https://github.com/VoidedKN0X/TapoCtrl) | [TapoCtrl-Linux](https://github.com/VoidedKN0X/TapoCtrl-Linux) |
| TextCtrl | Private SMS and MMS messaging | [TextCtrl](https://github.com/VoidedKN0X/TextCtrl) | – |
| TrueCtrl | Monitor and manage your TrueNAS server | [TrueCtrl](https://github.com/VoidedKN0X/TrueCtrl) | [TrueCtrl-Linux](https://github.com/VoidedKN0X/TrueCtrl-Linux) |
| TubeCtrl | YouTube without ads, with SponsorBlock, Return YouTube Dislike and DeArrow | [TubeCtrl](https://github.com/VoidedKN0X/TubeCtrl) | [TubeCtrl-Linux](https://github.com/VoidedKN0X/TubeCtrl-Linux) |
| VaultCtrl | Bitwarden and Vaultwarden password manager | [VaultCtrl](https://github.com/VoidedKN0X/VaultCtrl) | [VaultCtrl-Linux](https://github.com/VoidedKN0X/VaultCtrl-Linux) |
| WakeCtrl | Keep the screen awake, per app or while charging | [WakeCtrl](https://github.com/VoidedKN0X/WakeCtrl) | – |
| WrtCtrl | Manage your OpenWrt router | [WrtCtrl](https://github.com/VoidedKN0X/WrtCtrl) | [WrtCtrl-Linux](https://github.com/VoidedKN0X/WrtCtrl-Linux) |

## License

ReelCtrl is licensed under the [GNU General Public License v3.0](LICENSE). © VKNXWorks

ReelCtrl uses your phone's own fonts; nothing is downloaded. Playback by [AndroidX Media3](https://github.com/androidx/media) (Apache-2.0).
