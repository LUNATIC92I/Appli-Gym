# Tests

| Suite | Commande | Couvre |
|---|---|---|
| Règles | `./gradlew :core:domain:test` | Test de niveau simulé, répétition espacée, correction, plan, contenu |
| Données | `./gradlew :core:data:testDebugUnitTest` | Room, synchronisation, coupure réseau, jeton expiré |
| Interface | `./gradlew :app:testDebugUnitTest` | Parcours complets, petit écran et grand texte, tablette, thème sombre, anglais, Android 9, accessibilité |
| Analyse | `./gradlew :app:lintDebug` | Erreurs Android |
| Serveur | `cd backend && ./gradlew test` | 18 tests, dont 16 sur une base PostgreSQL réelle |

Le serveur attend une base de test vide : `HBH_TEST_DB_URL`, `HBH_TEST_DB_USER`, `HBH_TEST_DB_PASSWORD`. Avec `HBH_E2E_URL`, la suite Données fait dialoguer le vrai client Android avec un serveur démarré.

Les captures sont dans `android/app/build/shots`.

## Non couvert par les tests automatiques

Microphone, reconnaissance vocale et voix réels, installation de l'APK signé, qualité pédagogique des réponses de l'assistant, charge, lecteur d'écran TalkBack.

## Contrôle manuel sur téléphone

1. Installer, terminer l'accueil et le test, fermer puis rouvrir : la progression est conservée.
2. Mode avion : faire une leçon, des révisions et un examen.
3. Laboratoire vocal : refuser puis accepter le microphone, enregistrer, réécouter, lancer la reconnaissance en anglais.
4. Écouter une leçon avec chaque accent installé.
5. Avec un serveur : créer un compte, synchroniser, se connecter sur un second appareil.
6. Activer TalkBack et la plus grande taille de texte.
