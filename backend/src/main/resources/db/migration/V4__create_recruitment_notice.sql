-- Avis de recrutement et historique de leurs changements.

-- Recherche sans tenir compte des accents. Extension « trusted », comme pg_trgm.
CREATE EXTENSION IF NOT EXISTS unaccent;

-- unaccent() n'est pas déclarée IMMUTABLE car son dictionnaire est configurable. Le dictionnaire est ici
-- désigné explicitement, ce qui permet d'utiliser la fonction dans une colonne générée.
CREATE FUNCTION normalize_search(value TEXT) RETURNS TEXT
    LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE
AS $$ SELECT lower(public.unaccent('public.unaccent'::regdictionary, value)) $$;

CREATE TABLE recruitment_notice (
    id               UUID         NOT NULL DEFAULT gen_random_uuid(),
    -- Verrou optimiste : on ne valide que la version que l'on a relue.
    version          BIGINT       NOT NULL DEFAULT 0,
    status           VARCHAR(20)  NOT NULL,
    title            VARCHAR(300) NOT NULL,
    description      TEXT,
    -- Langue du texte original, conservé tel quel.
    language         VARCHAR(2),
    organization_id  UUID,
    country_id       UUID,
    category_id      UUID,
    source_id        UUID,
    -- Page où l'avis original peut être vérifié.
    source_url       VARCHAR(1000),
    -- Date de publication indiquée par la source, à distinguer de published_at (mise en ligne sur JobKibar).
    publication_date DATE,
    -- Informations facultatives : NULL signifie « non communiqué par la source ».
    notice_type      VARCHAR(20),
    deadline         DATE,
    position_count   INTEGER,
    education_level  VARCHAR(150),
    locality         VARCHAR(150),
    application_url  VARCHAR(1000),
    validated_by     UUID,
    validated_at     TIMESTAMPTZ,
    published_at     TIMESTAMPTZ,
    search_text      TEXT GENERATED ALWAYS AS (normalize_search(
                         title || ' ' || coalesce(locality, '') || ' ' || coalesce(description, ''))) STORED,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_recruitment_notice PRIMARY KEY (id),
    CONSTRAINT fk_notice_organization FOREIGN KEY (organization_id) REFERENCES organization (id),
    CONSTRAINT fk_notice_country FOREIGN KEY (country_id) REFERENCES country (id),
    CONSTRAINT fk_notice_category FOREIGN KEY (category_id) REFERENCES category (id),
    CONSTRAINT fk_notice_source FOREIGN KEY (source_id) REFERENCES source (id),
    CONSTRAINT fk_notice_validated_by FOREIGN KEY (validated_by) REFERENCES app_user (id),
    CONSTRAINT ck_notice_status CHECK (status IN (
        'BROUILLON', 'A_VERIFIER', 'VALIDE', 'PUBLIE', 'SUSPENDU', 'EXPIRE', 'ARCHIVE', 'REJETE')),
    CONSTRAINT ck_notice_language CHECK (language IN ('FR', 'EN')),
    CONSTRAINT ck_notice_type CHECK (notice_type IN ('CDI', 'CDD', 'STAGE', 'CONCOURS', 'CONSULTANCE')),
    CONSTRAINT ck_notice_title CHECK (btrim(title) <> ''),
    CONSTRAINT ck_notice_source_url CHECK (source_url ~* '^https?://'),
    CONSTRAINT ck_notice_application_url CHECK (application_url ~* '^https?://'),
    CONSTRAINT ck_notice_position_count CHECK (position_count > 0),
    CONSTRAINT ck_notice_deadline CHECK (deadline >= publication_date),
    -- Seuls un brouillon, ou un brouillon abandonné puis archivé, peuvent être incomplets.
    CONSTRAINT ck_notice_complete CHECK (status IN ('BROUILLON', 'ARCHIVE') OR (
        btrim(coalesce(description, '')) <> '' AND language IS NOT NULL AND organization_id IS NOT NULL
        AND country_id IS NOT NULL AND category_id IS NOT NULL AND source_id IS NOT NULL
        AND source_url IS NOT NULL AND publication_date IS NOT NULL)),
    -- Aucun avis en ligne sans validation humaine, quel que soit le code qui écrit dans la table.
    CONSTRAINT ck_notice_validated CHECK (status NOT IN ('VALIDE', 'PUBLIE', 'SUSPENDU', 'EXPIRE')
        OR (validated_by IS NOT NULL AND validated_at IS NOT NULL)),
    CONSTRAINT ck_notice_published CHECK (status NOT IN ('PUBLIE', 'SUSPENDU', 'EXPIRE')
        OR published_at IS NOT NULL)
);

CREATE INDEX ix_notice_status_published ON recruitment_notice (status, published_at DESC);
CREATE INDEX ix_notice_status_deadline ON recruitment_notice (status, deadline);
CREATE INDEX ix_notice_country ON recruitment_notice (country_id);
CREATE INDEX ix_notice_category ON recruitment_notice (category_id);
CREATE INDEX ix_notice_organization ON recruitment_notice (organization_id);
CREATE INDEX ix_notice_source ON recruitment_notice (source_id);

CREATE TABLE recruitment_notice_event (
    id          UUID        NOT NULL DEFAULT gen_random_uuid(),
    notice_id   UUID        NOT NULL,
    action      VARCHAR(20) NOT NULL,
    from_status VARCHAR(20),
    to_status   VARCHAR(20) NOT NULL,
    comment     VARCHAR(1000),
    -- NULL : action automatique (expiration).
    actor_id    UUID,
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT pk_recruitment_notice_event PRIMARY KEY (id),
    CONSTRAINT fk_notice_event_notice FOREIGN KEY (notice_id) REFERENCES recruitment_notice (id),
    CONSTRAINT fk_notice_event_actor FOREIGN KEY (actor_id) REFERENCES app_user (id),
    CONSTRAINT ck_notice_event_actor CHECK (actor_id IS NOT NULL OR action = 'EXPIRE')
);

CREATE INDEX ix_notice_event_notice ON recruitment_notice_event (notice_id, created_at);
