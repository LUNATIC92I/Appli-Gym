# Déploiement en production

## Mise en service

1. Un serveur Linux avec Docker, un nom de domaine qui pointe vers lui, les ports 80 et 443 ouverts.
2. Dans `backend/`, copier `.env.example` en `.env`, le compléter et limiter sa lecture : `chmod 600 .env`.
3. `docker compose up -d --build`, puis ouvrir `https://votre-domaine/health`.
4. Créer un compte dans l'application, puis lui donner les droits d'administration :

       docker compose exec api /opt/hbh/bin/hbh-backend make-admin adresse@exemple.org

5. Construire l'application avec `-PhbhApiUrl=https://votre-domaine/`.

Les fichiers Docker n'ont pas pu être exécutés dans l'environnement de développement. Les essayer sur un serveur de test avant la production.

## Variables

| Variable | Obligatoire | Rôle |
|---|---|---|
| `HBH_DB_URL`, `HBH_DB_USER`, `HBH_DB_PASSWORD` | oui | Base PostgreSQL |
| `HBH_JWT_SECRET` | oui | Signature des jetons, 32 caractères au moins |
| `HBH_PUBLIC_URL` | oui en production | Adresse HTTPS inscrite sur les certificats |
| `HBH_TRUST_PROXY` | derrière un proxy | `true` pour lire l'adresse IP réelle ; jamais si le serveur est exposé directement |
| `ANTHROPIC_API_KEY`, `HBH_AI_MODEL` | pour l'assistant | Clé et identifiant du modèle, à choisir dans la documentation du fournisseur |
| `HBH_AI_EFFORT` | non | Effort de réflexion, `low` par défaut |
| `HBH_FREE_DAILY`, `HBH_PREMIUM_DAILY` | non | Échanges par jour, 15 et 200 par défaut |
| `HBH_SMTP_*` | pour le mot de passe oublié | Serveur de courrier avec STARTTLS |

Fixer aussi un plafond de dépense mensuel chez le fournisseur de l'assistant.

## Services à raccorder

- Prononciation : implémenter `PronunciationAssessor`, ajouter la route d'envoi audio et l'écran correspondant.
- Connexion Google : créer un identifiant OAuth, vérifier le jeton côté serveur, relier le compte par adresse vérifiée.
- Paiement : Google Play Billing, avec vérification de l'achat côté serveur avant de modifier `subscriptions`.

## Sauvegardes

    docker compose exec -T db pg_dump -U hbh -Fc hbh > hbh-$(date +%F).dump
    docker compose exec -T db pg_restore -U hbh -d hbh_restauration --no-owner < hbh-2027-01-01.dump

Programmer la sauvegarde chaque jour, la chiffrer, la conserver ailleurs que sur le serveur et essayer une restauration chaque mois. Le secret des jetons et la clé de signature se sauvegardent séparément.

## Mise à jour

Sauvegarder, récupérer la nouvelle version, relancer `docker compose up -d --build`. Les migrations Flyway s'appliquent au démarrage. Une migration publiée ne se modifie jamais : en ajouter une nouvelle.

## Google Play

Envoyer le fichier AAB, activer la signature par Google Play, déclarer l'usage du microphone et des données de compte, fournir la politique de confidentialité et une adresse web de suppression de compte.
