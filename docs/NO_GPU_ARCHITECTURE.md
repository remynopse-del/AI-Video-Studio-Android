# Free, no-GPU architecture and implementation notes

Updated: 2026-12-17

## Current product behavior

- The Android app remains a WebView wrapper around the PWA editor.
- Browser-local still-image edits use Canvas.
- GIF and MP4 exports use FFmpeg.wasm and have memory/performance limits on mobile.
- ComfyUI remains an optional self-hosted image-to-image path; the existing Colab launcher requires CUDA and is GPU-only.
- A new opt-in AI Horde image-to-image path uses volunteer-hosted compute and does not require a local GPU or API token. Anonymous usage is lowest priority and may be rate-limited or unavailable. The image is uploaded only after explicit consent.
- AI Horde requests are polled at intervals greater than one second, and the client times out after ten minutes rather than polling indefinitely.

## Recommended Android media architecture

The native app should gradually move common video operations out of WebView memory and into Android's media stack.

1. **Media3 Transformer** for supported MP4 edits: trim, resize, rotation, overlays, effects and export. It uses Android MediaCodec hardware codecs when available; this is fixed-function media hardware, not a requirement for an NVIDIA/CUDA GPU.
2. **FFmpeg adapter** for GIF output, uncommon containers/codecs and advanced rate-control options where a suitable Android FFmpeg build is legally distributable.
3. **WorkManager** for durable background export, cancellation, progress notifications and retry.
4. **Storage Access Framework / content URIs** for input and output. Avoid Base64 transport of full video files through JavaScript interfaces.
5. A capability-aware router should select an engine based on requested operation, source codec/container, device encoder/decoder support and output format. It must surface fallback and failure reasons.

Media3 implementation caveats from AndroidX issue tracker research:
- Small output dimensions can be below a device encoder's supported minimum; do not assume every resolution is encodable. Validate dimensions and offer a supported fallback. See https://github.com/androidx/media/issues/3451.
- Device-specific frame-rate metadata and library-version regressions have caused export failures; pin a tested stable Media3 release and test representative OEM devices. See https://github.com/androidx/media/issues/3399.
- Variable-frame-rate files with long gaps between video samples have caused Transformer stalls on some versions/devices. Add timeout/watchdog handling and test screen recordings. See https://github.com/androidx/media/issues/3357.
- Encoder input buffers can consume substantial memory; AndroidX maintainers have discussed limiting frames buffered by Transformer. Benchmark low-memory phones before tuning. See https://github.com/androidx/media/issues/2342.

## Free AI image editing

### AI Horde (implemented as an optional first provider)

- Public, community-run distributed inference using volunteer workers.
- Anonymous API key is documented as `0000000000`; anonymous requests have the lowest priority and may be restricted under load.
- Native API is asynchronous: submit to `/api/v2/generate/async`, check `/api/v2/generate/check/{id}`, then retrieve `/api/v2/generate/status/{id}`.
- Polling more often than once per second is unnecessary; this client polls every 2.5 seconds and has a ten-minute client-side timeout.
- Image-to-image support is documented by the service; actual worker/model availability is variable.
- The current integration sends a resized JPEG (maximum 1024 px long edge), a prompt, denoising strength and a single image request. Browser CORS, API schema changes, worker support and anonymous admission remain external dependencies.
- Do not upload private/sensitive images. Explicit consent is required in the UI.

References:
- https://github.com/Haidra-Org/AI-Horde
- https://github.com/Haidra-Org/AI-Horde/blob/main/README_integration.md
- https://github.com/Haidra-Org/AI-Horde/blob/main/README_return_codes.md

### Cloudflare Workers AI (not enabled in client yet)

Cloudflare documents 10,000 Neurons/day on its free allocation, with model-specific usage and limitations. This is not an unlimited free image-editing entitlement. Some models require a paid billing method. If integrated, deploy a Worker proxy, store credentials server-side, enforce request quotas, and verify the exact image-to-image model's current free eligibility before advertising it.

- https://developers.cloudflare.com/workers-ai/platform/pricing/
- https://developers.cloudflare.com/workers-ai/

### ComfyUI

Keep as an advanced self-hosted option. The existing Colab notebook checks for CUDA, so it must be labelled GPU-only. CPU-only diffusion on Android/Colab is not a practical default.

## Open-source implementations reviewed

- https://github.com/naveenneog/ActionCut — Compose, clean architecture, timeline domain, Media3 Transformer and WorkManager.
- https://github.com/Inexra/opencut-mobile — lean Media3 editing baseline and Storage Access Framework.
- https://github.com/marcomorosi06/FFmpegGUI — engine ports, URI staging, command generation, cleanup and cancellable background jobs.
- https://github.com/JMR-dev/LibreMediaConverter — Media3/FFmpeg routing and quality-tier separation.
- https://developer.android.com/media/implement/editing-app — official Android editing guide.

## Next engineering milestones

1. Add a native Media3 export module and a dedicated Android picker/action so source content URIs stay native; do not move whole video byte arrays through WebView.
2. Add WorkManager export jobs and persist job state.
3. Implement engine routing and format/codec capability checks.
4. Keep PWA/browser export as a compatibility path with conservative memory limits.
5. Add device tests for H.264/AAC MP4, VFR screen recordings, portrait clips, low-resolution clips, large files and cancellation.
6. Add an optional Cloudflare Worker only after validating a currently free image-to-image model and its request limits.

## Honest limitations

- AI Horde is free community compute, not guaranteed capacity or a service-level agreement.
- The current AI Horde integration is newly added and has not yet been tested against a live request from the app. Anonymous queue admission, CORS and exact worker/model compatibility need an end-to-end test.
- Cloudflare's free allocation can be exhausted and is not a guarantee of free image editing for every model.
- Media3 is not yet wired into the current Android UI/export pipeline. The current local video path remains FFmpeg.wasm until the native module is implemented and device-tested.
- No CI build result or physical-device result should be described as verified until the corresponding workflow/test actually passes.
