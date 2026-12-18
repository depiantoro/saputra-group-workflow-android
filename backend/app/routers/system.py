from __future__ import annotations

import time

from fastapi import APIRouter, Depends
from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.core.deps import require_permission
from app.models.entities import AuditLog, Department, Report, Task

router = APIRouter(tags=["System"])


@router.get("/analytics/summary")
def analytics_summary(
    db: Session = Depends(get_db),
    user: dict = Depends(require_permission("VIEW_ANALYTICS")),
) -> dict:
    org_id = user["org_id"]
    total_tasks = db.scalar(select(func.count()).select_from(Task).where(Task.organization_id == org_id)) or 0
    done_tasks = db.scalar(
        select(func.count()).select_from(Task).where(Task.organization_id == org_id, Task.status == "COMPLETED")
    ) or 0
    overdue_tasks = db.scalar(
        select(func.count()).select_from(Task).where(Task.organization_id == org_id, Task.status == "OVERDUE")
    ) or 0
    pending_reports = db.scalar(
        select(func.count()).select_from(Report).where(Report.organization_id == org_id, Report.status == "SUBMITTED")
    ) or 0
    approved_reports = db.scalar(
        select(func.count()).select_from(Report).where(Report.organization_id == org_id, Report.status == "APPROVED")
    ) or 0
    return {
        "organization_id": org_id,
        "total_tasks": total_tasks,
        "completed_tasks": done_tasks,
        "overdue_tasks": overdue_tasks,
        "pending_reports": pending_reports,
        "approved_reports": approved_reports,
    }


@router.get("/audit-logs")
def list_audit_logs(
    db: Session = Depends(get_db),
    user: dict = Depends(require_permission("VIEW_AUDIT_LOGS")),
) -> list[dict]:
    rows = db.scalars(
        select(AuditLog)
        .where(AuditLog.organization_id == user["org_id"])
        .order_by(AuditLog.created_at.desc())
        .limit(200)
    ).all()
    return [
        {
            "id": a.id,
            "actor_name": a.actor_name,
            "action": a.action,
            "target_type": a.target_type,
            "target_id": a.target_id,
            "detail": a.detail,
            "created_at": a.created_at,
        }
        for a in rows
    ]


@router.get("/backup/export")
def export_backup(
    db: Session = Depends(get_db),
    user: dict = Depends(require_permission("EXPORT_BACKUP")),
) -> dict:
    org_id = user["org_id"]
    departments = db.scalars(select(Department).where(Department.organization_id == org_id)).all()
    tasks = db.scalars(select(Task).where(Task.organization_id == org_id)).all()
    reports = db.scalars(select(Report).where(Report.organization_id == org_id)).all()
    return {
        "exported_at_ms": int(time.time() * 1000),
        "organization_id": org_id,
        "departments": [{"id": d.id, "name": d.name, "work_domain": d.work_domain} for d in departments],
        "tasks": [{"id": t.id, "title": t.title, "status": t.status, "version": t.version} for t in tasks],
        "reports": [{"id": r.id, "report_number": r.report_number, "status": r.status, "version": r.version} for r in reports],
    }
