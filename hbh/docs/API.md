# API

JSON en UTF-8, préfixe `/v1`. Les messages d'erreur suivent `Accept-Language` (français par défaut) : `{"code": "...", "message": "..."}`. Les objets sont définis dans `android/core/domain/src/main/kotlin/com/hbh/domain/Api.kt`.

| Méthode et chemin | Accès | Rôle |
|---|---|---|
| POST `/auth/register`, `/auth/login` | public | Ouvre une session |
| POST `/auth/refresh`, `/auth/logout` | jeton de renouvellement | Renouvelle ou ferme la session |
| POST `/auth/password/forgot`, `/auth/password/reset` | public | Code envoyé par courrier, valable trente minutes |
| POST `/sync` | connecté | Envoie et reçoit la progression, 500 éléments au plus par liste |
| GET `/content?since=` | connecté | Leçons et mots modifiés depuis une révision |
| GET `/me/export`, DELETE `/me` | connecté | Export complet, suppression avec mot de passe |
| GET, POST `/certificates` | connecté | Liste, délivrance après contrôle des conditions |
| GET `/ai/status` | connecté | Disponibilité et échanges restants |
| POST `/ai/tutor`, `/ai/conversation/reply`, `/ai/conversation/evaluate`, `/ai/writing` | connecté | Assistant, compté dans la limite du jour |
| GET `/admin/overview` | support, editor, admin | Statistiques |
| GET `/admin/users`, `/admin/certificates` | support, admin | Consultation |
| PATCH `/admin/users/{id}`, POST `/admin/certificates/{n}/revoke`, GET `/admin/audit` | admin | Droits, formule, suspension, révocation, journal |
| GET, PUT `/admin/lessons/{id}`, `/admin/vocabulary/{id}` | editor, admin | Rédaction |

Hors préfixe : GET `/health`, GET `/verify/{numéro}`, `/admin/index.html`.

Codes : 400 demande non valide, 401 session absente, 403 droits insuffisants, 409 compte existant, 413 requête trop volumineuse, 422 conditions du certificat non remplies, 429 limite atteinte, 503 service non configuré ou indisponible.
