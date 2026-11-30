---
version: alpha
name: Lekto — maquette Catalogue
---

## Overview

Maquette web de la vue **Catalogue** de Lekto (issue #357), montrée dans une coque
Android et dans la coque bureau à rail. Le langage visuel suit `docs/design.md` du
dépôt : une seule encre et un papier chaud, trois papiers, **aucune couleur
d'accent**. L'identité de l'écran vient du titre serif, des chips à encre pleine, de
l'étagère de couvertures dérivées et du rythme des lignes de téléchargement.

Révision en cours : la ligne porte une **couverture** et devient la cible unique ; un
tap ouvre la **quatrième de couverture**, où le téléchargement quitte le bord droit de
la ligne pour la barre d'action du détail. La fiche porte un **synopsis** — le
paragraphe qu'un lecteur s'attend à trouver au dos du livre — et non une promesse
produit. Les faits du catalogue passent après le texte, le crédit de source ferme la
page.

Fichiers : `App.jsx` (composant `App`, tokens `THEMES`, catalogue `BOOKS`, styles dans
la constante `CSS`). Le reste du dépôt n'est pas modifié.

Révision #2 : la barre d'action ne porte plus aucune phrase — le bouton de
téléchargement est seul et centré, sans promesse produit. Les filets qui séparent deux
livres se règlent sur le contenu et non sur l'écran, et les chips de langue reprennent
exactement celles de la vue vocabulaire (rayon 8 dp, pastille de la langue, encre pleine
sur la chip active).

Révision #3 : la barre d'action tient sur **un seul axe centré**. Le bouton plein, l'en-tête
et la piste de progression, `Cancel`, la paire d'échec `Retry` / `Dismiss` et la rangée de fin
partagent la même colonne centrée. Le centrage appartient au conteneur `.action`
(`display: flex; flex-direction: column; align-items: center`), jamais à une marge
ajoutée par état : une action nouvelle hérite de l'axe. Le bloc d'échec garde sa largeur
de 340 px — la même que la piste — centré dans la barre, son texte aligné à gauche et ses
actions au centre.

## Surfaces et tokens

| Token | Clair | Sépia | Nuit |
| --- | --- | --- | --- |
| `--paper` | `#FAF7F2` | `#F6ECD8` | `#15130F` |
| `--surface` (champ de recherche) | `#F3EEE6` | `#EFE3C9` | `#1F1C17` |
| `--ink` | `#1C1A17` | `#3B2F1E` | `#E8E2D8` |
| `--muted` | `#6B6357` | `#6B5B41` | `#9A9083` |
| `--sep` (bordure, piste de règle) | `#D6CCBC` | `#D8C7A6` | `#3A342B` |
| `--hairline` (séparateur de ligne) | encre 10 % | encre 13 % | encre 13 % |
| `--red` (échec) | `#B3261E` | `#8C2F22` | `#F2B8B5` |

Lavis dérivés de l'encre : `--wash` 5,5 %, `--hover-wash` 5,5–7 %,
`--selected-wash` 12–16 %. Sur la coque bureau, la ligne courante utilise
`--hover-wash` et l'encre pleine, pas de pastille. Le fond de planche est neutre
(`#EDE9E2`, variante `#FAF7F2`), jamais un quatrième papier de lecture.

Teintes de couverture : exception documentée du §2.4 (la vignette de la Library porte
déjà la couleur de la langue). Valeurs : English `#4C6B8A`, Italian `#7A5F7A`,
French `#8A5A44`, Spanish `#9A7B33`, German `#5F7A5A`. Le champ est cette teinte
composée sur `--paper` — 24 % (clair), 27 % (sépia), 34 % (nuit) —, le dos à 80 % en
clair et sépia, **62 % la nuit** pour que la teinte ne s'allume pas sur le papier
noir. Le code à deux lettres reste le signal ; la couleur ne porte jamais
d'information seule. La variante « Encre » remplace la teinte par `--wash`.

## Typographie

- Serif (titres, couvertures, synopsis) : pile locale `ui-serif, "Iowan Old Style",
  "Palatino Linotype", Palatino, "Book Antiqua", Georgia, serif`. Aucune police
  distante.
- Sans (interface) : `ui-sans-serif, system-ui, -apple-system, "Segoe UI", Roboto,
  Helvetica, Arial, sans-serif`.
- Échelle : planche 42 px, titre d'écran 27 px (30 px bureau), titre de fiche 23 px
  (27 px bureau), titre de ligne 15,5 px (16,5 px bureau), auteur 11,5 px,
  meta 10,5 px. Capitales espacées à 0,12–0,16 em pour les libellés (`dt`, eyebrow,
  refs de notes).
- **Synopsis** : serif, 15 px / 1,62 (15,5 px bureau), mesure 46 caractères
  (54 bureau), encre pleine, `text-wrap: pretty`, lettrine `::first-letter` à 2,7 em
  posée par CSS — le texte reste une seule chaîne pour les lecteurs d'écran et la
  recherche.

## Composants

- `Cover` — champ teinté, dos, titre serif centré (4 lignes max), code à deux
  lettres en bas. `width` : 48 px (ligne téléphone), 52 px (ligne bureau), 132 px
  (fiche téléphone), 180 px (fiche bureau). Posée sur `.shelf` avec filet de 1 px.
- `Row` — une seule cible (`button` plein cadre). Couverture, titre, auteur, meta
  « langue · état », puis statut à droite. Statut = coche (15 px), pourcentage
  tabulaire, ou point rouge de 7 px ; jamais d'icône de téléchargement. Règle de
  progression 3 px en bas de ligne. Filet de séparation réglé sur le contenu — il part
  du bord de la couverture et s'arrête au bord du statut, jamais d'un bord d'écran à
  l'autre — et lavis de survol débordant de 10 dp le contenu, coins de 8 dp (§8).
- `Synopsis` — paragraphe de quatrième de couverture ; `data-lead="dropcap|plain"`.
- `ActionBar` — quatre états sur **un seul axe centré** (`.action` est une colonne
  `align-items: center` ; aucun état ne rajoute de marge de rattrapage) : `idle` (bouton
  plein encre « Download », 176 px mini sur téléphone, aucune phrase d'accompagnement),
  `downloading` (libellé et pourcentage tabulaire sur une ligne de 340 px, piste de 3 px
  `role="progressbar"`, Cancel), `done` (coche encre + « In your library » + retour au
  catalogue), `failed` (bloc bordé `--red` de 340 px centré, texte à gauche, `Retry` plein
  et `Dismiss` en texte souligné **centrés** sous lui).
- `Chip` — parité avec les chips de niveau de la vue vocabulaire : rayon 8 dp,
    `min-height` 32 px, pastille de la langue (7 px) devant le nom, encre pleine derrière
    la chip active et pastille cerclée de papier. Téléphone : une seule ligne qui défile.
    Bureau : les chips passent à la ligne.
- `FactList` — `dl` de trois faits (source, licence, langue), filet supérieur,
  colonnes `auto-fit minmax(104px, 1fr)` ; suit le synopsis.
- `Segmented` — contrôle de planche, encre pleine sur l'option active.

## Composition de la quatrième de couverture

Ordre imposé sur la fiche : retour → couverture sur son filet → titre serif → auteur ·
langue → **synopsis** → faits → crédit → barre d'action fixe. Le synopsis est le seul
bloc de texte long : il prend la place, les faits restent en capitales courtes et le
crédit en 11 px. Bureau : grille `180px | 1fr`, écart 32 px ; téléphone : colonne,
couverture alignée à gauche.

## Contrôles de la planche

Les valeurs par défaut vivent dans `TWEAK_DEFAULTS` (`/*EDITMODE-…*/`) et sont
reprises à l'identique par les contrôles, sinon « Réinitialiser » ment.

| Contrôle | Clé | Valeurs |
| --- | --- | --- |
| Papier | `ctrl-theme` | Clair / Sépia / Nuit |
| Format | `ctrl-lane` | Les deux / Téléphone / Bureau |
| Couvertures | `ctrl-tone` | Teinte / Encre |
| Synopsis | `ctrl-synopsis` | Lettrine / Plein |
| Notes | `ctrl-notes` | Visibles / Masquées |
| — | `reset` | rétablit papiers, format, filtres, téléchargements |

`TWEAK_DEFAULTS` : `canvasTone studio`, `density 1`,
`notes true`, `coverTone hue`, `synopsisLead dropcap`. L'accent reste l'encre : aucune
teinte d'accent n'est introduite.

## Données et états de démonstration

`BOOKS` reprend quatorze entrées du catalogue embarqué (domaine public) avec source
et licence (CC0 pour Standard Ebooks, CC BY-NC-SA pour Liber Liber) — deux licences
cohabitent, la fiche le dit. Les synopsis sont **rédigés pour la maquette** : ils
résument l'œuvre, ne la citent pas et ne portent aucun jugement. `catalogue.json` ne
transporte pas encore de champ `description` : à remplacer dès que le pipeline
l'exporte (`docs/dictionary-pipeline.md`).

États amorcés pour la revue : `cuore` déjà dans la bibliothèque, `frankenstein` en
échec, `pride` en cours (le téléchargement reprend réellement au montage). Les
téléchargements sont **simulés en mémoire** : rien n'est écrit dans un Vault, rien
n'est envoyé, un rechargement repart des états amorcés.

## Accessibilité

Cible unique par ligne avec `aria-label` complet (titre, auteur, langue, état) ;
`aria-pressed` sur les chips ; `progressbar` avec `aria-valuenow` ; annonces
`aria-live="polite"` pour démarrage, échec, annulation et arrivée dans la
bibliothèque ; Échap ferme la fiche et rend le focus à la ligne d'origine ; contour
de focus 2 px en encre partout ; `prefers-reduced-motion` coupe l'animation de fiche
et les transitions de règle.

## En attente / à trancher

1. Champ `description` (ou `blurb`) dans `catalogue.json` — blocage réel pour le
   synopsis ; les textes actuels sont des résumés de démonstration.
2. Exception couleur §2.4 : quatre couvertures teintées par langue à valider en revue
   (variante « Encre » prête à montrer l'alternative sobre).
3. Chips de langue : la planche n'affiche qu'English et Italiano, les deux langues du
   jeu de démonstration ; la Library en montre cinq.
4. Lecteur : l'état `done` renvoie au catalogue, pas à la lecture ; la portée de
     la maquette est dite par la légende de la planche, pas par la barre d'action.
   Aucun bouton « Read » n'est ajouté tant que le lecteur n'est pas dessiné.
5. Libellés définitifs des états (`Not downloaded` / `Downloading` / `Downloaded` /
   `Failed`) : anglais d'interface à aligner sur les chaînes Android.

## Journal des révisions

- **v1** — catalogue en lignes texte, téléchargement au bord droit (icône + libellé).
- **v2** — couvertures dérivées, ligne = cible unique, téléchargement déplacé dans la
  barre d'action de la quatrième de couverture ; états amorcés pour la revue.
- **v3** — la fiche porte un **synopsis** de quatrième de couverture (serif, mesure
  46 caractères, lettrine CSS) à la place de la promesse produit ; faits du catalogue
  déplacés après le texte ; contrôle « Synopsis » ; synopsis rédigés pour les
  quatorze entrées ; notes et attentes mises à jour.
- **v4** — phrases de promesse retirées de la barre d'action, bouton « Download »
  centré, filets de ligne réglés sur le contenu (et plus sur l'écran), chips de langue
  alignées sur celles de la vue vocabulaire (8 dp, pastille, encre pleine).


## Amendement — en-tête de fiche

Révision demandée en revue : sur le téléphone, le **titre, l'auteur et la langue**
passent **à droite de la couverture**, au lieu d'être empilés sous elle. La bande de
couverture devient une bande de métadonnées : l'en-tête tient en trois lignes et la
fiche se lit sans défiler sur 360 × 784 ; le synopsis reprend ensuite la largeur pleine.

- Grille de la fiche : `.detail-sheet { grid-template-columns: auto minmax(0, 1fr) }`,
  `.detail-meta` en colonne 2 ligne 1, `.detail-text` en `grid-column: 1 / -1` ligne 2.
- Bureau : la couverture reste en colonne et s'étend sur deux lignes de grille
  (`grid-row: 1 / span 2`) ; le texte garde sa colonne.

| Élément | Téléphone | Bureau |
| --- | --- | --- |
| Couverture de la fiche | 104 px de large (156 px de haut) | 180 px |
| `.detail-title` | 20 px / 1,16, serif 700, `text-wrap: balance` | 27 px |
| `.detail-author` | 12,5 px, encre à 78 % | idem |
| `.detail-langline` | 9,5 px capitales espacées, code langue en encre pleine | idem |
| Faits du catalogue | `Source` et `Licence` — la langue est montée dans l'en-tête | idem |

Les valeurs ci-dessus remplacent celles du tableau de typographie plus haut, écrites pour
l'empilement couverture / métadonnées : la bande partagée impose une couverture plus
étroite (104 px) et un titre plus petit (20 px) pour tenir à droite.

Composants : `DetailView` sépare désormais `.detail-meta` (titre, auteur, langue) de
`.detail-text` (synopsis, faits, crédit). `authorOf(book)` remplace la lecture directe de
`book.author` et écrit `Author unknown` quand la notice n'a pas d'auteur (Beowulf), au
lieu de laisser un blanc. Le libellé de langue de la barre de fiche est retiré : la
langue vit dans l'en-tête, une seule fois.

### En attente (complété)

- `catalogue.json` ne porte toujours pas de champ `description` : les synopses restent
  des résumés de démonstration, à remplacer par la sortie du pipeline.
- Une notice sans auteur (`Beowulf`, `author: null`) n'est pas un cas tranché côté
  données : `Author unknown` est une décision de rendu de la maquette, à confirmer.
- Un nom long (`Charlotte Perkins Gilman`) prend deux lignes à droite d'une couverture
  de 104 px : la fiche reste sans défilement, mais c'est la limite de cette bande.


## Amendement — phrases retirées, filets réglés sur le contenu, bouton centré

Quatre corrections de revue, toutes dans `App.jsx` :

1. **Aucune phrase sous l'action.** « Lands in your Vault. Nothing leaves the device. »
   et « Reading opens in the reader view — outside this mockup. » sont supprimés, ainsi
   que la règle `.action-note`. Une fiche de livre raconte le livre ; une promesse
   produit n'y a pas sa place (§7.9, « no tagline »).
2. **Bouton centré.** `.action-row` passe en `justify-content: center` ; le bouton plein
   encre garde 176 px de large au minimum sur téléphone et reste seul dans la barre.
   L'état `done` centre aussi la paire coche + retour.
3. **Filets inset au contenu.** La marge de 20 px (32 px bureau) quitte `.row-hit` pour
   `.shelf-list` ; le filet devient un `::after` en `left: 0; right: 0` de la ligne, donc
   du bord de la couverture au bord du statut, jamais d'un bord d'écran à l'autre. Le
   lavis de survol déborde de 10 dp le contenu (`width: calc(100% + 20px)`, `margin: 0
   -10px`) avec 8 dp de rayon, comme §8. `.row:not(:last-child)::after` : la dernière
   ligne ne ferme pas la liste. La règle de 3 px de progression suit le même bord
   (`left: 0; right: 0`).
4. **Chips de langue = chips de niveau.** Rayon 8 dp (et non plus 999 px), corps 12 px,
   `min-height` 32 px, pastille de la langue à 7 px devant le nom, pastille cerclée de
   papier sur la chip active. Sur Android la rangée tient sur une ligne et défile
   (`overflow-x`), la chip coupée disant qu'elle défile ; à la souris, elle passe à la
   ligne. Les teintes viennent de `LANGS[].hue`, interpolées dans la feuille de style.

Vérifié en preview : liste claire et nuit, fiche téléphone (bouton centré), fiche bureau
(état `done`), filtre de langue, recherche à un seul résultat (aucun filet après la
dernière ligne), ouverture et retour par Échap.

### En attente (complété)

- Le libellé « Download » reste en anglais d'interface, comme les états de ligne.
- La pastille des chips réutilise la teinte de la langue : même exception §2.4 que les
  couvertures, donc à trancher avec elle (contrôle « Couvertures : Teinte / Encre »).
- Les chips ne défilent pas encore : la planche n'expose que deux langues. À revoir
  si le catalogue s'ouvre à d'autres langues.

## Amendement — l'échec se centre sur l'axe de la barre

`Retry` et `Dismiss` ne se centrent pas « aussi » par une marge propre à l'échec : le
centrage est un comportement du conteneur, pour que toute action future en hérite.

- `.action` devient `display: flex; flex-direction: column; align-items: center` : le
  bouton plein, l'en-tête + piste, `Cancel`, le bloc d'échec et la rangée de fin partagent
  le même axe, sur les deux coques et les trois papiers.
- `.action-row` et `.fail-actions` passent en `justify-content: center`.
- `.action-col`, `.action-head`, `.progress-track` et `.fail` sont plafonnés à 340 px et
  centrés (`margin-inline: auto`) : la piste, l'en-tête, le bloc d'échec et le bouton se
  répondent d'aplomb.
- Dans le bloc d'échec, seul le texte reste à gauche (`.fail-text { align-self: stretch;
  text-align: left }`) : un paragraphe d'erreur centré se lit mal. `Retry` reste le bouton
  plein en `--red`, `Dismiss` le texte souligné, tous deux sur l'axe.

Vérifié en preview : fiche Frankenstein en échec sur téléphone et sur bureau, `Retry`
centré puis progression, `Dismiss` ramenant le bouton plein centré, état `downloading`
(progression et `Cancel` centrés) et état `done`.

- Sur téléphone, le bloc d'échec mesure 320 px (la largeur du contenu) et non 340 : le
  `max-width` le laisse se poser sur la largeur réelle de la barre.
- Deux avis de mise en page apparaissent dans la première seconde du téléchargement
  (piste à 2 %, remplissage de 6 px) et seulement là : les états `idle`, `done`, `failed`
  et un téléchargement à 34 % n'en produisent aucun. Le remplissage fait 3 px de haut par
  §7.9 ; l'avis vise donc la forme de l'indicateur, pas le centrage. À trancher côté Compose
  (envelopper la règle de 3 dp dans une zone de 24 dp sans épaissir le trait).

### En attente

- Le centrage est dupliqué à la main dans la future barre d'action Compose : côté Kotlin,
  cette règle doit vivre dans une primitive partagée (`ui/FilledAction.kt` +
  l'alignement de la barre), pas en padding par écran. La maquette ne peut que montrer le
  comportement visé.

  quand le catalogue en offrira trois ou plus.
