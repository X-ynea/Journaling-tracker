# Petits Carrés

Un journal « une case par jour » pour Android : une page par sujet, une couleur par réponse,
et un widget pour colorier la journée depuis l'écran d'accueil. Un second onglet suit les habitudes :
une grille par habitude, une case coloriée si c'est fait, rien si ça ne l'est pas.

- `data/` : pages, légendes et cases, enregistrées dans un fichier JSON sur le téléphone
- `render/GridPainter.kt` : dessin de la grille, partagé par l'app et le widget
- `ui/` : écrans Compose
- `reminder/` : rappels quotidiens, un pour le journal et un pour les habitudes (alarme exacte ; à justifier auprès de Google pour le Play Store)
- `widget/` : widget et choix de sa page

## Compiler

Il faut un JDK 17+ et le SDK Android 35.

    ./gradlew assembleRelease      # app/build/outputs/apk/release/app-release.apk
    ./gradlew testDebugUnitTest    # tests, et captures d'écran dans app/build/captures

L'APK est signée avec `app/debug.keystore`, versionnée exprès pour que chaque mise à jour
s'installe par-dessus la précédente. Il faudra une clé privée pour publier sur le Play Store.

## Publier une version

1. Augmenter `versionCode` et `versionName` dans `app/build.gradle.kts`.
2. Mettre à jour `RELEASE_NOTES.md`.
3. Pousser sur la branche par défaut : `.github/workflows/release.yml` teste, compile et publie.

Pour signer avec une clé privée, ajouter les secrets de dépôt `SIGNING_KEYSTORE_BASE64`
(keystore PKCS12, alias `release`, encodé en base64) et `SIGNING_PASSWORD`. Attention : changer
de clé oblige à désinstaller l'app, ce qui efface le journal.

Police : Lora (licence OFL, voir `licenses/`).
