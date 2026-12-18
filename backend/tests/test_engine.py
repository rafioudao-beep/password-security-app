import math
import random
import string
import time

from app.analysis.engine import estimate
from app.analysis.repeat import repeat_matches


def test_repeat_single_char():
    (m,) = repeat_matches("aaaa", lambda b: 7.0)
    assert (m.base_token, m.repeat_count, m.base_guesses) == ("a", 4, 7.0)


def test_repeat_block():
    (m,) = repeat_matches("abcabcabc", lambda b: 7.0)
    assert (m.base_token, m.repeat_count, m.i, m.j) == ("abc", 3, 0, 8)


def test_common_password_is_cheap():
    guesses, seq = estimate("password")
    assert guesses < 1e3 and seq[0].pattern == "dictionary"


def test_engine_finds_french_patterns():
    _, seq = estimate("azerty1998")
    assert [m.pattern for m in seq] in (["dictionary", "year"], ["spatial", "year"])


def test_random_password_is_expensive():
    assert estimate("q7#Vt!9xLm@2Rz$K")[0] >= 1e10


def test_long_inputs_stay_finite_and_fast():
    estimate("warmup")
    rng = random.Random(1)
    for pw in ["password" * 12 + "1234", "".join(rng.choices(string.printable[:94], k=256))]:
        start = time.perf_counter()
        guesses, _ = estimate(pw)
        assert time.perf_counter() - start < 2.0, pw
        assert math.isfinite(guesses)
