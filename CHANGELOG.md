# Changelog

Format inspiré de [Keep a Changelog](https://keepachangelog.com/fr/1.1.0/), versionnage [SemVer](https://semver.org/lang/fr/).

## [0.1.0] - Prototype

### Ajouté
- Cinq personnages 2D articulés, dessinés intégralement par code (Canvas/Path), sans aucune image.
- Squelette procédural : marche, course, saut, trébuchement, chute (sur le ventre ou le dos), sol, relevé en trois phases.
- Équilibre par pendule inversé : une rotation rapide de la gravité déséquilibre réellement les personnages.
- Physique 2D maison : gravité dynamique à direction lissée, inertie, frottements, rebonds légers, collisions personnage/décor et personnage/personnage.
- Comportements autonomes : pauses, demi-tours, évitement des bords, saut d'obstacles bas, saut par-dessus un camarade tombé, salutations, réactions de surprise.
- Personnalités (vitesse, agilité, maladresse, prudence, sociabilité, impulsivité, lenteur de récupération).
- Contrôle par l'accéléromètre réel : filtre passe-bas, zone morte, calibration, sensibilité à trois niveaux, repli tactile sans capteur.
- Sons synthétisés par code (pas, chute, choc, saut, relevé, salut) avec option muet.
- Bac à sable : sol, marches, obstacles, plateformes, murs.
- Boutons : recommencer, ajouter un personnage (jusqu'à 40), calibrer, son, sensibilité ; boussole de gravité.
- Tests unitaires du cœur (maths, capteur, gravité, physique, squelette, synthèse sonore), tests instrumentés (fumée).
- CI GitHub Actions : tests, APK debug en artefact.

### Limites connues
- Pas encore de niveaux, de menus, de score ni de sauvegarde de progression (prévus en 0.3.0).
- Collisions du décor : rectangles alignés sur les axes uniquement.
- Les extrémités du corps (pieds, tête) ne sont pas des collisionneurs : un corps couché peut légèrement mordre un mur.
