-- Recherches enregistrées par un candidat, et alertes envoyées par e-mail pour les nouveaux avis.

CREATE TABLE saved_search (
    id              UUID          NOT NULL DEFAULT gen_random_uuid(),
    user_id         UUID          NOT NULL,
    name            VARCHAR(80)   NOT NULL,
    keywords        VARCHAR(100),
    -- Codes ; un tableau vide ne restreint pas la recherche.
    countries       VARCHAR(2)[]  NOT NULL DEFAULT '{}',
    categories      VARCHAR(50)[] NOT NULL DEFAULT '{}',
    notice_types    VARCHAR(20)[] NOT NULL DEFAULT '{}',
    organization_id UUID,
    education_level VARCHAR(100),
    locality        VARCHAR(100),
    -- Seuls les avis mis en ligne après cette date sont annoncés. NULL : pas d'alerte.
    alert_since     TIMESTAMPTZ,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT pk_saved_search PRIMARY KEY (id),
    CONSTRAINT ck_saved_search_name CHECK (btrim(name) <> ''),
    CONSTRAINT fk_saved_search_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE,
    CONSTRAINT fk_saved_search_organization FOREIGN KEY (organization_id) REFERENCES organization (id)
);

CREATE INDEX ix_saved_search_user ON saved_search (user_id);
CREATE INDEX ix_saved_search_organization ON saved_search (organization_id);

-- Une ligne par candidat ayant enregistré une recherche.
CREATE TABLE alert_recipient (
    user_id         UUID        NOT NULL,
    language        VARCHAR(2)  NOT NULL,
    -- Figure dans le lien d'arrêt des alertes ; ne permet rien d'autre.
    unsubscribe_key UUID        NOT NULL DEFAULT gen_random_uuid(),
    last_checked_at TIMESTAMPTZ,
    last_sent_at    TIMESTAMPTZ,
    CONSTRAINT pk_alert_recipient PRIMARY KEY (user_id),
    CONSTRAINT uk_alert_recipient_key UNIQUE (unsubscribe_key),
    CONSTRAINT ck_alert_recipient_language CHECK (language IN ('fr', 'en')),
    CONSTRAINT fk_alert_recipient_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE
);

-- Avis déjà annoncés à un candidat, pour ne jamais lui annoncer deux fois le même.
CREATE TABLE alerted_notice (
    user_id   UUID        NOT NULL,
    notice_id UUID        NOT NULL,
    sent_at   TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_alerted_notice PRIMARY KEY (user_id, notice_id),
    CONSTRAINT fk_alerted_notice_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE,
    CONSTRAINT fk_alerted_notice_notice FOREIGN KEY (notice_id) REFERENCES recruitment_notice (id) ON DELETE CASCADE
);

CREATE INDEX ix_alerted_notice_notice ON alerted_notice (notice_id);
CREATE INDEX ix_alerted_notice_sent ON alerted_notice (sent_at);
