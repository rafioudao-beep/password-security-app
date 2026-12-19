import urllib.error

import pytest

import app.breach

REAL_FETCH_RANGE = app.breach.fetch_range


@pytest.fixture(autouse=True)
def no_network(monkeypatch):
    """Tests never reach Have I Been Pwned."""

    def refuse(prefix):
        raise urllib.error.URLError("network disabled in tests")

    monkeypatch.setattr(app.breach, "fetch_range", refuse)
