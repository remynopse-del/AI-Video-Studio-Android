# One-off dance clip expansion pipeline

This branch adds `tools/dance_clip_expand.py`, a CPU-only FFmpeg/OpenCV pipeline for portrait clips.

## What it does
- Mild luminance-local-contrast and unsharp enhancement on the original frame.
- Expands the canvas to 3x the source pixel area, using a blurred, low-detail enlargement of each frame as the surrounding background.
- Keeps the central source image crisp and scales it modestly for visibility.
- Appends an exact-duration passage taken from a selected clean dance section.
- Preserves the original end card and reuses the corresponding audio passage.

## Important limitation
The appended passage is a repeat of recorded choreography, not newly synthesized choreography. This avoids inventing new body poses or changing the dancer's identity. Genuine new dance motion requires a video-generation or 3D motion-animation model; ExMR reconstructs motion and requires a substantial GPU plus gated SAM 3D Body weights. ProPainter and DiffuEraser are video-inpainting systems, not dance generators, and their documented inference paths require GPU memory.

## Example
```bash
python tools/dance_clip_expand.py input.mp4 output.mp4 \
  --extend 5 --dance-start 15.6 --dance-end 20.6 --outro-start 20.6
```

Dependencies: Python 3 and FFmpeg with ffprobe, libx264 and AAC support. The implementation uses FFmpeg filters for faster CPU processing.
