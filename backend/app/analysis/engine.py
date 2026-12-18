"""Analysis engine: find every pattern, then the cheapest cover of the password."""

from app.analysis.dates import date_matches, year_matches
from app.analysis.dictionary import dictionary_matches
from app.analysis.keyboard import spatial_matches
from app.analysis.match import Match
from app.analysis.repeat import repeat_matches
from app.analysis.scoring import most_guessable_match_sequence
from app.analysis.sequence import sequence_matches

# Only the first characters are estimated: a longer password is at least as
# strong as its prefix, and the search grows quickly with the length.
MAX_ESTIMATED_LENGTH = 100


def omnimatch(password: str) -> list[Match]:
    matches = [
        *dictionary_matches(password),
        *spatial_matches(password),
        *repeat_matches(password, lambda base: estimate(base)[0]),
        *sequence_matches(password),
        *year_matches(password),
        *date_matches(password),
    ]
    matches.sort(key=lambda m: (m.i, m.j))
    return matches


def estimate(password: str) -> tuple[float, list[Match]]:
    password = password[:MAX_ESTIMATED_LENGTH]
    return most_guessable_match_sequence(password, omnimatch(password))
