import secrets
import string

MIN_LENGTH = 4

CHARACTER_CLASSES = (
    string.ascii_lowercase,
    string.ascii_uppercase,
    string.digits,
    string.punctuation,
)


def generate_password(length: int = 16) -> str:
    """Return a random password containing at least one character of each class."""
    if length < MIN_LENGTH:
        raise ValueError(f"Minimum {MIN_LENGTH} caractères.")

    characters = "".join(CHARACTER_CLASSES)

    while True:
        password = "".join(secrets.choice(characters) for _ in range(length))
        if all(any(c in cls for c in password) for cls in CHARACTER_CLASSES):
            return password
