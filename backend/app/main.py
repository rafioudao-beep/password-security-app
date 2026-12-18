import os

from flask import Flask

from app.api_v2 import api_v2, error

app = Flask(__name__)
# Keep accented characters readable in JSON responses.
app.json.ensure_ascii = False
# Reject oversized request bodies.
app.config["MAX_CONTENT_LENGTH"] = 16 * 1024
# Only answer to local host names (protects against DNS rebinding).
app.config["TRUSTED_HOSTS"] = ["127.0.0.1", "localhost"]
app.register_blueprint(api_v2)


@app.errorhandler(404)
def not_found(_):
    return error("Ressource introuvable.", 404)


@app.errorhandler(405)
def method_not_allowed(_):
    return error("Méthode non autorisée.", 405)


@app.errorhandler(413)
def too_large(_):
    return error("Requête trop volumineuse.", 413)


if __name__ == "__main__":
    # Local desktop app: listen on loopback only; debug mode is opt-in.
    app.run(host="127.0.0.1", port=5000, debug=os.environ.get("FLASK_DEBUG") == "1")
