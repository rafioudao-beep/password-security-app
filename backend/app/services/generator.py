import itertools
import math
import secrets
import string

MIN_LENGTH = 4

# Characters that are easy to confuse when read or typed by hand.
AMBIGUOUS = "0Oo1lI|"


def _enabled_classes(
    *, lowercase: bool, uppercase: bool, digits: bool, symbols: bool, exclude_ambiguous: bool
) -> list[str]:
    classes = [
        cls
        for cls, enabled in (
            (string.ascii_lowercase, lowercase),
            (string.ascii_uppercase, uppercase),
            (string.digits, digits),
            (string.punctuation, symbols),
        )
        if enabled
    ]
    if exclude_ambiguous:
        classes = ["".join(c for c in cls if c not in AMBIGUOUS) for cls in classes]
    return classes


def password_alphabet(
    *,
    lowercase: bool = True,
    uppercase: bool = True,
    digits: bool = True,
    symbols: bool = True,
    exclude_ambiguous: bool = False,
) -> str:
    """Return every character the generator may use with these options."""
    return "".join(
        _enabled_classes(
            lowercase=lowercase,
            uppercase=uppercase,
            digits=digits,
            symbols=symbols,
            exclude_ambiguous=exclude_ambiguous,
        )
    )


def entropy_bits(alphabet_size: int, length: int) -> float:
    """Entropy of a uniformly random string: length × log2(alphabet size)."""
    return length * math.log2(alphabet_size)


def password_entropy_bits(
    length: int,
    *,
    lowercase: bool = True,
    uppercase: bool = True,
    digits: bool = True,
    symbols: bool = True,
    exclude_ambiguous: bool = False,
) -> float:
    """Exact entropy of `generate_password` with these options.

    The generator draws uniformly among the strings that contain every enabled class,
    so the entropy is log2 of how many such strings exist. Counted by
    inclusion-exclusion over the classes that could be missing.
    """
    sizes = [
        len(cls)
        for cls in _enabled_classes(
            lowercase=lowercase,
            uppercase=uppercase,
            digits=digits,
            symbols=symbols,
            exclude_ambiguous=exclude_ambiguous,
        )
    ]
    total = sum(sizes)
    count = 0
    for k in range(len(sizes) + 1):
        for missing in itertools.combinations(sizes, k):
            count += (-1) ** k * (total - sum(missing)) ** length
    return math.log2(count)


def generate_password(
    length: int = 16,
    *,
    lowercase: bool = True,
    uppercase: bool = True,
    digits: bool = True,
    symbols: bool = True,
    exclude_ambiguous: bool = False,
) -> str:
    """Return a random password containing at least one character of each enabled class."""
    if length < MIN_LENGTH:
        raise ValueError(f"Minimum {MIN_LENGTH} caractères.")

    classes = _enabled_classes(
        lowercase=lowercase,
        uppercase=uppercase,
        digits=digits,
        symbols=symbols,
        exclude_ambiguous=exclude_ambiguous,
    )
    if not classes:
        raise ValueError("Au moins un type de caractères doit être choisi.")
    if length < len(classes):
        raise ValueError("Longueur trop courte pour les types de caractères choisis.")

    characters = "".join(classes)
    while True:
        password = "".join(secrets.choice(characters) for _ in range(length))
        if all(any(c in cls for c in password) for cls in classes):
            return password
