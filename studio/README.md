# Open Media Studio

Android-first installable browser editor.

## Local editing
- Image brightness/contrast/saturation, grayscale, blur, sharpen, prompt-driven output width and PNG/JPEG/WebP export using Canvas.
- GIF/video conversion using FFmpeg.wasm in the browser, with iterative size-target attempts and a 40-second processing cap.
- Video and GIF duration validation (40 seconds maximum); GIF frame timing is parsed from the GIF data rather than relying on HTML video playback.
- Local edits do not upload media.

## Generative AI image editing with ComfyUI
The Generative AI panel connects to a ComfyUI server that you control. It uploads a still image, submits an API-format workflow, waits for execution and downloads the first image returned by a SaveImage node. Video/GIF generation is not implemented in this integration yet.

1. Run ComfyUI on a GPU machine you control. Start it with browser CORS enabled, for example `python main.py --listen 0.0.0.0 --port 8188 --enable-cors-header=*`. Do not expose an unauthenticated ComfyUI instance to the public internet; use a private tunnel or authenticated reverse proxy.
2. Open the ComfyUI web interface and build an image-to-image workflow with a LoadImage node, a positive prompt input, a negative prompt input and a SaveImage output.
3. Export using **Save (API Format)**. Paste that JSON into the app's workflow box.
4. For a ready-made starter graph, tap **Load starter SD 1.5 workflow** in the app. It uses a standard CheckpointLoaderSimple, LoadImage, CLIPTextEncode, VAEEncode, KSampler, VAEDecode and SaveImage graph. Set the checkpoint filename field to a model actually installed in your ComfyUI `models/checkpoints` folder. If you use your own graph, in the API JSON set the LoadImage node's `inputs.image` value to `__IMAGE__`; set the positive and negative text encoder `inputs.text` values to `__PROMPT__` and `__NEGATIVE_PROMPT__`. Optionally set a seed input to `__SEED__` and a KSampler denoise input to `__DENOISE__` to use the editor's strength control. Keep the rest of the node graph unchanged.
5. Enter the ComfyUI base URL and a text instruction, choose an image, and tap Generate AI edit.

The workflow must use standard ComfyUI API endpoints: `/upload/image`, `/prompt`, `/history/{prompt_id}`, and `/view`. The browser needs CORS permission from the ComfyUI server. Some extensions/custom nodes require additional setup. The model and workflow determine the quality and whether the source subject remains consistent. The editor exposes denoise strength and a repeatable seed: start around 0.15–0.30 to retain more source structure, and use a fixed seed to reproduce a result. Higher denoise permits larger changes and may alter identity or fine details; no setting guarantees identity preservation.

## Hosting / cost
ComfyUI itself is open source, but GPU inference is not guaranteed to be free. A personal PC or a temporary GPU notebook can host it; availability, speed, storage and tunnel limits vary. Never put private access tokens in a public GitHub Pages app or workflow JSON.


## Google Colab GPU launcher (no Hugging Face token)
A ready-to-run notebook is included at [colab/Open_Media_Studio_ComfyUI_GPU.ipynb](../colab/Open_Media_Studio_ComfyUI_GPU.ipynb). Open it in Google Colab, select a GPU runtime, and run the cells in order. It installs ComfyUI, downloads and verifies the public 2.13 GB SD 1.5 FP16 checkpoint, and creates a temporary Cloudflare tunnel to a token-protected proxy. No Hugging Face token is required.

When the final cell prints the temporary server URL and session token, paste both into the app's ComfyUI server URL and Session access token fields. Tap **Load starter SD 1.5 workflow** and keep the checkpoint field as `v1-5-pruned-emaonly-fp16.safetensors`. Then select a still image, describe the edit, and generate. Keep the Colab runtime running while using the app. The temporary tunnel URL and token expire when the runtime stops. Anyone who has both can use the session, so keep them private.

The notebook exposes only the ComfyUI API routes used by the editor; the ComfyUI UI itself is not public. The app's browser must be online. Google may limit GPU access or disconnect free sessions; this is not a guaranteed always-on or unlimited free GPU.

## Deploy
GitHub Actions publishes `studio/` to GitHub Pages. Enable Pages with source **GitHub Actions**. Visit the published site in Android Chrome and use **Install app**.

## Limits
FFmpeg.wasm can be memory-intensive on phones. Generative AI currently supports still images only and requires a separately running ComfyUI server plus an API-format workflow. This app does not ship a model or provide free hosted GPU compute.


### No-GPU Android processing
- Android builds include an initial native Media3 MP4 export path, exposed as **Native Android MP4 export** when a video is selected in the Android app. It re-exports the selected clip using Android's media codec pipeline and saves through the Android document picker.
- The existing browser/PWA FFmpeg.wasm path remains available for GIF and compatibility exports. It still has higher memory overhead on phones.
- Optional anonymous AI Horde image-to-image editing is available in the editor after explicit upload consent. It uses community volunteer workers; queues and availability are not guaranteed.
- ComfyUI/Colab remains an optional self-hosted GPU path, not a requirement for local editing.
- See [No-GPU architecture research](../docs/NO_GPU_ARCHITECTURE.md) (from the studio folder) for design decisions, upstream issue references and limitations.
