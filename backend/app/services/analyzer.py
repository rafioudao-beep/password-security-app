# recupere en input un password
# verifie sa robustesse selon des criteres
# retourne un score et un niveau de robustesse, et des recommandations

import re
import string
from app.utils.passwd_checker import has_repetition, has_sequence, is_common_password

def check_password_strength(password: str) -> dict:
    score = 0
    feedback = []

    # Longueur
    length = len(password)

    if length >= 16:
        score += 40

    elif length >= 12:
        score += 30

    elif length >= 8:
        score += 15
        feedback.append("Longueur du mot de passe acceptable, mais vous pouvez faire plus long.")

    else:
        feedback.append("Mot de passe trop court.")

    # Majuscule
    if re.search(r'[A-Z]', password):
        score += 15
    else:
        feedback.append("Au moins une lettre majuscule requise.")

    # Minuscule
    if re.search(r'[a-z]', password):
        score += 15
    else:
        feedback.append("Au moins une lettre minuscule requise.")

    # Chiffre
    if re.search(r'\d', password):
        score += 15
    else:
        feedback.append("Au moins un chiffre requis.")

    # Caractere special
    if any(c in string.punctuation for c in password):
        score += 15
    else:
        feedback.append("Au moins un caractère spécial requis.")

    # Pénalités
    if has_repetition(password):
        score -= 20
        feedback.append("Évitez les répétitions consécutives de caractères (ex: aaaa).")

    if has_sequence(password):
        score -= 20
        feedback.append("Évitez les séquences (ex: 1234, abcd).")

    if is_common_password(password):
        score -= 40
        feedback.append("Évitez les mots de passe trop communs.")

    # Limiter le score entre 0 et 100
    score = max(0, min(100, score))

    # Evaluer la robustesse
    if score < 50:
        level = "Faible"
    elif score < 90:
        level = "Moyen"
    else:
        level = "Fort"

    return {
        "score": score,
        "level":  level,
        "feedback": feedback
    }
