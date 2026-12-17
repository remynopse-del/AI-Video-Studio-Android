# Single-subject video outpainting handoff (free-trial route)

## Source and objective
- Source file: `dancing_left_girl_only.mp4`
- Source properties observed in the current task: 330x1024, 30 fps, approximately 24.57 seconds, H.264/AAC, about 3.2 MB.
- Source contains one woman. The VideoExpander preview introduced an unwanted second woman on the right; reject that preview as a final.
- Target canvas: 576x1024 (9:16), centered source image, generating only the added side areas.
- Non-negotiable: preserve the original source pixels and original woman; exactly one woman in the entire output; no additional people.

## Candidate cloud workflow (not yet run)
Floyo publishes an LTX-2.5 IC-LoRA video-outpainting workflow:
https://www.floyo.ai/workflows/ltx-2-5-iclora-outpaint-for-video-ou-ei9kdjotaowq

The workflow page says it accepts a video, lets the user set a larger canvas, and generates surrounding content while preserving the original region and audio. It also warns that results may be softer and that doubling the canvas in one pass can be problematic.

Floyo's pricing page currently advertises a one-time free trial of 1 hour of GPU time, 10 GB storage with 72-hour persistence, and one concurrent run:
https://www.floyo.ai/pricing

This is a finite trial, not unlimited free rendering. Verify the free balance and that the chosen workflow runs on native/open LTX nodes without Partner Node charges before submitting. Do not start if the UI displays a charge or requests a paid upgrade.

## Prompt (paste into the workflow)
**Positive prompt**
"Continue the exact existing clothing-shop environment beyond the left and right edges of the source frame. Maintain the same camera, perspective, ceiling, lighting, shelves, hanging clothes, color temperature and realistic phone-video look. Preserve the original source video region exactly. There is exactly ONE human subject in the entire video: the original woman already present in the source. Do not create, duplicate, add, infer, or show any other person, face, body, mannequin, human silhouette, reflection, poster portrait, or human-like figure in the newly generated areas. The original woman remains unchanged in face, hair, clothing, body shape, position, and dance motion. Generate only plausible empty shop background in the new side regions."

**Negative prompt**
"second woman, extra person, duplicate subject, extra human, face, body, mannequin, human silhouette, reflection of a person, portrait, crowd, person-shaped clothing display, altered face, altered clothes, changed body proportions, extra limbs, flicker, temporal drift, camera movement, warped shelves, text, watermark."

## Processing plan
1. Use the 5-second test clip first, not the full source. Source aspect ratio is 330:1024; target 576:1024 gives a 9:16 canvas.
2. Set the input/source region to remain centered and pinned/preserved. Generate only the new side bands. Do not use a workflow that regenerates the original center.
3. Inspect all frames for extra people, face drift, body changes, flicker, seams, and changes to the original source region. Reject any result with a second person.
4. If the short test passes, process the original 24.57-second source in two overlapping segments of about 12.5 seconds each (the official H3 model supports 4–15 second outputs; the LTX workflow's exact maximum must be checked in its UI). Join with a short overlap and preserve the original audio.
5. Compare the finished output against the original frame-by-frame. Re-composite the original source pixels over the central source area if the workflow did not preserve them exactly, with a small feather only at the generated boundary. Recheck the seam.
6. Export MP4 H.264/AAC, 30 fps, and verify duration, audio sync, resolution, and playback.

## Privacy / action status
- No video has been uploaded to Floyo or any new third-party provider.
- User previously consented to a WeryAI upload only; that does not automatically authorize upload to Floyo.
- Floyo is a candidate because it advertises a one-time free GPU trial, but the exact workflow cost and compatibility must be verified in the live UI before any render.
- Do not spend money, accept a paid plan, or consume paid credits without explicit approval.
