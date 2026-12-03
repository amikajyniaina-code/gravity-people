# Architecture

## Principe

`core/` ne dépend pas d'Android : tout ce qui est logique de jeu (physique, équilibre, comportements, animation, mappage du capteur, synthèse sonore) se teste sur JVM avec `./gradlew test`. `android/` ne fait que brancher le matériel (capteur, écran, son) sur ce cœur.

Flux d'une image : `SensorGravitySource` → passe-bas (`LowPass3`) → `TiltMapper` → `GravityField.setTarget` → `PhysicsWorld.step` (×N à 1/120 s) → `EventQueue` (sons, particules) → `CharacterAnimator.build` → `CharacterRenderer.draw`.

## Repère et conventions

x vers la droite, y vers le bas (écran). `up = −gravité`, `tan = rot90(up)`. Les angles du corps (`phi`) sont relatifs à `up`, positifs vers `tan`. Dans le repère local d'un personnage : `lx` vers l'avant, `ly` vers le haut, angle `θ = 0` = pendre vers le bas.

## Physique

Chaque personnage est un corps *position seule* représenté par 4 cercles alignés sur son axe (pieds, bassin, torse, tête), plus un **pendule inversé** (`phi`, `omega`) pour l'équilibre.

- **Rotation de la gravité** : quand `up` tourne de δ, `phi` est décalé de −δ (le corps ne suit pas instantanément). Le contrôleur (ressort-amortisseur à couple saturé) doit le rattraper ; une rotation lente est absorbée, une rotation rapide fait trébucher ou tomber.
- **Perturbations** : variation de vitesse tangentielle du bassin au contact (chocs, freinage, atterrissages) → impulsion sur `omega` ; bruit proportionnel à la maladresse ; trébuchements spontanés.
- **Frottement de Coulomb** à partir de l'impulsion normale de contact ; frottement réduit quand le personnage marche.
- **Collisions** : cercle/boîte et cercle/cercle, 3 itérations par pas, restitution légère.

## États

`IDLE / WALK / RUN / GREET` (debout) → `STUMBLE` (rattrapage : pas dans le sens de la chute, couple ×1,3) → `FALLING` (effondrement) → `LYING` (aligné sur la surface de contact) → `GETUP` (interpolation cinématique en 3 phases : mains au sol, genoux repliés, redressement) → `IDLE`. `AIR` couvre les sauts et chutes libres. Le relevé n'est possible que si la pente est inférieure à ~37° ; sinon le personnage reste au sol et glisse.

## Comportements (`Brain`)

Les décisions produisent des *intentions* (direction, course, saut) à ~15 Hz par personnage ; la physique tranche. Capteurs : sondes devant (genou, bassin, tête) pour les obstacles et les marches sautables, sonde sous les pieds pour les bords, voisins devant pour saluer/éviter/sauter. Les traits de `Personality` modulent chaque choix.

## Animation (`CharacterAnimator`)

Pose calculée à chaque image à partir de l'état : jambes par IK 2 os vers des cibles de pas, bras en cinématique directe puis IK si la main est plaquée, torse/tête en lean. Pieds et mains sont projetés sur le plan de contact (point + normale) : le personnage ne s'enfonce pas dans le sol, même incliné.

## Capteur (`TiltMapper`)

Valeurs brutes (force spécifique) → `roll` (bord droit vers le bas) et `pitch` (rotation autour de x) relatifs à la position neutre calibrée → zone morte → gravité écran `(sin(roll·k), cos(roll·k)·cos(pitch·k′))`, normalisée ; l'intensité décroît quand la composante dans le plan est faible (téléphone à plat). La rotation d'affichage est compensée dans `SensorGravitySource`.

## Limites connues

Décor en rectangles alignés ; extrémités du corps non collisionnantes ; pas de pivot physique exact autour des pieds pendant la chute (la chute est une interpolation pendulaire, pas un ragdoll complet).
