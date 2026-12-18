"""Year and date matchers (French day-month-year order first)."""

import re

from app.analysis.match import Match

DATE_MIN_YEAR = 1000
DATE_MAX_YEAR = 2050

YEAR_RE = re.compile(r"19\d\d|20\d\d", re.ASCII)
DATE_WITH_SEPARATOR_RE = re.compile(r"^(\d{1,4})([\s/\\_.-])(\d{1,2})\2(\d{1,4})$", re.ASCII)
ASCII_DIGITS_RE = re.compile(r"[0-9]+")

# Ways to cut a digit-only token into three parts, by token length.
DATE_SPLITS = {
    4: [(1, 2), (2, 3)],
    5: [(1, 3), (2, 3)],
    6: [(1, 2), (2, 4), (4, 5)],
    7: [(1, 3), (2, 3), (4, 5), (4, 6)],
    8: [(2, 4), (4, 6)],
}

# Positions of (day, month, year) among the three parts, in order of preference.
ORDERS = ((0, 1, 2), (2, 1, 0), (1, 0, 2))  # day-month-year, year-month-day, month-day-year


def year_matches(password: str) -> list[Match]:
    return [
        Match("year", m.start(), m.end() - 1, m.group(), year=int(m.group()))
        for m in YEAR_RE.finditer(password)
    ]


def _year(part: str) -> int | None:
    if len(part) == 2:
        value = int(part)
        return 1900 + value if value > 50 else 2000 + value
    if len(part) == 4 and DATE_MIN_YEAR <= int(part) <= DATE_MAX_YEAR:
        return int(part)
    return None


def _read(parts: tuple[str, str, str], order: tuple[int, int, int]):
    day_part, month_part, year_part = (parts[k] for k in order)
    if len(day_part) > 2 or len(month_part) > 2:
        return None
    day, month, year = int(day_part), int(month_part), _year(year_part)
    if year is None or not 1 <= month <= 12 or not 1 <= day <= 31:
        return None
    return day, month, year


def _first_valid(candidates: list[tuple[str, str, str]]):
    for order in ORDERS:
        for parts in candidates:
            if reading := _read(parts, order):
                return reading
    return None


def date_matches(password: str) -> list[Match]:
    matches = []
    n = len(password)
    for i in range(n):
        for j in range(i + 3, min(n, i + 10)):
            token = password[i : j + 1]
            length = len(token)
            separator = ""
            if length in DATE_SPLITS and ASCII_DIGITS_RE.fullmatch(token):
                candidates = [(token[:a], token[a:b], token[b:]) for a, b in DATE_SPLITS[length]]
            elif 6 <= length <= 10 and (m := DATE_WITH_SEPARATOR_RE.match(token)):
                candidates = [(m.group(1), m.group(3), m.group(4))]
                separator = m.group(2)
            else:
                continue
            if reading := _first_valid(candidates):
                day, month, year = reading
                matches.append(
                    Match("date", i, j, token, day=day, month=month, year=year, separator=separator)
                )
    # Drop dates strictly inside another date.
    return [
        m for m in matches if not any(o is not m and o.i <= m.i and o.j >= m.j for o in matches)
    ]
