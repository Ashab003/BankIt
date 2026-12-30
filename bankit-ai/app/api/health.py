from typing import Literal

from fastapi import APIRouter
from pydantic import BaseModel

router = APIRouter(tags=["health"])


class HealthResponse(BaseModel):
    status: Literal["UP"]


# Only says that this process is running. It does not call Spring, Redis or the LLM,
# so a problem there does not make Docker restart a healthy service.
@router.get("/health")
def health() -> HealthResponse:
    return HealthResponse(status="UP")
