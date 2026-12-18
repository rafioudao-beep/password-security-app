import pytest

from app.main import app


@pytest.fixture
def client():
    app.config["TESTING"] = True
    return app.test_client()


def test_generate_returns_password_of_requested_length(client):
    res = client.post("/generate", json={"length": 20})
    assert res.status_code == 200
    assert len(res.get_json()["password"]) == 20


def test_generate_uses_default_length(client):
    res = client.post("/generate", json={})
    assert res.status_code == 200
    assert len(res.get_json()["password"]) == 16


@pytest.mark.parametrize("length", ["abc", 12.5, True, None, [], 7, 129, 10**9])
def test_generate_rejects_invalid_length(client, length):
    res = client.post("/generate", json={"length": length})
    assert res.status_code == 400
    assert "error" in res.get_json()


@pytest.mark.parametrize("path", ["/generate", "/analyze"])
def test_endpoints_reject_missing_or_invalid_json(client, path):
    assert client.post(path).status_code == 400
    assert client.post(path, data="not json", content_type="application/json").status_code == 400
    assert client.post(path, json=["a", "list"]).status_code == 400


def test_analyze_returns_score_level_and_feedback(client):
    res = client.post("/analyze", json={"password": "Un1qu3&Str0ng#Kiwi"})
    assert res.status_code == 200
    body = res.get_json()
    assert set(body) == {"score", "level", "feedback"}
    assert 0 <= body["score"] <= 100


def test_analyze_accepts_backslashes_and_quotes(client):
    res = client.post("/analyze", json={"password": 'ab\\"cd\\'})
    assert res.status_code == 200


@pytest.mark.parametrize("password", ["", None, 123, "x" * 257])
def test_analyze_rejects_invalid_password(client, password):
    res = client.post("/analyze", json={"password": password})
    assert res.status_code == 400
    assert "error" in res.get_json()


def test_feedback_keeps_accents(client):
    res = client.post("/analyze", json={"password": "abc"})
    assert "é" in res.get_data(as_text=True)


def test_foreign_host_header_is_rejected(client):
    res = client.post("/analyze", json={"password": "x"}, headers={"Host": "evil.example"})
    assert res.status_code == 400


@pytest.mark.parametrize("host", ["127.0.0.1:5000", "localhost:5000"])
def test_local_host_headers_are_accepted(client, host):
    res = client.post("/analyze", json={"password": "x"}, headers={"Host": host})
    assert res.status_code == 200


def test_oversized_body_is_rejected(client):
    res = client.post(
        "/analyze", data='{"password": "' + "a" * 20000 + '"}', content_type="application/json"
    )
    assert res.status_code == 413
    assert "error" in res.get_json()


def test_non_json_content_type_is_rejected(client):
    res = client.post("/analyze", data='{"password": "x"}', content_type="text/plain")
    assert res.status_code == 400


def test_generate_returns_entropy(client):
    res = client.post("/generate", json={"length": 16})
    assert res.get_json()["entropy_bits"] == 104.6


def test_generate_digits_only(client):
    body = {"length": 12, "lowercase": False, "uppercase": False, "symbols": False}
    res = client.post("/generate", json=body)
    data = res.get_json()
    assert res.status_code == 200
    assert data["password"].isdigit()
    assert data["entropy_bits"] == 39.9


def test_generate_rejects_no_class(client):
    body = {"lowercase": False, "uppercase": False, "digits": False, "symbols": False}
    res = client.post("/generate", json=body)
    assert res.status_code == 400
    assert "error" in res.get_json()


@pytest.mark.parametrize("value", ["yes", 1, None])
def test_generate_rejects_non_bool_flag(client, value):
    res = client.post("/generate", json={"symbols": value})
    assert res.status_code == 400


def test_generate_rejects_unknown_mode(client):
    res = client.post("/generate", json={"mode": "pin"})
    assert res.status_code == 400


def test_generate_passphrase(client):
    res = client.post("/generate", json={"mode": "passphrase", "words": 5, "separator": " "})
    data = res.get_json()
    assert res.status_code == 200
    assert len(data["password"].split(" ")) == 5
    assert data["entropy_bits"] == 64.5


@pytest.mark.parametrize(
    "extra",
    [{"words": 3}, {"words": 11}, {"words": "6"}, {"separator": "/"}, {"capitalize": "x"}],
)
def test_generate_passphrase_rejects(client, extra):
    res = client.post("/generate", json={"mode": "passphrase", **extra})
    assert res.status_code == 400
    assert "error" in res.get_json()
