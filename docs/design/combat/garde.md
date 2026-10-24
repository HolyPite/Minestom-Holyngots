# La Garde (ex-Stabilité) — fiche de design (jalon 1)

> Statut : **VALIDÉ** le 2026-10-13. Valeurs dans `config/combat.json5` (section `garde`), rechargeables avec `/reloadconfig`.

## Intention
La Stabilité existait mais restait **invisible** : personne ne savait qu'elle était là. Pourtant, c'est elle qui donne de la profondeur au combat au corps à corps : un coup lourd, une riposte ou une onde de choc doivent *ouvrir* un ennemi. On la renomme **Garde**. Le principe : **on la lit dans le comportement du mob, pas sur une jauge.**

## Règles
1. **Seuls les mobs ont une Garde** (stat `MAX_STABILITY`, affichée « Garde »). La défense du joueur reste l'esquive : pas de deuxième barre côté joueur.
2. **L'Impact** (stat `STABILITY_BREAK`) use la Garde :
   - frappe au corps à corps : `(Impact de l'arme + Impact de base) × facteur de timing` ;
   - facteur de **charge**, la même que pour les dégâts (barre d'attaque) : sous **50 %** de charge, **aucun Impact** (le spam-clic n'entame jamais la Garde) ; de 50 % à la charge pleine, une montée en courbe (au carré : une frappe à 75 % compte pour ~25 %) ; **×1,5** dans la fenêtre parfaite ; **×1** au-delà ;
   - projectiles et attaques de mobs : l'Impact de l'attaquant, sans facteur ;
   - outils dédiés : *Cercle de Rupture* (onde de choc), *Cercle de Contre-Taille* (riposte).
3. **Lecture dans le comportement**, en plus de la ligne de Garde (point 6) :
   - **50 %** de la Garde entamée : étincelles et un tintement métallique ;
   - **80 %** : le mob **titube**, avec fumée et un grognement sourd ;
   - **100 %** : **garde brisée**, le mob entre en **Brèche**.
4. **La Brèche**, la récompense :
   - le mob est **vraiment immobilisé** pendant **2 s** : il ne marche plus et n'attaque plus (corps à corps, distance, téléphoné) ;
   - il subit **+30 % de dégâts** de toutes les sources ;
   - le retour est fort : bouclier qui se brise, gerbe de particules, mot flottant **« BRÈCHE »**.
5. **Récupération** : la Garde remonte (40/s) après **3 s** sans coup. En sortie de Brèche, elle repart à zéro.
6. **Une ligne de Garde dans l'étiquette** du mob, entre son nom et ses cœurs : `◆◆◆◆◆◆◇◇◇◇ Garde` en jaune, **cachée tant que la Garde est intacte**, affichée dès qu'elle s'use, et **« BRÈCHE »** pendant la Brèche. C'est la même chose pour les boss. *(2026-10-24 : remplace la barre de boss des `MobTag.BOSS`, qu'on confondait avec une barre de vie ; elle était invisible tant que la Garde était pleine, puis apparaissait.)*

## Valeurs (`combat.json5` → `garde`)
`baseImpact` 10 · `minChargeForImpact` 0,5 · `chargeExponent` 2 · `perfectImpactFactor` 1,5 · `sparkRatio` 0,5 · `staggerRatio` 0,8 · `breachMs` 2000 · `breachDamageBonus` 0,3 · `regenDelayMs` 3000 · `regenPerSecond` 40.

## Plus tard (Parking)
- Impact de base différent selon le type d'arme (dague, épée, masse) quand les armes auront un type.
- Attaques spéciales de boss qui « brisent » le joueur (dessinées une par une, pas un compteur caché).
