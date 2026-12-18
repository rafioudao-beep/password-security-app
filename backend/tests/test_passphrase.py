import math
import re

import pytest

from app.services.passphrase import (
    generate_passphrase,
    load_wordlist,
    passphrase_entropy_bits,
)

WORDLIST_SIZE = 7682

# Mots retirés de la liste d'origine : grossiers, sexuels, injurieux ou trop chargés.
EXCLUDED_WORDS = {
    "abrutie",
    "alcoolo",
    "assassin",
    "assassine",
    "baiseuse",
    "bitte",
    "bourreau",
    "branle",
    "branlette",
    "branleuse",
    "caca",
    "cadavre",
    "cancer",
    "capote",
    "catin",
    "chatte",
    "chiant",
    "chiante",
    "chiotte",
    "cocu",
    "cocue",
    "connerie",
    "drogue",
    "emmerdant",
    "esclavage",
    "esclave",
    "fellation",
    "fesse",
    "foutu",
    "foutue",
    "gueule",
    "homo",
    "idiot",
    "idiote",
    "inceste",
    "ivrogne",
    "lesbien",
    "lesbienne",
    "lubrique",
    "massacre",
    "merdeuse",
    "merdier",
    "merdique",
    "meurtre",
    "meurtrier",
    "mongol",
    "mongole",
    "morveuse",
    "nazi",
    "nazie",
    "nazisme",
    "nichon",
    "ordure",
    "ordurier",
    "orgasme",
    "orgie",
    "perverse",
    "pipi",
    "pisse",
    "pochard",
    "pocharde",
    "poivrot",
    "poivrote",
    "porno",
    "racisme",
    "raciste",
    "rital",
    "ritale",
    "sadique",
    "sexe",
    "sida",
    "sperme",
    "suceur",
    "suceuse",
    "suicide",
    "tapin",
    "testicule",
    "torture",
    "travelo",
    "tuerie",
    "vagin",
    "vaginal",
    "vaginale",
    "viol",
    "violeur",
    "vomi",
    "vomissure",
}


def test_wordlist_is_clean():
    words = load_wordlist()
    assert len(words) == WORDLIST_SIZE
    assert len(set(words)) == WORDLIST_SIZE
    assert all(re.fullmatch(r"[a-z]{4,9}", w) for w in words)


def test_offensive_words_are_excluded():
    assert EXCLUDED_WORDS.isdisjoint(load_wordlist())


def test_passphrase_has_requested_words():
    parts = generate_passphrase(7, separator=".").split(".")
    assert len(parts) == 7
    assert all(p in load_wordlist() for p in parts)


def test_capitalize():
    for part in generate_passphrase(6, capitalize=True).split("-"):
        assert part[0].isupper()
        assert part[1:] == part[1:].lower()


def test_add_digit():
    phrase = generate_passphrase(6, add_digit=True)
    digits = [c for c in phrase if c.isdigit()]
    assert len(digits) == 1
    parts = phrase.split("-")
    with_digit = [p for p in parts if p[-1].isdigit()]
    assert len(with_digit) == 1
    assert with_digit[0][:-1] in load_wordlist()


def test_entropy():
    assert passphrase_entropy_bits(6, False) == pytest.approx(6 * math.log2(WORDLIST_SIZE))
    assert passphrase_entropy_bits(6, True) == pytest.approx(
        6 * math.log2(WORDLIST_SIZE) + math.log2(10) + math.log2(6)
    )


def test_passphrases_differ():
    assert len({generate_passphrase() for _ in range(50)}) == 50
