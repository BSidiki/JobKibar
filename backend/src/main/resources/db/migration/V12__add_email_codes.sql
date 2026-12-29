-- Codes envoyés par e-mail à un candidat : vérification de l'adresse et mot de passe oublié.

ALTER TABLE app_user
    ADD COLUMN email_verified_at TIMESTAMPTZ;

-- Une ligne au plus par compte et par usage : un nouveau code remplace le précédent.
CREATE TABLE email_code (
    id                UUID         NOT NULL DEFAULT gen_random_uuid(),
    user_id           UUID         NOT NULL,
    purpose           VARCHAR(20)  NOT NULL,
    -- Absente une fois le code utilisé. La ligne reste, pour compter les envois.
    code_hash         VARCHAR(100),
    sent_at           TIMESTAMPTZ  NOT NULL,
    failed_attempts   INTEGER      NOT NULL DEFAULT 0,
    period_started_at TIMESTAMPTZ  NOT NULL,
    sent_in_period    INTEGER      NOT NULL,
    CONSTRAINT pk_email_code PRIMARY KEY (id),
    CONSTRAINT uk_email_code UNIQUE (user_id, purpose),
    CONSTRAINT ck_email_code_purpose CHECK (purpose IN ('VERIFICATION', 'PASSWORD_RESET')),
    CONSTRAINT fk_email_code_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE
);
