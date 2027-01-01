import hmac
import os
from typing import Literal, Optional

import httpx
from dotenv import load_dotenv
from fastapi import FastAPI, Header, HTTPException
from pydantic import BaseModel, Field, field_validator

from personas import build_system_prompt

load_dotenv()

GROQ_CHAT_URL = "https://api.groq.com/openai/v1/chat/completions"

app = FastAPI(title="BetterMe AI Coach Service")


class HistoryItem(BaseModel):
    role: Literal["user", "assistant"]
    content: str = Field(..., min_length=1, max_length=2000)


class GoalItem(BaseModel):
    title: str = Field(..., min_length=1, max_length=200)
    description: Optional[str] = Field(default=None, max_length=1000)
    progress: int = Field(default=0, ge=0, le=100)
    status: Optional[str] = Field(default=None, max_length=50)
    deadline: Optional[str] = Field(default=None, max_length=50)


class CoachChatRequest(BaseModel):
    persona: Literal["TRAINER", "ADVISOR", "MONK"]
    message: str = Field(..., min_length=1, max_length=1000)
    history: list[HistoryItem] = Field(default_factory=list, max_length=10)
    goals: list[GoalItem] = Field(default_factory=list, max_length=10)

    @field_validator("message")
    @classmethod
    def strip_and_validate_message(cls, value: str) -> str:
        cleaned = value.strip()
        if not cleaned:
            raise ValueError("Message cannot be blank")
        return cleaned


class CoachChatResponse(BaseModel):
    reply: str


def verify_service_token(provided_token: Optional[str]) -> None:
    expected_token = os.getenv("AI_SERVICE_TOKEN", "").strip()
    # Reject if the server token is unset or does not match in constant time
    if not expected_token or not provided_token:
        raise HTTPException(status_code=401, detail="Unauthorized")
    if not hmac.compare_digest(provided_token.strip(), expected_token):
        raise HTTPException(status_code=401, detail="Unauthorized")


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}


@app.post("/coach/chat", response_model=CoachChatResponse)
async def coach_chat(
    request: CoachChatRequest,
    x_service_token: Optional[str] = Header(default=None, alias="X-Service-Token"),
) -> CoachChatResponse:
    verify_service_token(x_service_token)

    api_key = os.getenv("GROQ_API_KEY", "").strip()
    model = os.getenv("GROQ_MODEL", "").strip()
    if not api_key or not model:
        raise HTTPException(status_code=502, detail="Coach is unavailable")

    system_prompt = build_system_prompt(
        request.persona,
        [goal.model_dump() for goal in request.goals],
    )

    messages: list[dict[str, str]] = [{"role": "system", "content": system_prompt}]
    for item in request.history:
        messages.append({"role": item.role, "content": item.content})
    messages.append({"role": "user", "content": request.message})

    payload = {
        "model": model,
        "messages": messages,
        "temperature": 0.7,
        "max_tokens": 220,
    }
    headers = {
        "Authorization": f"Bearer {api_key}",
        "Content-Type": "application/json",
    }

    try:
        async with httpx.AsyncClient(timeout=20.0) as client:
            response = await client.post(GROQ_CHAT_URL, json=payload, headers=headers)
        if response.status_code != 200:
            raise HTTPException(status_code=502, detail="Coach is unavailable")

        data = response.json()
        reply = data["choices"][0]["message"]["content"].strip()
        if not reply:
            raise HTTPException(status_code=502, detail="Coach is unavailable")
        return CoachChatResponse(reply=reply)
    except HTTPException:
        raise
    except (httpx.HTTPError, ValueError, KeyError, IndexError, TypeError):
        raise HTTPException(status_code=502, detail="Coach is unavailable")