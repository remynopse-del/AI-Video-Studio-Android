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


### No-GPU Android processing
- Android builds include an initial native Media3 MP4 export path, exposed as **Native Android MP4 export** when a video is selected in the Android app. It re-exports the selected clip using Android's media codec pipeline and saves through the Android document picker. Optional target-size input estimates a video bitrate from the selected trim duration; the device encoder may ignore the request, and the final size is reported rather than guaranteed.
- The existing browser/PWA FFmpeg.wasm path remains available for GIF and compatibility exports. It still has higher memory overhead on phones.
- Optional anonymous AI Horde image-to-image editing is available in the editor after explicit upload consent. It uses community volunteer workers; queues and availability are not guaranteed.
- ComfyUI/Colab remains an optional self-hosted GPU path, not a requirement for local editing.
- See [No-GPU architecture research](docs/NO_GPU_ARCHITECTURE.md) (from the studio folder) for design decisions, upstream issue references and limitations.
