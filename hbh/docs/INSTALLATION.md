# Installation et construction

## Installer l'application sur un téléphone

Android 8.0 ou plus récent. Copier `app-release.apk` sur le téléphone, l'ouvrir et autoriser l'installation depuis cette source. Un APK construit sans adresse de serveur fonctionne hors ligne ; le compte, l'assistant et les certificats y sont annoncés comme non configurés.

## Construire

Il faut le JDK 21 et le SDK Android 36. Android Studio ouvre le dossier `android/`.

    cd android
    ./gradlew :app:assembleDebug
    ./gradlew :app:assembleRelease :app:bundleRelease -PhbhApiUrl=https://api.votre-domaine/

L'adresse doit utiliser HTTPS et se terminer par une barre oblique. Seule exception, `http://10.0.2.2:8080/` pour l'émulateur en version de test.

## Clé de signature

Créer la clé une seule fois, hors du dépôt, et en garder deux copies protégées. Sans elle, une application installée ne peut plus être mise à jour.

    keytool -genkeypair -keystore hbh.jks -alias hbh -keyalg RSA -keysize 4096 -validity 10000

Créer un fichier `keystore.properties` avec `storeFile`, `storePassword`, `keyAlias` et `keyPassword`, puis indiquer son chemin :

    export HBH_KEYSTORE_PROPERTIES=/chemin/keystore.properties

## Serveur en local

Il faut PostgreSQL 16 et une base vide.

    cd backend
    export HBH_DB_URL=jdbc:postgresql://localhost:5432/hbh HBH_DB_USER=hbh HBH_DB_PASSWORD=...
    export HBH_JWT_SECRET=$(openssl rand -hex 32)
    ./gradlew run

Les tables et le contenu sont créés au premier démarrage. Administration : `http://localhost:8080/admin/index.html`.

## Modifier le contenu

Modifier les sources de `content/`, puis lancer `python3 content/build.py` et `python3 content/strings.py`. Les contrôles refusent un exercice sans bonne réponse ou un texte non traduit.
