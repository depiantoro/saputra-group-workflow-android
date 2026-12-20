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
            status = "CONFLICT_REVIEW" if existing_sync.status == "CONFLICT_REVIEW" else "REJECTED"
            results.append(
                SyncItemResult(
                    idempotency_key=item.idempotency_key,
                    status=status,
                    message=(
                        "Konflik sebelumnya masih menunggu tinjauan."
                        if status == "CONFLICT_REVIEW"
                        else "Payload belum diterapkan ke data bisnis; antrean tetap perlu ditinjau."
                    ),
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

        # Do not claim SYNCED until an entity-specific handler has applied and
        # committed the business payload. This API currently only records queue
        # metadata, so keep the item visibly rejected instead of losing local work.
        db.add(
            SyncQueueRecord(
                id=str(uuid.uuid4()),
                organization_id=org_id,
                entity_type=item.entity_type.upper(),
                entity_id=item.entity_id,
                operation=item.operation.upper(),
                payload_version=item.payload_version,
                idempotency_key=item.idempotency_key,
                status="REJECTED",
                last_error="Payload belum diterapkan ke entitas bisnis; sinkronisasi belum tersedia untuk tipe ini.",
                updated_at=now_ms,
            )
        )
        results.append(
            SyncItemResult(
                idempotency_key=item.idempotency_key,
                status="REJECTED",
                message="Payload belum diterapkan ke data bisnis; data lokal tetap dipertahankan.",
            )
        )

    db.commit()
    return SyncBatchResponse(results=results)
