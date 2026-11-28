# Poinçon

Fetches the monthly TER subscription ticket (PDF) from the mailbox and keeps it on the phone, readable offline for ticket inspections.

## How it works

- Every 6 hours (WorkManager), or on demand, the app signs in to the mailbox that receives the SNCF mails, over IMAP with TLS (server, port, login and password set in the app; a password dedicated to the app is best, when the provider offers app or device passwords).
- It opens the folder chosen in the settings, or else the « All Mail » folder when the server has one (`\All`, as Gmail), else every folder but sent mail, drafts and trash, **read-only** (`EXAMINE`), and searches mails from `no-reply@abonnement-regional.sncf` (and `noreply@`, the sender until mid-2026) on the server.
- In each new mail it finds the « Télécharger mon titre » link. Only HTTPS links to `genetix.eto.prod.cdn.vsct.fr` are accepted, without following redirects, and only if the download is a PDF.
- The PDF is stored in app-private storage and rendered in-app at full brightness. Tickets are cleaned up 12 months after their last valid day.

## Security

- The password is encrypted with an Android Keystore AES-GCM key. It is never logged, never in saved UI state.
- No backup, no device transfer (`allowBackup=false`, data extraction rules exclude everything).
- The phone is the only place anything runs: no server, no inbound endpoint.
- Revoke the app's password at the mail provider if the phone is lost.

## Requirements

- Android 15+ (developed on a Xiaomi Mix Flip, HyperOS 3)
- A mailbox reachable over IMAP with TLS that receives the SNCF mails (directly, or through a forwarding rule)
- To build: Android Studio with JDK 17 or later, Android SDK platform 37

## Build

```bash
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

The debug build installs as `xyz.martelle.poincon.debug`, named « Poinçon debug »: beside the release, with its own account and tickets.

## Release

Release builds are signed with the key described in `keystore.properties` (ignored by git: `storeFile`, `keyAlias`), whose password is read from the `POINCON_KEYSTORE_PASSWORD` env var or the macOS Keychain item `poincon-keystore`. They are minified by R8 (`app/proguard-rules.pro` keeps what Angus Mail loads by name). Keep a copy of the keystore and its password off the Mac: Android refuses an update signed with another key, and the only way out is uninstalling, which wipes the account and the tickets.

`scripts/release.sh` prepares a release from a clean `main` that is not behind GitHub:

```bash
scripts/release.sh --dry-run 1.0.2   # builds and checks everything, then puts the version back and keeps nothing
scripts/release.sh 1.0.2
```

It bumps `versionCode`, sets `versionName`, runs the unit tests, builds the signed APK, checks its version and signing key, copies it to `build/poincon-1.0.2.apk`, then commits `chore: 🔖 release 1.0.2` and tags `v1.0.2` (signed). If a step fails, the version is put back.

Then publish it:

1. `git push && git push origin v1.0.2`
2. On GitHub, create a release from the `v1.0.2` tag (the script prints the link), and attach `build/poincon-1.0.2.apk`. Don't mark it as a pre-release: the app only sees the latest full release.

Installed apps pick it up within a day, or at once from Settings → Updates.

## Updates

The app updates itself from this repository's releases: once a day (and from the settings) it reads the latest release, compares its tag with the installed version, and offers the attached APK. Before handing it to Android's installer, it checks that the APK is Poinçon, newer, and signed with the same key. The first update asks to allow Poinçon to install apps; Android then confirms each install.

## License

[MIT](LICENSE). Poinçon is an independent project, not affiliated with SNCF.
