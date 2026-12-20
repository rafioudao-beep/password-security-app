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


TEST_TOKEN = "test-token"


@pytest.fixture(autouse=True)
def api_token():
    """Every test runs against an API configured with a known session token."""
    from app.main import app

    app.config["API_TOKEN"] = TEST_TOKEN
    yield
    app.config["API_TOKEN"] = TEST_TOKEN


@pytest.fixture
def auth_headers():
    return {"Authorization": f"Bearer {TEST_TOKEN}"}
