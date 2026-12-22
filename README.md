# Petits Carrés

Un journal « une case par jour » pour Android : une page par sujet, une couleur par réponse,
et un widget pour colorier la journée depuis l'écran d'accueil.

- `data/` : pages, légendes et cases, enregistrées dans un fichier JSON sur le téléphone
- `render/GridPainter.kt` : dessin de la grille, partagé par l'app et le widget
- `ui/` : écrans Compose
- `widget/` : widget et choix de sa page

## Compiler

Il faut un JDK 17+ et le SDK Android 35.

    ./gradlew assembleRelease      # app/build/outputs/apk/release/app-release.apk
    ./gradlew testDebugUnitTest    # tests, et captures d'écran dans app/build/captures

L'APK est signée avec `app/debug.keystore`, versionnée exprès pour que chaque mise à jour
s'installe par-dessus la précédente. Il faudra une clé privée pour publier sur le Play Store.

Police : Plus Jakarta Sans (licence OFL, voir `licenses/`).
