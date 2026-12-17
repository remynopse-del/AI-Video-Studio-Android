# Open Media Studio

Android-first installable browser editor.

## Local editing
- Image brightness/contrast, resize and PNG/JPEG/WebP export using Canvas.
- GIF/video conversion using FFmpeg.wasm in the browser.
- Video duration validation (40 seconds maximum).
- Local edits do not upload media.

## Generative AI image editing with ComfyUI
The Generative AI panel connects to a ComfyUI server that you control. It uploads a still image, submits an API-format workflow, waits for execution and downloads the first image returned by a SaveImage node. Video/GIF generation is not implemented in this integration yet.

1. Run ComfyUI on a GPU machine you control. Start it with browser CORS enabled, for example `python main.py --listen 0.0.0.0 --port 8188 --enable-cors-header=*`. Do not expose an unauthenticated ComfyUI instance to the public internet; use a private tunnel or authenticated reverse proxy.
2. Open the ComfyUI web interface and build an image-to-image workflow with a LoadImage node, a positive prompt input, a negative prompt input and a SaveImage output.
3. Export using **Save (API Format)**. Paste that JSON into the app's workflow box.
4. For a ready-made starter graph, tap **Load starter SD 1.5 workflow** in the app. It uses a standard CheckpointLoaderSimple, LoadImage, CLIPTextEncode, VAEEncode, KSampler, VAEDecode and SaveImage graph. Set the checkpoint filename field to a model actually installed in your ComfyUI `models/checkpoints` folder. If you use your own graph, in the API JSON set the LoadImage node's `inputs.image` value to `__IMAGE__`; set the positive and negative text encoder `inputs.text` values to `__PROMPT__` and `__NEGATIVE_PROMPT__`. Optionally set a seed input to `__SEED__`. Keep the rest of the node graph unchanged.
5. Enter the ComfyUI base URL and a text instruction, choose an image, and tap Generate AI edit.

The workflow must use standard ComfyUI API endpoints: `/upload/image`, `/prompt`, `/history/{prompt_id}`, and `/view`. The browser needs CORS permission from the ComfyUI server. Some extensions/custom nodes require additional setup. The model and workflow determine the quality and whether the source subject remains consistent; use low denoise for conservative image-to-image edits and inspect results.

## Hosting / cost
ComfyUI itself is open source, but GPU inference is not guaranteed to be free. A personal PC or a temporary GPU notebook can host it; availability, speed, storage and tunnel limits vary. Never put private access tokens in a public GitHub Pages app or workflow JSON.

## Deploy
GitHub Actions publishes `studio/` to GitHub Pages. Enable Pages with source **GitHub Actions**. Visit the published site in Android Chrome and use **Install app**.

## Limits
FFmpeg.wasm can be memory-intensive on phones. Generative AI currently supports still images only and requires a separately running ComfyUI server plus an API-format workflow. This app does not ship a model or provide free hosted GPU compute.
