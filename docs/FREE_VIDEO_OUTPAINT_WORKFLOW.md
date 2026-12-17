# Free video outpainting workflow

Last reviewed: 2026-12-17

## Goal

Expand the visible frame by generating new surroundings while preserving the original dancer and her movement. This is spatial outpainting, not blurred-background padding, mirroring, cropping, or temporal extension.

## Best no-payment first test: VideoExpander.ai

- Tool: https://videoexpander.ai/video-outpainting
- Its public page currently advertises a free tier, no account required, short video previews, MP4/MOV/WebM input, and 16:9, 9:16, 1:1, and 4:5 output ratios.
- Free download is advertised as standard quality; Pro is required for full-length expansion and higher-quality workflows.
- The page currently presents a CAPTCHA before free outpainting. Availability can vary by region, browser, queue, or anti-abuse checks.
- It states uploads and generated assets are kept temporarily for processing and download. Do not upload sensitive footage unless comfortable with the provider's terms and temporary processing.

## Test procedure for this clip

1. Use the prepared five-second sample first: dancing_girl_outpaint_test_5s.mp4 (5 seconds, 330 x 1024, H.264/AAC, about 630 KB).
2. Open https://videoexpander.ai/video-outpainting and upload the sample.
3. Select the intended output ratio. For this tall source, choose a modest expansion first; avoid extreme expansion on the first test.
4. Keep the source centered. Start with one outpaint pass and free quality.
5. Use this prompt:

> Expand the frame with entirely new, realistic surroundings. Preserve the original woman exactly, including her face, identity, hair, clothes, body proportions, position, and every movement. Do not regenerate, redraw, retime, or alter the woman. Keep the original source area intact. Match lighting, perspective, colour, and camera movement. Generate coherent detail beyond the original frame on every frame. No blur, mirrored edges, stretched pixels, duplicate people, or artificial borders.

6. Download the result if the free preview allows it.
7. Compare the original and output frame-by-frame. Reject if the dancer's face, hair, clothing, body shape, or movement changes; if generated edges flicker badly; or if the new scene changes abruptly.
8. Only after the sample passes should the full 24.57-second source be considered. The provider currently advertises free short previews and Pro for full-length expansion, so do not assume the complete clip can be processed for free.

## Other options and caveats

- WeryAI: https://www.weryai.com/video-outpainting advertises free signup credits, but if the account requires paid credits, stop; do not purchase without explicit approval.
- Magic Hour: https://magichour.ai/products/ai-video-expander. Its general free video generation allowance should not be mistaken for a guaranteed free outpainting allowance. Check the actual expander's displayed cost before submitting.
- Local ComfyUI H3 Video Outpaint: https://github.com/TwoAbove/ComfyUI-H3VideoOutpaint. This is open source but not a practical guaranteed no-GPU Android workflow. Model downloads and VRAM requirements are substantial. A free cloud GPU is variable and may not be allocated.

## Privacy and rights

The user explicitly authorized WeryAI upload, but that authorization does not automatically authorize uploads to other providers. Ask before sending the source or test clip to any other third-party service. Check current provider terms, retention, and usage rights before upload. Do not assume free-tier outputs are licensed for commercial use.

## Final finishing

After a valid outpaint result is obtained:
- Preserve source audio where possible.
- Use tools/finalize_video.py for optional 0.95x pitch-preserving slowdown.
- Run ffprobe and inspect the whole clip for duration, resolution, audio presence, visual seams, flicker, and subject drift.
- Do not describe blurred or mirrored padding as AI outpainting.