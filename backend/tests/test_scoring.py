import pytest

from app.analysis.keyboard import GRAPH_STATS
from app.analysis.match import Match
from app.analysis.scoring import (
    REFERENCE_YEAR,
    estimate_guesses,
    guesses_to_score,
    most_guessable_match_sequence,
)


def test_bruteforce_counts_ten_guesses_per_character():
    # Conservative, as zxcvbn: attackers use masks, not the full alphabet.
    assert estimate_guesses(Match("bruteforce", 0, 3, "aB3!"), 4) == 10**4
    assert estimate_guesses(Match("bruteforce", 0, 0, "k"), 1) == 11
    assert estimate_guesses(Match("bruteforce", 0, 1, "k9"), 2) == 100


def test_short_random_password_is_not_strong():
    from app.analysis import analyze

    assert analyze("k9#Lp2")["score"] <= 2


def test_dictionary_variations():
    m = Match("dictionary", 0, 4, "Passe", rank=10, matched_word="passe")
    assert estimate_guesses(m, 5) == 20  # first letter uppercase: x2
    r = Match("dictionary", 0, 4, "essap", rank=10, reversed=True)
    assert estimate_guesses(r, 5) == 20


def test_mixed_case_variations():
    m = Match("dictionary", 0, 3, "pAsS", rank=1)
    assert estimate_guesses(m, 4) == 4 + 6  # U=2, L=2: C(4,1) + C(4,2)


def test_l33t_variations():
    m = Match("dictionary", 0, 4, "p@sse", rank=10, l33t=True, sub={"@": "a"})
    assert estimate_guesses(m, 5) == 20  # S=1, U=0 -> x2


def test_spatial_formula_three_keys_one_turn():
    s, d = GRAPH_STATS["qwerty"]
    m = Match("spatial", 0, 2, "qwe", graph="qwerty", turns=1)
    assert estimate_guesses(m, 3) == pytest.approx(2 * s * d)


def test_sequence_and_dates():
    assert estimate_guesses(Match("sequence", 0, 5, "abcdef", ascending=True, delta=1), 6) == 24
    assert estimate_guesses(Match("sequence", 0, 3, "9876", ascending=False, delta=-1), 4) == 32
    year_space = max(abs(1998 - REFERENCE_YEAR), 20)
    assert estimate_guesses(Match("year", 0, 3, "1998", year=1998), 4) == year_space
    d = Match("date", 0, 9, "12/05/2001", year=2001, separator="/")
    assert estimate_guesses(d, 10) == max(abs(2001 - REFERENCE_YEAR), 20) * 365 * 4


def test_repeat_uses_base_guesses():
    m = Match("repeat", 0, 3, "abab", base_token="ab", base_guesses=12.0, repeat_count=2)
    assert estimate_guesses(m, 4) == 24


def test_short_submatch_has_floor():
    assert estimate_guesses(Match("dictionary", 0, 0, "a", rank=1), 5) == 10


def test_decomposition_prefers_cheapest_cover():
    pw = "motpasse"
    ms = [Match("dictionary", 0, 2, "mot", rank=1), Match("dictionary", 3, 7, "passe", rank=2)]
    guesses, seq = most_guessable_match_sequence(pw, ms)
    assert [m.token for m in seq] == ["mot", "passe"]
    assert guesses == pytest.approx(2 * (50 * 50) + 10_000)  # 2! * 50*50 (floors) + D^1


def test_gap_becomes_bruteforce():
    _, seq = most_guessable_match_sequence("xxmot", [Match("dictionary", 2, 4, "mot", rank=1)])
    assert [(m.pattern, m.token) for m in seq] == [("bruteforce", "xx"), ("dictionary", "mot")]


def test_empty_password():
    assert most_guessable_match_sequence("", []) == (1, [])


# zxcvbn adds a margin of 5 so that exactly 10^n guesses stays in the lower score.
@pytest.mark.parametrize(
    "g, score",
    [
        (999, 0),
        (1e3, 0),
        (1e3 + 5, 1),
        (1e6, 1),
        (1e6 + 5, 2),
        (1e8 + 5, 3),
        (1e10, 3),
        (1e10 + 5, 4),
    ],
)
def test_score_thresholds(g, score):
    assert guesses_to_score(g) == score
