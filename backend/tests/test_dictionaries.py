import re
from pathlib import Path

from app.analysis.dictionaries import DICTIONARY_NAMES, load_dictionaries

DATA_DIR = Path(__file__).resolve().parent.parent / "app" / "data"


def test_all_dictionaries_load_with_consecutive_ranks():
    dicts = load_dictionaries()
    assert set(dicts) == set(DICTIONARY_NAMES)
    for name, words in dicts.items():
        assert words, name
        assert sorted(words.values()) == list(range(1, len(words) + 1)), name


def test_known_ranks():
    d = load_dictionaries()
    assert d["passwords"]["123456"] == 1
    assert d["passwords"]["password"] == 2
    assert d["passwords_fr"]["azerty"] == 3
    assert d["french"]["de"] == 1


def test_words_are_lowercase_ascii():
    for name, words in load_dictionaries().items():
        pattern = r"[\x21-\x7e]+" if name.startswith("passwords") else r"[a-z]+"
        assert all(re.fullmatch(pattern, w) and w == w.lower() for w in words), name


def test_data_stays_under_5_mb():
    total = sum(p.stat().st_size for p in DATA_DIR.rglob("*") if p.is_file())
    assert total < 5 * 1024 * 1024
