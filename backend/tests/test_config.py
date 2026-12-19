"""Configuration safety tests; run with python -m unittest discover -s tests -v."""

from __future__ import annotations

import pathlib
import os
import sys
import unittest
from unittest.mock import patch

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))

with patch.dict(os.environ, {"APP_ENV": "development", "SECRET_KEY": ""}):
    from app.core.config import resolve_secret_key


class BackendConfigSafetyTest(unittest.TestCase):
    def test_production_requires_explicit_secret(self) -> None:
        with self.assertRaisesRegex(RuntimeError, "wajib diatur"):
            resolve_secret_key("production", None)

    def test_production_rejects_short_or_placeholder_secret(self) -> None:
        with self.assertRaisesRegex(RuntimeError, "minimal 32"):
            resolve_secret_key("production", "too-short")
        with self.assertRaisesRegex(RuntimeError, "placeholder"):
            resolve_secret_key("production", "GANTI_" + "x" * 40)
        with self.assertRaisesRegex(RuntimeError, "placeholder"):
            resolve_secret_key("production", "change-me-" + "x" * 40)

    def test_production_accepts_explicit_strong_secret(self) -> None:
        secret = "a" * 64
        self.assertEqual(resolve_secret_key("production", secret), secret)

    def test_development_secret_is_ephemeral_not_hard_coded(self) -> None:
        first = resolve_secret_key("development", None)
        second = resolve_secret_key("development", None)
        self.assertGreaterEqual(len(first), 32)
        self.assertNotEqual(first, second)


if __name__ == "__main__":
    unittest.main()
