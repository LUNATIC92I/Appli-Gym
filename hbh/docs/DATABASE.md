# Base de données

PostgreSQL 16. Le schéma de référence est `backend/src/main/resources/db/migration/V1__schema.sql`, avec ses clés, index et contraintes.

| Domaine | Tables |
|---|---|
| Comptes | `users`, `user_profiles`, `user_settings`, `learning_objectives`, `subscriptions`, `refresh_tokens`, `password_resets` |
| Contenu | `cefr_levels`, `courses`, `course_modules`, `lessons`, `lesson_content`, `exercises`, `exercise_questions`, `exercise_answers`, `vocabulary`, `grammar_topics`, `listening_materials` |
| Progression | `learning_events`, `vocabulary_reviews`, `learning_progress`, `user_assessments`, `achievements`, `certificates` |
| Assistant | `conversation_sessions`, `conversation_evaluations`, `writing_submissions`, `writing_corrections`, `ai_usage` |
| Exploitation | `audit_log` |

Cinq tables existent dans le schéma demandé mais ne sont pas encore alimentées : `daily_learning_plans` (le plan est calculé sur l'appareil), `conversation_messages` (les textes ne sont pas conservés sur le serveur), `speaking_sessions` (attend un service de prononciation), `notifications` (les rappels sont locaux) et `user_settings` au-delà de sa valeur initiale.

`learning_progress` et `achievements` sont calculées à partir de `learning_events`, qui fait foi. La suppression d'un utilisateur efface toutes ses lignes en cascade ; le journal d'administration ne garde que des identifiants.

Sur l'appareil, Room conserve les événements, les cartes, les mots personnels et les conversations. Les préférences sont dans DataStore.
