CREATE EXTENSION IF NOT EXISTS postgis;

CREATE TABLE IF NOT EXISTS acquisition (
    id            text PRIMARY KEY,
    source        text NOT NULL,
    satellite     text NOT NULL,
    instrument    text NOT NULL,
    type_capteur  text NOT NULL CHECK (type_capteur IN ('optique', 'radar', 'thermique')),
    produit       text NOT NULL,
    capture       tstzrange NOT NULL,          -- date de prise de vue
    publication   timestamptz,                 -- date de mise en ligne, toujours distincte de la capture
    resolution_m  real NOT NULL,
    nuages        real CHECK (nuages BETWEEN 0 AND 100),
    scr           text,
    emprise       geometry(MultiPolygon, 4326) NOT NULL,
    url_catalogue text NOT NULL,
    metadonnees   jsonb NOT NULL,
    vu_le         timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS acquisition_emprise_idx ON acquisition USING gist (emprise);
CREATE INDEX IF NOT EXISTS acquisition_capture_idx ON acquisition USING gist (capture);

CREATE TABLE IF NOT EXISTS recherche (
    id            bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    demandee_le   timestamptz NOT NULL DEFAULT now(),
    zone          geometry(MultiPolygon, 4326) NOT NULL,
    debut         timestamptz NOT NULL,
    fin           timestamptz NOT NULL CHECK (fin > debut),
    criteres      jsonb NOT NULL,
    nb_resultats  integer NOT NULL,
    etat_sources  jsonb NOT NULL               -- une absence n'a de sens que si la source a bien repondu
);

CREATE TABLE IF NOT EXISTS recherche_acquisition (
    recherche_id   bigint REFERENCES recherche ON DELETE CASCADE,
    acquisition_id text REFERENCES acquisition ON DELETE CASCADE,
    PRIMARY KEY (recherche_id, acquisition_id)
);
