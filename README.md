# VODKA PORT 0.1

Android launcher prototype built with Kotlin and Jetpack Compose.

## GTA VI intro stream

The intro screen embeds the official **Grand Theft Auto VI Launch Trailer** published by Rockstar Games. It is streamed from YouTube's official player; no video file is copied into this repository or APK.

- Official Rockstar Newswire: https://www.rockstargames.com/newswire/article/517572321a549a/watch-the-grand-theft-auto-vi-launch-trailer
- Official Rockstar video page: https://www.rockstargames.com/VI/media/videos
- Official Rockstar Games YouTube upload: https://www.youtube.com/watch?v=rz1B4B2yBZY
- Video ID: `rz1B4B2yBZY`

The player requests autoplay, preserves the video's native aspect ratio, and hides player controls. A **Skip** action is always available. Playback end advances to the launcher home screen. If the embed reports an error or does not initialize within 25 seconds, the app displays an offline/error fallback with **Continue without video** and **Retry** actions.

Playback requires an internet connection and may be affected by YouTube availability, regional restrictions, device policy, or embed settings. The app does not download or redistribute Rockstar video assets.

## Build

Requirements: JDK 17, Android SDK Platform 35, Android Build Tools 35.0.0, Gradle 8.9.

```bash
gradle assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

A GitHub Actions workflow at `.github/workflows/android.yml` builds the debug APK on pushes to `main` and on manual dispatch.

## Current limitations

VODKA PORT is an independent launcher prototype, not an Android port of GTA VI. The Play action can launch an already-installed compatible Android package entered in Settings. It cannot make the console/PC GTA VI executable run natively on Android. The on-screen controller test currently reports touch input inside the demo screen; it does not inject controls into unrelated apps.

Rockstar Games, Grand Theft Auto VI and related marks are owned by their respective rights holders. This project is unofficial and not affiliated with Rockstar Games or Take-Two Interactive.
