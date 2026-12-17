#!/usr/bin/env python3
"""CPU-only portrait clip enhancement and canvas expansion.

Keeps the original dancer pixels central and sharp, creates a soft enlarged
background from each frame, appends a 5-second dance passage, and retains
the original end card/audio after the appended passage.

Requires: Python 3, opencv-python, numpy, ffmpeg.
This is deterministic editing, not generative choreography.
"""
import argparse
import math
import os
import subprocess
import tempfile
import cv2
import numpy as np


def enhance(frame):
    # Mild luminance-only local contrast; preserve natural colour and identity.
    lab = cv2.cvtColor(frame, cv2.COLOR_BGR2LAB)
    l, a, b = cv2.split(lab)
    clahe = cv2.createCLAHE(clipLimit=1.35, tileGridSize=(8, 8))
    l = clahe.apply(l)
    out = cv2.cvtColor(cv2.merge((l, a, b)), cv2.COLOR_LAB2BGR)
    soft = cv2.GaussianBlur(out, (0, 0), 1.1)
    out = cv2.addWeighted(out, 1.22, soft, -0.22, 2.0)
    return out


def canvas_frame(frame, out_w, out_h, subject_scale):
    h, w = frame.shape[:2]
    # Fill the expanded canvas with a low-detail, blurred continuation.
    scale = max(out_w / w, out_h / h)
    bg = cv2.resize(frame, (int(round(w * scale)), int(round(h * scale))),
                    interpolation=cv2.INTER_LINEAR)
    y0 = max(0, (bg.shape[0] - out_h) // 2)
    x0 = max(0, (bg.shape[1] - out_w) // 2)
    bg = bg[y0:y0 + out_h, x0:x0 + out_w]
    sigma = max(18, int(min(out_w, out_h) * 0.035))
    bg = cv2.GaussianBlur(bg, (0, 0), sigmaX=sigma, sigmaY=sigma)
    bg = cv2.convertScaleAbs(bg, alpha=0.82, beta=8)

    fg = enhance(frame)
    fw = min(out_w, int(round(w * subject_scale)))
    fh = min(out_h, int(round(h * subject_scale)))
    fg = cv2.resize(fg, (fw, fh), interpolation=cv2.INTER_LANCZOS4)
    x = (out_w - fw) // 2
    y = (out_h - fh) // 2
    bg[y:y + fh, x:x + fw] = fg
    return bg


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("input")
    ap.add_argument("output")
    ap.add_argument("--extend", type=float, default=5.0)
    ap.add_argument("--dance-start", type=float, default=15.6)
    ap.add_argument("--dance-end", type=float, default=20.6)
    ap.add_argument("--outro-start", type=float, default=20.6)
    ap.add_argument("--subject-scale", type=float, default=1.10)
    ap.add_argument("--canvas-area-factor", type=float, default=3.0)
    args = ap.parse_args()

    cap = cv2.VideoCapture(args.input)
    if not cap.isOpened():
        raise SystemExit("Could not open input video")
    fps = cap.get(cv2.CAP_PROP_FPS) or 30.0
    w = int(cap.get(cv2.CAP_PROP_FRAME_WIDTH))
    h = int(cap.get(cv2.CAP_PROP_FRAME_HEIGHT))
    total = cap.get(cv2.CAP_PROP_FRAME_COUNT)
    duration = total / fps
    if not (0 <= args.dance_start < args.dance_end <= args.outro_start < duration + 0.01):
        raise SystemExit("Dance and outro time ranges are outside the source duration")
    if args.dance_end - args.dance_start < args.extend:
        raise SystemExit("Dance source segment must be at least as long as --extend")

    side = math.sqrt(args.canvas_area_factor)
    out_w = int(round(w * side / 2) * 2)
    out_h = int(round(h * side / 2) * 2)
    os.makedirs(os.path.dirname(os.path.abspath(args.output)), exist_ok=True)

    with tempfile.TemporaryDirectory() as td:
        silent = os.path.join(td, "video.mp4")
        writer = cv2.VideoWriter(silent, cv2.VideoWriter_fourcc(*"mp4v"), fps, (out_w, out_h))
        if not writer.isOpened():
            raise SystemExit("Could not create intermediate video")
        frames = []
        idx = 0
        dance_a = int(round(args.dance_start * fps))
        dance_b = int(round(args.dance_end * fps))
        outro_a = int(round(args.outro_start * fps))
        extension_n = int(round(args.extend * fps))
        while True:
            ok, frame = cap.read()
            if not ok:
                break
            if idx >= outro_a:
                break
            frames.append(frame.copy()) if dance_a <= idx < dance_b else None
            writer.write(canvas_frame(frame, out_w, out_h, args.subject_scale))
            idx += 1
        cap.release()

        if not frames:
            raise SystemExit("No dance frames found in requested range")
        # Add exactly the requested duration using the clean dance section.
        for j in range(extension_n):
            source_i = min(len(frames) - 1, int(j * fps / fps))
            writer.write(canvas_frame(frames[source_i], out_w, out_h, args.subject_scale))

        # Retain the original end card after the new dance passage.
        cap = cv2.VideoCapture(args.input)
        cap.set(cv2.CAP_PROP_POS_FRAMES, outro_a)
        while True:
            ok, frame = cap.read()
            if not ok:
                break
            writer.write(canvas_frame(frame, out_w, out_h, args.subject_scale))
        cap.release()
        writer.release()

        # Audio: original dance section, repeat the same 5 seconds, then original end card.
        audio_filter = (
            f"[0:a]atrim=0:{args.outro_start:.6f},asetpts=PTS-STARTPTS[a0];"
            f"[0:a]atrim={args.dance_start:.6f}:{args.dance_start + args.extend:.6f},"
            f"asetpts=PTS-STARTPTS[a1];"
            f"[0:a]atrim={args.outro_start:.6f}:{duration:.6f},asetpts=PTS-STARTPTS[a2];"
            "[a0][a1][a2]concat=n=3:v=0:a=1[a]"
        )
        cmd = [
            "ffmpeg", "-y", "-i", silent, "-i", args.input,
            "-filter_complex", audio_filter,
            "-map", "0:v:0", "-map", "[a]",
            "-c:v", "libx264", "-preset", "veryfast", "-crf", "20",
            "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", "160k",
            "-movflags", "+faststart", args.output
        ]
        subprocess.run(cmd, check=True)


if __name__ == "__main__":
    main()
