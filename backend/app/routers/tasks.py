from __future__ import annotations

import time
import uuid

from fastapi import APIRouter, Depends, HTTPException
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.core.deps import get_current_user, require_permission
from app.models.entities import AuditLog, Task
from app.schemas.dto import TaskCreateRequest, TaskProgressRequest

router = APIRouter(prefix="/tasks", tags=["Tasks"])


@router.get("")
def list_tasks(
    db: Session = Depends(get_db),
    user: dict = Depends(get_current_user),
) -> list[dict]:
    org_id = user["org_id"]
    query = select(Task).where(Task.organization_id == org_id).order_by(Task.due_at.asc())
    if user["role"] in ("SUPERVISOR", "KARYAWAN") and user.get("department_id"):
        query = query.where(Task.department_id == user["department_id"])
    rows = db.scalars(query).all()
    return [
        {
            "id": t.id,
            "department_id": t.department_id,
            "title": t.title,
            "instruction": t.instruction,
            "work_domain": t.work_domain,
            "location": t.location,
            "status": t.status,
            "priority": t.priority,
            "progress_percent": t.progress_percent,
            "due_at": t.due_at,
            "version": t.version,
            "updated_at": t.updated_at,
        }
        for t in rows
    ]


@router.post("", status_code=201)
def create_task(
    req: TaskCreateRequest,
    db: Session = Depends(get_db),
    user: dict = Depends(require_permission("CREATE_TASK")),
) -> dict:
    now_ms = int(time.time() * 1000)
    task = Task(
        id=req.id or str(uuid.uuid4()),
        organization_id=user["org_id"],
        department_id=req.department_id,
        title=req.title.strip(),
        instruction=req.instruction.strip(),
        work_domain=req.work_domain,
        location=req.location,
        priority=req.priority,
        due_at=req.due_at,
        status="PENDING",
        progress_percent=0,
        created_by=user["sub"],
        updated_by=user["sub"],
        version=1,
        updated_at=now_ms,
    )
    db.add(task)
    db.add(
        AuditLog(
            id=str(uuid.uuid4()),
            organization_id=user["org_id"],
            actor_user_id=user["sub"],
            actor_name=user["full_name"],
            action="CREATE_TASK",
            target_type="TASK",
            target_id=task.id,
            detail=f"Membuat tugas: {task.title}",
            created_at=now_ms,
        )
    )
    db.commit()
    return {"id": task.id, "version": task.version, "status": task.status}


@router.patch("/{task_id}/progress")
def update_task_progress(
    task_id: str,
    req: TaskProgressRequest,
    db: Session = Depends(get_db),
    user: dict = Depends(get_current_user),
) -> dict:
    task = db.scalar(
        select(Task).where(Task.id == task_id, Task.organization_id == user["org_id"])
    )
    if task is None:
        raise HTTPException(status_code=404, detail="Pekerjaan tidak ditemukan.")
    task.progress_percent = req.progress_percent
    task.status = req.status
    task.version += 1
    task.updated_at = int(time.time() * 1000)
    task.updated_by = user["sub"]
    db.commit()
    return {"id": task.id, "progress_percent": task.progress_percent, "status": task.status, "version": task.version}
