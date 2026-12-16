# AI Video Studio for Android

Native Android starter app for submitting AI video-generation jobs to a cloud backend.

## Current features

- Prompt-based video generation request UI
- Duration selector from 15 seconds to 10 minutes
- 16:9, 9:16 and 1:1 aspect ratios
- Standard, High and Ultra quality request presets
- HTTPS-only cloud API client
- GitHub Actions workflow that builds and uploads a debug APK

## Build

Requires JDK 17, Android SDK 35 and Gradle 8.x.

```bash
gradle assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## Cloud backend contract

Set the base URL in the app. The app sends:

`POST {BASE_URL}/v1/videos/generations`

JSON body:

```json
{
  "prompt": "A cinematic aerial shot of a futuristic coastal city",
  "duration_seconds": 60,
  "aspect_ratio": "16:9",
  "quality": "high"
}
```

Expected successful JSON response:

```json
{
  "id": "generation-job-id",
  "status": "queued"
}
```

Keep provider API keys on the backend. Do not embed secrets in the Android app or repository.

## Important implementation status

This repository contains the Android client starter and CI build workflow only. It does **not** include a video-generation model, cloud backend, job polling, generated-video playback, or download pipeline. A compatible backend and provider account/credentials must be deployed before video generation can work end-to-end. A ten-minute request is a requested duration; the selected provider/backend must support it or split and assemble clips.
