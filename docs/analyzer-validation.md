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
- Le test `backend/tests/test_zxcvbn_comparison.py` exige le même score (0 à 4) sur au moins 80 %
  des exemples.
- `uv run python tools/compare_with_zxcvbn.py` (depuis `backend/`) produit le tableau ci-dessous.

## Résultat

Accord : **91/100 (91 %)**.

| Mot de passe | Score (projet) | Score (zxcvbn) | log10 essais (projet) | log10 essais (zxcvbn) |
|---|---|---|---|---|
| `july4th1776` | 4 | 3 | 11.33 | 9.49 |
| `k9#Lp2` | 4 | 1 | 11.24 | 6.0 |
| `x7Qv!m3Z` | 4 | 2 | 13.77 | 8.0 |
| `Rf8$2kLp9q` | 4 | 3 | 17.94 | 10.0 |
| `wq3e` | 2 | 1 | 6.23 | 4.0 |
| `Xp9Lm2` | 4 | 1 | 10.75 | 6.0 |
| `7Hs!qk` | 3 | 1 | 8.63 | 6.0 |
| `Tz2#9Bw` | 4 | 2 | 13.84 | 7.0 |
| `yU8%kP3` | 4 | 2 | 12.37 | 7.0 |

## Explication des écarts

Les neuf écarts ont la même cause. Pour les caractères qui ne forment aucun motif, zxcvbn compte
10 essais par caractère, quels qu'ils soient. Le projet compte la taille de l'alphabet réellement
utilisé : 26 pour les minuscules, 26 pour les majuscules, 10 pour les chiffres, 33 pour les
symboles. Six caractères aléatoires mêlant ces quatre classes valent donc 95^6 ≈ 7 × 10^11 essais
ici, contre 10^6 pour zxcvbn.

Ce choix est assumé : il correspond à une attaque par force brute sur l'alphabet observé. Il est
plus généreux que zxcvbn pour les mots de passe courts et aléatoires. Pour `july4th1776`, zxcvbn
voit `july` suivi de sept caractères sans motif (10^7 essais), alors que le projet reconnaît
`july4` et `1776` dans ses listes et ne laisse que `th` en force brute. Les mots de passe humains
(mots connus, claviers, dates, répétitions) obtiennent le même score dans les deux outils.
