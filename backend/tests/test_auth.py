import logging

import pytest

from app.main import app
from tests.conftest import TEST_TOKEN

REFUSED = {"error": "Jeton manquant ou invalide."}

ROUTES = [
    ("get", "/api/v2/health"),
    ("post", "/api/v2/analyze"),
    ("post", "/api/v2/generate"),
    ("post", "/api/v2/breach"),
    ("get", "/api/v2/nope"),
]


@pytest.fixture
def raw_client():
    """Client that sends no Authorization header unless a test adds one."""
    app.config["TESTING"] = True
    return app.test_client()


def call(client, method, path, headers=None):
    return getattr(client, method)(path, json={"password": "x"}, headers=headers or {})


@pytest.mark.parametrize(("method", "path"), ROUTES)
def test_missing_token_is_refused(raw_client, method, path):
    res = call(raw_client, method, path)
    assert res.status_code == 401
    assert res.get_json() == REFUSED


@pytest.mark.parametrize(("method", "path"), ROUTES)
def test_wrong_token_is_refused(raw_client, method, path):
    res = call(raw_client, method, path, {"Authorization": "Bearer wrong"})
    assert res.status_code == 401
    assert res.get_json() == REFUSED


@pytest.mark.parametrize("header", ["Basic dGVzdA==", TEST_TOKEN, f"bearer{TEST_TOKEN}", "Bearer "])
def test_non_bearer_scheme_is_refused(raw_client, header):
    res = raw_client.get("/api/v2/health", headers={"Authorization": header})
    assert res.status_code == 401


def test_unconfigured_token_refuses_everything(raw_client):
    app.config["API_TOKEN"] = None
    res = raw_client.get("/api/v2/health", headers={"Authorization": f"Bearer {TEST_TOKEN}"})
    assert res.status_code == 401
    assert res.get_json() == REFUSED


def test_valid_token_is_accepted(raw_client, auth_headers):
    res = raw_client.get("/api/v2/health", headers=auth_headers)
    assert res.status_code == 200


def test_token_never_logged(raw_client, caplog):
    caplog.set_level(logging.DEBUG)
    raw_client.get("/api/v2/health", headers={"Authorization": "Bearer s3cr3t-guess"})
    assert "s3cr3t-guess" not in caplog.text
