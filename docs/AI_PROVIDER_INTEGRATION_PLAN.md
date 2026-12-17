# AI provider integration architecture

Status: design specification; no provider credentials or media are uploaded by this document.

## Product rule

Open Media Studio must remain useful with no AI server, no GPU, and no paid account. Local Android/FFmpeg operations are the baseline. AI providers are optional, independently configured adapters.

## Provider capability contract

Every provider adapter must expose:

- `id`, `displayName`, `kind` (`local`, `self_hosted`, or `hosted`).
- Capabilities: `image_generation`, `image_edit`, `image_inpaint`, `image_outpaint`, `video_generation`, `video_inpaint`, `video_outpaint`, `video_upscale`, `frame_interpolation`, `background_remove`.
- Supported media MIME types, maximum input bytes, maximum duration, and accepted dimensions.
- Compute requirements and whether inference is on-device, user-hosted, or third-party hosted.
- Authentication method and whether the provider can be used without payment.
- Retention disclosure URL and a human-readable upload-consent statement.

The UI must never infer that a public repository means free hosted inference. "Free/open-source code" and "free compute" are separate fields.

## Adapter lifecycle

1. User selects an operation and a provider.
2. App validates file type, byte size, duration, dimensions and provider limits before upload.
3. App displays provider name, destination host, media being sent, retention disclosure, and any cost/credit uncertainty.
4. User explicitly confirms this specific upload.
5. Adapter creates a job and returns a provider-neutral job ID.
6. UI polls or subscribes for progress; polling is authoritative and must recover after app restart.
7. User may cancel. If provider cancellation is unsupported, say so rather than faking it.
8. Result is downloaded to app-private storage, verified by MIME type and size, then offered as a new output. Never overwrite the source.
9. Temporary files and credentials are cleared according to retention rules.

## Provider-neutral job states

`validating`, `awaiting_consent`, `uploading`, `queued`, `running`, `succeeded`, `failed`, `cancel_requested`, `cancelled`, `expired`.

A job record should contain provider ID, remote job ID, created/updated timestamps, status, progress if known, error category, output metadata, and source hash. Do not store raw access tokens in the job record.

## ComfyUI adapter

Preferred first self-hosted adapter because it supports workflow execution, progress and output retrieval. Official documentation describes the existing server API and a newer versioned Comfy API v2. Prefer the versioned API when the configured server exposes it; support the native `/prompt`, `/history/{prompt_id}`, `/queue`, `/interrupt`, `/upload/image`, and `/view` routes only as a compatibility mode.

References:
- https://github.com/Comfy-Org/docs/blob/main/development/comfyui-server/comms_routes.mdx
- https://github.com/Comfy-Org/docs/blob/main/development/api-development/sdks-design.mdx
- https://github.com/Comfy-Org/comfy-api-proxy

### Security requirements

- Accept only HTTPS endpoints except explicit localhost/private-LAN self-hosting configuration.
- Reject URL credentials, unexpected ports, redirects to other hosts, and non-HTTP(S) schemes.
- Do not proxy arbitrary URLs or fetch user-supplied callback URLs (SSRF protection).
- Do not put ComfyUI tokens in JavaScript bundles, APK resources, logs, or Git history.
- For browser-to-server access, require a user-configured CORS-enabled endpoint or route through a controlled backend.
- Apply strict upload size, MIME, duration, frame-count, response-size, and timeout limits.
- Treat workflow JSON and custom nodes as untrusted executable server-side configuration. The app should not install nodes automatically.
- Do not load model weights automatically or imply that model licences follow the repository code licence.

## Initial provider catalogue

| Provider | Initial tasks | Execution | Caveats |
|---|---|---|---|
| ComfyUI / Comfy API | image edit, inpaint, outpaint, video workflows | user-hosted or paid hosted deployment | User supplies endpoint and workflow; model/node licences vary. |
| AI Horde | community image generation/edit | volunteer hosted workers | Best-effort availability and queue; explicit upload consent. |
| LanPaint workflows | image/video inpaint/outpaint | ComfyUI custom nodes/workflows | GPL-3.0 project; check node and model requirements. |
| ProPainter | video object removal | remote GPU worker | Heavy model; not phone CPU workload. |
| DiffuEraser / VideoPainter | video object removal/inpainting | remote GPU worker | Research pipelines; test temporal stability and model terms. |
| Real-ESRGAN | image/frame upscale | optional remote or Vulkan/ncnn experiment | Benchmark device memory and speed. |
| RIFE | frame interpolation | optional remote or Vulkan/ncnn experiment | Benchmark device memory and speed. |
| rembg | image background removal | CPU-capable server or device experiment | Model/runtime footprint varies. |
| LTX-Video / Wan / Hunyuan | video generation | remote GPU | Do not claim free compute based on open source. |

## Android no-GPU roadmap

P0: Keep local trim, resize, transcode, GIF, audio removal, and export independent of providers.

P1: Implement provider registry and connection test; no uploads during connection test.

P2: Implement Comfy API v2 job submit/status/result adapter with persistent WorkManager jobs and user-triggered consent.

P3: Implement native ComfyUI compatibility adapter and image upload.

P4: Add image inpainting/outpainting workflows, then video processing as bounded remote jobs.

P5: Add capability-specific adapters for video generation and enhancement only after API and licensing tests.

## Acceptance tests

- App opens and local editing works with all providers disconnected.
- A provider connection test sends no media.
- Upload cannot occur until the consent control is explicitly accepted for that job.
- The consent screen names the provider and exact host.
- Invalid URL, redirect, MIME, size and duration are rejected before upload.
- Secrets are not logged or included in crash reports.
- Job status survives Activity recreation and process restart.
- Cancellation and unsupported cancellation are represented honestly.
- Original source remains unchanged; output is a separate file.
- Failed or expired jobs leave no partial output presented as complete.
- Android CI and unit tests do not require CUDA/GPU or paid services.
