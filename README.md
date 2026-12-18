# Password Security App

[![CI](https://github.com/rafioudao-beep/password-security-app/actions/workflows/ci.yml/badge.svg)](https://github.com/rafioudao-beep/password-security-app/actions/workflows/ci.yml)
[![Licence MIT](https://img.shields.io/badge/licence-MIT-blue.svg)](LICENSE)

Application de bureau pour générer des mots de passe robustes et analyser ceux que l'on utilise déjà.
Une interface JavaFX dialogue avec une API Python/Flask qui tourne en local.

## Fonctionnalités

### Génération
- Mots de passe de 8 à 64 caractères dans l'interface (128 via l'API). On choisit les types de caractères
  (minuscules, majuscules, chiffres, symboles), chaque type coché apparaît au moins une fois, et on peut
  exclure les caractères faciles à confondre (`0 O o 1 l I |`).
- Phrases de passe de 4 à 10 mots français tirés d'une liste de 7 682 mots courants, sans mots grossiers ni choquants,
  soit environ 12,9 bits par mot.
  Séparateur au choix, majuscules et chiffre en option.
- L'entropie exacte du résultat est affichée. Elle compte seulement les mots de passe que le générateur
  peut produire (ceux qui contiennent chaque type coché) : 104,6 bits pour 16 caractères avec tous les types, 77,4 bits
  pour 6 mots.
- Tirage cryptographiquement sûr avec le module `secrets`.
- Le bouton de copie efface le presse-papier au bout de 30 secondes, et à la fermeture de l'application,
  s'il contient encore le mot de passe copié. Ce que l'on a copié entre-temps n'est pas touché.

### Analyse
- Score sur 100 et niveau : Faible, Moyen ou Fort.
- Détection des mots de passe courants, des répétitions (`aaaa`) et des suites (`1234`, `abcd`).
- Conseils pour renforcer le mot de passe.
- Le mot de passe saisi est masqué ; un bouton permet de l'afficher.

## Architecture

```
JavaFX (frontend/)  ──HTTP, 127.0.0.1:5000──>  Flask (backend/)
```

| Partie | Technologies | Points d'entrée |
|---|---|---|
| Backend | Python 3.12, Flask, uv, ruff, pytest | `backend/app/main.py`, `backend/app/services/` |
| Frontend | Java 17, JavaFX 21, Maven, Jackson, JUnit, TestFX | `frontend/src/main/java/app/MainApp.java` |
| Qualité | GitHub Actions | `.github/workflows/ci.yml` |

L'API n'écoute que sur `127.0.0.1`, refuse les noms d'hôte non locaux et les requêtes trop volumineuses,
et n'active le mode debug que si `FLASK_DEBUG=1`.

## Lancer l'application

Prérequis : [uv](https://docs.astral.sh/uv/) et un JDK 17 ou plus récent. Maven et JavaFX sont téléchargés
automatiquement par le Maven Wrapper.

1. Démarrer l'API :
   ```bash
   cd backend
   uv sync
   uv run python -m app.main
   ```
2. Dans un second terminal, lancer l'interface :
   ```bash
   cd frontend
   ./mvnw javafx:run        # Windows : mvnw.cmd javafx:run
   ```

## Tests

```bash
cd backend
uv run ruff check . && uv run ruff format --check . && uv run pytest
```

```bash
cd frontend
./mvnw verify                            # tests unitaires et tests d'interface
```

Les tests demandent un JDK 21 ou plus récent ; le code reste compilé pour Java 17.
Les tests d'interface tournent sans écran (TestFX et Monocle) et enregistrent une capture de chaque écran
dans `frontend/target/ui-screenshots/`. La CI publie ces captures avec chaque exécution.

## API

| Méthode et route | Corps | Réponse |
|---|---|---|
| `POST /generate` | Mot de passe : `{"length": 16, "lowercase": true, "uppercase": true, "digits": true, "symbols": true, "exclude_ambiguous": false}` ; tous les champs sont facultatifs, la longueur va de 8 à 128 | `{"password": "...", "entropy_bits": 104.6}` |
| `POST /generate` | Phrase de passe : `{"mode": "passphrase", "words": 6, "separator": "-", "capitalize": false, "add_digit": false}` ; 4 à 10 mots, séparateur parmi `-` `.` `_` et l'espace | `{"password": "...", "entropy_bits": 77.4}` |
| `POST /analyze` | `{"password": "..."}` : 1 à 256 caractères | `{"score": 0-100, "level": "Faible" \| "Moyen" \| "Fort", "feedback": ["..."]}` |

Une entrée invalide renvoie le code `400` et `{"error": "message"}`.

## Structure

```
password-security-app/
├── backend/
│   ├── app/
│   │   ├── main.py            # routes et validation des entrées
│   │   ├── services/          # génération et analyse
│   │   ├── utils/             # détection des motifs faibles
│   │   └── data/              # mots de passe courants, liste de mots français
│   ├── tests/
│   └── pyproject.toml
├── frontend/
│   ├── src/main/java/app/     # application, contrôleurs, client API
│   ├── src/main/resources/app/  # vues FXML, styles CSS
│   ├── src/test/java/app/     # tests unitaires et d'interface
│   └── pom.xml
└── .github/workflows/ci.yml
```

## Licence

Distribué sous licence MIT. Voir [LICENSE](LICENSE).

La liste de mots français (`backend/app/data/wordlist_fr.txt`) provient de la base
[Lexique 3](http://www.lexique.org) et reste sous licence CC BY-SA 4.0. Voir [NOTICE](NOTICE).
