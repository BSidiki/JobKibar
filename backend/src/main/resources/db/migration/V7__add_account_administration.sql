-- Gestion des comptes : mot de passe provisoire, fermeture immédiate des accès et historique.

ALTER TABLE app_user
    -- Renseignée tant que le mot de passe a été remis par un administrateur : la personne doit le remplacer.
    ADD COLUMN temporary_password_expires_at TIMESTAMPTZ,
    -- Recopiée dans chaque jeton d'accès : l'augmenter rend aussitôt inutilisables les jetons déjà remis.
    ADD COLUMN token_version INTEGER NOT NULL DEFAULT 0;

CREATE TABLE app_user_event (
    id         UUID        NOT NULL DEFAULT gen_random_uuid(),
    user_id    UUID        NOT NULL,
    action     VARCHAR(20) NOT NULL,
    -- Changements effectués, en clair. Jamais de mot de passe.
    detail     TEXT,
    actor_id   UUID        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT pk_app_user_event PRIMARY KEY (id),
    CONSTRAINT fk_user_event_user FOREIGN KEY (user_id) REFERENCES app_user (id),
    CONSTRAINT fk_user_event_actor FOREIGN KEY (actor_id) REFERENCES app_user (id),
    CONSTRAINT ck_user_event_action CHECK (action IN (
        'CREATE', 'UPDATE', 'DEACTIVATE', 'REACTIVATE', 'RESET_PASSWORD', 'CHANGE_PASSWORD'))
);

CREATE INDEX ix_user_event_user ON app_user_event (user_id, created_at);
