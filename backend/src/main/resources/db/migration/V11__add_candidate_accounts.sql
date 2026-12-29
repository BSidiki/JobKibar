-- Comptes candidats et avis favoris.

ALTER TABLE app_user
    ADD COLUMN account_type VARCHAR(20) NOT NULL DEFAULT 'ADMIN',
    -- Un candidat ne donne que son e-mail.
    ALTER COLUMN full_name DROP NOT NULL,
    ADD CONSTRAINT ck_app_user_type CHECK (account_type IN ('ADMIN', 'CANDIDATE')),
    ADD CONSTRAINT ck_app_user_admin_name CHECK (account_type = 'CANDIDATE' OR full_name IS NOT NULL),
    -- Les deux sortes de comptes sont séparées : l'inscription publique ne peut ni révéler, ni bloquer l'adresse
    -- d'un administrateur, et un administrateur peut aussi être candidat.
    DROP CONSTRAINT uk_app_user_email,
    ADD CONSTRAINT uk_app_user_email UNIQUE (email, account_type);

-- Jeton remis en échange de celui-ci. Permet à un candidat de reprendre un renouvellement dont la réponse s'est perdue.
ALTER TABLE refresh_token
    ADD COLUMN successor_id UUID,
    ADD CONSTRAINT fk_refresh_token_successor FOREIGN KEY (successor_id) REFERENCES refresh_token (id)
        ON DELETE SET NULL;

CREATE INDEX ix_refresh_token_successor ON refresh_token (successor_id);

CREATE TABLE favorite_notice (
    id         UUID        NOT NULL DEFAULT gen_random_uuid(),
    user_id    UUID        NOT NULL,
    notice_id  UUID        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT pk_favorite_notice PRIMARY KEY (id),
    CONSTRAINT uk_favorite_notice UNIQUE (user_id, notice_id),
    -- Supprimer un compte efface aussi ses favoris.
    CONSTRAINT fk_favorite_notice_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE,
    CONSTRAINT fk_favorite_notice_notice FOREIGN KEY (notice_id) REFERENCES recruitment_notice (id)
);

CREATE INDEX ix_favorite_notice_notice ON favorite_notice (notice_id);
