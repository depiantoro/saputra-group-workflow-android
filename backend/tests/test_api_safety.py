"""Endpoint regression tests using an isolated in-memory SQLite database."""

from __future__ import annotations

import pathlib
import os
import sys
import unittest

from fastapi.testclient import TestClient
from sqlalchemy import create_engine, select
from sqlalchemy.exc import SQLAlchemyError
from sqlalchemy.orm import Session, sessionmaker
from sqlalchemy.pool import StaticPool

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))

# Import the application with test-only configuration; never inherit a production
# database URL or secret from the machine running the test suite.
os.environ["APP_ENV"] = "test"
os.environ.pop("SECRET_KEY", None)
os.environ["DATABASE_URL"] = "sqlite://"

from app import main
from app.core.database import Base, get_db
from app.models.entities import SyncQueueRecord, Task
from app.routers.sync import sync_batch
from app.schemas.dto import SyncBatchRequest, SyncItemRequest


class BackendEndpointSafetyTest(unittest.TestCase):
    def setUp(self) -> None:
        self.engine = create_engine(
            "sqlite://",
            connect_args={"check_same_thread": False},
            poolclass=StaticPool,
        )
        Base.metadata.create_all(bind=self.engine)
        self.SessionLocal = sessionmaker(bind=self.engine, autoflush=False, future=True)
        self.db = self.SessionLocal()

    def tearDown(self) -> None:
        main.app.dependency_overrides.clear()
        self.db.close()
        self.engine.dispose()

    def test_health_reports_database_ready_only_after_query_succeeds(self) -> None:
        def override_db():
            yield self.db

        main.app.dependency_overrides[get_db] = override_db
        with TestClient(main.app) as client:
            response = client.get("/health")
        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.json()["database"], "ok")

    def test_health_returns_503_when_database_query_fails(self) -> None:
        class BrokenSession:
            def execute(self, *_args, **_kwargs):
                raise SQLAlchemyError("synthetic test failure")

        def override_db():
            yield BrokenSession()

        main.app.dependency_overrides[get_db] = override_db
        with TestClient(main.app) as client:
            response = client.get("/health")
        self.assertEqual(response.status_code, 503)
        self.assertEqual(response.json()["detail"], "Database belum siap.")

    def test_sync_does_not_claim_business_data_was_applied(self) -> None:
        request = SyncBatchRequest(
            items=[
                SyncItemRequest(
                    entity_type="TASK",
                    entity_id="task-1",
                    operation="UPDATE",
                    payload_version=2,
                    idempotency_key="org-1-task-1-v2",
                    payload={"title": "Perubahan uji"},
                )
            ]
        )
        response = sync_batch(request, self.db, {"org_id": "org-1", "sub": "user-1"})
        self.assertEqual(response.results[0].status, "REJECTED")
        record = self.db.scalar(
            select(SyncQueueRecord).where(SyncQueueRecord.idempotency_key == "org-1-task-1-v2")
        )
        self.assertIsNotNone(record)
        self.assertEqual(record.status, "REJECTED")
        self.assertEqual(len(self.db.scalars(select(Task)).all()), 0)

    def test_retry_of_unapplied_sync_remains_rejected(self) -> None:
        request = SyncBatchRequest(
            items=[
                SyncItemRequest(
                    entity_type="TASK",
                    entity_id="task-2",
                    operation="UPDATE",
                    payload_version=1,
                    idempotency_key="org-1-task-2-v1",
                    payload={},
                )
            ]
        )
        first = sync_batch(request, self.db, {"org_id": "org-1", "sub": "user-1"})
        self.db.expire_all()
        second = sync_batch(request, self.db, {"org_id": "org-1", "sub": "user-1"})
        self.assertEqual(first.results[0].status, "REJECTED")
        self.assertEqual(second.results[0].status, "REJECTED")


if __name__ == "__main__":
    unittest.main()
