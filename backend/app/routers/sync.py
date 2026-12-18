from __future__ import annotations

import time
import uuid

from fastapi import APIRouter, Depends
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.core.deps import get_current_user
from app.core.security import should_queue_conflict
from app.models.entities import Report, SyncQueueRecord
from app.schemas.dto import SyncBatchRequest, SyncBatchResponse, SyncItemResult

router = APIRouter(prefix="/sync", tags=["Sync"])


@router.post("/batch", response_model=SyncBatchResponse)
def sync_batch(
    req: SyncBatchRequest,
    db: Session = Depends(get_db),
    user: dict = Depends(get_current_user),
) -> SyncBatchResponse:
    """Idempotent offline-online sync endpoint with safe conflict queuing."""
    org_id = user["org_id"]
    now_ms = int(time.time() * 1000)
    results: list[SyncItemResult] = []

    for item in req.items:
        existing_sync = db.scalar(
            select(SyncQueueRecord).where(SyncQueueRecord.idempotency_key == item.idempotency_key)
        )
        if existing_sync is not None:
            results.append(
                SyncItemResult(
                    idempotency_key=item.idempotency_key,
                    status="DUPLICATE_IGNORED",
                    message="Idempotency key sudah diproses sebelumnya.",
                )
            )
            continue

        if item.entity_type.upper() == "REPORT":
            local_report = db.scalar(
                select(Report).where(Report.id == item.entity_id, Report.organization_id == org_id)
            )
            if local_report is not None and should_queue_conflict(
                local_report.status, local_report.version, item.payload_version
            ):
                db.add(
                    SyncQueueRecord(
                        id=str(uuid.uuid4()),
                        organization_id=org_id,
                        entity_type=item.entity_type.upper(),
                        entity_id=item.entity_id,
                        operation=item.operation.upper(),
                        payload_version=item.payload_version,
                        idempotency_key=item.idempotency_key,
                        status="CONFLICT_REVIEW",
                        last_error="Laporan sudah APPROVED; masuk antrean tinjauan konflik.",
                        updated_at=now_ms,
                    )
                )
                results.append(
                    SyncItemResult(
                        idempotency_key=item.idempotency_key,
                        status="CONFLICT_REVIEW",
                        message="Konflik pada laporan APPROVED dialihkan ke tinjauan manual.",
                    )
                )
                continue

        db.add(
            SyncQueueRecord(
                id=str(uuid.uuid4()),
                organization_id=org_id,
                entity_type=item.entity_type.upper(),
                entity_id=item.entity_id,
                operation=item.operation.upper(),
                payload_version=item.payload_version,
                idempotency_key=item.idempotency_key,
                status="SYNCED",
                updated_at=now_ms,
            )
        )
        results.append(
            SyncItemResult(
                idempotency_key=item.idempotency_key,
                status="SYNCED",
                message="Perubahan diterima dan tercatat secara idempotent.",
            )
        )

    db.commit()
    return SyncBatchResponse(results=results)
