import hmac
import os

from flask import Flask, request
from werkzeug.exceptions import HTTPException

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


if __name__ == "__main__":
    # Local desktop app: listen on loopback only; debug mode is opt-in.
    app.run(host="127.0.0.1", port=5000, debug=os.environ.get("FLASK_DEBUG") == "1")
