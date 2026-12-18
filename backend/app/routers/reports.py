from __future__ import annotations

import time
import uuid

from fastapi import APIRouter, Depends, HTTPException
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.core.deps import get_current_user, require_permission
from app.models.entities import Approval, AuditLog, Report
from app.schemas.dto import ReportCreateRequest, ReportReviewRequest

router = APIRouter(prefix="/reports", tags=["Reports"])


@router.get("")
def list_reports(
    db: Session = Depends(get_db),
    user: dict = Depends(get_current_user),
) -> list[dict]:
    query = select(Report).where(Report.organization_id == user["org_id"]).order_by(Report.created_at.desc())
    if user["role"] == "KARYAWAN":
        query = query.where(Report.author_user_id == user["sub"])
    elif user["role"] == "SUPERVISOR" and user.get("department_id"):
        query = query.where(Report.department_id == user["department_id"])
    rows = db.scalars(query).all()
    return [
        {
            "id": r.id,
            "report_number": r.report_number,
            "task_id": r.task_id,
            "department_id": r.department_id,
            "author_name": r.author_name,
            "method": r.method,
            "activity_summary": r.activity_summary,
            "output_quantity": r.output_quantity,
            "obstacle_note": r.obstacle_note,
            "status": r.status,
            "revision_note": r.revision_note,
            "version": r.version,
        }
        for r in rows
    ]


@router.post("", status_code=201)
def submit_report(
    req: ReportCreateRequest,
    db: Session = Depends(get_db),
    user: dict = Depends(require_permission("SUBMIT_REPORT")),
) -> dict:
    now_ms = int(time.time() * 1000)
    report_id = req.id or str(uuid.uuid4())
    report_no = req.report_number or f"RPT-{time.strftime('%Y%m%d')}-{str(uuid.uuid4())[:6].upper()}"
    # Security rule: reports always enter SUBMITTED (never auto-APPROVED even when OCR is used).
    report = Report(
        id=report_id,
        organization_id=user["org_id"],
        report_number=report_no,
        task_id=req.task_id,
        department_id=req.department_id,
        author_user_id=user["sub"],
        author_name=user["full_name"],
        method=req.method.upper(),
        activity_summary=req.activity_summary.strip(),
        output_quantity=req.output_quantity.strip(),
        obstacle_note=req.obstacle_note.strip(),
        extra_note=req.extra_note.strip(),
        status="SUBMITTED",
        sync_status="SYNCED",
        version=1,
        created_at=now_ms,
        updated_at=now_ms,
        updated_by=user["sub"],
    )
    db.add(report)
    db.add(
        AuditLog(
            id=str(uuid.uuid4()),
            organization_id=user["org_id"],
            actor_user_id=user["sub"],
            actor_name=user["full_name"],
            action="SUBMIT_REPORT",
            target_type="REPORT",
            target_id=report.id,
            detail=f"Mengirim {report.report_number} ({report.method})",
            created_at=now_ms,
        )
    )
    db.commit()
    return {"id": report.id, "report_number": report.report_number, "status": report.status, "version": report.version}


@router.post("/{report_id}/review")
def review_report(
    report_id: str,
    req: ReportReviewRequest,
    db: Session = Depends(get_db),
    user: dict = Depends(require_permission("VALIDATE_REPORT")),
) -> dict:
    report = db.scalar(
        select(Report).where(Report.id == report_id, Report.organization_id == user["org_id"])
    )
    if report is None:
        raise HTTPException(status_code=404, detail="Laporan tidak ditemukan.")
    if report.status == "APPROVED":
        raise HTTPException(
            status_code=409,
            detail="Laporan yang sudah disetujui bersifat permanen dan tidak dapat ditimpa tanpa proses revisi formal.",
        )
    if not req.approve and not req.note.strip():
        raise HTTPException(status_code=400, detail="Catatan revisi wajib diisi.")

    now_ms = int(time.time() * 1000)
    decision = "APPROVED" if req.approve else "REVISION_REQUIRED"
    report.status = decision
    report.revision_note = None if req.approve else req.note.strip()
    report.version += 1
    report.updated_at = now_ms
    report.updated_by = user["sub"]

    db.add(
        Approval(
            id=str(uuid.uuid4()),
            organization_id=user["org_id"],
            report_id=report.id,
            reviewer_user_id=user["sub"],
            reviewer_name=user["full_name"],
            decision=decision,
            note=req.note.strip(),
            reviewed_at=now_ms,
        )
    )
    db.add(
        AuditLog(
            id=str(uuid.uuid4()),
            organization_id=user["org_id"],
            actor_user_id=user["sub"],
            actor_name=user["full_name"],
            action="APPROVE_REPORT" if req.approve else "REQUEST_REVISION",
            target_type="REPORT",
            target_id=report.id,
            detail=f"{report.report_number} -> {decision}",
            created_at=now_ms,
        )
    )
    db.commit()
    return {"id": report.id, "status": report.status, "version": report.version}
