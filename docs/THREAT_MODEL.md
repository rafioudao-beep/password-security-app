# Modèle de menaces

Ce document explique ce que l'application protège, contre qui, avec quelles mesures, et ce qu'elle
ne protège pas. Il décrit la version 2.3.

## Périmètre

Password Security App est une application de bureau. Une interface JavaFX envoie le mot de passe à
une API Flask qui tourne sur la même machine (`127.0.0.1`, sur un port choisi par le système).
L'interface lance l'API au démarrage et l'arrête à la fermeture. L'API analyse le mot de passe sur
place et, si l'option est active, interroge le service Pwned Passwords de Have I Been Pwned pour
savoir s'il figure dans des fuites connues.

L'application ne stocke aucun mot de passe : ce n'est pas un gestionnaire de mots de passe. Elle n'a
ni comptes, ni synchronisation, ni base de données.

## Ce qu'on protège

| Actif | Où il passe | Pourquoi il compte |
|---|---|---|
| Le mot de passe saisi dans l'écran Analyser | Champ JavaFX, requête HTTP locale, mémoire de l'API | C'est souvent un vrai mot de passe que l'utilisateur emploie ailleurs. |
| Le mot de passe généré | Réponse de l'API, champ JavaFX, presse-papier | Il va servir de mot de passe réel. |
| Le presse-papier | Système d'exploitation | Toute application peut le lire. |

## Acteurs

1. **Un autre programme de la machine** qui appelle l'API locale.
2. **Une page web ouverte dans le navigateur**, qui peut envoyer des requêtes vers `127.0.0.1` ou
   tenter un DNS rebinding.
3. **Un observateur du réseau** entre la machine et Have I Been Pwned.
4. **Have I Been Pwned lui-même**, qui reçoit une partie de l'empreinte du mot de passe.
5. **Un logiciel malveillant installé sur la machine.** Il est hors périmètre : avec les droits de
   l'utilisateur, il peut lire le clavier, l'écran et la mémoire de l'application. Aucune mesure
   prise ici ne l'arrêterait.

## Frontières de confiance

```
[Interface JavaFX] ──HTTP local──> [API Flask, 127.0.0.1] ──HTTPS──> [api.pwnedpasswords.com]
        │                                    │
   presse-papier                     aucun disque, aucun journal du mot de passe
```

- Entre l'interface et l'API : la boucle locale. Tout programme local peut l'emprunter, mais l'API
  n'obéit qu'à celui qui présente le jeton de session, c'est-à-dire l'interface qui l'a lancée.
- Entre l'API et Have I Been Pwned : Internet, protégé par TLS avec vérification du certificat.

## Menaces et mesures

| Menace | Acteur | Mesure | Où |
|---|---|---|---|
| L'API est jointe depuis une autre machine | Réseau | Écoute sur `127.0.0.1` uniquement | `backend/app/main.py` |
| Un autre programme ou une page web utilise l'API | Programme local, page web | Jeton de session : 32 octets tirés au hasard par l'interface à chaque lancement, transmis sur l'entrée standard de l'API : jamais en argument, visible de tous dans la liste des processus, ni en variable d'environnement, héritée par les processus enfants et affichée par les outils d'inspection (sous Linux, `/proc/<pid>/environ` est lisible par les autres processus de l'utilisateur). Chaque requête doit porter `Authorization: Bearer <jeton>`, comparé à temps constant ; sinon erreur 401. Une page web ne connaît pas le jeton ; elle ne peut même pas envoyer d'en-tête `Authorization` vers une autre origine sans une autorisation CORS que l'API ne donne pas. | `backend/app/main.py`, `BackendProcess.java`, `ApiClient.java` |
| L'API reste active après la fermeture ou le plantage de l'interface | Programme local | L'API s'arrête dès que son entrée standard se ferme, ce que fait le système quand l'interface disparaît. À la fermeture normale, l'interface arrête aussi de force le processus et ses descendants après 3 s. | `backend/app/main.py`, `BackendProcess.java` |
| Une page web vise l'API par DNS rebinding | Page web | `TRUSTED_HOSTS` : seuls `127.0.0.1` et `localhost` sont acceptés comme hôte, les autres reçoivent une erreur 400 | `backend/app/main.py` |
| Une requête énorme épuise la mémoire ou le processeur | Programme local, page web | Corps limité à 16 Kio, mot de passe limité à 256 caractères, analyse limitée aux 100 premiers caractères (environ 0,4 s au pire) | `backend/app/main.py`, `backend/app/api_v2.py`, `backend/app/analysis/engine.py` |
| Le mot de passe se retrouve dans un journal | Quiconque lit les journaux | Aucun journal du mot de passe. En cas d'erreur, seul le type d'exception est journalisé, jamais son message (qui pourrait citer une partie du mot de passe) ; lancée par l'interface, l'API ignore `FLASK_DEBUG`, qui réactiverait les traces complètes. Les erreurs renvoyées au client ne citent pas non plus le mot de passe. | `backend/app/main.py`, tests `test_*_does_not_log_*` |
| Le mot de passe part sur Internet | Réseau, Have I Been Pwned | k-anonymity : seuls les 5 premiers caractères de l'empreinte SHA-1 sont envoyés. Have I Been Pwned renvoie toutes les fins d'empreintes connues pour ce préfixe et la comparaison se fait localement. | `backend/app/breach.py` |
| La taille de la réponse révèle si le mot de passe a fuité | Réseau | En-tête `Add-Padding: true` : le service ajoute des entrées factices (comptées 0) pour que toutes les réponses fassent entre 800 et 1 000 lignes | `backend/app/breach.py` |
| Interception ou falsification de la réponse | Réseau | HTTPS avec vérification du certificat (contexte TLS par défaut de Python), délai de 5 s par opération réseau, réponse limitée à 1 Mio | `backend/app/breach.py` |
| Le service est en panne ou la machine est hors ligne | Aucun | Statut `unavailable` : l'analyse locale reste complète et aucune erreur n'est affichée comme un échec de l'analyse | `backend/app/breach.py`, `AnalyzeController.java` |
| Des vérifications à chaque frappe multiplient les préfixes envoyés | Have I Been Pwned | La vérification part après 1 s sans frappe, ou sur le bouton « Vérifier », jamais à chaque touche. La case « Vérifier les fuites en ligne » coupe la vérification automatique ; seul un clic sur « Vérifier » envoie alors un préfixe. | `AnalyzeController.java` |
| Un mot de passe copié reste dans le presse-papier | Autre application | Effacement au bout de 30 s et à la fermeture, seulement si le presse-papier contient encore ce mot de passe | `SecureClipboard.java` |
| Quelqu'un lit l'écran par-dessus l'épaule | Personne à proximité | Champ masqué par défaut ; le surlignage des motifs n'apparaît que si l'utilisateur affiche le mot de passe | `analyze.fxml`, `AnalyzeController.java` |
| Le mot de passe généré est prévisible | Attaquant qui connaît la méthode | Tirage avec le module `secrets` ; l'entropie renvoyée par l'API est celle du tirage réel | `backend/app/services/` |

## Limites connues

- **L'API ne s'authentifie pas auprès de l'interface.** Le jeton prouve à l'API qui l'appelle, pas
  l'inverse. Si l'API s'arrête, l'interface cesse aussitôt d'envoyer des requêtes vers son port, qu'un
  autre programme pourrait occuper ; tant qu'elle tourne, elle garde ce port pour elle seule, y compris
  sous Windows (`SO_EXCLUSIVEADDRUSE`), où un autre programme pourrait sinon s'y attacher aussi.
- **Le jeton n'arrête pas un logiciel malveillant.** Un programme qui lit la mémoire de l'interface
  ou de l'API obtient le jeton ; il pourrait aussi lire le clavier. C'est l'acteur 5, hors périmètre.
- **En mode développement, le jeton est visible.** L'API lancée à la main l'affiche dans le terminal,
  et il passe ensuite en argument de `mvnw`. Avec `FLASK_DEBUG=1`, les traces d'erreur complètes
  s'affichent aussi ; la console de débogage, elle, reste désactivée. Ce mode n'est pas celui de l'application lancée normalement.
- **Have I Been Pwned voit le préfixe et l'adresse IP.** Le préfixe correspond à des centaines de
  mots de passe connus et à une infinité de mots de passe possibles, mais le service sait qu'une
  vérification a eu lieu depuis cette adresse. Décocher l'option et ne pas cliquer sur « Vérifier » évite tout appel.
- **SHA-1 est utilisé comme identifiant, pas comme protection.** C'est le format imposé par l'API ;
  l'empreinte complète ne quitte jamais la machine.
- **Le mot de passe reste en mémoire** dans la JVM (les champs JavaFX manipulent des `String`, qu'on
  ne peut pas effacer) et dans le processus Python le temps de la requête.
- **Le score est une estimation.** Il modélise un attaquant qui teste d'abord les motifs courants ;
  un attaquant qui connaît la méthode de création du mot de passe peut faire mieux. Les temps de
  cassage sont des ordres de grandeur.
- **La boucle locale n'est pas chiffrée.** Un programme capable d'écouter la boucle locale a déjà les
  droits d'un logiciel malveillant, hors périmètre.

## Vérifications

- `backend/tests/test_breach.py` : seul le préfixe est envoyé, les entrées factices sont ignorées,
  toute panne donne `unavailable`.
- `backend/tests/test_api.py` et `backend/tests/test_unicode_robustness.py` : erreurs en JSON, hôte
  non autorisé refusé, mot de passe absent des journaux même quand l'analyse échoue.
- `backend/tests/conftest.py` : aucun test n'accède au réseau.
- `backend/tests/test_auth.py` : toutes les routes refusent une requête sans jeton, avec un mauvais
  jeton ou sans jeton configuré ; le jeton présenté n'apparaît pas dans les journaux.
- `backend/tests/test_managed_mode.py` : l'API lit le jeton sur l'entrée standard, annonce son port,
  refuse un jeton vide, n'écrit jamais le jeton et s'arrête quand l'entrée standard se ferme ; son port
  ne peut pas être partagé et `FLASK_DEBUG` ne fait pas fuiter le mot de passe.
- `frontend/src/test/java/app/services/BackendProcessTest.java` : le jeton change à chaque lancement
  et n'apparaît pas dans la ligne de commande ; l'arrêt tue aussi les processus enfants.
- `frontend/src/test/java/app/ui/` : aucune vérification automatique quand l'option est décochée, réponses
  périmées ignorées, niveau forcé à « Très faible » pour un mot de passe trouvé dans une fuite.
