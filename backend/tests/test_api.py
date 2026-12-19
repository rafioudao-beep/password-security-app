import json
import logging
import tomllib
from pathlib import Path

import pytest

from app.main import app
from app.version import __version__
from tests.conftest import TEST_TOKEN


@pytest.fixture
def client():
    app.config["TESTING"] = True
    client = app.test_client()
    client.environ_base["HTTP_AUTHORIZATION"] = f"Bearer {TEST_TOKEN}"
    return client


def test_generate_returns_password_of_requested_length(client):
    res = client.post("/api/v2/generate", json={"length": 20})
    assert res.status_code == 200
    assert len(res.get_json()["password"]) == 20


def test_generate_uses_default_length(client):
    res = client.post("/api/v2/generate", json={})
    assert res.status_code == 200
    assert len(res.get_json()["password"]) == 16


@pytest.mark.parametrize("length", ["abc", 12.5, True, None, [], 7, 129, 10**9])
def test_generate_rejects_invalid_length(client, length):
    res = client.post("/api/v2/generate", json={"length": length})
    assert res.status_code == 400
    assert "error" in res.get_json()


@pytest.mark.parametrize("path", ["/api/v2/generate", "/api/v2/analyze", "/api/v2/breach"])
def test_endpoints_reject_missing_or_invalid_json(client, path):
    assert client.post(path).status_code == 400
    assert client.post(path, data="not json", content_type="application/json").status_code == 400
    assert client.post(path, json=["a", "list"]).status_code == 400


def test_analyze_returns_v2_result(client):
    res = client.post("/api/v2/analyze", json={"password": "azerty1998"})
    body = res.get_json()
    assert res.status_code == 200 and 0 <= body["score"] <= 4
    assert set(body["crack_times"]) == {
        "online_throttled",
        "online_unthrottled",
        "offline_slow",
        "offline_fast",
    }


def test_analyze_256_chars_returns_valid_json(client):
    res = client.post("/api/v2/analyze", json={"password": "aZ9!" * 64})
    assert res.status_code == 200
    text = res.get_data(as_text=True)
    json.loads(text, parse_constant=lambda c: pytest.fail(f"non-standard JSON constant {c}"))


def test_health(client):
    assert client.get("/api/v2/health").get_json() == {"status": "ok", "version": __version__}


@pytest.mark.parametrize(
    "method, path", [("post", "/analyze"), ("post", "/generate"), ("get", "/api/v2/analyze")]
)
def test_v1_routes_are_gone(client, method, path):
    res = getattr(client, method)(path, json={"password": "x"})
    assert res.status_code in (404, 405) and "error" in res.get_json()


def test_analyze_does_not_log_password(client, caplog):
    caplog.set_level(logging.DEBUG)
    client.post("/api/v2/analyze", json={"password": "S3cr3t-Unique-Value"})
    assert "S3cr3t-Unique-Value" not in caplog.text


def test_version_matches_pyproject():
    data = tomllib.loads(Path("pyproject.toml").read_text(encoding="utf-8"))
    assert data["project"]["version"] == __version__


def test_analyze_accepts_backslashes_and_quotes(client):
    res = client.post("/api/v2/analyze", json={"password": 'ab\\"cd\\'})
    assert res.status_code == 200


@pytest.mark.parametrize("path", ["/api/v2/analyze", "/api/v2/breach"])
@pytest.mark.parametrize("password", ["", None, 123, "x" * 257])
def test_password_endpoints_reject_invalid_password(client, path, password):
    res = client.post(path, json={"password": password})
    assert res.status_code == 400
    assert "error" in res.get_json()


def test_feedback_keeps_accents(client):
    res = client.post("/api/v2/analyze", json={"password": "abc"})
    assert "à deviner" in res.get_data(as_text=True)


def test_foreign_host_header_is_rejected(client):
    res = client.post("/api/v2/analyze", json={"password": "x"}, headers={"Host": "evil.example"})
    assert res.status_code == 400


@pytest.mark.parametrize("host", ["127.0.0.1:5000", "localhost:5000"])
def test_local_host_headers_are_accepted(client, host):
    res = client.post("/api/v2/analyze", json={"password": "x"}, headers={"Host": host})
    assert res.status_code == 200


def test_oversized_body_is_rejected(client):
    res = client.post(
        "/api/v2/analyze",
        data='{"password": "' + "a" * 20000 + '"}',
        content_type="application/json",
    )
    assert res.status_code == 413
    assert "error" in res.get_json()


def test_non_json_content_type_is_rejected(client):
    res = client.post("/api/v2/analyze", data='{"password": "x"}', content_type="text/plain")
    assert res.status_code == 400


def test_generate_returns_entropy(client):
    res = client.post("/api/v2/generate", json={"length": 16})
    assert res.get_json()["entropy_bits"] == 104.6


def test_generate_digits_only(client):
    body = {"length": 12, "lowercase": False, "uppercase": False, "symbols": False}
    res = client.post("/api/v2/generate", json=body)
    data = res.get_json()
    assert res.status_code == 200
    assert data["password"].isdigit()
    assert data["entropy_bits"] == 39.9


def test_generate_rejects_no_class(client):
    body = {"lowercase": False, "uppercase": False, "digits": False, "symbols": False}
    res = client.post("/api/v2/generate", json=body)
    assert res.status_code == 400
    assert "error" in res.get_json()


@pytest.mark.parametrize("value", ["yes", 1, None])
def test_generate_rejects_non_bool_flag(client, value):
    res = client.post("/api/v2/generate", json={"symbols": value})
    assert res.status_code == 400


def test_generate_rejects_unknown_mode(client):
    res = client.post("/api/v2/generate", json={"mode": "pin"})
    assert res.status_code == 400


def test_generate_passphrase(client):
    res = client.post("/api/v2/generate", json={"mode": "passphrase", "words": 5, "separator": " "})
    data = res.get_json()
    assert res.status_code == 200
    assert len(data["password"].split(" ")) == 5
    assert data["entropy_bits"] == 64.5


@pytest.mark.parametrize(
    "extra",
    [{"words": 3}, {"words": 11}, {"words": "6"}, {"separator": "/"}, {"capitalize": "x"}],
)
def test_generate_passphrase_rejects(client, extra):
    res = client.post("/api/v2/generate", json={"mode": "passphrase", **extra})
    assert res.status_code == 400
    assert "error" in res.get_json()


def test_breach_found(client, monkeypatch):
    import app.breach

    monkeypatch.setattr(
        app.breach, "fetch_range", lambda prefix: "1E4C9B93F3F0682250B6CF8331B7EE68FD8:3"
    )
    res = client.post("/api/v2/breach", json={"password": "password"})
    assert res.status_code == 200
    assert res.get_json() == {"status": "found", "count": 3}


def test_breach_unavailable_without_network(client):
    res = client.post("/api/v2/breach", json={"password": "password"})
    assert res.status_code == 200
    assert res.get_json() == {"status": "unavailable", "count": 0}


def test_breach_rejects_lone_surrogate(client):
    res = client.post(
        "/api/v2/breach", data='{"password": "\\ud800a"}', content_type="application/json"
    )
    assert res.status_code == 400


def test_breach_does_not_log_password_or_prefix(client, monkeypatch, caplog):
    import urllib.error

    import app.breach

    def fail(prefix):
        raise urllib.error.URLError(f"cannot reach range/{prefix}")

    monkeypatch.setattr(app.breach, "fetch_range", fail)
    caplog.set_level(logging.DEBUG)
    res = client.post("/api/v2/breach", json={"password": "password"})
    assert res.get_json()["status"] == "unavailable"
    assert "password" not in caplog.text.replace("/api/v2/", "")
    assert "5BAA6" not in caplog.text
    assert "5BAA6" not in res.get_data(as_text=True)
