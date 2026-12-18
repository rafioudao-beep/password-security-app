import os

from flask import Flask, jsonify, request

from app.services.analyzer import check_password_strength
from app.services.generator import entropy_bits, generate_password, password_alphabet

MIN_GENERATED_LENGTH = 8
MAX_GENERATED_LENGTH = 128
DEFAULT_GENERATED_LENGTH = 16
MAX_ANALYZED_LENGTH = 256

app = Flask(__name__)
# Keep accented characters readable in JSON responses.
app.json.ensure_ascii = False
# Reject oversized request bodies.
app.config["MAX_CONTENT_LENGTH"] = 16 * 1024
# Only answer to local host names (protects against DNS rebinding).
app.config["TRUSTED_HOSTS"] = ["127.0.0.1", "localhost"]


def error(message: str, status: int = 400):
    return jsonify({"error": message}), status


def read_json_object():
    data = request.get_json(silent=True)
    return data if isinstance(data, dict) else None


PASSWORD_FLAGS = ("lowercase", "uppercase", "digits", "symbols", "exclude_ambiguous")
FLAG_DEFAULTS = {"lowercase": True, "uppercase": True, "digits": True, "symbols": True}


def read_bool(data: dict, key: str, default: bool) -> bool | None:
    """Return the boolean value of `key`, its default if absent, or None if invalid."""
    value = data.get(key, default)
    return value if isinstance(value, bool) else None


@app.route("/generate", methods=["POST"])
def generate():
    data = read_json_object()
    if data is None:
        return error("Corps JSON invalide : un objet est attendu.")

    mode = data.get("mode", "password")
    if mode != "password":
        return error("'mode' doit valoir 'password'.")

    length = data.get("length", DEFAULT_GENERATED_LENGTH)
    # bool is a subclass of int in Python, so exclude it explicitly.
    if not isinstance(length, int) or isinstance(length, bool):
        return error("'length' doit être un nombre entier.")
    if not MIN_GENERATED_LENGTH <= length <= MAX_GENERATED_LENGTH:
        return error(
            f"'length' doit être compris entre {MIN_GENERATED_LENGTH} et {MAX_GENERATED_LENGTH}."
        )

    options = {}
    for key in PASSWORD_FLAGS:
        value = read_bool(data, key, FLAG_DEFAULTS.get(key, False))
        if value is None:
            return error(f"'{key}' doit être un booléen.")
        options[key] = value
    if not any(options[key] for key in FLAG_DEFAULTS):
        return error("Au moins un type de caractères doit être choisi.")

    password = generate_password(length, **options)
    entropy = entropy_bits(len(password_alphabet(**options)), length)
    return jsonify({"password": password, "entropy_bits": round(entropy, 1)})


@app.route("/analyze", methods=["POST"])
def analyze():
    data = read_json_object()
    if data is None:
        return error("Corps JSON invalide : un objet est attendu.")

    password = data.get("password")
    if not isinstance(password, str) or not password:
        return error("'password' doit être une chaîne non vide.")
    if len(password) > MAX_ANALYZED_LENGTH:
        return error(f"'password' ne doit pas dépasser {MAX_ANALYZED_LENGTH} caractères.")

    return jsonify(check_password_strength(password))


@app.errorhandler(413)
def too_large(_):
    return error("Requête trop volumineuse.", 413)


if __name__ == "__main__":
    # Local desktop app: listen on loopback only; debug mode is opt-in.
    app.run(host="127.0.0.1", port=5000, debug=os.environ.get("FLASK_DEBUG") == "1")
