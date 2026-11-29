# afs-udan (Udaan) - Safalta Ki Udaan Foundation
Developer: Deepak Singh Rajput

Versions: Gradle 8.7, AGP 8.5.2, Kotlin 1.9.24, JDK 17, compileSdk/targetSdk 34, minSdk 24.

Build locally: `./gradlew assembleDebug` -> app/build/outputs/apk/debug/app-debug.apk
Build on GitHub: push to main, then Actions > Android Build > Artifacts > udaan-debug-apk.
Firebase later: add app/google-services.json and uncomment the Firebase lines in both build.gradle.kts files.
