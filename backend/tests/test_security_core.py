"""Runnable with standard library: python -m unittest discover -s tests"""

from __future__ import annotations

import pathlib
import sys
import time
import unittest

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))

from app.core.security import (
    create_access_token,
    has_permission,
    hash_password,
    should_queue_conflict,
    verify_access_token,
    verify_password,
)


class BackendSecurityCoreTest(unittest.TestCase):
    def test_password_hash_unique_salt_and_verify(self) -> None:
        h1 = hash_password("SaputraKuat#2026")
        h2 = hash_password("SaputraKuat#2026")
        self.assertNotEqual(h1, h2)
        self.assertTrue(verify_password("SaputraKuat#2026", h1))
        self.assertFalse(verify_password("salah", h1))
        self.assertFalse(verify_password("SaputraKuat#2026", "corrupt"))

    def test_access_token_roundtrip_tamper_and_expiry(self) -> None:
        secret = "unit-test-secret-key-at-least-32-chars!!"
        token = create_access_token({"sub": "u1", "org_id": "o1", "role": "OWNER"}, secret, expire_minutes=5)
        payload = verify_access_token(token, secret)
        self.assertIsNotNone(payload)
        assert payload is not None
        self.assertEqual(payload["sub"], "u1")
        self.assertEqual(payload["org_id"], "o1")

        # Tampered token rejected
        self.assertIsNone(verify_access_token(token + "x", secret))
        # Wrong secret rejected
        self.assertIsNone(verify_access_token(token, "wrong-secret-key"))
        # Expired token rejected
        future = int(time.time()) + 1000
        self.assertIsNone(verify_access_token(token, secret, now_ts=future))

    def test_rbac_four_roles(self) -> None:
        self.assertTrue(has_permission("OWNER", "EXPORT_BACKUP"))
        self.assertFalse(has_permission("ADMIN", "EXPORT_BACKUP"))
        self.assertTrue(has_permission("ADMIN", "MANAGE_USERS"))
        self.assertTrue(has_permission("SUPERVISOR", "VALIDATE_REPORT"))
        self.assertFalse(has_permission("SUPERVISOR", "MANAGE_USERS"))
        self.assertTrue(has_permission("KARYAWAN", "SUBMIT_REPORT"))
        self.assertFalse(has_permission("KARYAWAN", "VALIDATE_REPORT"))

    def test_approved_report_conflict_guard(self) -> None:
        self.assertTrue(should_queue_conflict("APPROVED", local_version=2, incoming_version=3))
        self.assertFalse(should_queue_conflict("APPROVED", local_version=2, incoming_version=2))
        self.assertFalse(should_queue_conflict("SUBMITTED", local_version=1, incoming_version=2))


if __name__ == "__main__":
    unittest.main()
