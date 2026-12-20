import argparse
import hmac
import os
import secrets
import sys
import threading
from typing import TextIO

from flask import Flask, request
from werkzeug.exceptions import HTTPException
from werkzeug.serving import make_server

from app.api_v2 import api_v2, error


class LocalApi(Flask):
    def log_exception(self, exc_info):
        """Log the error type only: messages and tracebacks can quote the password."""
        self.logger.error("Unhandled %s on %s", exc_info[0].__name__, request.path)


app = LocalApi(__name__)
# Keep accented characters readable in JSON responses.
app.json.ensure_ascii = False
# Reject oversized request bodies.
app.config["MAX_CONTENT_LENGTH"] = 16 * 1024
# Only answer to local host names (protects against DNS rebinding).
app.config["TRUSTED_HOSTS"] = ["127.0.0.1", "localhost"]
# Session token shared with the desktop client; None refuses every request.
app.config["API_TOKEN"] = None
app.register_blueprint(api_v2)


@app.before_request
def require_token():
    """Only the client that started the API may use it (see docs/THREAT_MODEL.md)."""
    expected = app.config.get("API_TOKEN")
    header = request.headers.get("Authorization", "")
    scheme, _, given = header.partition(" ")
    if not expected or scheme != "Bearer" or not given:
        return error("Jeton manquant ou invalide.", 401)
    if not hmac.compare_digest(given.encode("utf-8"), expected.encode("utf-8")):
        return error("Jeton manquant ou invalide.", 401)
    return None


@app.errorhandler(HTTPException)
def http_error(exc):
    # Any other HTTP error (untrusted host, malformed request...) also answers in JSON.
    return error("Requête invalide.", exc.code or 400)


@app.errorhandler(404)
def not_found(_):
    return error("Ressource introuvable.", 404)


@app.errorhandler(405)
def method_not_allowed(_):
    return error("Méthode non autorisée.", 405)


@app.errorhandler(500)
def internal_error(_):
    return error("Erreur interne du serveur.", 500)


@app.errorhandler(413)
def too_large(_):
    return error("Requête trop volumineuse.", 413)


def run_managed(stdin: TextIO, stdout: TextIO) -> None:
    """Serve the desktop client that started this process.

    The token arrives on stdin, never on the command line or in the environment, where other
    processes could read it. The port is chosen by the system and announced on stdout. When stdin
    reaches end of file (the client closed it, or died), the server stops.
    """
    token = stdin.readline().rstrip("\r\n")
    if not token:
        print("Jeton de session absent.", file=sys.stderr)
        sys.exit(2)
    app.config["API_TOKEN"] = token
    server = make_server("127.0.0.1", 0, app, threaded=True)

    def stop_when_client_leaves():
        stdin.read()
        server.shutdown()

    threading.Thread(target=stop_when_client_leaves, daemon=True).start()
    print(f"PSA_READY {server.server_port}", file=stdout, flush=True)
    server.serve_forever()


def run_dev() -> None:
    """API started by hand, for development: fixed port, token printed once."""
    token = secrets.token_urlsafe(32)
    app.config["API_TOKEN"] = token
    print(f"Jeton de session : {token}")
    print("Interface (dans frontend/) :")
    print(f"  ./mvnw javafx:run -Dpsa.api.url=http://127.0.0.1:5000 -Dpsa.api.token={token}")
    # Local desktop app: listen on loopback only; debug mode is opt-in. No reloader: it would
    # restart the process and draw a new token.
    debug = os.environ.get("FLASK_DEBUG") == "1"
    app.run(host="127.0.0.1", port=5000, debug=debug, use_reloader=False)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="API locale de Password Security App.")
    parser.add_argument("--managed", action="store_true", help="démarrée par l'interface")
    if parser.parse_args().managed:
        run_managed(sys.stdin, sys.stdout)
    else:
        run_dev()
