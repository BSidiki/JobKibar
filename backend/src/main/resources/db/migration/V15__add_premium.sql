-- Formules Premium, paiements et périodes d'abonnement.

CREATE TABLE premium_plan (
    id            UUID          NOT NULL DEFAULT gen_random_uuid(),
    name_fr       VARCHAR(80)    NOT NULL,
    name_en       VARCHAR(80)    NOT NULL,
    duration_days INTEGER       NOT NULL,
    -- Francs CFA (XOF), sans centimes.
    price         NUMERIC(12, 0) NOT NULL,
    active        BOOLEAN       NOT NULL,
    created_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT pk_premium_plan PRIMARY KEY (id),
    CONSTRAINT ck_premium_plan_name_fr CHECK (btrim(name_fr) <> ''),
    CONSTRAINT ck_premium_plan_name_en CHECK (btrim(name_en) <> ''),
    CONSTRAINT ck_premium_plan_duration CHECK (duration_days > 0),
    CONSTRAINT ck_premium_plan_price CHECK (price > 0)
);

CREATE TABLE payment (
    id              UUID           NOT NULL DEFAULT gen_random_uuid(),
    -- Référence communiquée au prestataire et au client.
    reference       VARCHAR(30)    NOT NULL,
    -- NULL une fois le compte supprimé : la trace comptable reste, sans la personne.
    user_id         UUID,
    amount          NUMERIC(12, 0) NOT NULL,
    currency        VARCHAR(3)     NOT NULL,
    provider        VARCHAR(30)    NOT NULL,
    -- Identifiant de la transaction chez le prestataire. NULL tant qu'il n'a pas répondu.
    provider_token  VARCHAR(500),
    status          VARCHAR(20)    NOT NULL,
    last_checked_at TIMESTAMPTZ,
    confirmed_at    TIMESTAMPTZ,
    created_at      TIMESTAMPTZ    NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT pk_payment PRIMARY KEY (id),
    CONSTRAINT uk_payment_reference UNIQUE (reference),
    CONSTRAINT fk_payment_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE SET NULL,
    CONSTRAINT ck_payment_amount CHECK (amount > 0),
    CONSTRAINT ck_payment_status CHECK (status IN ('EN_ATTENTE', 'CONFIRME', 'ECHOUE', 'EXPIRE')),
    CONSTRAINT ck_payment_confirmed CHECK ((status = 'CONFIRME') = (confirmed_at IS NOT NULL))
);

CREATE INDEX ix_payment_user_created ON payment (user_id, created_at);
CREATE INDEX ix_payment_pending ON payment (last_checked_at) WHERE status = 'EN_ATTENTE';

-- Une ligne par achat. Sans dates tant que le paiement n'est pas confirmé.
CREATE TABLE premium_subscription (
    id            UUID        NOT NULL DEFAULT gen_random_uuid(),
    user_id       UUID        NOT NULL,
    plan_id       UUID        NOT NULL,
    payment_id    UUID        NOT NULL,
    -- Durée achetée : elle ne change pas si la formule est modifiée ensuite.
    duration_days INTEGER     NOT NULL,
    starts_at     TIMESTAMPTZ,
    ends_at       TIMESTAMPTZ,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT pk_premium_subscription PRIMARY KEY (id),
    -- Un paiement n'ouvre jamais deux périodes.
    CONSTRAINT uk_premium_subscription_payment UNIQUE (payment_id),
    CONSTRAINT fk_premium_subscription_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE,
    CONSTRAINT fk_premium_subscription_plan FOREIGN KEY (plan_id) REFERENCES premium_plan (id),
    CONSTRAINT fk_premium_subscription_payment FOREIGN KEY (payment_id) REFERENCES payment (id),
    CONSTRAINT ck_premium_subscription_duration CHECK (duration_days > 0),
    CONSTRAINT ck_premium_subscription_period CHECK (
        (starts_at IS NULL AND ends_at IS NULL) OR (starts_at IS NOT NULL AND ends_at > starts_at))
);

CREATE INDEX ix_premium_subscription_user ON premium_subscription (user_id, ends_at);
CREATE INDEX ix_premium_subscription_plan ON premium_subscription (plan_id);
