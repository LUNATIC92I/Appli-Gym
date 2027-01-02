# Architecture

Trois modules, du plus stable au plus changeant.

| Module | Contenu | Dépend de |
|---|---|---|
| `:core:domain` | Kotlin pur : modèles, calculs (IMC, énergie, répétition maximale, disques, progression), catalogue des programmes, menus, validation des saisies | rien |
| `:core:data` | Room, DataStore, lecture des contenus livrés, comptes, photos, séances, profil de démonstration | `:core:domain` |
| `:app` | Écrans Compose, ViewModels, navigation, rappels | les deux |

Modèle MVVM : les écrans lisent des `StateFlow` et appellent des fonctions des ViewModels. Aucun écran n'accède directement à la base. L'injection est assurée par Hilt.

## Choix importants

- **Séance.** Toutes les séries prévues sont créées au lancement. Chaque validation est écrite aussitôt dans la base. Le repos est enregistré sous forme d'heure de fin : il reste juste après une fermeture de l'application.
- **Progression.** La charge proposée suit la double progression : répétitions d'abord, charge ensuite.
- **Programmes.** Les 28 programmes sont composés par `Programs.kt` à partir de séances types. L'objectif fixe séries, répétitions et repos ; le niveau fixe le nombre de séances et la difficulté.
- **Animations.** Vidéos H.264 courtes lues en boucle par Media3. Une image fixe s'affiche tant que la vidéo n'est pas prête.
- **Graphiques.** Courbes interactives avec Vico, anneaux et barres dessinés avec Compose.

## Protection des données

- L'autorisation Internet est retirée du manifeste : aucune donnée ne peut sortir de l'application.
- Mot de passe : empreinte PBKDF2 (SHA-256, 120 000 tours) avec sel aléatoire, blocage de 30 secondes après cinq essais.
- Photos : copiées dans l'espace privé de l'application, sans les métadonnées ni la position.
- Sauvegarde automatique Android désactivée.
- Le mot de passe protège l'accès dans l'application. La base elle-même n'est pas chiffrée au-delà du chiffrement du téléphone.

## Produire de nouveau les contenus

```
python3 contenu/aliments.py        # aliments.json
python3 contenu/exercices.py       # exercices.json, avec contrôle des identifiants
python animation3d/rendu.py IMAGES final
python animation3d/video.py IMAGES android/app/src/main/assets
```

Le rendu demande Blender en module Python (`bpy`) et les données MakeHuman. Il dure plus d'une heure sur quatre processeurs.
