# Third-party notices

This file records the principal runtime and test dependencies currently referenced by the project. It is not a substitute for the complete licence texts or a legal review.

| Component | Version | Licence / notice |
|---|---:|---|
| `@ffmpeg/ffmpeg` browser wrapper | 0.12.10 | MIT |
| `@ffmpeg/util` | 0.12.1 | MIT |
| `@ffmpeg/core` WebAssembly binary | 0.12.6 | The WebAssembly core contains FFmpeg code. FFmpeg is LGPL v2.1+ by default; optional GPL components can change the resulting licence. Verify the exact binary build configuration before mirroring or redistributing it. |
| AndroidX Media3 Transformer / Common / Effect | 1.6.1 | Apache License 2.0 |
| AndroidX WorkManager | 2.12.0 | Apache License 2.0 |
| AndroidX Activity, Compose, Lifecycle and WebKit | Declared versions in `app/build.gradle.kts` | Apache License 2.0 |
| Kotlinx Coroutines Android | 1.9.0 | Apache License 2.0 |
| JUnit | 4.13.2 | Eclipse Public License 1.0 |

## Upstream licence references

- [FFmpeg legal and licensing information](https://ffmpeg.org/legal.html)
- [FFmpeg.wasm source and releases](https://github.com/ffmpegwasm/ffmpeg.wasm)
- [AndroidX Media source licence](https://github.com/androidx/media/blob/release/LICENSE)
- [AndroidX Work source](https://github.com/androidx/androidx/tree/androidx-main/work)
- [JUnit 4 licence](https://github.com/junit-team/junit4/blob/main/LICENSE)

AI Horde and ComfyUI are optional external services or servers; their server-side code is not bundled in this Android APK. The PWA loads the pinned FFmpeg wrapper and core assets from a CDN at runtime.

## Project licence status

There is currently no repository-level `LICENSE` file declaring the licence for this project's own source code. This notices file does not grant rights to redistribute or modify the project. The repository owner should choose and add a project licence before presenting the app itself as legally open source or authorizing redistribution.
