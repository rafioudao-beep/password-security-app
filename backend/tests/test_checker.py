import pytest

from app.services.analyzer import check_password_strength
from app.utils.passwd_checker import has_repetition, has_sequence, is_common_password


@pytest.mark.parametrize(
    "pwd", ["password", "Password2024!", "P@ssw0rd", "qwerty123", "Admin@123", "!!Welcome123"]
)
def test_common_passwords_are_detected(pwd):
    assert is_common_password(pwd)


@pytest.mark.parametrize(
    "pwd", ["Tr0mbone-Lovely-Gare!", "Kiwi#Userland-42", "Glove7!Work-Bench", "Zx9!mQ2#vL"]
)
def test_short_common_words_inside_longer_passwords_are_not_flagged(pwd):
    assert not is_common_password(pwd)


def test_repetition_and_sequence():
    assert has_repetition("ab1111cd")
    assert not has_repetition("ab111cd")
    assert has_sequence("xxABCDxx")
    assert has_sequence("pw6789")
    assert not has_sequence("a1b2c3d4")


def test_strong_random_password_is_strong():
    assert check_password_strength("q7#Vt!9xLm@2Rz$K")["level"] == "Fort"


def test_common_password_is_weak():
    assert check_password_strength("password")["level"] == "Faible"
