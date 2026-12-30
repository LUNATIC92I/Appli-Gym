# Installation, compilation et signature

## Installer l'APK

1. Copier l'APK sur le téléphone (Android 8.0 ou plus récent).
2. L'ouvrir et autoriser l'installation depuis cette source.

La version de démonstration (`com.alquran.app.debug`) et la version finale (`com.alquran.app`) peuvent coexister.

## Compiler

Prérequis : Android Studio récent, JDK 17 ou 21, SDK Android 36. Ouvrir le dossier `android/`, ou :

```
cd android
./gradlew :app:assembleDebug
./gradlew :core:domain:test :core:data:testDebugUnitTest :app:testDebugUnitTest
./gradlew :app:lintDebug
```

## Signer une version finale

Créer une clé, la conserver hors du dépôt et en garder une copie sûre. Une clé perdue empêche toute mise à jour.

```
keytool -genkeypair -keystore alquran.jks -alias alquran -keyalg RSA -keysize 4096 -validity 10000
```

Créer un fichier `keystore.properties` :

```
storeFile=/chemin/vers/alquran.jks
storePassword=...
keyAlias=alquran
keyPassword=...
```

Puis :

```
export ALQURAN_KEYSTORE_PROPERTIES=/chemin/vers/keystore.properties
./gradlew :app:assembleRelease :app:bundleRelease
```

Sans ce fichier, l'APK produit n'est pas signé. L'APK fourni avec cette livraison porte une clé provisoire : il sert aux essais. Google Play demande le fichier AAB signé avec votre propre clé.

## Avant Google Play

- Remplacer la clé provisoire et vérifier le nom de paquet, définitif après la première publication.
- Essayer l'application sur plusieurs téléphones réels.
- Publier une politique de confidentialité et remplir la déclaration de sécurité des données : aucune collecte, position approximative traitée sur l'appareil.
- Justifier l'alarme précise (`SCHEDULE_EXACT_ALARM`) par les rappels de prière.
- Régler les points de licence de `SOURCES.md` et faire relire les textes éditoriaux.
