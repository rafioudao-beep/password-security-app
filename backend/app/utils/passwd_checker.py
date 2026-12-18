"""Penalty checks used by the password analyzer."""

import re
from functools import lru_cache
from pathlib import Path

COMMON_PASSWORDS_FILE = Path(__file__).resolve().parent.parent / "data" / "commonpassword.txt"

# A common word hidden inside a longer password is only penalized when it is
# long enough and makes up a large share of the password.
MIN_EMBEDDED_WORD_LENGTH = 6


def has_repetition(password: str, repeat_len: int = 4) -> bool:
    """True if a character is repeated `repeat_len` times in a row (e.g. 'aaaa')."""
    pattern = r"(.)\1{" + str(repeat_len - 1) + r",}"
    return re.search(pattern, password) is not None


def has_sequence(password: str, seq_len: int = 4) -> bool:
    """True if the password contains an alphabetic or numeric run (e.g. 'abcd', '1234')."""
    password = password.lower()
    for seq in ("abcdefghijklmnopqrstuvwxyz", "0123456789"):
        for i in range(len(seq) - seq_len + 1):
            if seq[i:i + seq_len] in password:
                return True
    return False


@lru_cache(maxsize=1)
def load_common_passwords() -> frozenset:
    with open(COMMON_PASSWORDS_FILE, "r", encoding="utf-8") as f:
        return frozenset(line.strip().lower() for line in f if line.strip())


def is_common_password(password: str) -> bool:
    """True if the password is, or is built around, a well-known password.

    Matches the whole password ('qwerty123'), the password stripped of leading
    and trailing digits/symbols ('Password2024!' -> 'password'), or a long
    common word that makes up at least half of the password.
    """
    common = load_common_passwords()
    pwd = password.lower()
    core = re.sub(r"^[^a-z]+|[^a-z]+$", "", pwd)

    if pwd in common or core in common:
        return True

    return any(
        len(word) >= MIN_EMBEDDED_WORD_LENGTH and len(word) * 2 >= len(pwd) and word in pwd
        for word in common
    )
