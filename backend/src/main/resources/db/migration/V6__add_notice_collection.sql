-- Collecte assistée : provenance des avis déposés automatiquement et repérage des doublons.

-- Empreinte d'une adresse web, identique pour deux écritures de la même page : protocole, « www. », casse du
-- domaine, barre finale, ancre simple et paramètres de suivi sont ignorés. Une ancre qui contient « / » ou « = »
-- est conservée : certains sites s'en servent pour désigner l'offre affichée.
CREATE FUNCTION url_key(value TEXT) RETURNS TEXT
    LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE
AS $$
    SELECT md5(lower(substring(address FROM '^[^/?#]*')) || substring(address FROM '^[^/?#]*(.*)$'))
    FROM (SELECT regexp_replace(regexp_replace(regexp_replace(regexp_replace(btrim(value),
        '^https?://(www\.)?', '', 'i'),
        '#[^/=]*$', ''),
        '(?<=[?&])(utm_[a-z_]+|fbclid|gclid)=[^&#]*&?', '', 'gi'),
        '[?&/]+$', '') AS address) AS cleaned
$$;

-- Ce que le collecteur a déposé, gardé tel quel même si un administrateur corrige ensuite l'avis.
-- NULL partout : avis saisi à la main.
ALTER TABLE recruitment_notice
    ADD COLUMN collected_at           TIMESTAMPTZ,
    ADD COLUMN collected_url          VARCHAR(1000),
    -- Distingue plusieurs offres présentées sur une même page.
    ADD COLUMN collected_reference    VARCHAR(100),
    ADD COLUMN collected_organization VARCHAR(200),
    ADD CONSTRAINT ck_notice_collected CHECK (
        CASE WHEN collected_at IS NULL
            THEN collected_url IS NULL AND collected_reference IS NULL AND collected_organization IS NULL
            ELSE collected_url IS NOT NULL
        END);

-- Une offre n'est déposée qu'une fois, même par deux collectes simultanées.
CREATE UNIQUE INDEX uk_notice_collected
    ON recruitment_notice (url_key(collected_url), coalesce(collected_reference, ''))
    WHERE collected_url IS NOT NULL;
CREATE INDEX ix_notice_source_url ON recruitment_notice (url_key(source_url));

-- La collecte s'ajoute à l'expiration parmi les actions sans administrateur.
ALTER TABLE recruitment_notice_event
    DROP CONSTRAINT ck_notice_event_actor,
    ADD CONSTRAINT ck_notice_event_actor CHECK (actor_id IS NOT NULL OR action IN ('EXPIRE', 'COLLECT'));
