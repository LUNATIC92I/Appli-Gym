# Lac Tchad, consultation d'images satellitaires

Plateforme de recherche, d'affichage, de vérification et de comparaison d'images satellitaires réelles. Réglée par défaut sur le 24 décembre 2026, de 06h00 à 11h00 UTC. Aucune image simulée, aucune donnée de démonstration.

## Constat des catalogues, le 28 décembre 2026

| Source | Dans la fenêtre | Passages les plus proches |
|---|---|---|
| Sentinel-1 (radar, 10 m) | Aucun | 20 décembre, 25 décembre à 04h53, 26 décembre à 17h13 |
| Sentinel-2 (optique, 10 m) | Aucun | 23 décembre à 09h23 et 09h45, 26 décembre à 09h33 |
| Landsat 8 et 9 (30 m) | Aucun | 20 et 27 décembre |
| Sentinel-3 (300 et 500 m) | Un passage à 08h52 | |
| MODIS, VIIRS, PACE | Aucun | 24 décembre, à partir de 11h30 |
| Meteosat MTG (environ 1 km) | 30 images, une toutes les 10 minutes | |

Un produit peut être publié après coup. La plateforme interroge les catalogues à chaque recherche.

## Démarrage

Avec Docker :

```bash
cp .env.example .env      # renseigner POSTGRES_PASSWORD
docker compose up --build
```

Puis ouvrir http://localhost:8000.

Sans Docker (Python 3.13, Node 22) :

```bash
cd frontend && npm ci && npm run build && cd ../backend
python3 -m venv .venv && .venv/bin/pip install -r requirements-dev.txt
.venv/bin/uvicorn app.main:app --port 8000
```

L'archive PostGIS est facultative : créer une base, charger `db/001_schema.sql`, puis définir `DATABASE_URL`.

## Sources à clé

Planet, Maxar, Sentinel Hub et Google Earth Engine demandent un compte. Les clés se placent dans `.env` et restent côté serveur. Sans clé, la source est signalée « clé requise » et n'est pas comptée comme une absence d'image. Ces quatre connecteurs suivent la documentation publique mais n'ont pas été essayés avec un compte réel. Planet, Maxar et Earth Engine ne donnent que des métadonnées. Sentinel Hub ne fait que contrôler l'accès. Earth Engine demande en plus `pip install earthengine-api`.

## Ce que fait le contrôle

- Chaque résultat est refiltré par heure et par zone, sans se fier au catalogue.
- EUMETView renvoie l'image la plus proche quand l'heure demandée manque, sans le dire. Un créneau vide ou identique à son voisin est donc rejeté.
- Une copie publique n'est affichée que si elle correspond au produit officiel par son identifiant. À défaut, un retraitement de la même prise de vue est admis et signalé.
- Une source en panne donne « constat incomplet », jamais « aucune image ».
- Capture et publication sont toujours affichées séparément.

## Limites

- À 300 m ou 1 km par pixel, on ne voit ni bâtiment, ni véhicule, ni bateau.
- L'heure Meteosat est celle du cycle de 10 minutes, pas l'instant exact du survol.
- Les mosaïques NASA peuvent mêler plusieurs passages d'un même jour.
- La comparaison mesure des écarts de surface entre deux dates. Elle n'en donne pas la cause et ne prouve aucune activité militaire.
- Le filtre des nuages laisse passer les images dont le taux n'est pas publié.

## Sécurité

Définir `APP_TOKEN` et placer un serveur HTTPS devant l'application avant toute exposition sur un réseau. Le serveur ne contacte que les hôtes listés dans `backend/app/net.py`.

## Tests

```bash
cd backend
.venv/bin/pytest                                   # sans réseau
GEOINT_LIVE=1 .venv/bin/pytest tests/test_live.py  # sur les vrais catalogues
```

## Organisation

`backend/app/sources` connecteurs, `render.py` lecture des images, `verify.py` contrôles, `compare.py` comparaison, `report.py` rapport PDF, `db.py` archive, `frontend/src` interface.

Données : Copernicus Sentinel, USGS Landsat, NASA EOSDIS, EUMETSAT. Fond de carte : OpenStreetMap, OpenFreeMap. Police IBM Plex, licence SIL OFL 1.1.
