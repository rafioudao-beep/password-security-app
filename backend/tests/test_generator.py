import string

import pytest

from app.services.generator import generate_password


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
