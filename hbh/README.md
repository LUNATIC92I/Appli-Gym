# HBH English Academy

Speak with Confidence. Communicate with Excellence.

Application Android d'apprentissage de l'anglais, du niveau A1 au niveau C2, avec son serveur et son administration web.

| Dossier | Contenu |
|---|---|
| `android/` | Application Kotlin et Jetpack Compose (modules `core:domain`, `core:data`, `core:design`, `app`) |
| `backend/` | API Ktor, PostgreSQL, administration web, page de vérification des certificats |
| `content/` | Sources des leçons, du vocabulaire et des textes de l'interface, avec leurs contrôles |
| `identity/` | Monogramme |
| `docs/` | Architecture, feuille de route, API, base de données, tests, installation, déploiement |

Commencer par [docs/INSTALLATION.md](docs/INSTALLATION.md). L'état réel de chaque fonction est dans [docs/ROADMAP.md](docs/ROADMAP.md).

Identifiants de l'assistant sur un poste de développement :

    ant auth login   # or set ANTHROPIC_API_KEY, ant CLI: https://platform.claude.com/docs/en/cli-sdks-libraries/cli/quickstart

Ce serveur lit la variable `ANTHROPIC_API_KEY` ; un déploiement utilise toujours une clé fournie par l'environnement.
