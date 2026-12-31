# Tests et limites connues

## Tests automatiques

| Suite | Tests | Ce qui est vérifié |
| --- | --- | --- |
| `core:domain` | 32 | calcul de la zakat, Nisab, année lunaire, Zakat al-Fitr, évaluations du guide, recherche normalisée, empreinte, prières, Qibla, calendrier, révision, quiz, découpage des mots |
| `core:data` | 29 | guide complet et référencé, migration d'une base personnelle existante sans perte, prix des métaux, base livrée (nombre de versets, empreinte, recherche, références), téléchargements simulés, contrôle d'empreinte, données personnelles, sauvegarde et restauration |
| `app`, logique | 11 | listes de lecture audio, commandes du lecteur, calcul des rappels, adresses audio |
| `app`, parcours du guide | 10 | leçon complète, fiches des ablutions et du Hajj, listes de suivi, ordre des Takbir, évaluation, certificat, calculateurs, historique, recherche, arabe, petit écran sombre |
| `app`, autres parcours | 13 | parcours complets dans l'activité réelle, sur la base livrée : lecture, signets, écoute, tafsir, zikr, invocations, apprentissage, prières, recherche, réglages, redémarrage, arabe, tablette, petit écran avec grands caractères |

Les tests s'exécutent sur la machine virtuelle Java avec Robolectric. Les captures de `captures/` proviennent de ces parcours. Elles montrent l'application réelle, avec une date et une ville fixées pour les tests.

## Ce qui n'a pas été essayé

Aucun téléphone ni émulateur n'était disponible. Restent à vérifier sur appareil réel :

- le son lui-même, la lecture en arrière-plan et les commandes de l'écran verrouillé ;
- la boussole et la localisation ;
- l'heure d'arrivée des notifications, notamment sur les téléphones qui limitent les tâches en arrière-plan ;
- la vibration, la fluidité et la consommation ;
- la version finale réduite (R8), compilée et contrôlée, mais jamais lancée ;
- la lecture d'écran avec TalkBack ;
- la synthèse vocale des explications et l'enregistrement du certificat dans le téléphone.

Liste d'essai conseillée : écouter Al-Fatihah écran verrouillé, télécharger une sourate puis l'écouter en mode avion, activer un rappel de prière proche, comparer les horaires à ceux de la mosquée, redémarrer le téléphone et vérifier que le rappel suivant arrive, exporter puis importer une sauvegarde.

## Limites connues

- Le contenu du guide n'a pas été relu par des spécialistes des sciences islamiques.
- Les invocations du guide n'ont pas d'audio, faute d'enregistrement sous licence vérifiée.
- Dans l'interface arabe, les explications détaillées du guide restent en français.
- Le prix de l'or et de l'argent est indicatif. Il peut être saisi à la main.
- Les tafsirs classiques sont en arabe. En français, seul Al-Mukhtasar est disponible sous des conditions de diffusion vérifiées.
- Dans l'interface arabe, les références détaillées des invocations restent en français.
- Les horaires sont calculés. Une mosquée peut suivre d'autres angles : la méthode et les ajustements sont réglables.
- La synchronisation en ligne n'existe pas. Elle est remplacée par un fichier de sauvegarde.
- L'anglais n'est pas fourni. `ARCHITECTURE.md` décrit la marche à suivre.
