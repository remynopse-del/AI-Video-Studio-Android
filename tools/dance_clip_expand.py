#!/usr/bin/env python3
"""CPU-only portrait video enhancement, 3x-area canvas expansion and extension.

The added dance passage reuses recorded choreography; this is not generative
pose synthesis. Requires FFmpeg with libx264 and AAC support.
"""
import argparse
import json
import math
import os
import subprocess


def probe(path):
    raw = subprocess.check_output([
        "ffprobe", "-v", "error", "-show_entries",
        "format=duration:stream=width,height,avg_frame_rate",
        "-of", "json", path
    ], text=True)
    data = json.loads(raw)
    video = next(s for s in data["streams"] if "width" in s)
    n, d = map(int, video["avg_frame_rate"].split("/"))
    return float(data["format"]["duration"]), video["width"], video["height"], n / d


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("input")
    ap.add_argument("output")
    ap.add_argument("--extend", type=float, default=5.0)
    ap.add_argument("--dance-start", type=float, default=15.6)
    ap.add_argument("--dance-end", type=float, default=20.6)
    ap.add_argument("--outro-start", type=float, default=20.6)
    ap.add_argument("--subject-scale", type=float, default=1.45)
    ap.add_argument("--canvas-area-factor", type=float, default=3.0)
    args = ap.parse_args()

    duration, w, h, fps = probe(args.input)
    if not (0 <= args.dance_start < args.dance_end <= args.outro_start < duration):
        raise SystemExit("Invalid dance/outro time ranges")
    if args.dance_end - args.dance_start < args.extend:
        raise SystemExit("Dance source section must be at least --extend seconds")

    factor = math.sqrt(args.canvas_area_factor)
    ow = int(round(w * factor / 2) * 2)
    oh = int(round(h * factor / 2) * 2)
    fw = int(round(w * args.subject_scale / 2) * 2)
    fh = int(round(h * args.subject_scale / 2) * 2)
    os.makedirs(os.path.dirname(os.path.abspath(args.output)), exist_ok=True)

    chains = ["[0:v]split=3[src0][src1][src2]"]
    inputs = [
        ("src0", f"0", "main"),
        ("src1", f"{args.dance_start}:{args.dance_start + args.extend}", "dance"),
        ("src2", f"{args.outro_start}:{duration}", "outro"),
    ]
    for src, interval, label in inputs:
        if label == "main":
            trim = f"trim=0:{args.outro_start:.6f}"
        else:
            start, end = map(float, interval.split(":"))
            trim = f"trim={start:.6f}:{end:.6f}"
        chains.append(
            f"[{src}]{trim},setpts=PTS-STARTPTS,split=2[{label}bgsrc][{label}fgsrc]"
        )
        chains.append(
            f"[{label}bgsrc]scale={ow}:{oh}:force_original_aspect_ratio=increase,"
            f"crop={ow}:{oh},boxblur=20:2,eq=brightness=-0.07[{label}bg]"
        )
        chains.append(
            f"[{label}fgsrc]scale={fw}:{fh}:flags=lanczos,"
            f"eq=contrast=1.12:brightness=0.04,"
            f"unsharp=5:5:0.60:5:5:0.0[{label}fg]"
        )
        chains.append(
            f"[{label}bg][{label}fg]overlay=(W-w)/2:(H-h)/2,setsar=1[{label}v]"
        )
    chains.append("[mainv][dancev][outrov]concat=n=3:v=1:a=0[v]")
    chains.extend([
        f"[0:a]atrim=0:{args.outro_start:.6f},asetpts=PTS-STARTPTS[a0]",
        f"[0:a]atrim={args.dance_start:.6f}:{args.dance_start + args.extend:.6f},asetpts=PTS-STARTPTS[a1]",
        f"[0:a]atrim={args.outro_start:.6f}:{duration:.6f},asetpts=PTS-STARTPTS[a2]",
        "[a0][a1][a2]concat=n=3:v=0:a=1[a]"
    ])
    cmd = [
        "ffmpeg", "-y", "-i", args.input,
        "-filter_complex", ";".join(chains),
        "-map", "[v]", "-map", "[a]",
        "-c:v", "libx264", "-preset", "ultrafast", "-crf", "22",
        "-pix_fmt", "yuv420p", "-r", str(fps),
        "-c:a", "aac", "-b:a", "160k", "-movflags", "+faststart",
        args.output
    ]
    subprocess.run(cmd, check=True)


if __name__ == "__main__":
    main()
