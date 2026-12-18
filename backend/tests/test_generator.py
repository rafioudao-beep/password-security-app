import math
import string

import pytest

from app.services.generator import (
    AMBIGUOUS,
    entropy_bits,
    generate_password,
    password_alphabet,
    password_entropy_bits,
)


@pytest.mark.parametrize("length", [8, 12, 32, 128])
def test_password_has_requested_length_and_all_classes(length):
    pwd = generate_password(length)
    assert len(pwd) == length
    assert any(c.islower() for c in pwd)
    assert any(c.isupper() for c in pwd)
    assert any(c.isdigit() for c in pwd)
    assert any(c in string.punctuation for c in pwd)


def test_passwords_are_not_repeated():
    assert len({generate_password(16) for _ in range(50)}) == 50


@pytest.mark.parametrize("length", [0, 3])
def test_too_short_length_is_rejected(length):
    with pytest.raises(ValueError):
        generate_password(length)


def test_only_enabled_classes_are_used():
    pwd = generate_password(20, lowercase=False, uppercase=False, symbols=False)
    assert pwd.isdigit()


def test_exclude_ambiguous_removes_lookalikes():
    for _ in range(200):
        pwd = generate_password(64, exclude_ambiguous=True)
        assert not set(pwd) & set(AMBIGUOUS)


def test_no_class_enabled_raises():
    with pytest.raises(ValueError):
        generate_password(16, lowercase=False, uppercase=False, digits=False, symbols=False)


def test_entropy_bits():
    assert entropy_bits(94, 16) == pytest.approx(104.87, abs=0.01)
    assert len(password_alphabet()) == 94
    assert len(password_alphabet(exclude_ambiguous=True)) == 87


def test_password_entropy_counts_only_accepted_passwords():
    # Longueur 3, minuscules + chiffres : 36^3 chaînes, moins celles sans lettre (10^3)
    # et celles sans chiffre (26^3).
    expected = math.log2(36**3 - 26**3 - 10**3)
    assert password_entropy_bits(3, uppercase=False, symbols=False) == pytest.approx(expected)


def test_password_entropy_is_below_naive_estimate_for_short_passwords():
    assert password_entropy_bits(8) == pytest.approx(51.32, abs=0.01)
    assert password_entropy_bits(8) < entropy_bits(94, 8)
