# Password Security App

[![CI](https://github.com/rafioudao-beep/password-security-app/actions/workflows/ci.yml/badge.svg)](https://github.com/rafioudao-beep/password-security-app/actions/workflows/ci.yml)
[![Licence MIT](https://img.shields.io/badge/licence-MIT-blue.svg)](LICENSE)

Application de bureau pour générer des mots de passe robustes et analyser ceux que l'on utilise déjà.
Une interface JavaFX dialogue avec une API Python/Flask qui tourne en local.

![Analyse de « Azerty1998! » pendant la saisie : motifs surlignés, niveau Très faible, 624 apparitions dans des fuites connues](docs/images/demo.gif)

| Analyse, thème clair | Génération, thème sombre |
|---|---|
| ![Écran Analyser en thème clair](docs/images/analyze-light.png) | ![Écran Générer en thème sombre](docs/images/generate-dark.png) |

## Fonctionnalités

### Génération
- Mots de passe de 8 à 64 caractères dans l'interface (128 via l'API). On choisit les types de caractères
  (minuscules, majuscules, chiffres, symboles), chaque type coché apparaît au moins une fois, et on peut
  exclure les caractères faciles à confondre (`0 O o 1 l I |`).
- Phrases de passe de 4 à 10 mots français tirés d'une liste de 7 682 mots courants, sans mots grossiers ni choquants,
  soit environ 12,9 bits par mot.
  Séparateur au choix, majuscules et chiffre en option.
- L'API renvoie l'entropie exacte du résultat, que l'interface n'affiche pas. Elle compte seulement les mots
  de passe que le générateur peut produire (ceux qui contiennent chaque type coché) : 104,6 bits pour 16 caractères avec tous les types, 77,4 bits
  pour 6 mots.
- Tirage cryptographiquement sûr avec le module `secrets`.
- Le bouton de copie efface le presse-papier au bout de 30 secondes, et à la fermeture de l'application,
  s'il contient encore le mot de passe copié. Ce que l'on a copié entre-temps n'est pas touché.

### Analyse
L'analyseur est écrit dans le projet et suit la méthode de zxcvbn : il cherche les motifs qu'un attaquant
essaierait en premier, estime le nombre d'essais nécessaires, puis garde le découpage le moins coûteux.
- Motifs reconnus : mots de passe courants (listes anglaise et française), mots français et anglais,
  prénoms et noms de famille, avec majuscules, accents, substitutions (`p@ssw0rd`) ou écriture à l'envers ;
  suites de touches sur claviers AZERTY et QWERTY (`azerty`, `qsdf`, `1qaz`) ; répétitions (`aaaa`,
  `abcabc`) ; suites logiques (`abcd`, `9876`) ; années et dates (`1998`, `12/05/2001`, `120501`).
- Niveau sur 5 : Très faible, Faible, Moyen, Fort, Très fort (moins de 10^3, 10^6, 10^8, 10^10 essais, ou plus).
- Temps pour deviner le mot de passe dans quatre scénarios, en ordres de grandeur :

  | Dans l'interface | Scénario | Vitesse supposée |
  |---|---|---|
  | Sur un site qui limite les essais | En ligne, avec limitation | 100 essais par heure |
  | Sur un site sans limite d'essais | En ligne, sans limitation | 10 essais par seconde |
  | Données volées, site bien protégé | Hors ligne, hachage lent (bcrypt, Argon2) | 10 000 essais par seconde |
  | Données volées, site mal protégé | Hors ligne, hachage rapide (MD5, SHA-1 sur GPU) | 10 milliards d'essais par seconde |

- Conseils tirés des motifs trouvés, par exemple « C'est l'un des 10 mots de passe les plus utilisés. »
- L'analyse se fait pendant la saisie. Le mot de passe reste masqué ; une fois affiché, les motifs trouvés
  sont surlignés.
- Les caractères qui ne forment aucun motif comptent pour 10 essais chacun, comme dans zxcvbn : un
  attaquant procède par masques (`Aaaaaa99`) et ne parcourt pas tout l'alphabet. Un mot de passe
  aléatoire de 6 caractères n'est donc jamais jugé fort.
- Les scores ont été comparés à ceux de zxcvbn sur 100 exemples : ils sont identiques. La méthode est
  décrite dans [docs/analyzer-validation.md](docs/analyzer-validation.md).

### Fuites connues
- L'écran Analyser vérifie si le mot de passe figure dans les fuites recensées par
  [Have I Been Pwned](https://haveibeenpwned.com/Passwords). Le mot de passe ne quitte jamais la machine :
  l'API calcule son empreinte SHA-1 et n'envoie que les 5 premiers caractères, puis compare la suite
  localement (k-anonymity). Les réponses sont complétées par des entrées factices pour que leur taille
  ne révèle rien.
- La vérification part après une seconde sans frappe, ou sur le bouton « Vérifier ». La case
  « Vérifier les fuites en ligne » coupe la vérification automatique ; le bouton reste disponible
  pour une vérification volontaire. Hors ligne, l'analyse locale reste complète.
- Un mot de passe trouvé dans une fuite est classé « Très faible », quelle que soit l'estimation.

### Écran Sécurité
Il explique, sans vocabulaire technique, ce que deviennent les mots de passe, comment les fuites sont
vérifiées et ce que veulent dire les temps affichés.

### Interface
- Thème sombre par défaut et thème clair, au choix en bas de la barre latérale. Le choix est gardé
  d'un lancement à l'autre.
- Les contrastes des deux thèmes respectent le niveau AA des WCAG ; un test le vérifie pour chaque
  couleur de texte, de bordure et de niveau.
- Polices IBM Plex Sans et IBM Plex Mono, fournies avec l'application. Les mots de passe s'affichent
  en Plex Mono, où `0` et `O`, `1`, `l` et `I` ne se confondent pas.
- Tout se fait aussi au clavier, avec un contour de focus visible.

## Choix de sécurité

Le [modèle de menaces](docs/THREAT_MODEL.md) détaille chaque mesure, le fichier qui l'applique et les
limites connues. Les principales :
- Le mot de passe ne quitte pas la machine. Pour les fuites, seuls 5 caractères hexadécimaux de son
  empreinte SHA-1 partent vers Have I Been Pwned, et la taille des réponses ne trahit rien.
- Seule l'interface peut utiliser l'API. À chaque lancement, l'interface tire un jeton de 32 octets et le
  transmet à l'API sur son entrée standard. Les arguments d'un processus, eux, sont visibles de tous
  dans la liste des processus, et ses variables d'environnement passent à ses processus enfants et
  s'affichent dans les outils d'inspection. Une requête sans ce jeton reçoit une erreur 401.
- L'API ne survit pas à l'interface. Elle s'arrête quand son entrée standard se ferme, ce qui arrive
  aussi si l'interface plante.
- Ni le mot de passe ni le jeton ne sont journalisés ou renvoyés dans un message d'erreur, et des tests
  le vérifient. Rien n'est écrit sur le disque.
- Le presse-papier est nettoyé 30 secondes après une copie, et seulement s'il contient encore le mot
  de passe copié.

## Architecture

```mermaid
flowchart LR
    UI["Interface JavaFX<br/>frontend/"] -- "lance, envoie le jeton sur stdin" --> API
    API -- "PSA_READY &lt;port&gt; sur stdout" --> UI
    UI -- "HTTP 127.0.0.1:&lt;port&gt;<br/>Authorization: Bearer &lt;jeton&gt;" --> API["API Flask<br/>backend/"]
    API -- "HTTPS, 5 caractères<br/>de l'empreinte SHA-1" --> HIBP["Pwned Passwords<br/>(Have I Been Pwned)"]
```

| Partie | Technologies | Points d'entrée |
|---|---|---|
| Backend | Python 3.12, Flask, uv, ruff, pytest | `backend/app/api_v2.py`, `backend/app/analysis/` |
| Frontend | Java 17, JavaFX 21, Maven, Jackson, JUnit, TestFX | `frontend/src/main/java/app/MainApp.java` |
| Qualité | GitHub Actions | `.github/workflows/ci.yml` |

L'API n'écoute que sur `127.0.0.1`, sur un port choisi par le système. Elle refuse les requêtes sans jeton,
les noms d'hôte non locaux et les requêtes trop volumineuses, et n'active le mode debug que si `FLASK_DEBUG=1`.

## Lancer l'application

Prérequis : [uv](https://docs.astral.sh/uv/) et un JDK 17 ou plus récent. Maven et JavaFX sont téléchargés
automatiquement par le Maven Wrapper.

```bash
cd frontend
./mvnw javafx:run        # Windows : mvnw.cmd javafx:run
```

L'interface lance l'API toute seule et l'arrête à la fermeture. Au premier lancement, `uv run` installe
Python et les dépendances de l'API, ce qui peut prendre une à deux minutes ; pour le faire à l'avance :
`cd backend && uv sync`.

### Mode développement

Pour travailler sur l'API, on peut la lancer à la main. Elle écoute alors sur le port 5000 et affiche un
jeton de session, ainsi que la commande à copier pour y brancher l'interface :

```bash
cd backend
uv run python -m app.main
```

```bash
cd frontend
./mvnw javafx:run -Dpsa.api.url=http://127.0.0.1:5000 -Dpsa.api.token=<jeton affiché>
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
Les images de ce README viennent de `ReadmeCapturesUiTest`, qui pilote l'interface face à la vraie API
(`./mvnw test -Dtest=ReadmeCapturesUiTest -Dpsa.readme.captures=true`).

## API

Chaque requête doit porter l'en-tête `Authorization: Bearer <jeton>` ; sans lui, l'API répond `401` et
`{"error": "Jeton manquant ou invalide."}`.

| Méthode et route | Corps | Réponse |
|---|---|---|
| `POST /api/v2/generate` | Mot de passe : `{"length": 16, "lowercase": true, "uppercase": true, "digits": true, "symbols": true, "exclude_ambiguous": false}` ; tous les champs sont facultatifs, la longueur va de 8 à 128 | `{"password": "...", "entropy_bits": 104.6}` |
| `POST /api/v2/generate` | Phrase de passe : `{"mode": "passphrase", "words": 6, "separator": "-", "capitalize": false, "add_digit": false}` ; 4 à 10 mots, séparateur parmi `-` `.` `_` et l'espace | `{"password": "...", "entropy_bits": 77.4}` |
| `POST /api/v2/analyze` | `{"password": "..."}` : 1 à 256 caractères | voir ci-dessous |
| `POST /api/v2/breach` | `{"password": "..."}` : 1 à 256 caractères | `{"status": "found", "count": 9545824}` ; `status` vaut `found`, `not_found` ou `unavailable` (hors ligne ou service en panne) |
| `GET /api/v2/health` | | `{"status": "ok", "version": "2.3.0"}` |

Réponse de l'analyse (extrait) :

```json
{
  "score": 1,
  "level": "Faible",
  "guesses_log10": 4.18,
  "crack_times": {"offline_slow": {"seconds": 1.5, "display": "2 secondes"}, "...": "..."},
  "matches": [{"pattern": "dictionary", "i": 0, "j": 5, "token": "azerty",
               "label": "Mot de passe courant", "guesses_log10": 1.7}, "..."],
  "feedback": {"warning": "...", "suggestions": ["..."]}
}
```

Une entrée invalide renvoie le code `400` et `{"error": "message"}` ; une route inconnue, `404` avec le même format.

## Structure

```
password-security-app/
├── backend/
│   ├── app/
│   │   ├── main.py            # application Flask, jeton, lancement par l'interface
│   │   ├── api_v2.py          # routes /api/v2 et validation des entrées
│   │   ├── analysis/          # moteur d'analyse : motifs, essais, temps, conseils
│   │   ├── breach.py          # vérification des fuites (k-anonymity)
│   │   ├── services/          # génération de mots de passe et de phrases de passe
│   │   └── data/              # dictionnaires classés, liste de mots français
│   ├── tools/                 # construction des dictionnaires, comparaison avec zxcvbn
│   ├── tests/
│   └── pyproject.toml
├── frontend/
│   ├── src/main/java/app/     # application, contrôleurs, client API
│   ├── src/main/resources/app/  # vues FXML, thèmes CSS, polices
│   ├── src/test/java/app/     # tests unitaires et d'interface
│   └── pom.xml
├── docs/                      # modèle de menaces, validation de l'analyseur, images
└── .github/workflows/ci.yml
```

## Licence

Distribué sous licence MIT. Voir [LICENSE](LICENSE).

Les données embarquées viennent de sources libres, chacune sous sa propre licence : listes de zxcvbn (MIT),
mots de passe français de Richelieu (CC BY 4.0), fréquences de mots FrequencyWords et liste de mots
Lexique 3 (CC BY-SA 4.0, dans des fichiers séparés), prénoms de l'Insee (Licence Ouverte). Les polices
IBM Plex sont sous SIL Open Font License 1.1. Le détail est dans [NOTICE](NOTICE).
