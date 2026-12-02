# AFS Udaan 1.2
Developer: Deepak Singh Rajput - Founder of Safalta Ki Udaan

Gradle 8.7, AGP 8.5.2, Kotlin 1.9.24, JDK 17, compileSdk/targetSdk 34, minSdk 24.

Build: ./gradlew assembleDebug  |  Release: ./gradlew assembleRelease (needs a signing config to install).
R8 is off by default; app/proguard-rules.pro is ready. To shrink the APK, set isMinifyEnabled = true and
isShrinkResources = true in app/build.gradle.kts, then test PDF reading, sign-in and uploads on a release build.

Firebase: app/google-services.json (the plugin is applied automatically when it exists).
Rules to publish: firebase/firestore.rules and firebase/storage.rules.
First admin: in the Firebase console create a document admins/<your-auth-uid> (any field), then sign in with that account.
Collections: classes, tutorials, questions, users, teachers, blocked, admins, live/current.
