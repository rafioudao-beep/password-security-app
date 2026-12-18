"""Repeat matcher: a block typed several times in a row (aaaa, abcabc)."""

import re
from collections.abc import Callable

from app.analysis.match import Match

GREEDY = re.compile(r"(.+)\1+", re.DOTALL)
LAZY = re.compile(r"(.+?)\1+", re.DOTALL)
LAZY_ANCHORED = re.compile(r"^(.+?)\1+$", re.DOTALL)


def repeat_matches(password: str, estimate: Callable[[str], float]) -> list[Match]:
    """Find repeats; `estimate` gives the guesses of the repeated block."""
    matches = []
    position = 0
    while position < len(password):
        greedy = GREEDY.search(password, position)
        if greedy is None:
            break
        lazy = LAZY.search(password, position)
        if len(greedy.group(0)) > len(lazy.group(0)):
            found = greedy
            base = LAZY_ANCHORED.match(greedy.group(0)).group(1)
        else:
            found = lazy
            base = lazy.group(1)
        i, j = found.start(), found.end() - 1
        matches.append(
            Match(
                "repeat",
                i,
                j,
                found.group(0),
                base_token=base,
                base_guesses=estimate(base),
                repeat_count=len(found.group(0)) // len(base),
            )
        )
        position = j + 1
    return matches
