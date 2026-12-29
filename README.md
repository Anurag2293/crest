# Crest

An Android app for following cricket, football, chess and Formula 1. Home is one large block per team you follow, in its color and with its logo, showing the live score, the latest result or the next match in your own time zone. Whoever is playing is at the top.

Tap a block for that team's page. Below the blocks, each sport has a page with everything else: tables, results, scorecards and chess boards.

Native Kotlin and Jetpack Compose, package `com.anurag.crest`, Android 10 and later.

## Install

Download the APK from the [latest release](https://github.com/Anurag2293/crest/releases/latest) and open it on the phone.

To keep it up to date with [Ferry](https://github.com/Anurag2293/mac-tools/tree/main/ferry), run this once on the Mac:

```bash
ferry apps add Anurag2293/crest
```

## Data

| Sport | Source | Key | Terms |
|---|---|---|---|
| Formula 1 | [Jolpica](https://github.com/jolpica/jolpica-f1) for results, [f1calendar](https://github.com/sportstimes/f1) for session times | None | CC BY-NC-SA 4.0, MIT |
| Chess | [Lichess broadcasts](https://lichess.org/api) | None | Public API |
| Football | [football-data.org](https://www.football-data.org) | Free | Football data provided by the Football-Data.org API |
| Live cricket | [CricketData](https://cricketdata.org) | Free, 100 requests a day | Personal, non-commercial use |
| Cricket scorecards | [Cricsheet](https://cricsheet.org) | None | ODC Attribution License |

## Logos

The app downloads each logo to the phone when it is first shown: football from football-data.org, cricket and Formula 1 from the lead image of the team's Wikipedia article, and chess artwork from Lichess. Other cricket sides use CricketData's image, and a team without one shows its name. Logos are trademarks of their owners, so never commit one to this repository, screenshots included.

## Keys and limits

Enter the two keys in the app's Settings. They stay on the phone and are left out of backups. Never commit a key: this repository is public and football-data.org's terms forbid it.

Every source has a disk cache and a request limit below the provider's own (`data/Net.kt`). There is no free live timing for Formula 1, so results appear after each session.

## Build

Needs the Android SDK (platform 35) and JDK 21, whose path is set in `gradle.properties`.

```bash
echo "sdk.dir=/opt/homebrew/share/android-commandlinetools" > local.properties
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
./gradlew testDebugUnitTest assembleDebug
# app/build/outputs/apk/debug/app-debug.apk
```

The parser tests run against saved responses from the real services in `app/src/test/resources`.

## Release

A push to `main` that touches the app publishes a GitHub Release tagged `android-v<versionName>` with the signed APK. A pull request builds the same APK as a workflow artifact without publishing. `versionCode` is the HEAD commit's time in seconds since 2026-01-01 UTC.

The release key is `~/.config/crest/release.keystore`, with its password in `keystore.properties` next to it. CI gets the same key from the repository secrets `CREST_KEYSTORE_B64` and `CREST_KEYSTORE_PASSWORD`, and refuses to publish an APK signed with any other key. Do not delete it: a new key means uninstalling the app first.

The fonts (Barlow and Barlow Condensed) and the chess pieces (from Noto Sans Symbols 2) are under the SIL Open Font License, in `licenses/`.
