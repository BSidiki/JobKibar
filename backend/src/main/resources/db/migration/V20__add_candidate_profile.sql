-- Téléphone facultatif d'un candidat et acceptation des conditions d'utilisation. Les comptes créés avant n'ont ni l'un
-- ni l'autre. Ces données disparaissent avec le compte.
ALTER TABLE app_user
    ADD COLUMN phone             VARCHAR(16),
    ADD COLUMN terms_version     VARCHAR(30),
    ADD COLUMN terms_accepted_at TIMESTAMPTZ,
    ADD CONSTRAINT ck_app_user_phone CHECK (phone ~ '^\+[1-9][0-9]{7,14}$'),
    ADD CONSTRAINT ck_app_user_terms CHECK ((terms_version IS NULL) = (terms_accepted_at IS NULL)),
    ADD CONSTRAINT ck_app_user_candidate_only
        CHECK (account_type = 'CANDIDATE' OR (phone IS NULL AND terms_version IS NULL));

-- Un candidat peut se connecter avec son téléphone. Faute de vérification par SMS, le numéro n'est volontairement pas
-- unique : le réserver au premier venu permettrait d'en priver son propriétaire.
CREATE INDEX ix_app_user_phone ON app_user (phone) WHERE phone IS NOT NULL;
