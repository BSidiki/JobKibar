-- Référentiels : pays, catégories, organismes et sources.
-- Toutes les dates techniques sont en TIMESTAMPTZ et manipulées en UTC par l'application.

-- Recherche par fragment de nom. Extension « trusted » : installable par le propriétaire de la base.
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE TABLE country (
    id         UUID         NOT NULL DEFAULT gen_random_uuid(),
    code       VARCHAR(2)   NOT NULL,
    name_fr    VARCHAR(100) NOT NULL,
    name_en    VARCHAR(100) NOT NULL,
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_country PRIMARY KEY (id),
    CONSTRAINT uk_country_code UNIQUE (code),
    CONSTRAINT ck_country_code CHECK (code ~ '^[A-Z]{2}$'),
    CONSTRAINT ck_country_name_fr CHECK (btrim(name_fr) <> ''),
    CONSTRAINT ck_country_name_en CHECK (btrim(name_en) <> '')
);

CREATE TABLE category (
    id         UUID         NOT NULL DEFAULT gen_random_uuid(),
    code       VARCHAR(50)  NOT NULL,
    name_fr    VARCHAR(150) NOT NULL,
    name_en    VARCHAR(150) NOT NULL,
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_category PRIMARY KEY (id),
    CONSTRAINT uk_category_code UNIQUE (code),
    CONSTRAINT ck_category_code CHECK (code ~ '^[A-Z][A-Z0-9_]*$'),
    CONSTRAINT ck_category_name_fr CHECK (btrim(name_fr) <> ''),
    CONSTRAINT ck_category_name_en CHECK (btrim(name_en) <> '')
);

CREATE INDEX ix_category_active_name_fr ON category (active, name_fr);

CREATE TABLE organization (
    id          UUID         NOT NULL DEFAULT gen_random_uuid(),
    name        VARCHAR(200) NOT NULL,
    acronym     VARCHAR(30),
    -- NULL : organisme régional ou international, sans pays de rattachement unique.
    country_id  UUID,
    website_url VARCHAR(500),
    active      BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_organization PRIMARY KEY (id),
    CONSTRAINT fk_organization_country FOREIGN KEY (country_id) REFERENCES country (id),
    CONSTRAINT ck_organization_name CHECK (btrim(name) <> ''),
    CONSTRAINT ck_organization_website_url CHECK (website_url ~* '^https?://')
);

-- Un même nom est admis dans deux pays différents, mais pas deux fois dans le même pays (ni sans pays).
CREATE UNIQUE INDEX uk_organization_name_country
    ON organization (lower(name), country_id) NULLS NOT DISTINCT;
CREATE INDEX ix_organization_country ON organization (country_id);
CREATE INDEX ix_organization_name_trgm ON organization USING gin (lower(name) gin_trgm_ops);
CREATE INDEX ix_organization_acronym_trgm ON organization USING gin (lower(acronym) gin_trgm_ops);

CREATE TABLE source (
    id                    UUID         NOT NULL DEFAULT gen_random_uuid(),
    name                  VARCHAR(200) NOT NULL,
    url                   VARCHAR(500) NOT NULL,
    country_id            UUID,
    organization_id       UUID,
    -- La collecte assistée ne pourra porter que sur des sources explicitement autorisées.
    collection_authorized BOOLEAN      NOT NULL DEFAULT FALSE,
    active                BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_source PRIMARY KEY (id),
    CONSTRAINT uk_source_url UNIQUE (url),
    CONSTRAINT fk_source_country FOREIGN KEY (country_id) REFERENCES country (id),
    CONSTRAINT fk_source_organization FOREIGN KEY (organization_id) REFERENCES organization (id),
    CONSTRAINT ck_source_name CHECK (btrim(name) <> ''),
    CONSTRAINT ck_source_url CHECK (url ~* '^https?://')
);

CREATE INDEX ix_source_country ON source (country_id);
CREATE INDEX ix_source_organization ON source (organization_id);
CREATE INDEX ix_source_name_trgm ON source USING gin (lower(name) gin_trgm_ops);
