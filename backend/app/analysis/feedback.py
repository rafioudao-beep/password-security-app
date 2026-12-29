"""Labels and advice written from the patterns found in a password."""

from app.analysis.match import Match
from app.analysis.scoring import START_UPPER

PASSWORD_LISTS = {"passwords", "passwords_fr"}
WORD_LISTS = {"french", "english_wikipedia"}
NAME_LISTS = {"female_names", "male_names", "french_first_names", "surnames"}

DICTIONARY_LABELS = {
    "passwords": "Mot de passe courant",
    "passwords_fr": "Mot de passe courant",
    "english_wikipedia": "Mot anglais",
    "french": "Mot français",
    "us_tv_and_film": "Culture populaire",
    "female_names": "Prénom",
    "male_names": "Prénom",
    "french_first_names": "Prénom",
    "surnames": "Nom de famille",
}
PATTERN_LABELS = {
    "repeat": "Répétition",
    "sequence": "Suite logique",
    "year": "Année",
    "date": "Date",
    "bruteforce": "Caractères sans motif",
}

ADD_WORD = "Ajoutez un ou deux mots : les mots peu courants valent mieux."
ONE_WORD = "Un mot seul est facile à deviner."
RANK_BUCKETS = ((100, "100"), (1_000, "1 000"), (10_000, "10 000"))


def label(match: Match) -> str:
    if match.pattern == "dictionary":
        text = DICTIONARY_LABELS[match.dictionary_name]
        if match.reversed:
            text += " (à l'envers)"
        if match.l33t:
            text += " (lettres remplacées)"
        return text
    if match.pattern == "spatial":
        return f"Suite de touches ({match.graph.upper()})"
    return PATTERN_LABELS[match.pattern]


def get_feedback(score: int, sequence: list[Match]) -> dict:
    if score > 2:
        return {"warning": "", "suggestions": []}
    longest = max(sequence, key=lambda m: len(m.token))
    warning, suggestions = _pattern_feedback(longest, len(sequence) == 1)
    return {"warning": warning, "suggestions": [ADD_WORD, *suggestions]}


def _pattern_feedback(match: Match, alone: bool) -> tuple[str, list[str]]:
    pattern = match.pattern
    if pattern == "dictionary":
        return _dictionary_feedback(match, alone)
    if pattern == "spatial":
        warning = (
            "Les rangées de touches comme « azerty » sont faciles à deviner."
            if match.turns == 1
            else "Les suites de touches courtes sont faciles à deviner."
        )
        return warning, ["Évitez les touches qui se suivent sur le clavier."]
    if pattern == "repeat":
        warning = (
            "Les répétitions comme « aaa » sont faciles à deviner."
            if len(match.base_token) == 1
            else "Les répétitions comme « abcabc » sont à peine plus difficiles à deviner "
            "que « abc »."
        )
        return warning, ["Évitez les mots et les caractères répétés."]
    if pattern == "sequence":
        return (
            "Les suites comme « abc » ou « 6543 » sont faciles à deviner.",
            ["Évitez les suites logiques."],
        )
    if pattern == "year":
        return (
            "Les années récentes sont faciles à deviner.",
            ["Évitez les années récentes.", "Évitez les années qui vous concernent."],
        )
    if pattern == "date":
        return (
            "Les dates sont souvent faciles à deviner.",
            ["Évitez les dates et les années qui vous concernent."],
        )
    return "", []


def _dictionary_feedback(match: Match, alone: bool) -> tuple[str, list[str]]:
    name = match.dictionary_name
    warning = ""
    if name in PASSWORD_LISTS:
        if alone and not match.l33t and not match.reversed:
            if match.rank <= 10:
                warning = "C'est l'un des 10 mots de passe les plus utilisés."
            elif match.rank <= 100:
                warning = "C'est l'un des 100 mots de passe les plus utilisés."
            else:
                warning = "C'est un mot de passe très courant."
        elif match.guesses is not None and match.guesses <= 1e4:
            warning = "Ressemble à un mot de passe très courant."
    elif name in WORD_LISTS:
        bucket = next((text for limit, text in RANK_BUCKETS if match.rank <= limit), None)
        if bucket:
            warning = (
                f"Le mot « {match.matched_word} » figure parmi les {bucket} mots les plus courants."
            )
        elif alone:
            warning = ONE_WORD
    elif name in NAME_LISTS:
        warning = (
            "Un nom ou un prénom seul est facile à deviner."
            if alone
            else "Les noms et prénoms courants sont faciles à deviner."
        )
    elif alone:
        warning = ONE_WORD

    suggestions = []
    token = match.token
    if START_UPPER.match(token):
        suggestions.append("Une majuscule au début n'aide pas beaucoup.")
    elif token.upper() == token and token.lower() != token:
        suggestions.append(
            "Tout en majuscules est presque aussi facile à deviner que tout en minuscules."
        )
    if match.reversed and len(token) >= 4:
        suggestions.append("Un mot à l'envers n'est pas beaucoup plus difficile à deviner.")
    if match.l33t and match.sub:
        char = min(match.sub)
        suggestions.append(
            f"Remplacer « {match.sub[char]} » par « {char} » ne trompe pas les pirates."
        )
    return warning, suggestions
