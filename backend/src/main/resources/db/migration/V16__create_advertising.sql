-- Campagnes publicitaires directes : annonceurs, campagnes et affichages comptés par jour.

CREATE TABLE advertiser (
    id            UUID         NOT NULL DEFAULT gen_random_uuid(),
    -- Montré au public avec chaque publicité.
    name          VARCHAR(100) NOT NULL,
    contact_name  VARCHAR(150),
    contact_phone VARCHAR(40),
    contact_email VARCHAR(254),
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_advertiser PRIMARY KEY (id),
    CONSTRAINT ck_advertiser_name CHECK (btrim(name) <> '')
);

CREATE UNIQUE INDEX uk_advertiser_name ON advertiser (lower(name));

CREATE TABLE campaign (
    id            UUID           NOT NULL DEFAULT gen_random_uuid(),
    version       BIGINT         NOT NULL DEFAULT 0,
    advertiser_id UUID           NOT NULL,
    -- Nom interne, jamais montré au public.
    name          VARCHAR(120)   NOT NULL,
    status        VARCHAR(20)    NOT NULL,
    placement     VARCHAR(20)    NOT NULL,
    -- Jours inclus, en UTC.
    start_date    DATE           NOT NULL,
    end_date      DATE           NOT NULL,
    title_fr      VARCHAR(60)    NOT NULL,
    text_fr       VARCHAR(200)   NOT NULL,
    title_en      VARCHAR(60),
    text_en       VARCHAR(200),
    target_url    VARCHAR(1000),
    -- Montant convenu avec l'annonceur, en francs CFA (XOF). Pour information : aucun paiement n'est traité ici.
    price         NUMERIC(12, 0),
    -- Image du bandeau, dans le stockage S3.
    image_id      UUID,
    image_key     VARCHAR(200),
    image_type    VARCHAR(20),
    image_size    INTEGER,
    image_width   INTEGER,
    image_height  INTEGER,
    created_at    TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT pk_campaign PRIMARY KEY (id),
    CONSTRAINT fk_campaign_advertiser FOREIGN KEY (advertiser_id) REFERENCES advertiser (id),
    CONSTRAINT ck_campaign_name CHECK (btrim(name) <> ''),
    CONSTRAINT ck_campaign_status CHECK (status IN ('BROUILLON', 'ACTIVE', 'SUSPENDUE')),
    CONSTRAINT ck_campaign_placement CHECK (placement IN ('LISTE', 'FICHE')),
    CONSTRAINT ck_campaign_dates CHECK (end_date >= start_date AND end_date - start_date < 366),
    CONSTRAINT ck_campaign_french CHECK (btrim(title_fr) <> '' AND btrim(text_fr) <> ''),
    CONSTRAINT ck_campaign_english CHECK ((title_en IS NULL) = (text_en IS NULL)),
    CONSTRAINT ck_campaign_target_url CHECK (target_url ~* '^https?://'),
    CONSTRAINT ck_campaign_price CHECK (price >= 0),
    CONSTRAINT ck_campaign_image CHECK (
        num_nonnulls(image_id, image_key, image_type, image_size, image_width, image_height) IN (0, 6)),
    CONSTRAINT ck_campaign_image_type CHECK (image_type IN ('image/jpeg', 'image/png'))
);

CREATE INDEX ix_campaign_advertiser ON campaign (advertiser_id);
CREATE INDEX ix_campaign_running ON campaign (placement, end_date) WHERE status = 'ACTIVE';

-- Pays où la campagne s'affiche.
CREATE TABLE campaign_country (
    campaign_id UUID NOT NULL,
    country_id  UUID NOT NULL,
    CONSTRAINT pk_campaign_country PRIMARY KEY (campaign_id, country_id),
    CONSTRAINT fk_campaign_country_campaign FOREIGN KEY (campaign_id) REFERENCES campaign (id),
    CONSTRAINT fk_campaign_country_country FOREIGN KEY (country_id) REFERENCES country (id)
);

-- Totaux par jour seulement : rien n'est gardé sur les personnes.
CREATE TABLE campaign_daily_stat (
    campaign_id UUID   NOT NULL,
    day         DATE   NOT NULL,
    views       BIGINT NOT NULL,
    clicks      BIGINT NOT NULL,
    CONSTRAINT pk_campaign_daily_stat PRIMARY KEY (campaign_id, day),
    CONSTRAINT fk_campaign_daily_stat_campaign FOREIGN KEY (campaign_id) REFERENCES campaign (id),
    CONSTRAINT ck_campaign_daily_stat_counts CHECK (views >= 0 AND clicks >= 0)
);
