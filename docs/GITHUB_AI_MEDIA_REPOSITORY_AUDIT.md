# GitHub AI Media Repository Audit

Audit date: 2026-12-17  
Account checked: [remynopse-del](https://github.com/remynopse-del)  
Working project: [AI-Video-Studio-Android](https://github.com/remynopse-del/AI-Video-Studio-Android)  
Working branch: `dance-clip-enhancement-2026-12`

## Executive result

The linked GitHub account currently exposes 21 repositories. The following 16 are confirmed GitHub forks (their API metadata identifies the upstream parent). The four repositories previously thought missing are now present as forks: Real-ESRGAN, ECCV2022-RIFE, GFPGAN and rembg.

This is an inventory of the account at audit time, not a claim that every fork is current or buildable. Fork presence does not mean upstream updates have been merged.

## Confirmed forks already in the account

| Local repository | Upstream parent | Primary capability | Notes |
|---|---|---|---|
| [ComfyUI](https://github.com/remynopse-del/ComfyUI) | [Comfy-Org/ComfyUI](https://github.com/Comfy-Org/ComfyUI) | Workflow engine for image/video models | Best optional remote backend; not an Android runtime. |
| [krita-ai-diffusion](https://github.com/remynopse-del/krita-ai-diffusion) | [Acly/krita-ai-diffusion](https://github.com/Acly/krita-ai-diffusion) | Image generation, inpainting and editing | Desktop/Krita integration. |
| [PowerPaint](https://github.com/remynopse-del/PowerPaint) | [open-mmlab/PowerPaint](https://github.com/open-mmlab/PowerPaint) | Prompt-guided image inpainting | Model and GPU requirements apply. |
| [Inpaint-Anything](https://github.com/remynopse-del/Inpaint-Anything) | [geekyutao/Inpaint-Anything](https://github.com/geekyutao/Inpaint-Anything) | Image object removal/inpainting | Research implementation; not a mobile app. |
| [IOPaint](https://github.com/remynopse-del/IOPaint) | [Sanster/IOPaint](https://github.com/Sanster/IOPaint) | Image inpainting/object removal UI | Upstream was archived in 2025; retain for reference, not as the main maintained dependency. |
| [Wan2.2](https://github.com/remynopse-del/Wan2.2) | [Wan-Video/Wan2.2](https://github.com/Wan-Video/Wan2.2) | Video generation | Large model; remote GPU only for this project. |
| [FramePack](https://github.com/remynopse-del/FramePack) | [lllyasviel/FramePack](https://github.com/lllyasviel/FramePack) | Long-form image-to-video generation | GPU-intensive; evaluate cloud execution only. |
| [HunyuanVideo](https://github.com/remynopse-del/HunyuanVideo) | [Tencent-Hunyuan/HunyuanVideo](https://github.com/Tencent-Hunyuan/HunyuanVideo) | Video generation | Large model; check model-specific terms. |
| [ProPainter](https://github.com/remynopse-del/ProPainter) | [sczhou/ProPainter](https://github.com/sczhou/ProPainter) | Temporal video object removal/inpainting | High-value remote worker candidate. |
| [DiffuEraser](https://github.com/remynopse-del/DiffuEraser) | [lixiaowen-xw/DiffuEraser](https://github.com/lixiaowen-xw/DiffuEraser) | Diffusion-based video object removal | Remote GPU candidate. |
| [VideoPainter](https://github.com/remynopse-del/VideoPainter) | [TencentARC/VideoPainter](https://github.com/TencentARC/VideoPainter) | Video inpainting | Research/model pipeline; remote GPU candidate. |
| [Real-ESRGAN](https://github.com/remynopse-del/Real-ESRGAN) | [xinntao/Real-ESRGAN](https://github.com/xinntao/Real-ESRGAN) | Image/frame upscaling and restoration | BSD-3-Clause upstream code; benchmark ncnn/Vulkan before mobile use. |
| [ECCV2022-RIFE](https://github.com/remynopse-del/ECCV2022-RIFE) | [hzwer/ECCV2022-RIFE](https://github.com/hzwer/ECCV2022-RIFE) | Frame interpolation / slow motion | MIT upstream code; evaluate Vulkan/mobile ports. |
| [GFPGAN](https://github.com/remynopse-del/GFPGAN) | [TencentARC/GFPGAN](https://github.com/TencentARC/GFPGAN) | Face restoration | Model and dependency licences need separate review. |
| [rembg](https://github.com/remynopse-del/rembg) | [danielgatis/rembg](https://github.com/danielgatis/rembg) | Image background removal | MIT upstream code; on-device performance depends on model/runtime. |
| [ExMR](https://github.com/remynopse-del/ExMR) | [twehrbein/ExMR](https://github.com/twehrbein/ExMR) | Experimental image/video research tool | Inspect README, license and maintenance before integration. |

## Other account repositories (not identified as forks in this audit)

- [AI-Video-Studio-Android](https://github.com/remynopse-del/AI-Video-Studio-Android) — main Android/PWA editor project.
- [AI-Video-Studio](https://github.com/remynopse-del/AI-Video-Studio) — separate project.
- [MultiFace-AI-Studio.](https://github.com/remynopse-del/MultiFace-AI-Studio.) — separate project.
- [her-live-wallpaper](https://github.com/remynopse-del/her-live-wallpaper) — separate project.
- [ShimejiStudio2D](https://github.com/remynopse-del/ShimejiStudio2D) — separate project.

## New upstream candidates to add

These are not present in the account inventory above. Use the direct fork links if you want to add them. Forking copies source code, not model weights, cloud credits, GPU capacity or hosted inference.

| Priority | Upstream repository | Why it adds something new | Caution |
|---|---|---|---|
| P1 | [scraed/LanPaint](https://github.com/scraed/LanPaint) · [Fork](https://github.com/scraed/LanPaint/fork) | ComfyUI inpainting and outpainting, including video mask editor and Wan 2.2 video outpainting/inpainting workflows. | GPL-3.0; substantial GPU/model requirements. Strongest new match for video outpainting. |
| P1 | [Lightricks/LTX-Video](https://github.com/Lightricks/LTX-Video) · [Fork](https://github.com/Lightricks/LTX-Video/fork) | Official video generation and editing ecosystem; useful for image-to-video and adapter workflows. | Apache-2.0 repository; model checkpoints have their own terms and require GPU inference. |
| P2 | [invoke-ai/InvokeAI](https://github.com/invoke-ai/InvokeAI) · [Fork](https://github.com/invoke-ai/InvokeAI/fork) | Mature image-generation and canvas editing interface with inpainting/outpainting. | Apache-2.0 code; server/desktop oriented, not a direct Android runtime. |
| P2 | [advimman/lama](https://github.com/advimman/lama) · [Fork](https://github.com/advimman/lama/fork) | Fast mask-based image object removal; useful as a lighter baseline beside diffusion inpainting. | Apache-2.0 repository; benchmark model and CPU runtime before mobile integration. |
| P2 | [k4yt3x/video2x](https://github.com/k4yt3x/video2x) · [Fork](https://github.com/k4yt3x/video2x/fork) | Video super-resolution and frame interpolation orchestration. | AGPL-3.0; review copyleft obligations and all backend model licences before distributing a combined product. |
| P3 | [Tencent-Hunyuan/HunyuanVideo-1.5](https://github.com/Tencent-Hunyuan/HunyuanVideo-1.5) · [Fork](https://github.com/Tencent-Hunyuan/HunyuanVideo-1.5/fork) | Newer lightweight Hunyuan video generation line. | Repository does not declare a standard SPDX licence; inspect official model terms before use. |
| P3 | [UnboundedTechnologies/Wan2GP](https://github.com/UnboundedTechnologies/Wan2GP) · [Fork](https://github.com/UnboundedTechnologies/Wan2GP/fork) | UI/workflow launcher for several video and image model families, with optimisations aimed at lower-GPU systems. | Licence metadata is not asserted in the API response; inspect the repository's current licence and model requirements before adopting. |

## Integration plan for the Android/PWA project

1. Keep core Android editing independent of AI and CUDA: trim, resize, transcode, GIF handling, audio removal, and file export should still work offline/on-device.
2. Treat ComfyUI as the optional workflow execution gateway. Do not bundle its model weights in the APK.
3. Prioritise LanPaint + Wan2.2/ProPainter/DiffuEraser for remote video inpainting/outpainting experiments; keep each workflow separately selectable and versioned.
4. Prioritise rembg and LaMa for low-cost image tasks; compare them with PowerPaint and IOPaint rather than replacing the current tools blindly.
5. Use Real-ESRGAN for still/frame enhancement and RIFE for interpolation; evaluate Video2X only after the AGPL implications are understood.
6. Keep LTX-Video and Wan/Hunyuan generation as optional remote jobs. No assumption that a free GitHub repository provides free hosted GPU time.
7. Add a provider capability registry with task, input/output limits, hardware needs, licence, remote-upload disclosure, and availability. Ask before sending a user's media to any third-party service.
8. Never store API tokens in source code, app assets, Git history, public workflow logs or APKs. Use user-entered secrets on a server-side worker where needed.
9. Keep model weights, code licences and hosted service terms tracked separately. The upstream code licence does not automatically cover weights or training data.
10. Before any fork is merged into the app, pin a commit, review dependencies/security, run static checks and Android CI, and test on an actual Android device.

## What was and was not done

- Completed: read the linked account's repository inventory and verified upstream-parent metadata for the 16 forks listed above.
- Completed: confirmed Real-ESRGAN, RIFE, GFPGAN and rembg are already forked; do not create duplicate copies.
- Completed: added this audit to the existing project branch.
- Not completed: creating the seven new forks. The connected GitHub actions available in this session support repository reads and file/branch writes but do not expose GitHub's create-fork operation. The direct fork links above open GitHub's fork flow for the user.
- Not completed: running large AI models. This session has no GPU worker attached, and a GitHub fork alone does not provide compute.
