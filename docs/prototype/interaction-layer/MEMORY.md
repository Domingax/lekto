---
schemaVersion: 1
scope: workspace
updatedAt: "2026-11-28T19:49:54.870Z"
workspaceName: "opencodesign"
---

# Project Memory

## Project Overview
- Lekto — client Android de lecture (anglais/français) présenté comme prototype interactif dans une coque Android.
- Objectif du workspace : injecter de la « vie » et des codes Android authentiques (feedback au tap, transitions, panneaux, tourne de page) dans une interface jusque-là statique.

## Current State
- `App.jsx` (~2910 lignes) est la source de vérité ; `frames/android.jsx` fournit le cadre.
- **La passe accessibilité/mouvement est complète** (mon rapport antérieur était trop pessimiste) : contrat de focus aller/retour avec repli quand la ligne d'origine a disparu, région live `sr-only` branchée sur `announce`, filet de bord au scroll sur les en-têtes, `reduce-motion` global, aucune primitive morte restante.
- Dernière vérification : preview ok, 418 nœuds, 0 erreur console, 0 erreur d'asset, 4 avertissements de layout (cibles < 48 px, contraste non mesurable sur fonds translucides) — avis, pas défauts.
- Code mort `PAGES` supprimé.

## Artifacts
- `App.jsx` — prototype complet (écrans, primitives, styles inline dans `<StyleSheet/>`).
- `frames/android.jsx` — cadre/coque du téléphone (chrome de prototype, pas du produit).
- `DESIGN.md` — baton du design system ; inclut désormais le state layer du mot.
- `docs/design.md` + `ARCHITECTURE.md` / `CONTEXT.md` — langage visuel d'origine et contexte produit.

## Design Direction
- Encre sur papier, trois thèmes (light / dark / sepia / system), couleur de maîtrise pour les niveaux de vocabulaire.
- Mouvement Material : wash d'encre depuis le doigt, enfoncement, relâchement ressort, panneaux qui montent/descendent, écran poussé avec parallaxe.
- Bibliothèque en cartes (bascule Cards / Rows conservée comme option).
- Le chrome autour du téléphone assume d'être du prototype.

## User Feedback
- Demande explicite : plus d'interactivité, surtout sur Android — effet au tap sur les boutons, transitions à l'ouverture/fermeture des panneaux, réaction au tap sur l'écran.
- Suggestion des cards pour la liste des livres.
- Autorisation explicite d'outrepasser `DESIGN.md` si judicieux (overrides consignés dans le baton).
- Reprendre le travail là où il s'est arrêté plutôt que reconstruire.

## Decisions
- Une seule primitive `Pressable` porte tout le feedback tactile (ripple, press-in, lift, haptique).
- Feuille : entrée 380 ms, sortie 240 ms, drag-to-dismiss, scrim cliquable.
- Écran poussé : 300 ms, parallaxe 8 %, couche de base inerte (`useInert`).
- Le lecteur n'anime plus deux fois à l'ouverture (push + slide) — corrigé.
- Les extraits de chaque livre sont réels et cohérents avec leur titre.
- **Le mot du lecteur prend un state layer** (wash d'encre + anneau 2 dp) et non un ripple : le tap doit atterrir sur un mot, pas sur un rectangle. Sa transition 140 ms existait sans règle `:active` pour l'alimenter.
- Méthode de travail : relire `App.jsx` par tranches de 30–40 lignes ; les relectures larges reviennent tronquées et faisaient caler la passe.

## Open Questions
- Faut-il conserver la vue « rows » à terme, ou les cards deviennent-elles l'unique liste ?
- `reduce-motion` neutralise tout (y compris le wash) — faut-il en préserver une part ?

## Next Steps
- Arbitrer les 4 avertissements de layout : cibles tactiles < 48 px (nav, chips) et contraste sur fonds translucides — décider lesquels sont de vrais défauts.
- Décider du sort de la vue « rows » et purger l'option si elle n'est pas retenue.
- Vérifier en preview le state layer du mot au tap (dark + sepia), Escape sur la feuille, et le retour de focus après pop.
- Rappel de lecture : les captures attrapent les animations en cours — utiliser le chemin « Reduced » pour voir l'état posé.

## Promotion Candidates For DESIGN.md
- Durées et courbes du système de mouvement (sheet in/out, push écran, page turn, pop de pastille).
- Comportement du `Pressable` (wash d'encre, press-in, lift conditionnel, haptique).
- State layer du mot interactif (wash + anneau) distingué du ripple de bouton.
- Sémantique du focus lors d'un push/pop et rôle de la région live.
- Code visuel du scroll-edge hairline sur les en-têtes.
- Politique de mouvement réduit (ce qui est neutralisé, ce qui reste).

## Recent History
- 2026-11-28 — Reprise : cartographie de `App.jsx`, 3 edits appliqués, puis blocage (ancrages manqués, lectures tronquées).
- 2026-11-28 — Diagnostic : la passe a11y/mouvement était déjà en place. Vraie cause du blocage = relectures larges tronquées → travail par tranches courtes.
- 2026-11-28 — Ajout du state layer au mot, suppression de `PAGES`, consignation dans `DESIGN.md`, preview ok (0 erreur console), lecteur plein cadre confirmé via Reduced.