"""Passphrase generation from a French word list (Diceware style)."""

import math
import secrets
from functools import lru_cache
from pathlib import Path

WORDLIST_FILE = Path(__file__).resolve().parent.parent / "data" / "wordlist_fr.txt"
SEPARATORS = ("-", ".", " ", "_")


@lru_cache(maxsize=1)
def load_wordlist() -> tuple[str, ...]:
    with open(WORDLIST_FILE, encoding="utf-8") as f:
        return tuple(line.strip() for line in f if line.strip())


def generate_passphrase(
    words: int = 6, *, separator: str = "-", capitalize: bool = False, add_digit: bool = False
) -> str:
    """Return `words` random words joined by `separator`."""
    wordlist = load_wordlist()
    chosen = [secrets.choice(wordlist) for _ in range(words)]
    if capitalize:
        chosen = [w.capitalize() for w in chosen]
    if add_digit:
        index = secrets.randbelow(words)
        chosen[index] += str(secrets.randbelow(10))
    return separator.join(chosen)


def passphrase_entropy_bits(words: int, add_digit: bool) -> float:
    """Entropy of a passphrase: each word, plus the digit value and its position if added."""
    bits = words * math.log2(len(load_wordlist()))
    if add_digit:
        bits += math.log2(10) + math.log2(words)
    return bits
