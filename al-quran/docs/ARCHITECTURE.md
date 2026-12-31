# Architecture

## Modules

| Module | Rôle | Dépend de |
| --- | --- | --- |
| `core:domain` | Kotlin pur : modèles, normalisation de la recherche, empreinte du Coran, prières, Qibla, calendrier hégirien, révision espacée, quiz, programme | rien d'Android |
| `core:data` | Room, DataStore, Retrofit, téléchargements WorkManager, sauvegarde | `domain` |
| `core:design` | Couleurs, polices, motifs géométriques, composants | rien |
| `app` | Écrans Compose, ViewModel, navigation, audio Media3, rappels | les trois |

Chaque écran lit un état immuable fourni par son ViewModel. Les dépôts exposent des `Flow` et des fonctions `suspend`. Hilt assemble l'ensemble.

## Données

Deux bases séparées :

- `content.db`, livrée dans l'application et en lecture seule : Coran, traductions, tafsirs, invocations, hadiths, sujets, vocabulaire, villes, guide pratique (tables `guide_*`), index de recherche FTS4, sources.
- `user.db`, créée sur l'appareil : signets, favoris, lectures, séances de zikr, mémorisation, vocabulaire, quiz, leçons, commentaires consultés, étapes et actions validées du guide, résultats d'évaluation, calculs de zakat, derniers prix de l'or et de l'argent.

Les réglages sont dans DataStore. Lors d'une nouvelle version du contenu, il faut augmenter la version de `ContentDatabase` pour que la base livrée remplace la précédente. Pour `user.db`, toute évolution demande une migration Room : les schémas exportés sont dans `core/data/schemas`. La version 2 de `user.db` ajoute quatre tables par migration automatique. Un test part d'une base de version 1 remplie et vérifie que rien n'est perdu.

## Guide pratique et zakat

Le contenu vient de `pipeline/editorial/guide/`, un fichier par module. `build.py` refuse une étape sans référence, une citation dont le texte arabe ne figure pas dans le recueil annoncé ou une illustration absente. Les illustrations sont des dessins vectoriels produits par `outils/illustrations/dessins.py`.

`Zakat` et `GuideRules`, dans `core:domain`, contiennent tous les calculs, sans dépendance à Android. `MetalRepository` est le seul composant du guide à utiliser le réseau. Il ne transmet aucune donnée personnelle : il télécharge deux fichiers publics de prix, garde les derniers en base et les affiche avec leur date.

## Règles propres au texte coranique

- Le texte enregistré est celui de Tanzil, caractère pour caractère. Son empreinte SHA-256 est inscrite dans le code et peut être recalculée depuis l'écran « Sources et authenticité ».
- La basmala initiale est séparée du premier verset à l'affichage seulement.
- La source sépare les signes de pause par une espace. L'affichage les pose sur la fin du mot. Le texte copié ou partagé garde sa forme d'origine.
- Le texte reçu du réseau pour un tafsir n'est affiché que si son empreinte correspond à celle inscrite dans la base.
- Le nom d'un ouvrage n'accompagne jamais le texte d'un autre, même pendant un chargement.

## Audio

`PlayerService` est une `MediaSessionService` : écoute en arrière-plan et commandes sur l'écran verrouillé. L'interface n'envoie que des identifiants (récitateur, sourate, verset). L'adresse est calculée dans le service, qui choisit le fichier téléchargé s'il existe. Un cache de 150 Mo évite de retélécharger un verset répété.

## Rappels

`ReminderPlan.compute` calcule la liste des rappels à partir des réglages, de l'heure et du fuseau, sans dépendance à Android. `Reminders` programme les alarmes. Elles sont replanifiées après un redémarrage, une mise à jour, un changement d'heure ou de fuseau, et par une tâche périodique. Aucun rappel n'est actif par défaut.

## Ajouter une langue

1. Ajouter une colonne à `outils/textes.txt` et le dossier correspondant dans `outils/textes.py`.
2. Déclarer la langue dans `res/xml/locales.xml` et dans `localeFilters` (`app/build.gradle.kts`).
3. Ajouter une traduction du Coran dans la table `translation` et les titres traduits des sujets et des invocations dans le pipeline.

L'interface se traduit donc sans toucher aux écrans. Le contenu bilingue passe par la fonction `loc()`, à étendre à trois langues.

## Synchronisation

Aucun serveur n'est fourni : l'application propose à la place l'export et l'import d'un fichier. Une synchronisation demanderait un service hébergé, un compte et une politique de confidentialité adaptée. Le format de sauvegarde versionné peut servir de base.
