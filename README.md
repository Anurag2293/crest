# Crest

A personal Android app for following sports: cricket, football, chess and Formula 1 to start with.
Native Kotlin and Jetpack Compose, package `com.anurag.crest`.

The home screen lists the sports. No data source is connected yet.

## Build

Needs the Android SDK (platform 35) and JDK 21, whose path is set in `gradle.properties`.

```bash
echo "sdk.dir=/opt/homebrew/share/android-commandlinetools" > local.properties
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
./gradlew assembleDebug
# app/build/outputs/apk/debug/app-debug.apk
```
