# Password Security App

[![CI](https://github.com/rafioudao-beep/password-security-app/actions/workflows/ci.yml/badge.svg)](https://github.com/rafioudao-beep/password-security-app/actions/workflows/ci.yml)
[![Licence MIT](https://img.shields.io/badge/licence-MIT-blue.svg)](LICENSE)

Application de bureau pour générer des mots de passe robustes et analyser ceux que l'on utilise déjà.
Une interface JavaFX dialogue avec une API Python/Flask qui tourne en local.

## Fonctionnalités

### Génération
- Longueur configurable : 12 à 32 caractères dans l'interface, 8 à 128 via l'API.
- Au moins une minuscule, une majuscule, un chiffre et un caractère spécial.
- Tirage cryptographiquement sûr avec le module `secrets`.

### Analyse
- Score sur 100 et niveau : Faible, Moyen ou Fort.
- Détection des mots de passe courants, des répétitions (`aaaa`) et des suites (`1234`, `abcd`).
- Conseils pour renforcer le mot de passe.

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
uv run ruff check . && uv run pytest     # lint, tests et couverture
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
| `POST /generate` | `{"length": 16}` : entier de 8 à 128, 16 par défaut | `{"password": "..."}` |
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
│   │   └── data/              # liste de mots de passe courants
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
