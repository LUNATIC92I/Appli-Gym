# Installation

## Installer l'APK

1. Copier l'APK sur le téléphone et l'ouvrir.
2. Android demande l'autorisation d'installer depuis cette source : l'accorder.
3. Créer un profil, ou ouvrir le profil de démonstration.

Android 8.0 au minimum.

## Ouvrir le projet

Ouvrir le dossier `android/` dans Android Studio. JDK 17 ou plus récent, SDK Android 36.

```
./gradlew :app:assembleDebug
./gradlew :core:domain:test :core:data:testDebugUnitTest :app:testDebugUnitTest
./gradlew :app:lintRelease
./gradlew :app:assembleRelease
```

Les captures d'écran des tests sont écrites dans `app/build/shots`.

## Signature

Créer `android/keystore.properties`, ignoré par Git, ou indiquer un fichier par la variable `BANAYE_KEYSTORE_PROPERTIES` :

```
storeFile=/chemin/vers/cle.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Conserver la clé en lieu sûr : sans elle, aucune mise à jour ne peut remplacer une version déjà installée.
