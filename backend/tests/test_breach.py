import http.client
import ssl
import urllib.error
import urllib.request

import pytest

from app import breach
from tests.conftest import REAL_FETCH_RANGE

# SHA-1("password") = 5BAA61E4C9B93F3F0682250B6CF8331B7EE68FD8
PREFIX = "5BAA6"
SUFFIX = "1E4C9B93F3F0682250B6CF8331B7EE68FD8"


def body(*lines):
    return "\n".join(lines)


def fake(text):
    seen = []

    def fetch(prefix):
        seen.append(prefix)
        return text

    fetch.seen = seen
    return fetch


def test_only_prefix_is_sent():
    fetch = fake(body("0018A45C4D1DEF81644B54AB7F969B88D65:1"))
    breach.check_breach("password", fetch)
    assert fetch.seen == [PREFIX]


def test_found_returns_count():
    other = "0018A45C4D1DEF81644B54AB7F969B88D65:1"
    result = breach.check_breach("password", fake(body(other, f"{SUFFIX}:9545824")))
    assert result == {"status": "found", "count": 9545824}


def test_lowercase_and_crlf_are_accepted():
    text = "\r\n".join(["0018A45C4D1DEF81644B54AB7F969B88D65:1", "", f"{SUFFIX.lower()}:12", ""])
    assert breach.check_breach("password", fake(text)) == {"status": "found", "count": 12}


def test_padding_entry_is_not_a_match():
    result = breach.check_breach("password", fake(body(f"{SUFFIX}:0")))
    assert result == {"status": "not_found", "count": 0}


def test_absent_suffix_is_not_found():
    result = breach.check_breach("password", fake(body("0018A45C4D1DEF81644B54AB7F969B88D65:4")))
    assert result == {"status": "not_found", "count": 0}


def raising(exc):
    def fetch(prefix):
        raise exc

    return fetch


@pytest.mark.parametrize(
    "fetch",
    [
        raising(urllib.error.URLError("x")),
        raising(TimeoutError()),
        raising(urllib.error.HTTPError("https://example.invalid", 503, "x", None, None)),
        raising(ssl.SSLError()),
        raising(ValueError("too big")),
        raising(http.client.IncompleteRead(b"")),
        raising(http.client.BadStatusLine("x")),
        fake("garbage"),
        fake("ABC:notanumber"),
        fake(""),
        fake("\r\n\r\n"),
        fake("ok:1"),
        fake("ZZ18A45C4D1DEF81644B54AB7F969B88D65:1"),
    ],
)
def test_failures_are_unavailable(fetch):
    assert breach.check_breach("password", fetch) == {"status": "unavailable", "count": 0}


def test_default_fetch_is_used_and_disabled_in_tests():
    assert breach.check_breach("password") == {"status": "unavailable", "count": 0}


class FakeResponse:
    def __init__(self, data):
        self.data = data

    def read(self, n=-1):
        return self.data if n < 0 else self.data[:n]

    def __enter__(self):
        return self

    def __exit__(self, *exc):
        return False


def test_fetch_range_sends_padding_and_timeout(monkeypatch):
    calls = []

    def urlopen(request, timeout=None, **kwargs):
        calls.append((request, timeout))
        return FakeResponse(f"{SUFFIX}:3".encode())

    monkeypatch.setattr(urllib.request, "urlopen", urlopen)
    assert REAL_FETCH_RANGE(PREFIX) == f"{SUFFIX}:3"
    request, timeout = calls[0]
    assert request.full_url == "https://api.pwnedpasswords.com/range/5BAA6"
    assert request.get_header("Add-padding") == "true"
    assert "password-security-app" in request.get_header("User-agent")
    assert timeout == 5


def test_fetch_range_rejects_oversized_body(monkeypatch):
    big = b"A" * (breach.MAX_RESPONSE_BYTES + 1)
    monkeypatch.setattr(urllib.request, "urlopen", lambda request, timeout=None: FakeResponse(big))
    with pytest.raises(ValueError):
        REAL_FETCH_RANGE(PREFIX)
