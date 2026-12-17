# Open Media Studio PWA

Android-first installable browser editor. Current functionality:
- Image brightness/contrast, resize and PNG/JPEG/WebP export using Canvas.
- GIF/video conversion using FFmpeg.wasm in the browser.
- 40-second video validation and 250 MB upload selection limit.
- No upload required for local editing.
- PWA installation from Chrome on Android.

## Deploy
The GitHub Pages workflow publishes this directory at the repository Pages site. Enable Pages from GitHub Actions if required. Visit the published URL in Android Chrome → ⋮ → Install app.

## Limits
FFmpeg.wasm downloads a large WebAssembly runtime and can be memory-intensive on phones. Very large media may fail on lower-memory devices. Current prompt field provides operation shortcuts; it does not yet implement arbitrary generative instructions. AI object removal, background replacement, pose changes and identity-preserving video edits need a configured model workflow (e.g. ComfyUI on a GPU host) and workflow-specific input/output adapter. No permanently free hosted GPU is guaranteed.