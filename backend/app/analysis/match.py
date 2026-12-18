"""Pattern match found in a password, shared by all matchers."""

import unicodedata
from dataclasses import dataclass, field


@dataclass
class Match:
    pattern: str
    i: int  # first index (code points, inclusive)
    j: int  # last index (inclusive)
    token: str
    guesses: float | None = None
    # dictionary
    dictionary_name: str = ""
    matched_word: str = ""
    rank: int = 0
    reversed: bool = False
    l33t: bool = False
    sub: dict[str, str] = field(default_factory=dict)  # substituted char -> letter
    # spatial
    graph: str = ""
    turns: int = 0
    shifted_count: int = 0
    # repeat
    base_token: str = ""
    base_guesses: float = 0.0
    repeat_count: int = 0
    # sequence
    ascending: bool = True
    delta: int = 0
    # year and date
    year: int = 0
    month: int = 0
    day: int = 0
    separator: str = ""


def fold(text: str) -> str:
    """Lowercase and strip accents character by character, keeping the length."""
    # Lowercase each character separately: "İ".lower() is two characters.
    return "".join(unicodedata.normalize("NFKD", c.lower())[0] for c in text)
