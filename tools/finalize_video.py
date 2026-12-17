#!/usr/bin/env python3
"""Apply a subtle speed adjustment while preserving audio pitch.

This is a finishing step for an already-approved video. It does not generate
frames, alter choreography, or perform AI outpainting. Requires FFmpeg and
ffprobe with libx264/AAC support.
"""
import argparse
import json
import subprocess


def probe(path):
    raw = subprocess.check_output([
        "ffprobe", "-v", "error", "-show_entries",
        "format=duration:stream=codec_type,width,height,avg_frame_rate",
        "-of", "json", path
    ], text=True)
    data = json.loads(raw)
    video = next(s for s in data["streams"] if s["codec_type"] == "video")
    audio = any(s["codec_type"] == "audio" for s in data["streams"])
    return float(data["format"]["duration"]), video, audio


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("input")
    parser.add_argument("output")
    parser.add_argument("--speed", type=float, default=0.95,
                        help="Playback rate; 0.95 is a gentle 5%% slowdown")
    parser.add_argument("--crf", type=int, default=18)
    parser.add_argument("--preset", default="medium")
    args = parser.parse_args()

    if not 0.5 <= args.speed <= 2.0:
        parser.error("--speed must be between 0.5 and 2.0")
    if not 0 <= args.crf <= 51:
        parser.error("--crf must be between 0 and 51")

    duration, video, has_audio = probe(args.input)
    filters = [f"[0:v]setpts=PTS/{args.speed:.8f},fps={video['avg_frame_rate']}[v]"]
    maps = ["-map", "[v]"]
    if has_audio:
        # atempo preserves pitch; factor must be in [0.5, 2.0].
        filters.append(f"[0:a]atempo={args.speed:.8f}[a]")
        maps += ["-map", "[a]"]

    cmd = [
        "ffmpeg", "-y", "-i", args.input,
        "-filter_complex", ";".join(filters), *maps,
        "-c:v", "libx264", "-preset", args.preset, "-crf", str(args.crf),
        "-pix_fmt", "yuv420p",
    ]
    if has_audio:
        cmd += ["-c:a", "aac", "-b:a", "192k"]
    else:
        cmd += ["-an"]
    cmd += ["-movflags", "+faststart", args.output]
    subprocess.run(cmd, check=True)

    out_duration, out_video, out_audio = probe(args.output)
    expected = duration / args.speed
    if abs(out_duration - expected) > max(0.15, expected * 0.01):
        raise SystemExit(
            f"Duration verification failed: expected about {expected:.3f}s, "
            f"got {out_duration:.3f}s"
        )
    if has_audio and not out_audio:
        raise SystemExit("Audio verification failed: output lost its audio stream")
    print(json.dumps({
        "input_duration_seconds": round(duration, 3),
        "output_duration_seconds": round(out_duration, 3),
        "speed": args.speed,
        "audio_pitch_preserved": has_audio,
        "output_width": int(out_video["width"]),
        "output_height": int(out_video["height"]),
    }, indent=2))


if __name__ == "__main__":
    main()
