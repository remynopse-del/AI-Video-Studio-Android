# AI media tool research and integration shortlist

Research snapshot: 2026-12-17

This is a curated integration plan for Open Media Studio (Android + PWA). It records upstream projects and practical integration paths; it does **not** copy third-party source code into this repository. Upstream projects should be forked or added as submodules only after their current licence, model-weight terms, dependency chain, and Android/server compatibility have been checked.

## Important hardware constraint

The Android app must remain useful without a CUDA/NVIDIA GPU. Keep editing, trimming, resizing, GIF conversion, export, and lightweight image operations on-device. Treat large diffusion/video-generation models as optional remote jobs (user-controlled Colab or a separately operated server). GitHub Actions is suitable for building and testing the app, not for running large generative models continuously. A repository being free/open source does not make its model inference free or GPU-free.

## Recommended shortlist

| Capability | Upstream | Recommendation and integration notes |
|---|---|---|
| Workflow orchestration for image/video AI | https://github.com/Comfy-Org/ComfyUI | Best flexible backend candidate. Integrate through its documented HTTP/WebSocket API using an optional user-configured endpoint. Keep workflows versioned in this project; do not bundle model weights. Check each custom node and checkpoint licence separately. |
| Stable Diffusion image generation and inpainting UI/backend | https://github.com/lllyasviel/stable-diffusion-webui-forge | Useful alternative backend for lower-VRAM optimisation and existing SD extensions. Server-side only; not an Android-native runtime. Verify extension and checkpoint licences individually. |
| Text/image-to-video and video editing research | https://github.com/Wan-Video/Wan2.1 | Strong open model family to evaluate for a future remote generation adapter. Apache-2.0 is shown for the repository, but inspect the exact model card and weight terms. Even its small 1.3B option requires substantial GPU memory; not suitable for direct execution on typical Android phones or CPU-only GitHub runners. |
| Text/image-to-video research | https://github.com/zai-org/CogVideo | Alternative model family. The upstream repo identifies Apache-2.0 for the project and notes model-specific differences; check the selected checkpoint's licence and hardware needs before use. GPU server required. |
| Image restoration/upscaling | https://github.com/xinntao/Real-ESRGAN | High-value enhancement candidate for photos and frames. Upstream repository identifies BSD-3-Clause. Evaluate its ncnn/Vulkan implementation for non-CUDA desktop/mobile experiments; benchmark Android memory, speed, and binary compatibility before promising on-device support. |
| Video upscaling and frame interpolation | https://github.com/k4yt3x/video2x | Broad wrapper for enhancement/interpolation backends. Upstream is AGPL-3.0 and includes dependencies with their own licences. Keep as an optional separate service or assess AGPL obligations before integrating/distributing it. |
| Video object removal / temporal inpainting | https://github.com/sczhou/ProPainter | Strong candidate for removing objects across video frames. A copy already exists in this GitHub account at https://github.com/remynopse-del/ProPainter; inspect and maintain that fork rather than creating a duplicate. GPU-heavy; expose as remote batch processing. |
| Image inpainting / object removal | https://github.com/Sanster/IOPaint | Popular historical UI with LaMa and diffusion-based replace workflows, but upstream was archived on 2025-08-13. Do not adopt as the main maintained dependency. Reuse the concepts and evaluate maintained model implementations directly. |
| Image inpainting model | https://github.com/advimman/lama | Evaluate LaMa for fast mask-based object removal. Confirm current maintenance, model-weight terms, and dependencies before bundling. A small CPU-capable server test is more realistic than assuming phone performance. |
| Frame interpolation | https://github.com/hzwer/ECCV2022-RIFE | Candidate for smooth slow motion and FPS conversion. GPU inference is typical; evaluate ncnn/Vulkan ports for optional non-CUDA hardware and keep it outside the critical Android export path. |

## Priority for this app

1. **Keep the existing native Android editing/export path independent of AI.** It is the reliable no-GPU fallback.
2. **Add an AI provider interface**, not a hard dependency on one backend. Providers should advertise capabilities (image generation, inpainting, video generation, video inpainting, upscaling), input limits, estimated resource needs, and whether media leaves the device.
3. **First useful AI feature: image inpainting/object removal** through a user-configured ComfyUI endpoint, with explicit upload consent, progress, cancellation, and a clear privacy notice.
4. **Next: video object removal** using the existing ProPainter fork behind an optional remote worker. Process frames in bounded batches and preserve original audio/timing during muxing.
5. **Then: upscaling/interpolation** via Real-ESRGAN/RIFE or Video2X after benchmarking and licence review.
6. **Video generation last** (Wan2.1/CogVideoX) because GPU demand, storage, queue time, model licensing, and output size make it the least dependable free feature.

## Integration safety and compatibility checklist

- Never download model weights automatically on app startup.
- Do not embed Hugging Face tokens, provider keys, or private endpoints in the APK, PWA bundle, or Git history.
- Require explicit user confirmation before uploading any photo/video to a remote worker; state the destination and retention policy.
- Use signed/allow-listed provider URLs; enforce upload size, MIME type, duration, frame count, timeouts, and response-size limits.
- Use job IDs, polling/WebSocket progress, cancellation, bounded retries, and cleanup of temporary files.
- Keep original media immutable; write AI results as new outputs and preserve timestamps/audio where relevant.
- Pin versions/commits for server dependencies; test API compatibility before updating.
- Generate a third-party notices entry for every code dependency and separately track model/checkpoint licences. Repository code licences do not automatically cover model weights, datasets, or hosted APIs.
- Run Android CI and unit tests without requiring a GPU. Keep GPU integration tests optional and clearly marked.

## Upstream references checked

- ComfyUI: https://github.com/Comfy-Org/ComfyUI
- Forge: https://github.com/lllyasviel/stable-diffusion-webui-forge
- Wan2.1: https://github.com/Wan-Video/Wan2.1
- CogVideo: https://github.com/zai-org/CogVideo
- Real-ESRGAN: https://github.com/xinntao/Real-ESRGAN
- Video2X: https://github.com/k4yt3x/video2x
- ProPainter: https://github.com/sczhou/ProPainter
- IOPaint (archived): https://github.com/Sanster/IOPaint
- LaMa: https://github.com/advimman/lama
- RIFE: https://github.com/hzwer/ECCV2022-RIFE
