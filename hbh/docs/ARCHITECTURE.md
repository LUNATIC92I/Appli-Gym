# Architecture

## Vue d'ensemble

L'application fonctionne d'abord hors ligne. Les leçons, le vocabulaire, le test, les examens et la progression sont sur l'appareil. Le serveur apporte le compte, la synchronisation, l'assistant, les certificats et l'administration.

| Module | Rôle | Dépend de |
|---|---|---|
| `core:domain` | Règles pédagogiques en Kotlin pur : test, répétition espacée, correction, plan du jour, examens, certificats, contrats d'API | rien |
| `core:data` | Room, DataStore, Retrofit, WorkManager, dépôts | `domain` |
| `core:design` | Thème, composants, icônes | rien |
| `app` | Écrans par fonction (MVVM), navigation, voix, rappels, injection Hilt | les trois autres |
| `backend` | API, base, assistant, administration | les sources de `domain`, compilées une seconde fois |

Le serveur compile les mêmes fichiers `domain` que l'application. Les conditions d'un certificat et les contrats d'API ne peuvent donc pas diverger.

## Synchronisation et conflits

La progression est un journal d'événements qui ne sont jamais modifiés. Deux appareils se réunissent par union, sans perte. Pour les cartes de vocabulaire et le profil, la version la plus récente l'emporte. Une date placée dans le futur est ramenée à l'heure du serveur. Les échanges sont paginés par un curseur.

## Fournisseurs remplaçables

| Interface | Implémentation livrée |
|---|---|
| `LanguageModel` | `AnthropicModel`, par le SDK officiel |
| `PronunciationAssessor` | aucune ; l'application annonce la prononciation comme non mesurée |
| `Mailer` | `SmtpMailer` |

La reconnaissance et la synthèse vocales sont celles d'Android. La reconnaissance indique si les mots ont été compris ; elle ne mesure pas la prononciation.

## Sécurité

- Aucun secret dans l'application. La clé de l'assistant n'existe que dans l'environnement du serveur.
- Mots de passe hachés avec bcrypt, jeton d'accès de quinze minutes, jeton de renouvellement à usage unique conservé sous forme d'empreinte. La réutilisation tardive d'un ancien jeton ferme toute la session.
- Essais de connexion limités par adresse électronique et par adresse IP. Ces compteurs sont en mémoire : avec plusieurs instances du serveur, il faut les placer dans Redis.
- Rôles `learner`, `support`, `editor`, `admin`, relus en base à chaque appel d'administration. Les actions sensibles sont inscrites dans un journal.
- Requêtes SQL toujours paramétrées, tailles limitées, politique de contenu stricte sur les pages web.
- Les journaux ne contiennent ni adresse, ni jeton, ni texte écrit par l'utilisateur.
- Le chiffrement au repos est celui du téléphone et du disque du serveur ; l'activer chez l'hébergeur.

## Données personnelles

Les textes envoyés à l'assistant sont transmis au fournisseur configuré et ne sont pas conservés par le serveur HBH, qui garde les notes, les catégories d'erreurs et les volumes. Les conversations restent dans la base de l'appareil. L'utilisateur peut supprimer son compte depuis l'application ; toutes ses lignes sont effacées en cascade. Avant l'ouverture au public, il faut publier une politique de confidentialité et vérifier la durée de conservation du fournisseur.

## Limite des certificats

Les leçons et examens se déroulent sur l'appareil, sans surveillance. Le serveur recalcule les conditions et ne compte que les simulations qu'il a évaluées, mais une personne techniquement compétente pourrait falsifier ses résultats d'exercices. La page de vérification mentionne l'absence de surveillance.
