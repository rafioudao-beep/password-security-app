"""Analysis engine: find every pattern, then the cheapest cover of the password."""

import math

from app.analysis.crack_times import crack_times
from app.analysis.dates import date_matches, year_matches
from app.analysis.dictionary import dictionary_matches
from app.analysis.feedback import get_feedback, label
from app.analysis.keyboard import spatial_matches
from app.analysis.match import Match
from app.analysis.repeat import repeat_matches
from app.analysis.scoring import guesses_to_score, most_guessable_match_sequence
from app.analysis.sequence import sequence_matches

# Only the first characters are estimated: a longer password is at least as
# strong as its prefix, and the search grows quickly with the length.
MAX_ESTIMATED_LENGTH = 100

LEVELS = ("Très faible", "Faible", "Moyen", "Fort", "Très fort")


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


def analyze(password: str) -> dict:
    """Full analysis returned by the API."""
    guesses, sequence = estimate(password)
    score = guesses_to_score(guesses)
    return {
        "score": score,
        "level": LEVELS[score],
        "guesses_log10": round(math.log10(guesses), 2),
        "crack_times": crack_times(guesses),
        "matches": [
            {
                "pattern": m.pattern,
                "i": m.i,
                "j": m.j,
                "token": m.token,
                "label": label(m),
                "guesses_log10": round(math.log10(m.guesses), 2),
            }
            for m in sequence
        ],
        "feedback": get_feedback(score, sequence),
    }
