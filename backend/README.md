# AI Video Studio Cloud Backend

FastAPI adapter for Agnes AI video generation.

## Environment

Set these on the hosting provider (never commit keys):

- `AGNES_API_KEY` — key from the Agnes developer platform
- `AGNES_VIDEO_MODEL` — optional; defaults to `agnes-video-2.5`
- `AGNES_BASE_URL` — optional; defaults to `https://apihub.agnes-ai.com`
- `PORT` — supplied by most hosts; defaults to 8000 in the container

## Run locally

```bash
python -m venv .venv
. .venv/bin/activate
pip install -r requirements.txt
export AGNES_API_KEY="your-key"
uvicorn main:app --host 0.0.0.0 --port 8000
```

## API

- `GET /health`
- `POST /v1/videos/generations` — JSON: `prompt`, `duration_seconds` (4–12), `aspect_ratio`, `quality`
- `GET /v1/videos/generations/{video_id}` — status and output URL

Agnes video generation is asynchronous. This initial adapter submits and polls individual clips. It does not yet orchestrate multi-clip projects, persistent job history, storage, FFmpeg assembly, user authentication, or production deployment. Long-form videos up to ten minutes require a separate scene planner and stitching pipeline; Agnes free-tier limits and model availability must be confirmed in the account console.
