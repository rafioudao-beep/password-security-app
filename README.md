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
- Longueur configurable
- Caractères spéciaux inclus/exclus
- Mots de passe complexes et sécurisés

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
pip install -r requirements.txt
python app/main.py
```

### Frontend
```bash
cd frontend
# Configuration Java et JavaFX requise
# Lancer via IDE ou script build.ps1
```

## API Endpoints

### Génération
- **POST** `/generate`
- **Body**: `{ "length": 12 }`
- **Response**: `{ "password": "generated_password" }`

### Analyse
- **POST** `/analyze`
- **Body**: `{ "password": "password_to_check" }`
- **Response**: Analyse détaillée

## Technologies

- **Backend**: Python 3, Flask
- **Frontend**: Java 17, JavaFX 17, FXML, CSS
- **Communication**: API REST JSON
- **Packaging**: JAR avec bibliothèques incluses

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
│   └── requirements.txt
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

## Développement

### Lancer le backend
```bash
cd backend
python app/main.py
```

### Lancer le frontend
```bash
cd frontend
# Via IDE 
# ou via script PowerShell
```

## Notes

- L'application utilise une architecture client-serveur
- Communication via API REST JSON
- Interface moderne 
- Support des mots de passe complexes et sécurisés
