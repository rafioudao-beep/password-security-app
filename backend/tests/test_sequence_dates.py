from app.analysis.dates import date_matches, year_matches
from app.analysis.sequence import sequence_matches


def test_sequences():
    got = {(m.token, m.ascending, m.delta) for m in sequence_matches("xabcdefx9876zaceg")}
    assert {("abcdef", True, 1), ("9876", False, -1), ("aceg", True, 2)} <= got


def test_mixed_classes_are_not_a_sequence():
    assert sequence_matches("xyZ") == []


def test_year():
    (m,) = year_matches("pass1998")
    assert (m.i, m.j, m.year) == (4, 7, 1998)


def test_date_with_separator():
    m = next(m for m in date_matches("12/05/2001") if m.i == 0 and m.j == 9)
    assert (m.day, m.month, m.year, m.separator) == (12, 5, 2001, "/")


def test_compact_french_date():
    m = next(m for m in date_matches("120501") if (m.i, m.j) == (0, 5))
    assert (m.day, m.month, m.year) == (12, 5, 2001)


def test_eight_digit_date():
    m = next(m for m in date_matches("01121998") if (m.i, m.j) == (0, 7))
    assert (m.day, m.month, m.year) == (1, 12, 1998)


def test_invalid_date_rejected():
    assert all((m.i, m.j) != (0, 5) for m in date_matches("993312"))
