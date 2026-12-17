# Finalization and quality-control procedure

This is deliberately separate from generative outpainting. Do not use the CPU blur-background script as a substitute for generated scenery.

## 1. Outpaint first

Preferred open-source route: https://github.com/TwoAbove/ComfyUI-H3VideoOutpaint

- Set `source_pixels=exact` to composite the original pixels back over the decoded output (the node documents a 16 px fade at each generated band edge).
- Keep the generation canvas portrait; the node targets a 9:12 portrait canvas.
- Use deterministic `res_multistep` sampling and the documented initial settings in `VIDEO_OUTPAINT_CLOUD_RESEARCH.md`.
- Review seams and colour differences. The node notes generated bands may be warmer/more saturated than soft source footage.
- The node requires H3 model, Qwen3-VL text encoder, video VAE and audio VAE. The smallest official ComfyUI H3 diffusion checkpoint is listed as 16 GB on disk, but this is not a complete VRAM estimate.
- H3 open-weight training is strongest around 5–15 seconds. The node uses sequential temporal windows and requires frame counts on a 17k+5 grid; inspect boundaries carefully on longer clips.

## 2. Quality-control checklist

Compare source and output at matching timestamps:
- Face, hair, skin, clothing, silhouette and body proportions remain unchanged.
- Original dance timing and poses remain unchanged.
- Generated surroundings do not flicker, swim, duplicate the subject, or show hard seams.
- Audio remains synchronized and does not acquire unintended generated sound.
- Check the beginning, middle, end, and each temporal-window join at full resolution.

Reject a render if the dancer is redrawn or the central action changes. A visually plausible background is not enough if the subject's identity or motion drifts.

## 3. Gentle slowdown

After the outpaint has passed review, run:

```bash
python tools/finalize_video.py approved_outpaint.mp4 final_slow.mp4 --speed 0.95
```

The default 0.95 speed makes the clip about 5.3% longer. FFmpeg's `atempo` filter adjusts audio tempo while preserving pitch. The script verifies duration and that the audio stream remains present. Listen to the result and check lip/movement sync if applicable.

## 4. Export

- H.264 video, AAC audio, MP4 container, `yuv420p`, `+faststart`.
- Keep the source frame rate; do not interpolate frames unless judder is specifically observed and a separate interpolation pass is approved.
- Use CRF 18 for a high-quality finishing encode. A higher CRF can reduce file size but adds compression loss.
- Verify with `ffprobe`: duration, dimensions, frame rate, video/audio streams, and playable container.
- Retain the untouched original as the reference master.

## 5. Privacy and hosted services

WeryAI advertises free signup credits and a 30-second MP4/MOV limit on its outpainting page. Its public FAQ confirms free credits and that free outputs are for personal use, but the public material reviewed here did not establish a clear video-upload retention/deletion period or sufficiently specific training-use terms. Do not upload a private source clip unless the owner explicitly approves the transfer after reviewing the current privacy terms.

## 6. Known limitation

The project has not yet run an actual H3 outpainting job. The scripts in this branch are CPU-side preparation/finalization utilities; they do not themselves generate new scenery. A completed render must not be claimed until a real cloud/local inference job has run and its output has passed the checks above.
