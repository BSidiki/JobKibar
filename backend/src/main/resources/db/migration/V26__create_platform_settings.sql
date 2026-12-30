-- Réglages modifiables depuis l'administration. Une seule ligne ; au départ, rien ne change pour personne.
CREATE TABLE platform_settings (
    id                   UUID    NOT NULL,
    -- Verrou optimiste.
    version              BIGINT  NOT NULL DEFAULT 0,
    advertising_enabled  BOOLEAN NOT NULL DEFAULT TRUE,
    alert_emails_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    orange_money_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    moov_money_enabled   BOOLEAN NOT NULL DEFAULT TRUE,
    coris_money_enabled  BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT pk_platform_settings PRIMARY KEY (id),
    CONSTRAINT ck_platform_settings_single CHECK (id = '00000000-0000-0000-0000-000000000001')
);

INSERT INTO platform_settings (id) VALUES ('00000000-0000-0000-0000-000000000001');

-- Liste des candidats dans l'administration, du plus récent au plus ancien.
CREATE INDEX ix_app_user_type_created ON app_user (account_type, created_at DESC);
