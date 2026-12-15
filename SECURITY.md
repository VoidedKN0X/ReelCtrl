# Security policy

Thank you for helping keep ReelCtrl and its users safe.

## Reporting a problem

**Please don't report security problems in a public issue.** Report them privately instead:

1. Go to the [Security tab](https://github.com/VoidedKN0X/ReelCtrl/security) of this repo.
2. Click **Report a vulnerability** and describe what you found, how to reproduce it, and which version of ReelCtrl you used.

Only the maintainer can see the report. I'll reply as soon as I can, work on a fix, and credit you in the changelog if you'd like.

## Supported versions

Only the latest release gets security fixes. Please update before reporting, and check the [changelog](CHANGELOG.md) to see whether it's already fixed.

## What counts

ReelCtrl has no server and no account: it plays files on your phone and the network streams you open. So these count:

- Any way for ReelCtrl to send your data, history or files off the phone, or to go online for anything but a stream you opened
- A video, song, subtitle or playlist file (or a stream) that makes ReelCtrl run code, open other files, or crash or hang in a way that could be abused
- Ways around the app lock, or protected screens showing up in screenshots when they shouldn't
- Another app on the phone being able to read ReelCtrl's history, positions or playlists, control playback beyond play, pause, seek and skip, or make ReelCtrl play something you didn't ask for
- Weaknesses in the app lock PIN
- Anything that lets someone run code or read files they shouldn't

## How releases are protected

Every release is built from this repo by GitHub Actions and signed with the same release key. Its SHA-256 certificate fingerprint is:

```
40:2D:CE:C8:2C:A0:FD:C1:A9:58:5A:11:38:4B:6B:D6:90:D0:58:6D:01:0A:2E:49:25:DC:3E:AC:24:63:1F:6E
```

The key never meets the build: the job that runs Gradle (and with it every plugin and library) has no secrets and produces an unsigned APK. A separate job that checks out nothing and runs no build code signs that APK, then refuses to pass it on unless it is signed by exactly this certificate and its contents are unchanged.

The [CtrlF-Droid repo](https://voidedkn0x.github.io/CtrlF-Droid/) only accepts APKs signed with this key.
