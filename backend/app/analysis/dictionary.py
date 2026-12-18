"""Dictionary matcher: words from ranked lists, with case, l33t and reversed variants."""

from collections.abc import Mapping
from itertools import product

from app.analysis.dictionaries import load_dictionaries
from app.analysis.match import Match, fold

# Letter -> characters commonly used in its place.
L33T_TABLE = {"a": "@4", "e": "3", "i": "1!|", "l": "1|", "o": "0", "s": "$5", "t": "7+"}

Index = tuple[dict[str, list[tuple[str, int]]], int]
_default_index: Index | None = None


def _build_index(dictionaries: Mapping[str, Mapping[str, int]]) -> Index:
    """Word -> [(dictionary name, rank)], and the length of the longest word."""
    index: dict[str, list[tuple[str, int]]] = {}
    for name, words in dictionaries.items():
        for word, rank in words.items():
            index.setdefault(word, []).append((name, rank))
    return index, max((len(w) for w in index), default=0)


def _index(dictionaries: Mapping[str, Mapping[str, int]] | None) -> Index:
    global _default_index
    if dictionaries is not None:
        return _build_index(dictionaries)
    if _default_index is None:
        _default_index = _build_index(load_dictionaries())
    return _default_index


def _scan(text: str, index: Index):
    """Yield (i, j, word, name, rank) for every dictionary word found in `text`."""
    words, max_len = index
    n = len(text)
    for i in range(n):
        for j in range(i, min(n, i + max_len)):
            word = text[i : j + 1]
            for name, rank in words.get(word, ()):
                yield i, j, word, name, rank


def _l33t_maps(folded: str) -> list[dict[str, str]]:
    """Every way to read the substitution characters present in the password."""
    options: dict[str, list[str]] = {}
    for letter, chars in L33T_TABLE.items():
        for char in chars:
            if char in folded:
                options.setdefault(char, []).append(letter)
    if not options:
        return []
    chars = sorted(options)
    return [
        dict(zip(chars, letters, strict=True)) for letters in product(*(options[c] for c in chars))
    ]


def dictionary_matches(
    password: str, dictionaries: Mapping[str, Mapping[str, int]] | None = None
) -> list[Match]:
    index = _index(dictionaries)
    folded = fold(password)
    n = len(password)
    matches: list[Match] = []

    for i, j, word, name, rank in _scan(folded, index):
        matches.append(
            Match(
                "dictionary",
                i,
                j,
                password[i : j + 1],
                dictionary_name=name,
                matched_word=word,
                rank=rank,
            )
        )

    for ri, rj, word, name, rank in _scan(folded[::-1], index):
        i, j = n - 1 - rj, n - 1 - ri
        if word == word[::-1]:  # palindrome: same as the plain match
            continue
        matches.append(
            Match(
                "dictionary",
                i,
                j,
                password[i : j + 1],
                dictionary_name=name,
                matched_word=word,
                rank=rank,
                reversed=True,
            )
        )

    seen: set[tuple[int, int, str, str]] = set()
    for sub_map in _l33t_maps(folded):
        unsubbed = "".join(sub_map.get(c, c) for c in folded)
        for i, j, word, name, rank in _scan(unsubbed, index):
            token_folded = folded[i : j + 1]
            sub = {c: sub_map[c] for c in sorted(set(token_folded)) if c in sub_map}
            if j == i or not sub or (i, j, word, name) in seen:
                continue
            seen.add((i, j, word, name))
            matches.append(
                Match(
                    "dictionary",
                    i,
                    j,
                    password[i : j + 1],
                    dictionary_name=name,
                    matched_word=word,
                    rank=rank,
                    l33t=True,
                    sub=sub,
                )
            )

    matches.sort(key=lambda m: (m.i, m.j))
    return matches
