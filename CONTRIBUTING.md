# Contribuer à Gravity People

Merci de votre intérêt ! Quelques règles simples pour garder le projet sain.

## Principes non négociables
- **2D uniquement**, aucun rendu ni caméra 3D.
- **Aucun fichier image, sprite ou pack graphique importé** : tout est dessiné par code (Canvas, Path, vecteurs XML écrits à la main).
- **Pas de son externe** : les effets sont synthétisés dans `core/Synth.kt`.
- Le **cœur du jeu** (`com.gravitypeople.core`) reste du **Kotlin pur** : aucun import `android.*`. C'est ce qui le rend testable sur JVM.

## Mise en place
1. Installer JDK 17 et Android Studio (ou le SDK Android avec `ANDROID_HOME` défini).
2. `git clone` puis `./gradlew test assembleDebug`.

## Flux de travail
1. Créez une branche : `feat/…`, `fix/…`, `docs/…`.
2. Ajoutez ou adaptez des **tests** pour toute modification du cœur (`app/src/test`).
3. Vérifiez : `./gradlew test assembleDebug`.
4. Messages de commit explicites, au format `type(portée): résumé` (ex. `fix(physics): évite le double rebond au sol`).
5. Ouvrez une Pull Request décrivant le comportement observé avant/après ; pour tout ce qui touche au ressenti (équilibre, animations), précisez l'appareil de test.

## Style
- Kotlin officiel (`kotlin.code.style=official`), fonctions courtes, pas d'allocation dans la boucle de jeu (`step`, `build`, `draw`).
- Commentaires utiles : expliquez le *pourquoi*, pas le *quoi*.

## Signaler un bug
Indiquez : modèle d'appareil, version d'Android, étapes, comportement attendu/observé, capture ou vidéo si possible. Ne joignez jamais de clés, mots de passe ou données personnelles.
