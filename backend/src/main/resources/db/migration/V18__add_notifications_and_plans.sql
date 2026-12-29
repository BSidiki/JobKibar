-- Organismes favoris, réglages des notifications, moyen de paiement et formules Premium des maquettes.

CREATE TABLE favorite_organization (
    id              UUID        NOT NULL DEFAULT gen_random_uuid(),
    user_id         UUID        NOT NULL,
    organization_id UUID        NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT pk_favorite_organization PRIMARY KEY (id),
    CONSTRAINT uk_favorite_organization UNIQUE (user_id, organization_id),
    CONSTRAINT fk_favorite_organization_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE,
    CONSTRAINT fk_favorite_organization_organization FOREIGN KEY (organization_id) REFERENCES organization (id)
        ON DELETE CASCADE
);

CREATE INDEX ix_favorite_organization_organization ON favorite_organization (organization_id);

ALTER TABLE alert_recipient
    ADD COLUMN deadline_reminders BOOLEAN NOT NULL DEFAULT true,
    ADD COLUMN notice_updates     BOOLEAN NOT NULL DEFAULT true;

-- Moyen choisi par l'acheteur. Inconnu pour les paiements antérieurs.
ALTER TABLE payment
    ADD COLUMN method VARCHAR(20),
    ADD CONSTRAINT ck_payment_method CHECK (method IN ('ORANGE_MONEY', 'MOOV_MONEY', 'CORIS_MONEY'));

-- Formules de départ, modifiables dans l'administration. Celles déjà créées ne sont ni remplacées ni complétées.
INSERT INTO premium_plan (name_fr, name_en, duration_days, price, active)
SELECT plan.name_fr, plan.name_en, plan.duration_days, plan.price, true
FROM (VALUES ('1 Mois', '1 Month', 30, 500),
             ('3 Mois', '3 Months', 90, 1200),
             ('6 Mois', '6 Months', 180, 2000),
             ('12 Mois', '12 Months', 365, 3500)) AS plan (name_fr, name_en, duration_days, price)
WHERE NOT EXISTS (SELECT 1 FROM premium_plan);
