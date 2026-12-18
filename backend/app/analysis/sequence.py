"""Sequence matcher: runs with a constant step, such as abcd, 9876 or aceg."""

from app.analysis.match import Match

MAX_DELTA = 5
MIN_LENGTH = 3


def _char_class(c: str) -> str | None:
    if "a" <= c <= "z":
        return "lower"
    if "A" <= c <= "Z":
        return "upper"
    if "0" <= c <= "9":
        return "digits"
    return None


def _make_match(password: str, i: int, j: int, delta: int) -> Match | None:
    token = password[i : j + 1]
    if len(token) < MIN_LENGTH or not 1 <= abs(delta) <= MAX_DELTA:
        return None
    classes = {_char_class(c) for c in token}
    if len(classes) != 1 or None in classes:
        return None
    return Match("sequence", i, j, token, ascending=delta > 0, delta=delta)


def sequence_matches(password: str) -> list[Match]:
    matches = []
    n = len(password)
    if n < MIN_LENGTH:
        return matches
    i = 0
    last_delta = None
    for k in range(1, n):
        delta = ord(password[k]) - ord(password[k - 1])
        if last_delta is None:
            last_delta = delta
            continue
        if delta == last_delta:
            continue
        if match := _make_match(password, i, k - 1, last_delta):
            matches.append(match)
        i = k - 1
        last_delta = delta
    if last_delta is not None and (match := _make_match(password, i, n - 1, last_delta)):
        matches.append(match)
    return matches
