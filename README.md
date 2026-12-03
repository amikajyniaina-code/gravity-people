# GRAVITY PEOPLE

> Un petit monde vivant dessiné sur une feuille de papier. **Votre téléphone est la manette** : inclinez-le, la gravité tourne, et de minuscules bonhommes articulés trébuchent, tombent, roulent… puis se relèvent.

Jeu Android 2D en Kotlin. **Tout est dessiné et synthétisé par code** : aucune image, aucun sprite, aucun fichier audio importé.

![Statut](https://img.shields.io/badge/version-0.1.0--prototype-orange) ![Android](https://img.shields.io/badge/Android-7.0%2B%20(API%2024)-green) ![Licence](https://img.shields.io/badge/licence-MIT-blue)

## Concept

Cinq personnages colorés vivent sur une feuille quadrillée. Ils marchent, s'arrêtent, se retournent, se saluent, sautent par-dessus un camarade tombé. Vous ne les commandez pas : vous **inclinez le téléphone** et la gravité change progressivement. Ceux qui perdent l'équilibre agitent les bras, font quelques pas maladroits, puis tombent, posent les mains au sol, ramènent les jambes et se redressent.

L'objectif du jeu, à terme, est de guider cette petite population à travers des labyrinthes (voir la feuille de route). **Priorité du projet : la qualité et le naturel des personnages**, pas le nombre de niveaux.

## État du prototype (0.1.0)

Ce que contient réellement cette version :

| Fonction | État |
|---|---|
| Personnages articulés 2D (tête, torse, 2 bras, 2 jambes, expressions) | ✅ implémenté |
| Marche, course, saut, trébuchement, chute, sol, relevé en 3 phases | ✅ implémenté |
| Équilibre physique (pendule inversé) perturbé par la rotation de la gravité | ✅ implémenté, testé |
| Collisions personnage/décor et personnage/personnage | ✅ implémenté, testé |
| Comportements autonomes + 5 personnalités | ✅ implémenté, testé |
| Accéléromètre réel, filtre, zone morte, calibration, sensibilité | ✅ logique testée ; ⚠️ ressenti à valider sur appareil |
| Sons synthétisés par code | ✅ génération testée ; ⚠️ lecture à valider sur appareil |
| Niveaux/labyrinthes, objectif, score, menus, sauvegarde de progression | ⏳ à venir (0.3.0) |

> **Transparence sur la vérification.** Le cœur du jeu (`core/`, Kotlin pur) est couvert par des tests JVM qui passent. La couche Android (`android/` : Canvas, capteur, SoundPool, thread de rendu) a été écrite avec soin mais **n'a pas encore été compilée contre le SDK Android ni testée sur un téléphone** par son auteur. Le workflow GitHub Actions (`./gradlew test assembleDebug`) est le premier vrai juge : si la compilation échoue, ouvrez une issue avec le log.

## Caractéristiques techniques

- Kotlin, **aucune dépendance d'exécution** (SDK Android + stdlib uniquement), Android 7.0+ (API 24), portrait.
- Boucle de jeu à **pas physique fixe de 1/120 s**, rendu plafonné à 60 i/s, aucune allocation dans la boucle.
- Physique 2D maison (pas de Box2D) : 4 cercles le long du corps + pendule inversé ; mesuré à ~85 µs/pas pour 40 personnages sur JVM de bureau.
- Animation procédurale : cycle de marche, IK à 2 os pour jambes et bras, plaquage des pieds et des mains sur le plan de contact (y compris sur sol incliné).
- Capteur : accéléromètre brut → passe-bas → mappeur roll/pitch relatif à la position neutre calibrée → gravité lissée (vitesse angulaire limitée).
- Économie de batterie : capteurs et thread arrêtés dès que l'app passe en arrière-plan.

## Prérequis

- **JDK 17**
- **Android SDK** (plateforme 34 + build-tools) — le plus simple : installer [Android Studio](https://developer.android.com/studio)
- Un téléphone Android 7.0+ avec accéléromètre (ou un émulateur : le jeu bascule alors sur un contrôle tactile)

## Installation et compilation

```bash
git clone <URL_DE_VOTRE_DEPOT> gravity-people
cd gravity-people

./gradlew assembleDebug        # compile l'APK debug
./gradlew test                 # tests unitaires JVM
./gradlew connectedAndroidTest # tests instrumentés (appareil/émulateur connecté)
```

L'APK debug est produit dans : `app/build/outputs/apk/debug/app-debug.apk`

Installation sur un téléphone (débogage USB activé) :

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Si Gradle ne trouve pas le SDK, créez `local.properties` (fichier local, ignoré par Git) :
`sdk.dir=/chemin/vers/Android/Sdk`

## Ouvrir dans Android Studio

*File ▸ Open…* et choisissez le dossier du projet ; laissez la synchronisation Gradle se terminer, puis lancez la configuration **app**.

## Comment jouer (prototype)

- **Inclinez** le téléphone à gauche/droite : la gravité tourne. Inclinez vers l'avant/l'arrière : la gravité verticale diminue, puis s'inverse si vous allez assez loin.
- **Touchez** un personnage pour le pousser.
- Barre du haut : ↺ recommencer · ＋ ajouter un personnage · ⌖ **calibrer** (tenez le téléphone dans votre position de jeu confortable, puis touchez) · ♪ son · ▮▮▮ sensibilité (70 / 100 / 140 %).
- Sans accéléromètre : faites glisser le doigt depuis le centre de l'écran pour choisir la direction de la gravité.
- La boussole en bas à droite montre la gravité courante.

## Architecture

```
gravity-people/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── res/                      # strings, thème, icône vectorielle écrite à la main
│       │   └── java/com/gravitypeople/
│       │       ├── core/                 # Kotlin PUR (testable sur JVM, aucun import android.*)
│       │       │   ├── PhysicsWorld.kt   # intégration, collisions, équilibre, machine à états
│       │       │   ├── Brain.kt          # comportements autonomes
│       │       │   ├── Animator.kt       # squelette procédural, IK, plaquage au sol
│       │       │   ├── Character.kt      # état, personnalités, dimensions
│       │       │   ├── GravityField.kt   # gravité lissée + file d'événements
│       │       │   ├── TiltMapper.kt     # accéléromètre → gravité écran, filtre, calibration
│       │       │   ├── Level.kt          # décor (boîtes) et bac à sable
│       │       │   ├── Synth.kt          # effets sonores synthétisés + encodeur WAV
│       │       │   └── MathUtil.kt       # maths, RNG déterministe
│       │       └── android/              # couche plateforme
│       │           ├── MainActivity.kt, GameView.kt   # fenêtre, thread de jeu
│       │           ├── GameEngine.kt                  # orchestration capteur→physique→rendu
│       │           ├── CharacterRenderer.kt, WorldRenderer.kt, Hud.kt, Particles.kt
│       │           └── SensorGravitySource.kt, SoundManager.kt, Settings.kt
│       ├── test/       # tests JVM du cœur
│       └── androidTest/# test instrumenté de fumée
├── docs/               # ARCHITECTURE.md, captures d'écran
├── .github/workflows/android.yml
├── CHANGELOG.md · CONTRIBUTING.md · LICENSE
└── gradlew, gradle/    # wrapper Gradle 8.9
```

Détails de conception : [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## Captures d'écran et démonstrations

*À ajouter* — déposez vos images dans `docs/screenshots/` et référencez-les ici :

```markdown
![Marche](docs/screenshots/marche.png)
![Chute](docs/screenshots/chute.png)
```

## Feuille de route

- **0.1.0** — prototype fonctionnel *(cette version)*
- **0.2.0** — amélioration des animations et de la physique (pivot de chute, collisions des extrémités)
- **0.3.0** — premiers niveaux complets (labyrinthes, zone d'arrivée, score, menus, sauvegarde)
- **1.0.0** — première version stable

Ces jalons sont indicatifs.

## Contribuer

Voir [CONTRIBUTING.md](CONTRIBUTING.md). Licence : [MIT](LICENSE).
