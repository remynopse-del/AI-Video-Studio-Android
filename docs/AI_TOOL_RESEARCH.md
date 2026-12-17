# AI media tool research and integration shortlist

Research snapshot: 2026-12-17  
Project: Open Media Studio (Android + PWA)  
Working branch: `dance-clip-enhancement-2026-12`

This is a research and engineering decision record. It does not vendor third-party code or model weights. Upstream source licences, custom-node licences, model-weight terms, dataset terms and hosted-service terms must be checked independently before redistribution or commercial use.

## Executive decision

Build a provider-neutral studio with three execution classes:

1. **On-device deterministic editing** for trim, resize, transcode, GIF, audio removal and safe export. This remains available offline and does not upload media.
2. **Community-hosted image inference** through AI Horde for occasional image-to-image work. This is the only currently identified no-account/no-card inference option in the project, but anonymous jobs receive the lowest queue priority and depend on volunteers.
3. **User-controlled remote GPU inference** through ComfyUI for high-quality inpainting, outpainting, image restoration and video workflows. The user must supply a running endpoint or launch a free GPU notebook when available. No free GPU uptime is guaranteed.

Do not treat a GitHub fork as compute capacity. Do not make large diffusion/video models a requirement for opening or using the Android app.

## Findings from current upstream documentation

### ComfyUI: best extensible remote engine

The native ComfyUI server exposes HTTP and WebSocket routes including `/prompt`, `/history/{prompt_id}`, `/queue`, `/interrupt`, `/upload/image`, `/upload/mask` and `/view`. The current studio's native adapter uses the legacy upload/submit/history/view flow. This is suitable as a compatibility path but should not be the only future integration.

Comfy's newer versioned API v2 is designed for external applications: versioned contracts, idempotent submission, durable job IDs, poll-first recovery, asset uploads and retrievable outputs. A self-hosted ComfyUI instance serves this API through the separate `comfy-api-proxy` service. The proxy binds to loopback by default; if exposed remotely, it must be protected with a bearer token or an authenticated reverse proxy. Comfy Cloud API access is paid, so it is not a free default.

**Decision:** implement a v2 adapter when the app can store durable job state; retain the existing legacy adapter for ordinary user-hosted ComfyUI servers. Never expose a Comfy API key in the PWA bundle or APK.  
References:
- https://github.com/Comfy-Org/docs/blob/main/development/comfyui-server/comms_routes.mdx
- https://github.com/Comfy-Org/docs/blob/main/openapi-v2.yaml
- https://github.com/Comfy-Org/docs/blob/main/development/api-development/sdks-design.mdx
- https://github.com/Comfy-Org/docs/blob/main/development/comfyui-server/api-proxy.mdx
- https://support.comfy.org/articles/2703236295-comfy-api-deploy-your-comfyui-workflow-as-an-api

### AI Horde: practical free image path, with limits

AI Horde is a volunteer-run distributed inference service. Anonymous use is supported with the public anonymous key, but anonymous requests have the lowest priority. Workers choose which models they host; model availability and queue time change as workers connect and disconnect. Jobs can remain queued or expire if no compatible worker is available. Image-to-image is supported; denoising strength determines how strongly the source image can change. A mask can constrain edits when using the appropriate painting/mask flow.

The studio already submits image-to-image requests with explicit user consent. It must continue to disclose that the image is sent to a community service. Avoid private, confidential or sensitive media. Do not promise a completion time.

**Decision:** keep Horde as optional image-to-image only. Add queue diagnostics, cancellation where supported, source-image dimension validation, and a clear retry state. Do not represent Horde as a video model host.  
References:
- https://github.com/Haidra-Org/AI-Horde
- https://github.com/Haidra-Org/AI-Horde/blob/main/README_integration.md
- https://aihorde.net/docs/image/settings/img2img/
- https://aihorde.net/docs/image/learn/img2img/
- https://stablehorde.net/docs/image/learn/concepts_horde/

### LanPaint: best fit for video mask editing/outpainting research

LanPaint is a ComfyUI custom-node package for mask-constrained image inpainting/outpainting and video inpainting/outpainting. It includes a video mask editor with interpolated masks and Wan 2.2 video workflows. The upstream README recommends keeping Wan 2.2 video inpainting at 40 frames or fewer for stability. Its published benchmark for 40-frame 480p workflows reports roughly 38–40 GB VRAM; 81-frame examples report roughly 40–43 GB VRAM. Those figures are for the listed Wan 2.2 14B FP8 setup on an RTX Pro 6000 and are not universal requirements, but they demonstrate why this cannot run on an ordinary Android phone or a CPU-only runner.

LanPaint's upstream licence is GPL-3.0. Its nodes do not include the GPU capacity or model weights required to run the workflows.

**Decision:** prioritize LanPaint as the first advanced ComfyUI workflow target for video inpainting/outpainting, but only through a separately provisioned GPU worker. Start with still-image mask workflows before video. Check GPL obligations and all model terms before bundling or redistributing.  
References:
- https://github.com/scraed/LanPaint
- https://comfy.org/cloud/supported-nodes/LanPaint/

### Mobile inference: possible for selected small models, not large video diffusion

ONNX Runtime supports Android execution through CPU, XNNPACK and NNAPI. Performance depends on the phone, model graph, quantization and operator coverage. Android's NNAPI has been deprecated in Android 15; Android recommends considering alternatives for performance-critical workloads. This means a mobile AI path should be experimental and capability-tested, not assumed to be accelerated on every handset.

RIFE ncnn Vulkan is an inference implementation for frame interpolation, but its upstream release instructions focus on desktop operating systems and do not establish a ready-to-install Android APK integration. Real-ESRGAN ncnn Vulkan is another promising native path, but Android ARM64/Vulkan packaging, device-driver compatibility, memory use and performance need an explicit build and device test.

**Decision:** do not add heavyweight model dependencies to the Android APK yet. Prototype one quantized background-removal or image-restoration model with ONNX Runtime CPU/XNNPACK first; treat NNAPI/Vulkan as optional accelerators. For RIFE/Real-ESRGAN, use a dedicated Android NDK/ncnn build only after a real target-device benchmark.  
References:
- https://onnxruntime.ai/docs/tutorials/mobile/
- https://onnxruntime.ai/docs/execution-providers/NNAPI-ExecutionProvider.html
- https://developer.android.com/ndk/guides/neuralnetworks/
- https://github.com/nihui/rife-ncnn-vulkan
- https://github.com/xinntao/Real-ESRGAN-ncnn-vulkan

### Video2X: useful orchestration, licensing caution

Video2X combines video super-resolution and interpolation backends, including ncnn-based tools such as RIFE and Real-ESRGAN. Its upstream project is AGPL-3.0 and its dependency table contains separate licences. This is useful as a reference or separately hosted service, but adopting it into a distributed combined app requires a deliberate AGPL compliance review.

**Decision:** do not embed Video2X into the Android APK. Prefer calling a separately deployed worker or integrating compatible permissively licensed components individually after legal review.  
Reference: https://github.com/k4yt3x/video2x

### Free GPU notebooks: fallback only, never a promise

Google Colab's free tier may provide GPUs, but availability and usage limits are dynamic and not guaranteed. Runtime lifetimes, idle timeouts and accelerator availability vary. It is useful for manual experiments and short user-started jobs, not a dependable always-on backend or unattended production queue.

**Decision:** keep the Colab notebook as an optional manual launch path. Clearly explain that users may receive CPU-only runtime or no GPU, and that a session can terminate. Do not build app reliability around a free notebook remaining online.  
Reference: https://research.google.com/colaboratory/faq.html

## Current repository assessment

- The studio has a local Canvas image editor, browser FFmpeg.wasm GIF/MP4 processing, Android native MP4 export, AI Horde image-to-image and legacy ComfyUI image-to-image.
- The Android and PWA copies of the studio assets must remain byte-identical; CI checks this.
- The current ComfyUI starter workflow is an image-to-image graph and expects a checkpoint filename that exists on the configured ComfyUI server.
- The current AI Horde path supports still-image image-to-image only. It does not implement temporal video inpainting, video outpainting, or object tracking.
- The experimental Agnes backend is not connected to the editor and is not a free/open-source inference path.
- The project source licence is not yet declared. Do not assume that the collection of third-party forks grants redistribution rights for a combined binary.

## Integration roadmap, ordered by value and feasibility

| Priority | Feature | Preferred implementation | Why |
|---|---|---|---|
| P0 | Reliable local editing/export | Existing Canvas + Android Media3/MediaCodec + FFmpeg.wasm fallback | Works without cloud, GPU or account. |
| P1 | AI image-to-image reliability | Harden AI Horde request validation, queue display, timeout/cancel and output verification | Uses volunteer compute without a card; already partly integrated. |
| P1 | ComfyUI connection diagnostics | Test endpoint without uploading media; discover features and model/node availability | Reduces failed uploads and avoids unnecessary data transfer. |
| P2 | Image inpainting/outpainting | ComfyUI API workflow with mask upload and LanPaint/standard inpaint node templates | Best controllable route for object removal and generative fill. |
| P2 | Background removal | Benchmark rembg/ONNX model on CPU/XNNPACK; optional server fallback | More bounded than diffusion and potentially practical on-device. |
| P3 | Photo/frame restoration | Real-ESRGAN or GFPGAN as remote workflow first; then device benchmark | Good visible quality gains; model/runtime compatibility needs testing. |
| P3 | Frame interpolation | RIFE remote workflow first; optional ncnn Vulkan native build later | Video processing is compute-intensive and needs careful frame/audio muxing. |
| P4 | Video object removal/outpainting | ProPainter/DiffuEraser/VideoPainter or LanPaint workflows on a remote GPU | Temporal consistency and VRAM requirements make this unsuitable for the phone. |
| P5 | Text/image-to-video generation | LTX-Video, Wan or Hunyuan via remote GPU only | Highest compute, model licence and hosting uncertainty. |

## Security, privacy and reliability requirements

- A provider connection test must not upload media.
- Before each upload, display the provider, exact host, file name/type/size, purpose and retention/privacy notice; require a separate affirmative consent for that job.
- Do not send private or sensitive images to community workers.
- Use HTTPS for remote hosts. Permit HTTP only for explicit localhost/private-LAN self-hosting.
- Do not put API tokens in APK resources, JavaScript source, Git history, URLs, logs or crash reports.
- Reject URL credentials and unexpected URL schemes; do not build an open proxy or fetch arbitrary callback URLs.
- Validate MIME type, dimensions, duration, frame count, upload size and output size before processing.
- Treat workflow JSON and custom nodes as user-controlled server configuration. Never install custom nodes or model files automatically.
- Preserve the source file; save outputs separately and verify their MIME type and size.
- Make jobs resumable where possible. Persist provider, remote job ID, timestamps and status, but never raw credentials.
- Make cancellation truthful: if the provider does not support cancelling an active job, explain that local polling can stop but remote work may continue.
- Keep CI independent of GPU availability. GPU integration tests should be manual/optional and clearly labelled.

## Research references

- ComfyUI server API routes: https://github.com/Comfy-Org/docs/blob/main/development/comfyui-server/comms_routes.mdx
- Comfy API v2 contract: https://github.com/Comfy-Org/docs/blob/main/openapi-v2.yaml
- Comfy API v2 SDK design: https://github.com/Comfy-Org/docs/blob/main/development/api-development/sdks-design.mdx
- Comfy API proxy: https://github.com/Comfy-Org/docs/blob/main/development/comfyui-server/api-proxy.mdx
- AI Horde integration: https://github.com/Haidra-Org/AI-Horde/blob/main/README_integration.md
- AI Horde image-to-image: https://aihorde.net/docs/image/settings/img2img/
- LanPaint: https://github.com/scraed/LanPaint
- ONNX Runtime Android: https://onnxruntime.ai/docs/tutorials/mobile/
- Android NNAPI deprecation: https://developer.android.com/ndk/guides/neuralnetworks/
- RIFE ncnn Vulkan: https://github.com/nihui/rife-ncnn-vulkan
- Real-ESRGAN ncnn Vulkan: https://github.com/xinntao/Real-ESRGAN-ncnn-vulkan
- Video2X licence/dependencies: https://github.com/k4yt3x/video2x
- Google Colab resource limits: https://research.google.com/colaboratory/faq.html

## AI Horde masked inpainting and cancellation integration (2026-12-17)

The browser and Android editor now expose an optional painted-mask path for AI Horde image edits. The mask is drawn on a canvas at the same resized dimensions as the WebP source image; white brush strokes mark the region to regenerate and black remains protected. The request switches from `source_processing: img2img` to `source_processing: inpainting` and supplies the WebP mask as `source_mask`. The source image and mask are only submitted after the existing explicit consent checkbox is selected.

The editor also exposes cancellation using `DELETE /api/v2/generate/status/{id}`. Cancellation removes waiting work, but the service documentation warns that work already assigned to a volunteer worker may finish and may still be charged. Therefore the UI reports cancellation as a request, not a guarantee that all processing has stopped.

Compatibility notes:
- AI Horde documents `source_mask` as a base64-encoded WebP mask for inpainting/outpainting; if omitted, the mask must be embedded in the source image alpha channel.
- The editor sends the painted mask separately, so it does not depend on alpha-channel mask encoding.
- Masked requests can be skipped when volunteer workers do not support painting; a queue timeout or unsupported-worker response remains possible.
- Anonymous requests remain lowest priority. This integration is not a free GPU running on the Android phone; remote volunteer capacity and model support vary.
- The editor limits the uploaded source image to 1024 px on its longest side and aligns working dimensions to 64-pixel increments. Mask and source dimensions are kept identical.
- A changed source image invalidates the old mask in the UI. Users should review the painted area carefully before submitting.

Primary references:
- AI Horde API endpoint catalogue: https://aihorde.net/api/ (POST generate/async, GET generate/check, GET generate/status, DELETE generate/status).
- AI Horde image-to-image guide: https://api.stablehorde.net/docs/image/learn/img2img/
- AI Horde API integration guide: https://github.com/Haidra-Org/AI-Horde/blob/main/README_integration.md
- AI Horde generation request schema documents `source_mask` as base64 WebP and `source_processing` modes: https://horde-sdk.readthedocs.io/en/latest/reference/api/horde_sdk/ai_horde_api/apimodels/generate/async_/
- Cancellation semantics: https://haidra-org.github.io/AI-Horde/how-to/send_text_generation_requests/ (the image API also exposes DELETE on generate/status; assigned work may still finish).

## AI Horde inpainting compatibility and queue diagnostics (2026-12-17)

The current browser/Android AI Horde request uses the documented asynchronous generation endpoint with `source_processing: "inpainting"` and a base64 WebP `source_mask`. The SDK request schema explicitly permits a base64-encoded WebP mask for inpainting/outpainting. White mask pixels mark the area to regenerate; black pixels protect the source. The dedicated inpainting tutorial recommends denoising strength 1 and an inpainting-trained model; the app now sends strength 1 when a painted inpainting mask is enabled, while retaining the adjustable strength slider for unmasked img2img.

A no-upload availability check now calls `GET /api/v2/status/performance` and displays general image worker count, thread count and queued/processing requests. These figures are not proof that a worker supports a particular model or mask. Per-request `is_possible`, `wait_time`, `waiting` and `processing` fields are used where available to provide more useful queue feedback. The polling window is 30 minutes; after timeout the client makes a best-effort DELETE cancellation request rather than abandoning an active request.

Official compatibility references:
- Inpainting mode and mask behavior: https://aihorde.net/docs/image/learn/inpainting/
- Source mode compatibility and supported model families: https://aihorde.net/docs/image/settings/source/
- API request schema for `source_mask` (base64 WebP) and `source_processing`: https://horde-sdk.readthedocs.io/en/latest/reference/api/horde_sdk/ai_horde_api/apimodels/generate/async_/
- Performance endpoint response fields: https://horde-sdk.readthedocs.io/en/stable/reference/api/horde_sdk/ai_horde_api/apimodels/status/
- Queue feasibility and per-request eligible worker caveats: https://haidra-org.github.io/AI-Horde/explanation/request_feasibility_and_queue_pressure/
- Cancellation endpoint and integration recommendations: https://github-wiki-see.page/m/Haidra-Org/AI-Horde/wiki/Integration-Guide

Model/worker availability changes continuously. The app does not hardcode a model that might not exist or be available; users should understand that anonymous priority is low and that an online worker count does not guarantee a compatible inpainting worker.

## AI Horde canvas outpainting implementation (2026-12-17)

The mask editor now includes canvas expansion presets (25%, 50% or 100% added on every side). It centers the resized original image on a larger canvas, marks the new border white in the mask, and leaves the original image area transparent in the mask overlay. On submission it sends the expanded source image and matching WebP mask with `source_processing: "outpainting"`. Without expansion, the same painted-mask workflow sends `source_processing: "inpainting"`. The API schema explicitly supports both modes and the same optional base64 WebP mask field.

Output dimensions are aligned to 64-pixel increments and capped at 3072 pixels per side. Expansion is centered and preserves the source image's resized dimensions rather than stretching it to fill the larger canvas. The model must infer the added scene; large expansions are less reliable, so smaller steps are recommended. Worker/model compatibility varies, especially for masked modes.

References:
- AI Horde outpainting instructions: https://horde.stablehorde.net/docs/image/settings/outpainting/
- Source modes and model-family compatibility: https://aihorde.net/docs/image/settings/source/
- API `source_mask` schema: https://horde-sdk.readthedocs.io/en/latest/reference/api/horde_sdk/ai_horde_api/apimodels/generate/async_/
