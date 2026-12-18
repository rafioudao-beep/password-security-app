"""Guess estimates for each pattern and the cheapest way to cover a password.

The approach follows zxcvbn (Wheeler, USENIX Security 2016): an attacker tries
patterns in order of likelihood, so the password costs as many guesses as the
cheapest sequence of patterns that covers it.
"""

import math
import re
import string
from datetime import date

from app.analysis.keyboard import GRAPH_STATS
from app.analysis.match import Match

REFERENCE_YEAR = date.today().year
MIN_YEAR_SPACE = 20
MIN_GUESSES_BEFORE_GROWING_SEQUENCE = 10_000
MIN_SUBMATCH_GUESSES_SINGLE_CHAR = 10
MIN_SUBMATCH_GUESSES_MULTI_CHAR = 50
MAX_GUESSES = 1e300
MAX_EXPONENT = 300

START_UPPER = re.compile(r"^[A-Z][^A-Z]+$")
END_UPPER = re.compile(r"^[^A-Z]+[A-Z]$")
ALL_UPPER = re.compile(r"^[^a-z]+$")

PUNCTUATION = set(string.punctuation + " ")


def _power(base: float, exponent: int) -> float:
    """base ** exponent without OverflowError (inf beyond 10^300)."""
    if base <= 1:
        return 1.0
    if exponent * math.log10(base) > MAX_EXPONENT:
        return math.inf
    return float(base) ** exponent


def _factorial(n: int) -> float:
    """n! as a float, inf when it would not fit."""
    return math.inf if n > 170 else float(math.factorial(n))


def _sum_of_combinations(a: int, b: int) -> int:
    """Sum of C(a + b, k) for k = 1..min(a, b)."""
    return sum(math.comb(a + b, k) for k in range(1, min(a, b) + 1))


def cardinality(token: str) -> int:
    lower = upper = digits = symbols = other = False
    for c in token:
        if "a" <= c <= "z":
            lower = True
        elif "A" <= c <= "Z":
            upper = True
        elif "0" <= c <= "9":
            digits = True
        elif c in PUNCTUATION:
            symbols = True
        else:
            other = True
    return 26 * lower + 26 * upper + 10 * digits + 33 * symbols + 100 * other


def uppercase_variations(token: str) -> int:
    if token.lower() == token:
        return 1
    if START_UPPER.match(token) or END_UPPER.match(token) or ALL_UPPER.match(token):
        return 2
    upper = sum(c.isupper() for c in token)
    lower = sum(c.islower() for c in token)
    return _sum_of_combinations(upper, lower)


def l33t_variations(match: Match) -> int:
    if not match.l33t:
        return 1
    variations = 1
    lowered = match.token.lower()
    for char, letter in match.sub.items():
        subbed, unsubbed = lowered.count(char), lowered.count(letter)
        if subbed == 0 or unsubbed == 0:
            variations *= 2
        else:
            variations *= _sum_of_combinations(subbed, unsubbed)
    return variations


def _spatial_guesses(match: Match) -> float:
    starts, degree = GRAPH_STATS[match.graph]
    length = len(match.token)
    guesses = 0.0
    for i in range(2, length + 1):
        for j in range(1, min(match.turns, i - 1) + 1):
            guesses += math.comb(i - 1, j - 1) * starts * _power(degree, j)
    if match.shifted_count:
        shifted, unshifted = match.shifted_count, length - match.shifted_count
        guesses *= 2 if unshifted == 0 else _sum_of_combinations(shifted, unshifted)
    return guesses


def _sequence_guesses(match: Match) -> float:
    first = match.token[0]
    if first in "aAzZ019":
        base = 4
    elif first.isdigit():
        base = 10
    else:
        base = 26
    if not match.ascending:
        base *= 2
    return base * len(match.token) * abs(match.delta)


def _year_space(year: int) -> int:
    return max(abs(year - REFERENCE_YEAR), MIN_YEAR_SPACE)


def _raw_guesses(match: Match) -> float:
    pattern = match.pattern
    if pattern == "bruteforce":
        return _power(cardinality(match.token), len(match.token))
    if pattern == "dictionary":
        reversed_factor = 2 if match.reversed else 1
        return (
            match.rank
            * uppercase_variations(match.token)
            * l33t_variations(match)
            * reversed_factor
        )
    if pattern == "spatial":
        return _spatial_guesses(match)
    if pattern == "repeat":
        return match.base_guesses * match.repeat_count
    if pattern == "sequence":
        return _sequence_guesses(match)
    if pattern == "year":
        return _year_space(match.year)
    if pattern == "date":
        return _year_space(match.year) * 365 * (4 if match.separator else 1)
    raise ValueError(f"unknown pattern {pattern!r}")


def estimate_guesses(match: Match, password_length: int) -> float:
    if match.guesses is not None:
        return match.guesses
    floor = 1
    if len(match.token) < password_length:
        floor = (
            MIN_SUBMATCH_GUESSES_SINGLE_CHAR
            if len(match.token) == 1
            else MIN_SUBMATCH_GUESSES_MULTI_CHAR
        )
    match.guesses = max(_raw_guesses(match), floor)
    return match.guesses


def most_guessable_match_sequence(password: str, matches: list[Match]) -> tuple[float, list[Match]]:
    """Return the guesses of the cheapest cover of `password` and that cover."""
    n = len(password)
    if n == 0:
        return 1, []
    by_end: list[list[Match]] = [[] for _ in range(n)]
    for m in matches:
        by_end[m.j].append(m)

    # For each end index k and sequence length l: last match, product of guesses, total.
    best_m: list[dict[int, Match]] = [{} for _ in range(n)]
    best_pi: list[dict[int, float]] = [{} for _ in range(n)]
    best_g: list[dict[int, float]] = [{} for _ in range(n)]

    def update(m: Match, length: int) -> None:
        k = m.j
        pi = estimate_guesses(m, n)
        if length > 1:
            pi *= best_pi[m.i - 1][length - 1]
        g = _factorial(length) * pi
        g += _power(MIN_GUESSES_BEFORE_GROWING_SEQUENCE, length - 1)
        for other_length, other_g in best_g[k].items():
            if other_length <= length and other_g <= g:
                return
        best_m[k][length], best_pi[k][length], best_g[k][length] = m, pi, g

    def bruteforce(i: int, j: int) -> Match:
        return Match("bruteforce", i, j, password[i : j + 1])

    for k in range(n):
        for m in by_end[k]:
            if m.i > 0:
                for length in list(best_m[m.i - 1]):
                    update(m, length + 1)
            else:
                update(m, 1)
        update(bruteforce(0, k), 1)
        for i in range(1, k + 1):
            for length, last in list(best_m[i - 1].items()):
                if last.pattern != "bruteforce":
                    update(bruteforce(i, k), length + 1)

    length = min(best_g[n - 1], key=lambda lg: best_g[n - 1][lg])
    guesses = best_g[n - 1][length]
    sequence: list[Match] = []
    k = n - 1
    while k >= 0:
        m = best_m[k][length]
        sequence.insert(0, m)
        k = m.i - 1
        length -= 1
    return min(guesses, MAX_GUESSES), sequence


def guesses_to_score(guesses: float) -> int:
    for score, threshold in enumerate((1e3, 1e6, 1e8, 1e10)):
        if guesses < threshold:
            return score
    return 4
