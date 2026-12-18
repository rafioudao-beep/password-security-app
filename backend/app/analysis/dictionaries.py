"""Ranked word lists used by the dictionary matcher (built by tools/build_dictionaries.py)."""

from functools import lru_cache
from pathlib import Path

DICTIONARY_DIR = Path(__file__).resolve().parent.parent / "data" / "dictionaries"

DICTIONARY_NAMES = (
    "passwords",
    "passwords_fr",
    "english_wikipedia",
    "us_tv_and_film",
    "surnames",
    "female_names",
    "male_names",
    "french",
    "french_first_names",
)


@lru_cache(maxsize=1)
def load_dictionaries() -> dict[str, dict[str, int]]:
    """Return dictionary name -> word -> rank (1 = most frequent)."""
    dictionaries = {}
    for name in DICTIONARY_NAMES:
        lines = (DICTIONARY_DIR / f"{name}.txt").read_text(encoding="utf-8").splitlines()
        dictionaries[name] = {word: rank for rank, word in enumerate(lines, start=1)}
    return dictionaries
