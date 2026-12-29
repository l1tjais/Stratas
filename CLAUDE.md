# Stratas: notes for Claude

Personal Android app for jais (Galaxy Z Flip 5; their girlfriend uses it on an S23). Goal: organize their whole life in one place and keep screen time low. Data stays on the phone. Kotlin + Jetpack Compose, single `app` module, package `com.l1tjais.stratas` (never change it: phones would stop updating).

## Releasing (automatic; do it after every user-facing change, without asking)
1. Write plain-English notes in `app/src/main/assets/whats_new.md`: what was added, changed or removed, from the user's point of view. No technical words (no "refactor", "API", "Compose", class names). Headings with `#`, bullets with `-`. Replace the previous version's notes.
2. Commit with Claude as co-author and push to `main`.
3. `.github/workflows/publish.yml` builds a signed APK (version `appVersion.<commit count>`) and publishes a GitHub release. Installed apps update themselves from it. Pushes that touch only docs don't publish.

Signing: the key comes from repo secrets `STRATAS_KEYSTORE` (base64 keystore) and `STRATAS_KEY_PASSWORD`. A copy lives in `/mnt/project-files/stratas-signing/`. Never commit it, and never replace it: phones would refuse updates and need a reinstall.

## In-app updates
`update/Updater.kt` reads `releases/latest` of `l1tjais/stratas`, takes the build number from the tag's last part, downloads the `.apk` asset and installs it with PackageInstaller (no user tap where Android allows). It runs on every app open and every 6 hours in the background (`UpdateWorker`).

## Build locally
Needs JDK 17+ and the Android SDK (platform android-37.2). `./gradlew assembleDebug`.
