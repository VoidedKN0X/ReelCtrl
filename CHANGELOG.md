# Changelog

What changed in each ReelCtrl release. Every release on the [Releases page](https://github.com/VoidedKN0X/ReelCtrl/releases) also lists the exact changes in that build.

To publish a new version: bump `versionCode` and `versionName` in `app/build.gradle.kts`, add a section here, and push to `main`. Pushes without a version bump only build; they don't make a release.

## v0.1.10 (2027-01-01)

Checked before this release was published, with made-up videos, songs and playlists, with builds shrunk like the released one that can't use the internet, and without a crash of ReelCtrl. **On a Samsung Galaxy S9:** updated from 0.1.9 with the app lock on, where the PIN was kept; the lock turned off and on again, each with a restart; a playlist given a name longer than 40 characters, which 0.1.9 cut and this version keeps; renaming a playlist and typing a stream's address with the phone on its side; a playlist's panel with the largest text on its side, opened, tapped and closed with Back. **On an Android emulator:** every field with the keyboard open, in English upright and on its side, and in German with the largest text on its side; 26 settings changed and still there after a restart; the settings and a playlist saved to files and read into an emptied ReelCtrl; the menus of a film, of a song in the queue, of a playlist and of the history with the phone on its side, in English and in German with the largest text, to their last entry, in 0.1.9 and in this version; the time slider pulled from its start, which went back in 0.1.9 and moves the song now; "Play", "Shuffle", "Queue" and "Equalizer" in English, German and French; 27 pages, panels and questions gone through with a measuring build, in German upright and on its side and in French upright with the largest text, and in German on its side with the normal one, and an album, an artist, a folder and a song's "Information" and "Add to playlist" opened with the largest text in German. **Not tried:** a real finger, TalkBack, and a stream from a real camera or server.

### Fixed
- **With the phone on its side, you can see what you type when you search.** The field was behind the keyboard. The title makes way while the keyboard is open. In a question, the buttons come right after the field, one swipe away.
- With the largest text and the phone on its side, the menu of a song in the queue was cut off at its last entry, "Remove from the queue". It can be scrolled now, as can the menus of a playlist and of the history.
- Panels at the bottom keep a fixed distance from the top now. In another Ctrl app, one that was almost as tall as the screen stopped reacting to taps and Back; in ReelCtrl that wasn't seen.
- With large text, titles, names and explanations get more lines instead of ending after one or two.
- With the largest text, "Play" and "Shuffle", and "Queue" and "Equalizer", stand below each other when a word doesn't fit. In German and French some of them were cut off.
- **The name of a playlist can be 100 characters long.** Before, a name stopped at 40, and a longer one lost its end as soon as you changed a letter.
- On the page of the song that plays, pulling the time slider from its very start moves it. With Android's gestures it went back instead.
- "Jump to time" also takes a comma, for keyboards that have no colon: 1,30 is 1:30.

## v0.1.9 (2026-12-30)

Checked before this release was published, on a Samsung Galaxy S9 with test builds shrunk like the released ones and without internet access; no crash was logged. **Update:** from 0.1.8 with the app lock on; the PIN still worked, a wrong one was refused, and a playlist and a changed setting were kept. **Playing:** a video on the phone started, went on and stopped at Pause, with the sound turned down. **Questions:** "New playlist" at the normal text size (it looks as in 0.1.8), with larger and the largest text, and at the largest with the phone on its side; a name typed at the largest text with the keyboard open made the playlist. **"Forgot PIN?"** in English and German at the largest text, upright and on its side, read to its last word; it wasn't carried out this time. **The icon** in the app list and on the home screen, light, dark and in the wallpaper's colours. **Not tried again,** because this update doesn't change it: streams, saving and opening playlist files, and the fingerprint. **Not tried:** a real finger, and a stream from a real camera or server.

### Changed
- The app icon is cleaner: two dark specks on its edge are gone, and the end of the film strip no longer sticks into a hole of the reel.

### Fixed
- With large text, a question's title and words scroll together, so the end can be reached.

## v0.1.8 (2026-12-29)

Checked before this release was published, with test builds shrunk like the released one, without internet access or, for playing streams, only with a made-up server on the same device; no crash was logged. **On a Samsung Galaxy S9:** updated from 0.1.7 with the app lock on, where the PIN and the settings were kept and a wrong PIN was refused; Back pressed twice while a new PIN was being saved; the lock turned off, and on again after a restart; the PIN page on its side in German at the largest text. A playlist was saved as a file after Android had really ended ReelCtrl while the file page was open, and the file was whole. The settings page in light and dark, at normal and at the largest text. **A password in an address, on an Android emulator:** 0.1.7 showed it on the first page of Browse, in the player, in "Information", in the notification and as a title in History and in a playlist; after the update none of these showed it, also for the titles 0.1.7 had saved, and the address still opened. **Playing, on the emulator:** a video on the phone, also with the phone turned and in the small window; an MP4 and an HLS list over http; both with a name and password in the address; pausing, jumping, and the sound going on with the app in the background. A wrong password was sent four times and then no more. When the server sent the player on to another address, or the parts of a list were at another address, the name and password didn't go there. The password wasn't in the notification, in the playback log or in Android's log. **Also on the emulator:** turning on the fingerprint (a made-up finger) asked for the PIN first, and a finger that wasn't saved was refused; "Forgot PIN?" with a screen lock on the phone deleted nothing until the screen lock was given. Damaged settings, a damaged lock file and both copies of the lock file damaged were each noticed at the start, and saving to a file then left no empty file behind. "Forgot PIN?" (German and French) and the question about damaged settings (German) at the largest text with the phone on its side, scrolled to the end. **Not tried:** a real finger, "Forgot PIN?" on a phone with a screen lock, a phone with full storage, a stream from a real camera or server, an rtsp stream that plays, and a server that wants "Digest".

### Changed
- **Turning on fingerprint unlock asks for your PIN first.** That way nobody can add their own finger while the app happens to be open. If it is on already, nothing changes.

### Fixed
- **A password in a stream's address is no longer shown.** With an address such as rtsp://name:password@camera, the first page of Browse and the player's "Information" showed the password. If the address ended with a slash, it was also the title, in the player, in Android's notification, in History and in playlists. Now "•••" stands there, also for a token or key in the address. Titles that were saved that way show the server's name instead. The address itself is kept, and a playlist you save as a file still has it.
- **An http or https stream with a name and password in its address plays.** ReelCtrl never sent them, so the server refused the stream (answer 401). Only for the common "Basic" sign-in: a camera that wants "Digest" still refuses. Over plain http to a public address they aren't sent, because others could read them on the way.
- A playlist saved as a file after Android ended ReelCtrl while you chose the place is saved whole. Before, the file stayed empty, without a word.
- Turning the lock off is refused when the app locks at that same moment.
- Back and Cancel no longer leave a PIN page while your PIN is being checked or saved. The page says "Saving…" meanwhile.
- The PIN keys no longer move when a longer message comes or goes.
- After a wrong PIN, some of the keys you had pressed lost their background.
- With the phone on its side, the PIN keys were below the edge of the screen. They now stand beside the dots.
- When your settings or a playlist can't be read, saving them to a file leaves no empty file behind.
- In Settings, the icons beside the switches stand on the same tile as the other icons.
- With very large text, the explanations in Settings are no longer cut off.
- With very large text, or with the phone on its side, a question whose text or title doesn't fit can be scrolled. Its last words were cut off. On its side, a question is wider too, so more of it is in sight.
- With very large text, a question's long button and "Cancel" could overlap, so that a tap could land on the wrong one. They now stand under each other, apart.

## v0.1.7 (2026-12-25)

Checked before this release was published, on a Samsung Galaxy S9 with a made-up playlist; ReelCtrl has no sign-in. A build like the released one, updated from 0.1.6 with the app lock on: the PIN and the playlist were kept, and a wrong PIN was refused. On its own: the lock turned on, off and on again. In a test build: with a lock file damaged in one place the PIN still worked; damaged settings were reported behind the lock page, Try again brought them back once the file was good, and Start over asked first, put the damaged file aside and kept the playlist. "Forgot PIN?", with a made-up confirmation instead of the phone's screen lock, removed everything ReelCtrl keeps. When ReelCtrl was ended (with a command) behind the page where you pick the file for your settings, the file still got the saved settings; with damaged ones it stayed empty, and ReelCtrl showed that the settings can't be read. Not tried on a phone: full storage, a lock file damaged in both places, playlists, positions and history that can't be opened, folders you added, and the fingerprint.

### Fixed
- **Damaged settings no longer count as none.** When the file with your settings couldn't be read, ReelCtrl started with the standard settings without a word, and the next change replaced your own, with the list of folders you added. Now it says so, changes nothing, and lets you try again or start over. Until then "Hide in screenshots" and "Hide in recent apps" count as on, and nothing new is kept in the history or as a position. A file that is only unreadable for a moment is tried again by itself.
- When the phone's storage is full, a change to the settings is refused with a message. Before, nothing was said, and adding a folder or restoring settings looked as if it had worked.
- Settings that can't be read are no longer exported as if the standard ones were yours; ReelCtrl says that they can't be read. When Android closed ReelCtrl behind the page where you pick the file, the export waits for your saved settings.

### Security
- **The app lock only goes off once that is saved.** On a phone with full storage, turning it off could delete its keys although "off" wasn't saved, and at the next start no PIN opened the lock any more. Now the lock stays on, your PIN keeps working, and ReelCtrl says so.
- **A damaged lock file no longer opens the app.** Android reads such a file as an empty one, so ReelCtrl took it for "no app lock". The lock is now saved in two places with a checksum. If one is damaged, the other counts and your PIN keeps working. If both are, the app stays locked.

## v0.1.6 (2026-12-25)

Checked before this release was published, on a Samsung Galaxy S9 with a made-up playlist; ReelCtrl has no sign-in. A build like the released one, updated from 0.1.5 with the app lock on: the PIN was kept, also after a restart, and a wrong PIN was refused. A playlist was kept too, in an update without the lock. A test build with made-up failures of the secure keys and a made-up fingerprint: with the PIN's key failing, nothing on the phone changed, and the PIN worked again once the key did; the fingerprint opened the lock and a new PIN was chosen; with the fingerprint failing too, the reset kept the playlist. Not tried with ReelCtrl: secure storage that only doesn't answer for a moment, playlists, positions and history that can't be opened, a phone that really lost its key, a real fingerprint, the reset with a real screen lock, a save that fails because the phone can't replace a file, and the new pages in Dutch, German and French.

### Fixed
- **"Wrong PIN" for the right PIN after a phone update.** The PIN is checked with a key in the phone's secure hardware, and after a system update some phones can't use that key any more. ReelCtrl now asks the hardware itself. If the key is lost, the lock screen says so, your fingerprint opens it, and you choose a PIN again. Without a fingerprint, the phone's screen lock lets you reset the lock and keep everything else. If the secure storage only didn't answer, it says that instead of counting a wrong try.
- **Playlists, positions, history and recent streams that can't be opened are kept.** They stay exactly as they were saved, and what you do meanwhile joins them when they open again.

### Security
- New keys for the PIN and what ReelCtrl keeps are no longer made in the separate security chip but in the phone's ordinary secure hardware, and a key that still works moves over by itself. This gives up some protection against someone who takes the phone apart, for keys that survive a phone update.
- Without a key, playlists and history are not saved, and never saved unencrypted.
- A key is only replaced after the new copy was read back and opened, and nothing is deleted before that.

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
