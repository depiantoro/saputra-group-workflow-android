from __future__ import annotations

from typing import Any

from pydantic import BaseModel, Field


class LoginRequest(BaseModel):
    email: str = Field(min_length=3)
    password: str = Field(min_length=4)


class TokenResponse(BaseModel):
    access_token: str
    token_type: str = "bearer"
    user_id: str
    organization_id: str
    full_name: str
    email: str
    role: str
    department_id: str | None = None


class TaskCreateRequest(BaseModel):
    id: str | None = None
    department_id: str
    title: str = Field(min_length=2, max_length=200)
    instruction: str = ""
    work_domain: str = ""
    location: str = ""
    priority: str = "Sedang"
    due_at: int


class TaskProgressRequest(BaseModel):
    progress_percent: int = Field(ge=0, le=100)
    status: str


class ReportCreateRequest(BaseModel):
    id: str | None = None
    report_number: str | None = None
    department_id: str
    task_id: str | None = None
    method: str = "FORM"
    activity_summary: str = Field(min_length=2)
    output_quantity: str = ""
    obstacle_note: str = ""
    extra_note: str = ""


class ReportReviewRequest(BaseModel):
    approve: bool
    note: str = ""


class SyncItemRequest(BaseModel):
    entity_type: str
    entity_id: str
    operation: str
    payload_version: int = Field(ge=1)
    idempotency_key: str = Field(min_length=3)
    payload: dict[str, Any] = Field(default_factory=dict)


class SyncBatchRequest(BaseModel):
    items: list[SyncItemRequest]


class SyncItemResult(BaseModel):
    idempotency_key: str
    status: str  # SYNCED, DUPLICATE_IGNORED, CONFLICT_REVIEW, REJECTED
    message: str = ""


class SyncBatchResponse(BaseModel):
    results: list[SyncItemResult]
