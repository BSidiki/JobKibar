-- Dépôts Mobile Money faits par le candidat lui-même, puis vérifiés à la main sur le relevé de l'opérateur.

ALTER TABLE platform_settings ADD COLUMN wave_enabled BOOLEAN NOT NULL DEFAULT TRUE;

ALTER TABLE payment
    DROP CONSTRAINT ck_payment_method,
    ADD CONSTRAINT ck_payment_method CHECK (method IN ('ORANGE_MONEY', 'MOOV_MONEY', 'CORIS_MONEY', 'WAVE'));

-- Numéros de JobKibar. Aucun n'est créé ici : l'achat par dépôt s'ouvre quand un administrateur en ajoute un.
CREATE TABLE deposit_account (
    id          UUID         NOT NULL DEFAULT gen_random_uuid(),
    country_id  UUID         NOT NULL,
    method      VARCHAR(20)  NOT NULL,
    number      VARCHAR(30)  NOT NULL,
    -- Nom que l'opérateur montre à la personne qui dépose.
    holder_name VARCHAR(100) NOT NULL,
    active      BOOLEAN      NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_deposit_account PRIMARY KEY (id),
    CONSTRAINT fk_deposit_account_country FOREIGN KEY (country_id) REFERENCES country (id),
    CONSTRAINT ck_deposit_account_method CHECK (method IN ('ORANGE_MONEY', 'MOOV_MONEY', 'CORIS_MONEY', 'WAVE')),
    CONSTRAINT ck_deposit_account_number CHECK (btrim(number) <> ''),
    CONSTRAINT ck_deposit_account_holder CHECK (btrim(holder_name) <> '')
);

-- Un seul numéro proposé par opérateur et par pays.
CREATE UNIQUE INDEX uk_deposit_account_active ON deposit_account (country_id, method) WHERE active;

-- Un dépôt par paiement. Rien ici ne désigne la personne : ces lignes survivent à son compte.
CREATE TABLE deposit (
    id              UUID         NOT NULL DEFAULT gen_random_uuid(),
    payment_id      UUID         NOT NULL,
    method          VARCHAR(20)  NOT NULL,
    -- Copie du numéro montré : il ne change pas si le réglage est modifié ensuite.
    account_number  VARCHAR(30)  NOT NULL,
    account_holder  VARCHAR(100) NOT NULL,
    status          VARCHAR(20)  NOT NULL,
    transaction_id  VARCHAR(40),
    -- Même identifiant sans ponctuation, en capitales : deux écritures d'une même transaction se reconnaissent.
    transaction_key VARCHAR(40),
    declarations    INTEGER      NOT NULL DEFAULT 0,
    declared_at     TIMESTAMPTZ,
    decided_by      UUID,
    decided_at      TIMESTAMPTZ,
    refusal_reason  VARCHAR(300),
    created_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_deposit PRIMARY KEY (id),
    CONSTRAINT uk_deposit_payment UNIQUE (payment_id),
    CONSTRAINT fk_deposit_payment FOREIGN KEY (payment_id) REFERENCES payment (id) ON DELETE CASCADE,
    CONSTRAINT fk_deposit_decided_by FOREIGN KEY (decided_by) REFERENCES app_user (id),
    CONSTRAINT ck_deposit_status CHECK (status IN ('ATTENDU', 'A_VERIFIER', 'VALIDE', 'REFUSE')),
    CONSTRAINT ck_deposit_declared CHECK (
        status = 'ATTENDU' OR (transaction_id IS NOT NULL AND transaction_key IS NOT NULL AND declared_at IS NOT NULL)),
    CONSTRAINT ck_deposit_decided CHECK (
        (status IN ('VALIDE', 'REFUSE')) = (decided_by IS NOT NULL AND decided_at IS NOT NULL)),
    CONSTRAINT ck_deposit_refusal CHECK ((status = 'REFUSE') = (refusal_reason IS NOT NULL))
);

-- Une transaction n'ouvre Premium qu'une fois. Refusée, elle peut être déclarée de nouveau.
CREATE UNIQUE INDEX uk_deposit_transaction ON deposit (transaction_key) WHERE status IN ('A_VERIFIER', 'VALIDE');
CREATE INDEX ix_deposit_to_check ON deposit (declared_at) WHERE status = 'A_VERIFIER';

-- Ce qui désigne la personne, effacé avec son compte.
CREATE TABLE deposit_sender (
    deposit_id UUID        NOT NULL,
    user_id    UUID        NOT NULL,
    phone      VARCHAR(16) NOT NULL,
    -- Capture facultative, en JPEG, effacée dès la décision.
    proof      BYTEA,
    CONSTRAINT pk_deposit_sender PRIMARY KEY (deposit_id),
    CONSTRAINT fk_deposit_sender_deposit FOREIGN KEY (deposit_id) REFERENCES deposit (id) ON DELETE CASCADE,
    CONSTRAINT fk_deposit_sender_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE
);

CREATE INDEX ix_deposit_sender_user ON deposit_sender (user_id);
