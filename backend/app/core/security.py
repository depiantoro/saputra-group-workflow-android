"""Zero-dependency security helpers (PBKDF2-HMAC-SHA256 + HMAC-signed bearer tokens + RBAC).

Passwords match the Android client format: "<iterations>:<salt_b64>:<hash_b64>".
"""

from __future__ import annotations

import base64
import hashlib
import hmac
import json
import secrets
import time
from typing import Any

PBKDF2_ITERATIONS = 120_000
PBKDF2_KEY_LEN = 32
SALT_BYTES = 16

ROLE_PERMISSIONS: dict[str, set[str]] = {
    "OWNER": {
        "VIEW_ORG_DASHBOARD",
        "MANAGE_USERS",
        "CREATE_TASK",
        "ASSIGN_TASK",
        "SUBMIT_REPORT",
        "VALIDATE_REPORT",
        "VIEW_ALL_REPORTS",
        "VIEW_TEAM_REPORTS",
        "VIEW_ANALYTICS",
        "MANAGE_SETTINGS",
        "VIEW_AUDIT_LOGS",
        "EXPORT_BACKUP",
    },
    "ADMIN": {
        "MANAGE_USERS",
        "CREATE_TASK",
        "ASSIGN_TASK",
        "SUBMIT_REPORT",
        "VALIDATE_REPORT",
        "VIEW_ALL_REPORTS",
        "VIEW_TEAM_REPORTS",
        "VIEW_ANALYTICS",
        "MANAGE_SETTINGS",
        "VIEW_AUDIT_LOGS",
    },
    "SUPERVISOR": {
        "CREATE_TASK",
        "ASSIGN_TASK",
        "SUBMIT_REPORT",
        "VALIDATE_REPORT",
        "VIEW_TEAM_REPORTS",
        "VIEW_ANALYTICS",
    },
    "KARYAWAN": {
        "SUBMIT_REPORT",
    },
}


def hash_password(password: str, iterations: int = PBKDF2_ITERATIONS) -> str:
    salt = secrets.token_bytes(SALT_BYTES)
    derived = hashlib.pbkdf2_hmac("sha256", password.encode("utf-8"), salt, iterations, PBKDF2_KEY_LEN)
    salt_b64 = base64.b64encode(salt).decode("ascii")
    hash_b64 = base64.b64encode(derived).decode("ascii")
    return f"{iterations}:{salt_b64}:{hash_b64}"


def verify_password(password: str, stored_hash: str) -> bool:
    parts = stored_hash.split(":")
    if len(parts) != 3:
        return False
    try:
        iterations = int(parts[0])
        salt = base64.b64decode(parts[1])
        expected = base64.b64decode(parts[2])
    except (ValueError, TypeError):
        return False
    actual = hashlib.pbkdf2_hmac("sha256", password.encode("utf-8"), salt, iterations, len(expected))
    return hmac.compare_digest(expected, actual)


def _b64url_encode(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")


def _b64url_decode(data: str) -> bytes:
    padding = "=" * (-len(data) % 4)
    return base64.urlsafe_b64decode((data + padding).encode("ascii"))


def create_access_token(payload: dict[str, Any], secret_key: str, expire_minutes: int) -> str:
    now = int(time.time())
    body = {
        **payload,
        "iat": now,
        "exp": now + (expire_minutes * 60),
    }
    body_b64 = _b64url_encode(json.dumps(body, separators=(",", ":"), sort_keys=True).encode("utf-8"))
    sig = hmac.new(secret_key.encode("utf-8"), body_b64.encode("ascii"), hashlib.sha256).digest()
    return f"{body_b64}.{_b64url_encode(sig)}"


def verify_access_token(token: str, secret_key: str, now_ts: int | None = None) -> dict[str, Any] | None:
    parts = token.split(".")
    if len(parts) != 2:
        return None
    body_b64, sig_b64 = parts
    expected_sig = hmac.new(secret_key.encode("utf-8"), body_b64.encode("ascii"), hashlib.sha256).digest()
    try:
        actual_sig = _b64url_decode(sig_b64)
        if not hmac.compare_digest(expected_sig, actual_sig):
            return None
        payload = json.loads(_b64url_decode(body_b64).decode("utf-8"))
    except (ValueError, TypeError, UnicodeDecodeError):
        return None
    current = int(time.time()) if now_ts is None else now_ts
    if int(payload.get("exp", 0)) <= current:
        return None
    return payload


def has_permission(role: str, permission: str) -> bool:
    return permission in ROLE_PERMISSIONS.get(role.upper(), set())


def should_queue_conflict(local_status: str, local_version: int, incoming_version: int) -> bool:
    """Approved reports must never be overwritten automatically during sync."""
    return local_status.upper() == "APPROVED" and incoming_version != local_version
