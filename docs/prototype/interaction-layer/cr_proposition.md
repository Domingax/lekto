Voici l'inventaire des changements, recoupé avec [`DESIGN.md`](http://DESIGN.md) et les constantes réelles du code.

## **1. Une seule primitive pour le tactile**

`Pressable` porte tout le feedback de l'app — boutons, lignes, cartes, chips, nav. Rien n'est cliquable sans réponse :

- wash d'encre **qui part du point touché** (460 ms, 10 % d'encre ; 8 % au repos ; 14 % en thème sombre, où l'encre sur nuit lit plus faible)
- enfoncement à `scale(0.972)` en 90 ms, relâchement ressort en 260 ms avec léger dépassement
- **ombre transitoire** `0 6px 16px` seulement sous le doigt — rien ne garde d'ombre au repos
- cible 48 dp, anneau de focus, tick haptique 8 ms

## **2. Le registre de mouvement**

Chaque token est *utilisé*, pas seulement déclaré :


| **Token**     | **Valeur**               | **Où**                              |
| :------------- | :------------------------ | :----------------------------------- |
| `--press-in`  | 90 ms                    | tout appui                          |
| `--press-out` | 260 ms, léger rebond     | relâchement                         |
| `--ripple`    | 460 ms, 10 % encre       | boutons, lignes, cartes, chips, nav |
| `--push`      | 300 ms, parallaxe 8 %    | écran poussé                        |
| `--page`      | 300 ms, glissement 22 px | tourne de page                      |
| `--sheet-in`  | 380 ms                   | panneaux                            |
| `--sheet-out` | 240 ms                   | fermeture                           |
| `--stagger`   | 45 ms / 320 ms           | entrée de liste                     |
| `--nav`       | 320 ms                   | indicateur de navigation            |
| `--haptic`    | 8 ms                     | taps primaires, écriture de niveau  |


## **3. Panneaux**

Montée 380 ms, descente 240 ms **alignée sur le timer de démontage** — le panneau n'est plus jamais démonté en vol (c'était un vrai défaut). Plus : drag-to-dismiss, scrim cliquable, Escape, focus qui entre puis revient, angles carrés au bord bas, et **la page se soulève de 24 dp** sous un panneau au lieu d'être remise en page.

## **4. Écrans poussés**

300 ms avec parallaxe, couche de base `inert`, focus sur le bouton retour à l'ouverture, retour du focus sur la ligne d'origine au pop — avec repli sur le titre de section quand cette ligne a disparu (marquer un livre terminé supprime sa carte). Le lecteur n'anime plus **deux fois** à l'ouverture : c'était la correction de départ.

## **5. La bibliothèque en cartes**

Cartes en colonne unique, 12 dp, hairline, plaque 56 × 76 (couverture ou vignette de langue), `Auteur · 46 %`, filet de progression 3 dp, entrée en cascade. La **carte de reprise** est le seul contrôle rempli de l'étagère, son extrait en serif de lecture. La vue compacte reste derrière la bascule `Shelf: rows` pour comparaison.

## **6. Le mot du lecteur**

La cible la plus tapée de l'app ne prend **pas** de ripple — un ripple dans une ligne de prose lit comme un défaut. Elle prend le *state layer* Material : 140 ms de wash au tap + anneau 2 dp (le tap atterrit sur un mot, pas un rectangle), puis 14 % une fois la fiche ouverte.

## **7. Le système, hérité par tous les écrans**

- **Annonces** : région `sr-only` polie, avec nonce pour que deux messages identiques se ré-annoncent ; changement d'écran, écriture de niveau, thème, page, livre terminé.
- **Filet de bord au scroll** : aucun diviseur permanent sous l'app bar ; au-delà de 2 px de scroll, un filet 1 px apparaît et s'efface, réévalué à chaque navigation.
- **Mouvement réduit** : attrape-tout qui neutralise animations et transforms (y compris l'enfoncement et le soulèvement de panneau) mais **garde le wash comme teinte fixe**, parce que c'est du feedback et non du déplacement. L'OS est respecté via `REDUCED_BY_OS`, et un relecteur peut forcer `Motion: Full` sur la scène.
- Trois thèmes (light / dark / sepia / système) en custom properties : tout recolore depuis un point.

## **8. Trois overrides assumés de** `docs/[design.md](http://design.md)`

- **O1** — ombres transitoires seulement (§4 les interdit au repos : c'est tenu).
- **O2** — le tap, pas le survol ; `Delete` reste un swipe.
- **O3** — l'étagère passe en cartes (§7.1 prévoyait des lignes).

## **Reste à arbitrer**

Quatre avertissements de layout (cibles < 48 px sur la nav et les chips, contraste non mesurable sur fonds translucides), le sort de la vue `rows`, et un écart que j'ai relevé dans la source : le sélecteur de niveau expose **5 boutons** alors que [`DESIGN.md`](http://DESIGN.md) documente 4 états de maîtrise (`Known` s'ajoute en encre). C'est soit une intention, soit un reste à trancher.