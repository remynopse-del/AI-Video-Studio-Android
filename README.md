# Open Media Studio (Android + PWA)

A free/open-source-first media editor with a Progressive Web App and an Android WebView shell.

> AI integration research and a prioritised upstream shortlist: [docs/AI_TOOL_RESEARCH.md](docs/AI_TOOL_RESEARCH.md).
> Verified account fork inventory and next repositories to fork: [docs/GITHUB_AI_MEDIA_REPOSITORY_AUDIT.md](docs/GITHUB_AI_MEDIA_REPOSITORY_AUDIT.md).
> AI provider adapter architecture and privacy/job lifecycle: [docs/AI_PROVIDER_INTEGRATION_PLAN.md](docs/AI_PROVIDER_INTEGRATION_PLAN.md). This catalog does not vendor third-party code or model weights; each dependency and model licence must be reviewed before distribution.

## Current working features

- Still-image edits in Canvas: brightness, contrast, saturation, grayscale, blur, sharpen and resize.
- GIF and short-video conversion with FFmpeg.wasm: GIF optimization and MP4 H.264 output, with best-effort target-size attempts.
- Short clips are limited to 40 seconds; source files are limited to 250 MB. FFmpeg.wasm can require substantially more memory than the source file, especially on mobile.
- Optional AI Horde image-to-image processing through volunteer-run community workers. The user must explicitly consent before an image is uploaded; anonymous queue capacity and availability are not guaranteed.
- Optional self-hosted ComfyUI image-to-image integration. It requires a separately running ComfyUI server; the included Colab launcher requires a GPU and is not needed for local editing.
- Android native MP4 export using Media3/MediaCodec: trim, proportional resize, remove audio, progress, cancellation and best-effort target-size bitrate request. This uses the phone's supported media codec pipeline and does not require CUDA or an NVIDIA GPU.
- Android document picker for saving exported files. The selected source document URI is persisted where the document provider supports persistable grants.

## Build and install

GitHub Actions builds a debug APK on pushes to `main` and publishes the PWA to GitHub Pages.

- Repository: https://github.com/remynopse-del/AI-Video-Studio-Android
- PWA: https://remynopse-del.github.io/AI-Video-Studio-Android/
- APK: open the latest successful **Android APK** workflow run and download the `AI-Video-Studio-debug` artifact.

Local Android build requires JDK 17, Android SDK 35 and Gradle:

```bash
./gradlew --no-daemon assembleDebug
```

## Export accuracy and limitations

- A target file size is a best-effort request, not a guarantee. Media3 documents that device encoders may ignore requested bitrate settings; the app reports the actual output size.
- Very small output dimensions and uncommon source codecs may not be supported by every device encoder. The native width control enforces a safer lower bound, but device-level compatibility still needs physical-device testing.
- Native MP4 export currently runs while the Activity is alive. It is not yet a durable WorkManager job and may be interrupted if Android destroys the app process. The selected source URI is persisted, but export job state/output recovery is not.
- GIF and browser MP4 processing use FFmpeg.wasm in browser memory. This is convenient but memory-intensive on phones; use the native Android MP4 path for supported short MP4 clips.
- AI Horde and ComfyUI are optional remote AI paths. Local editing does not upload media. Never upload private or sensitive images to community services.
- CI compilation is not the same as physical-device verification. Test representative Android devices, codecs, portrait/landscape clips, VFR screen recordings, large files and cancellation before relying on the app for important footage.

## Optional cloud video-generation prototype

The `backend/` folder contains an experimental FastAPI adapter for a separately configured Agnes provider. It is not connected to the current editor UI and is not required for local media editing. It accepts 4–12 second generation requests; it does not implement ten-minute multi-scene generation, persistent job storage or a complete client polling/download flow. Provider access and pricing must be independently confirmed.

## Architecture notes

See [No-GPU architecture research](docs/NO_GPU_ARCHITECTURE.md) for the Media3/FFmpeg split, upstream compatibility issues and planned durable background export work.


### Background and large-file saving

- Android MP4 exports run as persisted WorkManager foreground work with a progress/cancel notification and a separate completion notification. The app can reopen the completed file after Activity recreation and prompt the user to save it.
- Completed MP4s remain in app-private storage until saved through Android's document picker. Dismissing the picker does not discard the output.
- Android WebView saves large GIF/MP4 files through bounded 256 KiB chunks into a private temporary file, then copies the completed file through the document picker. Incomplete temporary files are cleaned on cancellation or after the stale-file retention window.
- Media3 exports restart from the beginning after process interruption; they are not frame-checkpoint resumable. Android 15+ media-processing foreground services are time-limited, and Android 16 job quotas still apply to WorkManager-backed jobs.


## Security and dependency maintenance

GitHub CodeQL scans Kotlin/Java, JavaScript and Python, and Dependabot checks Gradle, GitHub Actions and backend Python dependencies weekly. See [third-party notices](THIRD_PARTY_NOTICES.md) for dependency licensing notes. The repository currently does not declare a project-wide source-code licence; a maintainer must choose one before redistribution rights can be assumed.


The repository includes the official Gradle 8.9 wrapper. Its distribution URL and SHA-256 are pinned in `gradle/wrapper/gradle-wrapper.properties`; use `./gradlew` so local builds, CI and CodeQL use the same Gradle version.
