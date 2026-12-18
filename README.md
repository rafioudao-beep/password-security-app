# Password Security App

Application client-serveur pour :
- Générer des mots de passe forts et complexes
- Vérifier la robustesse d'un mot de passe
- Fournir des conseils de sécurité

## Architecture

### Backend (Python/Flask)
- **Point d'entrée**: `backend/app/main.py`
- **Services**:
  - `backend/app/services/generator.py` - Génération de mots de passe
  - `backend/app/services/analyzer.py` - Analyse de robustesse
- **Utilitaires**: `backend/app/utils/passwd_checker.py`
- **Dépendances**: `backend/requirements.txt`

### Frontend (Java/JavaFX)
- **Application principale**: `frontend/src/app/MainApp.java`
- **Contrôleurs MVC**: `frontend/src/app/controllers/`
- **Services API**: `frontend/src/app/services/ApiClient.java`
- **Vues FXML**: `frontend/resources/app/views/`
- **Styles CSS**: `frontend/resources/app/styles/main.css`
- **Bibliothèques**: JavaFX 17.0.18

## Fonctionnalités

### Génération de mots de passe
- Longueur configurable (12 à 32 caractères dans l'interface, 8 à 128 via l'API)
- Au moins une minuscule, une majuscule, un chiffre et un caractère spécial
- Tirage cryptographiquement sûr (module `secrets`)

### Analyse de robustesse
- Vérification contre les mots de passe communs
- Évaluation de la complexité
- Conseils d'amélioration

### Interface utilisateur
- Design moderne 
- Navigation intuitive

## Installation

### Backend
```bash
cd backend
python -m venv .venv
.venv/bin/pip install -r requirements.txt      # Windows : .venv\Scripts\pip
python -m app.main                             # API sur http://127.0.0.1:5000
```

Mode debug (développement uniquement) : définir `FLASK_DEBUG=1` avant le lancement.

### Frontend
Prérequis : JDK 17+ et le SDK JavaFX 17, placé dans `frontend/lib/javafx-sdk-17.0.18/`
ou indiqué par la variable d'environnement `JAVAFX_LIB`.

```powershell
cd frontend
./build.ps1    # compile, copie les ressources et lance l'application
```

L'API doit tourner avant de lancer l'interface.

## Tests

```bash
cd backend
.venv/bin/pip install -r requirements-dev.txt
.venv/bin/python -m pytest
```

## API Endpoints

### Génération
- **POST** `/generate`
- **Body**: `{ "length": 16 }` (entier entre 8 et 128, 16 par défaut)
- **Response**: `{ "password": "generated_password" }`

### Analyse
- **POST** `/analyze`
- **Body**: `{ "password": "password_to_check" }` (1 à 256 caractères)
- **Response**: `{ "score": 0-100, "level": "Faible" | "Moyen" | "Fort", "feedback": ["conseil", ...] }`

### Erreurs
Une entrée invalide renvoie le code **400** et `{ "error": "message" }`.

## Technologies

- **Backend**: Python 3, Flask
- **Frontend**: Java 17, JavaFX 17, FXML, CSS
- **Communication**: API REST JSON
- **Tests**: pytest

## Structure des fichiers

```
password_security_app/
├── backend/
│   ├── app/
│   │   ├── main.py
│   │   ├── services/
│   │   │   ├── generator.py
│   │   │   └── analyzer.py
│   │   └── utils/
│   │       └── passwd_checker.py
│   ├── tests/
│   ├── requirements.txt
│   └── requirements-dev.txt
├── frontend/
│   ├── src/app/
│   │   ├── MainApp.java
│   │   ├── controllers/
│   │   ├── services/
│   │   └── utils/
│   ├── resources/app/
│   │   ├── views/
│   │   ├── styles/
│   │   └── images/
│   └── lib/
└── README.md
```

## Notes

- L'application utilise une architecture client-serveur
- Communication via API REST JSON
- Interface moderne 
- Support des mots de passe complexes et sécurisés
