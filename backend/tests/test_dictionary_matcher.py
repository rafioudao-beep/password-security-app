import pytest

from app.analysis.dictionary import dictionary_matches
from app.analysis.match import fold

D = {"d1": {"mot": 1, "passe": 2, "lit": 3, "ete": 4}}


def test_plain_words_found_with_original_token():
    ms = dictionary_matches("MotDePasse", D)
    assert [(m.token, m.i, m.j, m.matched_word, m.rank) for m in ms] == [
        ("Mot", 0, 2, "mot", 1),
        ("Passe", 5, 9, "passe", 2),
    ]


def test_reversed_word():
    (m,) = [m for m in dictionary_matches("essap", D) if m.reversed]
    assert (m.matched_word, m.i, m.j) == ("passe", 0, 4)


def test_l33t_substitution():
    (m,) = dictionary_matches("p@sse", D)
    assert m.l33t and m.sub == {"@": "a"} and m.matched_word == "passe"


def test_ambiguous_l33t_char_tries_both_letters():
    assert any(
        m.matched_word == "lit" and m.sub == {"1": "l"} for m in dictionary_matches("1it", D)
    )


def test_accents_are_folded():
    (m,) = dictionary_matches("Été", D)
    assert (m.token, m.matched_word) == ("Été", "ete")


def test_default_dictionaries_are_used():
    assert any(m.dictionary_name == "passwords" for m in dictionary_matches("password"))


@pytest.mark.parametrize("text", ["Été", "😀abc", "ﬁ"])
def test_fold_keeps_length(text):
    assert len(fold(text)) == len(text)
