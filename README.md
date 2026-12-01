# AFS Udaan 1.2
Developer: Deepak Singh Rajput - Founder of Safalta Ki Udaan

Gradle 8.7, AGP 8.5.2, Kotlin 1.9.24, JDK 17, compileSdk/targetSdk 34, minSdk 24.

Build: ./gradlew assembleDebug  |  Release: ./gradlew assembleRelease (needs a signing config to install).
R8 is off by default; app/proguard-rules.pro is ready. To enable, set isMinifyEnabled = true in app/build.gradle.kts.

Firebase: put google-services.json in app/ (the plugin is applied automatically when it exists).
Collections: classes (title, teacher, url, free, createdAt), tutorials (title, url, free, createdAt),
teachers/{uid}, live/current (isLive, title, schedule, streamUrl).
