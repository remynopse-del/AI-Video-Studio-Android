# Video outpainting: cloud execution research

Status: research note; no source video has been uploaded to a third-party service.

## Goal and invariants

Expand the existing portrait video by generating new scenery outside the original frame. Do not replace, redraw, or regenerate the dancer. Preserve the source pixels in the original image area wherever possible. Keep the original frame rate and audio. Apply a very mild slowdown only after the outpaint is approved.

## Findings

### MiniMax H3 + ComfyUI-H3VideoOutpaint

Repository: https://github.com/TwoAbove/ComfyUI-H3VideoOutpaint

This is the strongest open-source match found so far. It expands a video canvas with temporally consistent generated bands. Its `source_pixels=exact` option composites the real source pixels back over the decoded output, with a 16 px fade at band edges and per-frame tone matching. It supports portrait expansion toward 9:12 and uses sliding temporal windows.

Required components include current ComfyUI with native MiniMax H3 support, H3 FL2VA model, Qwen3-VL text encoder, H3 video VAE, and H3 audio VAE. ComfyUI's current model guide lists the smallest pruned W6A8 model at about 16 GB, with other variants larger. The model weights are only one part of total memory use.

Recommended starting settings from the node README: 1.0 generation megapixel, 0.7 minimum source megapixel, 1.5 max upscale, 20 steps, deterministic `res_multistep`, `simple` scheduler, temporal window `auto`, and `source_pixels=exact`.

### Free cloud options

- **Kaggle:** official notebook documentation describes a free P100 GPU with 16 GB VRAM and limited availability/quotas. This is not a practical H3 target: the smallest listed H3 checkpoint alone is approximately 16 GB, before VAE, encoder, activations, and working memory. Do not spend time downloading H3 to a P100.
- **Google Colab Free:** GPUs are not guaranteed; hardware, usage limits, and runtime availability vary. Use it only as a hardware-probe first. Check `nvidia-smi` and available VRAM before downloading any model.
- **Hugging Face ZeroGPU:** current documentation lists 48 GB hardware but only 5 minutes of daily GPU time for free accounts. Useful for testing a small demo/segment if an appropriate public Space exists; not a reliable full-clip render route. Existing ZeroGPU Spaces may be used free, but their own model support and queues vary.
- **WeryAI Video Outpainting:** its public product page advertises signup trial credits, no card, MP4/MOV up to 30 seconds and up to 1080p. The 24.6-second source is within its advertised duration ceiling. This is the most practical no-GPU trial candidate, but credits, processing limits, and identity fidelity must be checked in the actual account before use. No source video should be uploaded until the user explicitly approves the third-party transfer and its privacy/data terms have been reviewed.
- **Beeble Reframe:** promising dedicated video outpainting, but published limits indicate clips up to 20 seconds and paid generation. It would require trimming/splitting and is not the first free option.

## Recommended execution plan

1. Do not use Kaggle P100 for H3.
2. If the user wants a local-to-them/private route, test Colab hardware allocation first; abort before model downloads unless VRAM is sufficient for the complete stack.
3. If Colab cannot provide enough memory, test WeryAI only after explicit user approval to upload the clip. Begin with a short representative segment, not the whole source.
4. Compare output against the original at matching frames: face, hair, clothing, pose, and central source pixels must remain unchanged. Reject results that redraw the dancer or invent movement.
5. Once spatial outpainting passes, apply a subtle 0.95x playback speed to the approved result, preserve audio pitch where feasible, and run a final audio/video sync and codec check.

## Sources

- H3 outpainting node: https://github.com/TwoAbove/ComfyUI-H3VideoOutpaint
- ComfyUI MiniMax H3 model sizes and setup: https://github.com/Comfy-Org/docs/blob/main/tutorials/video/minimax/minimax-h3.mdx
- Kaggle notebook GPU specifications: https://www.kaggle.com/docs/notebooks
- Google Colab resource limits: https://research.google.com/colaboratory/faq.html
- Hugging Face ZeroGPU quotas/specifications: https://huggingface.co/docs/hub/en/spaces-zerogpu
- WeryAI video outpainting claims: https://www.weryai.com/video-outpainting

## Important distinction

The existing CPU FFmpeg script in this branch produces a blurred source-derived surround. That is a fallback effect, not generative video outpainting. Keep it clearly labelled as such and do not describe it as AI-generated scenery.
