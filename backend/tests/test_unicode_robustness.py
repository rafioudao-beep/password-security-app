import json
import logging
import math
import random

import pytest

from app.analysis import analyze
from app.analysis.match import fold
from app.main import app
from tests.conftest import TEST_TOKEN


@pytest.fixture
def client():
    app.config["TESTING"] = False  # exceptions go through the error handlers, as in production
    client = app.test_client()
    client.environ_base["HTTP_AUTHORIZATION"] = f"Bearer {TEST_TOKEN}"
    return client


@pytest.mark.parametrize("password", ["ab1²34", "²²²²", "١٩٩٨abc", "İstanbul2024", "aİpassword"])
def test_unusual_characters_are_analyzed(password):
    result = analyze(password)
    assert "".join(m["token"] for m in result["matches"]) == password


def test_fold_keeps_length_for_special_lowercase():
    assert len(fold("İ")) == 1


def test_random_unicode_never_breaks_the_analysis():
    rng = random.Random(7)
    alphabet = "aZ9!²³¹İıßﬁé😀\u0301 ٣"
    for _ in range(300):
        pw = "".join(rng.choice(alphabet) for _ in range(rng.randint(1, 30)))
        result = analyze(pw)
        assert math.isfinite(result["guesses_log10"])
        assert all(0 <= m["i"] <= m["j"] < len(pw) for m in result["matches"]), pw


def test_server_error_is_json_and_does_not_log_password(client, caplog, monkeypatch):
    def boom(password):
        raise ValueError(f"bad value {password!r}")

    monkeypatch.setattr("app.api_v2.analyze", boom)
    caplog.set_level(logging.DEBUG)
    res = client.post("/api/v2/analyze", json={"password": "S3cr3t-Crash"})
    assert res.status_code == 500
    assert res.get_json() == {"error": "Erreur interne du serveur."}
    assert "S3cr3t-Crash" not in caplog.text


def test_lone_surrogate_returns_json(client):
    res = client.post(
        "/api/v2/analyze", data='{"password": "\\ud800abc"}', content_type="application/json"
    )
    assert res.status_code in (200, 400, 500)
    json.loads(res.get_data(as_text=True))


def test_foreign_host_is_rejected_with_json(client):
    res = client.post("/api/v2/analyze", json={"password": "x"}, headers={"Host": "evil.example"})
    assert res.status_code == 400
    assert "error" in res.get_json()
