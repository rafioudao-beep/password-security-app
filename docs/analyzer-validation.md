# Validation de l'analyseur

L'analyseur de mots de passe est écrit dans ce projet. Il suit la méthode de zxcvbn (Wheeler,
USENIX Security 2016) : découper le mot de passe en motifs, estimer le nombre d'essais de chacun,
puis garder le découpage le moins coûteux pour un attaquant. Pour vérifier que ses estimations
restent cohérentes, ses scores sont comparés à ceux de
[zxcvbn-python](https://github.com/dwolfhub/zxcvbn-python) 4.5.0, la bibliothèque de référence.
zxcvbn ne sert qu'aux tests (dépendance de développement) ; l'application ne l'utilise pas.

## Méthode

- 100 mots de passe variés dans `backend/tests/data/comparison_samples.txt` : mots de passe connus,
  suites de touches, répétitions et suites logiques, dates, mots avec majuscules ou substitutions
  (l33t), chaînes aléatoires et phrases de passe en anglais. Aucun mot uniquement français :
  zxcvbn n'a pas de dictionnaire français, l'écart ne mesurerait que cette absence.
- Le test `backend/tests/test_zxcvbn_comparison.py` exige le même score (0 à 4) sur au moins 95 %
  des exemples.
- `uv run python tools/compare_with_zxcvbn.py` (depuis `backend/`) produit le tableau ci-dessous.

## Résultat

Accord : **100/100 (100 %)**.

Le nombre d'essais peut différer légèrement d'un outil à l'autre sans changer le score. Le projet
reconnaît des motifs absents de zxcvbn : mots de passe et mots français, prénoms français, suites de
touches AZERTY. Pour `july4th1776`, zxcvbn voit `july` suivi de sept caractères sans motif, alors que
le projet trouve aussi `1776` ; les deux arrivent au même score.

## Force brute

Pour les caractères qui ne forment aucun motif, le projet compte 10 essais par caractère, comme
zxcvbn. Compter la taille de l'alphabet (95 caractères imprimables) donnerait 95^6 ≈ 7 × 10^11
essais pour `k9#Lp2` et le classerait « Très fort », alors qu'un attaquant le trouve en une minute
avec un hachage rapide. Les attaquants procèdent par masques (une majuscule, des minuscules, deux
chiffres à la fin) et ne parcourent pas l'alphabet entier : l'estimation prudente est plus proche
de leur coût réel.

Les seuils de score reprennent aussi la marge de zxcvbn : exactement 10^6 essais reste au niveau
« Faible », il faut 10^6 + 5 essais pour passer à « Moyen ».
