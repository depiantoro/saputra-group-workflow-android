from __future__ import annotations

import time
import uuid

from fastapi import APIRouter, Depends, HTTPException, status
from sqlalchemy import select
from sqlalchemy.orm import Session

from app.core.config import settings
from app.core.database import get_db
from app.core.deps import get_current_user
from app.core.security import create_access_token, verify_password
from app.models.entities import AuditLog, User
from app.schemas.dto import LoginRequest, TokenResponse

router = APIRouter(prefix="/auth", tags=["Auth"])


@router.post("/login", response_model=TokenResponse)
def login(req: LoginRequest, db: Session = Depends(get_db)) -> TokenResponse:
    user = db.scalar(select(User).where(User.email == req.email.strip().lower()))
    if user is None or not user.is_active or not verify_password(req.password, user.password_hash):
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Email atau kata sandi tidak sesuai.",
        )

    token = create_access_token(
        payload={
            "sub": user.id,
            "org_id": user.organization_id,
            "full_name": user.full_name,
            "email": user.email,
            "role": user.role,
            "department_id": user.department_id,
        },
        secret_key=settings.SECRET_KEY,
        expire_minutes=settings.TOKEN_EXPIRE_MINUTES,
    )
    db.add(
        AuditLog(
            id=str(uuid.uuid4()),
            organization_id=user.organization_id,
            actor_user_id=user.id,
            actor_name=user.full_name,
            action="API_LOGIN",
            target_type="USER",
            target_id=user.id,
            detail=f"Login API sebagai {user.role}",
            created_at=int(time.time() * 1000),
        )
    )
    db.commit()
    return TokenResponse(
        access_token=token,
        user_id=user.id,
        organization_id=user.organization_id,
        full_name=user.full_name,
        email=user.email,
        role=user.role,
        department_id=user.department_id,
    )


@router.get("/me")
def me(user: dict = Depends(get_current_user)) -> dict:
    return {
        "user_id": user["sub"],
        "organization_id": user["org_id"],
        "full_name": user["full_name"],
        "email": user["email"],
        "role": user["role"],
        "department_id": user.get("department_id"),
    }
