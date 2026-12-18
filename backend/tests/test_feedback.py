from app.analysis.engine import analyze


def test_top10_password_warning():
    r = analyze("password")
    assert r["score"] == 0 and r["level"] == "Très faible"
    assert r["feedback"]["warning"] == "C'est l'un des 10 mots de passe les plus utilisés."


def test_french_word_warning_names_the_word():
    r = analyze("chemise")
    assert r["feedback"]["warning"] == (
        "Le mot « chemise » figure parmi les 10 000 mots les plus courants."
    )


def test_l33t_suggestion():
    suggestions = analyze("p@ssword")["feedback"]["suggestions"]
    assert "Remplacer « a » par « @ » ne trompe pas les attaquants." in suggestions


def test_keyboard_warning():
    r = analyze("qsdfghjk")
    assert r["feedback"]["warning"].startswith("Les rangées de touches")


def test_strong_password_has_no_feedback():
    r = analyze("q7#Vt!9xLm@2Rz$K")
    assert r["score"] == 4 and r["level"] == "Très fort"
    assert r["feedback"] == {"warning": "", "suggestions": []}


def test_result_shape_and_matches_cover_password():
    r = analyze("azerty1998")
    assert set(r) == {"score", "level", "guesses_log10", "crack_times", "matches", "feedback"}
    assert "".join(m["token"] for m in r["matches"]) == "azerty1998"
    assert all(
        set(m) == {"pattern", "i", "j", "token", "label", "guesses_log10"} for m in r["matches"]
    )
    assert r["matches"][0]["label"] == "Mot de passe courant"
    assert r["matches"][1]["label"] == "Année"
