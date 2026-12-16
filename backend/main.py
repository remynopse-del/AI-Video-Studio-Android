import os
import uuid
from typing import Literal

import httpx
from fastapi import FastAPI, HTTPException
from pydantic import BaseModel, Field

AGNES_BASE_URL = os.getenv("AGNES_BASE_URL", "https://apihub.agnes-ai.com").rstrip("/")
AGNES_API_KEY = os.getenv("AGNES_API_KEY", "")
AGNES_MODEL = os.getenv("AGNES_VIDEO_MODEL", "agnes-video-2.5")

app = FastAPI(title="AI Video Studio Cloud API", version="0.1.0")


class GenerateRequest(BaseModel):
    prompt: str = Field(min_length=3, max_length=4000)
    duration_seconds: int = Field(ge=4, le=12)
    aspect_ratio: Literal["16:9", "9:16", "1:1"] = "16:9"
    quality: Literal["standard", "high", "ultra"] = "high"


@app.get("/health")
async def health():
    return {"status": "ok", "provider": "agnes", "configured": bool(AGNES_API_KEY)}


@app.post("/v1/videos/generations")
async def create_generation(request: GenerateRequest):
    if not AGNES_API_KEY:
        raise HTTPException(status_code=503, detail="Agnes is not configured. Set AGNES_API_KEY on the server.")
    payload = {
        "model": AGNES_MODEL,
        "prompt": request.prompt,
        "mode": "text",
        "seconds": request.duration_seconds,
        "size": {"standard": "720P", "high": "1080P", "ultra": "2K"}[request.quality],
        "aspect_ratio": request.aspect_ratio,
    }
    async with httpx.AsyncClient(timeout=60) as client:
        try:
            response = await client.post(
                f"{AGNES_BASE_URL}/v1/videos",
                headers={"Authorization": f"Bearer {AGNES_API_KEY}", "Content-Type": "application/json"},
                json=payload,
            )
        except httpx.HTTPError as exc:
            raise HTTPException(status_code=502, detail=f"Agnes connection failed: {exc.__class__.__name__}")
    if response.is_error:
        raise HTTPException(status_code=response.status_code, detail=f"Agnes rejected the request: {response.text[:500]}")
    data = response.json()
    video_id = data.get("video_id") or data.get("id")
    if not video_id:
        raise HTTPException(status_code=502, detail="Agnes response did not include video_id.")
    return {"id": str(video_id), "status": data.get("status", "queued"), "provider": "agnes"}


@app.get("/v1/videos/generations/{video_id}")
async def get_generation(video_id: str):
    if not AGNES_API_KEY:
        raise HTTPException(status_code=503, detail="Agnes is not configured. Set AGNES_API_KEY on the server.")
    async with httpx.AsyncClient(timeout=30) as client:
        try:
            response = await client.get(
                f"{AGNES_BASE_URL}/agnesapi",
                params={"video_id": video_id, "model_name": AGNES_MODEL},
                headers={"Authorization": f"Bearer {AGNES_API_KEY}"},
            )
        except httpx.HTTPError as exc:
            raise HTTPException(status_code=502, detail=f"Agnes connection failed: {exc.__class__.__name__}")
    if response.is_error:
        raise HTTPException(status_code=response.status_code, detail=f"Agnes status lookup failed: {response.text[:500]}")
    data = response.json()
    return {
        "id": video_id,
        "status": data.get("status", "processing"),
        "url": data.get("url"),
        "provider": "agnes",
    }
