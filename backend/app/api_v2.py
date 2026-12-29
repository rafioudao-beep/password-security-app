"""Routes of the local API, version 2."""

from flask import Blueprint, jsonify, request

from app import breach
from app.analysis import analyze
from app.services.generator import generate_password, password_entropy_bits
from app.services.passphrase import SEPARATORS, generate_passphrase, passphrase_entropy_bits
from app.version import __version__

MIN_GENERATED_LENGTH = 8
MAX_GENERATED_LENGTH = 128
DEFAULT_GENERATED_LENGTH = 16
MAX_ANALYZED_LENGTH = 256
MIN_PASSPHRASE_WORDS = 4
MAX_PASSPHRASE_WORDS = 10
DEFAULT_PASSPHRASE_WORDS = 6

PASSWORD_FLAGS = ("lowercase", "uppercase", "digits", "symbols", "exclude_ambiguous")
FLAG_DEFAULTS = {"lowercase": True, "uppercase": True, "digits": True, "symbols": True}

api_v2 = Blueprint("api_v2", __name__, url_prefix="/api/v2")


def error(message: str, status: int = 400):
    return jsonify({"error": message}), status


def read_json_object():
    data = request.get_json(silent=True)
    return data if isinstance(data, dict) else None


def read_bool(data: dict, key: str, default: bool) -> bool | None:
    """Return the boolean value of `key`, its default if absent, or None if invalid."""
    value = data.get(key, default)
    return value if isinstance(value, bool) else None


@api_v2.get("/health")
def health():
    return jsonify({"status": "ok", "version": __version__})


def read_password():
    """Return (password, None) for a valid request, or (None, error response)."""
    data = read_json_object()
    if data is None:
        return None, error("Corps JSON invalide : un objet est attendu.")
    password = data.get("password")
    if not isinstance(password, str) or not password:
        return None, error("'password' doit être une chaîne non vide.")
    if len(password) > MAX_ANALYZED_LENGTH:
        return None, error(
            f"Le mot de passe ne doit pas dépasser {MAX_ANALYZED_LENGTH} caractères."
        )
    if any(0xD800 <= ord(c) <= 0xDFFF for c in password):
        return None, error("Le mot de passe contient des caractères invalides.")
    return password, None


@api_v2.post("/analyze")
def analyze_password():
    password, failure = read_password()
    if failure:
        return failure
    return jsonify(analyze(password))


@api_v2.post("/breach")
def breach_check():
    password, failure = read_password()
    if failure:
        return failure
    return jsonify(breach.check_breach(password))


@api_v2.post("/generate")
def generate():
    data = read_json_object()
    if data is None:
        return error("Corps JSON invalide : un objet est attendu.")

    mode = data.get("mode", "password")
    if mode == "passphrase":
        return generate_passphrase_response(data)
    if mode != "password":
        return error("'mode' doit valoir 'password' ou 'passphrase'.")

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
    entropy = password_entropy_bits(length, **options)
    return jsonify({"password": password, "entropy_bits": round(entropy, 1)})


def generate_passphrase_response(data: dict):
    words = data.get("words", DEFAULT_PASSPHRASE_WORDS)
    if not isinstance(words, int) or isinstance(words, bool):
        return error("'words' doit être un nombre entier.")
    if not MIN_PASSPHRASE_WORDS <= words <= MAX_PASSPHRASE_WORDS:
        return error(
            f"'words' doit être compris entre {MIN_PASSPHRASE_WORDS} et {MAX_PASSPHRASE_WORDS}."
        )

    separator = data.get("separator", "-")
    if separator not in SEPARATORS:
        return error("'separator' doit être l'un de : - . _ ou une espace.")

    flags = {}
    for key in ("capitalize", "add_digit"):
        value = read_bool(data, key, False)
        if value is None:
            return error(f"'{key}' doit être un booléen.")
        flags[key] = value

    passphrase = generate_passphrase(words, separator=separator, **flags)
    entropy = passphrase_entropy_bits(words, flags["add_digit"])
    return jsonify({"password": passphrase, "entropy_bits": round(entropy, 1)})
