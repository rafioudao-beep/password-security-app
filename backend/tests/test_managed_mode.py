"""The API started by the desktop client: token on stdin, port on stdout, exit on stdin EOF."""

import os
import re
import socket
import subprocess
import sys
import urllib.error
import urllib.request
from pathlib import Path

import pytest

import app.main

BACKEND_DIR = Path(__file__).resolve().parents[1]
READY = re.compile(r"^PSA_READY (\d+)\n$")


@pytest.fixture
def start():
    procs = []

    def launch(token_line, args=("-m", "app.main", "--managed"), **env):
        proc = subprocess.Popen(  # noqa: S603 (our own interpreter)
            [sys.executable, *args],
            cwd=BACKEND_DIR,
            env={**os.environ, **env},
            stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
            text=True,
        )
        procs.append(proc)
        proc.stdin.write(token_line)
        proc.stdin.flush()
        return proc

    yield launch
    for proc in procs:
        if proc.poll() is None:
            proc.kill()
        proc.wait(timeout=15)


def wait_ready(proc):
    line = proc.stdout.readline()
    match = READY.match(line)
    assert match, f"unexpected ready line: {line!r}"
    return int(match.group(1))


def get(port, token=None, host=None):
    request = urllib.request.Request(f"http://127.0.0.1:{port}/api/v2/health")
    if token is not None:
        request.add_header("Authorization", f"Bearer {token}")
    if host is not None:
        request.add_header("Host", host)
    try:
        with urllib.request.urlopen(request, timeout=15) as res:  # noqa: S310 (local http URL)
            return res.status
    except urllib.error.HTTPError as exc:
        return exc.code


def test_managed_server_announces_port_and_requires_token(start):
    proc = start("tok-123\n")
    port = wait_ready(proc)
    assert get(port, "tok-123") == 200
    assert get(port) == 401


def test_managed_server_exits_when_stdin_closes(start):
    proc = start("tok-123\n")
    wait_ready(proc)
    proc.stdin.close()
    assert proc.wait(timeout=5) == 0


def test_empty_token_is_rejected(start):
    proc = start("\n")
    assert proc.wait(timeout=15) == 2
    assert "PSA_READY" not in proc.stdout.read()


def test_crlf_token_is_accepted(start):
    proc = start("tok-crlf\r\n")
    port = wait_ready(proc)
    assert get(port, "tok-crlf") == 200


def test_token_not_in_output(start):
    proc = start("tok-123\n")
    port = wait_ready(proc)
    get(port, "tok-123")
    get(port, "wrong")
    proc.stdin.close()
    proc.wait(timeout=5)
    out, err = proc.stdout.read(), proc.stderr.read()
    assert "tok-123" not in out
    assert "tok-123" not in err


def test_port_is_accepted_by_host_check(start):
    proc = start("tok-123\n")
    port = wait_ready(proc)
    assert get(port, "tok-123", host=f"127.0.0.1:{port}") == 200
    assert get(port, "tok-123", host=f"evil.example:{port}") == 400


def test_port_cannot_be_shared(start):
    """On Windows, SO_REUSEADDR alone would let another program listen on the same port."""
    proc = start("tok-123\n")
    port = wait_ready(proc)
    with socket.socket() as other:
        other.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        with pytest.raises(OSError):
            other.bind(("127.0.0.1", port))
            other.listen()


FAILING_ANALYSIS = """
import sys
import app.api_v2
import app.main

def fail(password):
    raise RuntimeError("cannot analyze " + password)

app.api_v2.analyze = fail
app.main.run_managed(sys.stdin, sys.stdout)
"""


def test_inherited_debug_variable_does_not_leak_the_password(start):
    proc = start("tok-123\n", args=("-c", FAILING_ANALYSIS), FLASK_DEBUG="1")
    port = wait_ready(proc)
    request = urllib.request.Request(
        f"http://127.0.0.1:{port}/api/v2/analyze",
        data=b'{"password": "S3cretPw"}',
        headers={"Authorization": "Bearer tok-123", "Content-Type": "application/json"},
    )
    with pytest.raises(urllib.error.HTTPError) as failure:
        urllib.request.urlopen(request, timeout=15)  # noqa: S310 (local http URL)
    assert failure.value.code == 500
    assert failure.value.headers.get_content_type() == "application/json"
    proc.stdin.close()
    proc.wait(timeout=5)
    assert "S3cretPw" not in proc.stderr.read()


def test_dev_mode_never_serves_the_debugger_console(monkeypatch):
    """The Werkzeug console would answer before the token check."""
    options = {}
    monkeypatch.setenv("FLASK_DEBUG", "1")
    monkeypatch.setattr(app.main.app, "run", lambda **kwargs: options.update(kwargs))
    app.main.run_dev()
    assert options["debug"] is True
    assert options["use_debugger"] is False
