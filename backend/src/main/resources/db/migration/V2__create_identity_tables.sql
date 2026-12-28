-- Identité : comptes, rôles et jetons de renouvellement.

CREATE TABLE app_role (
    id         UUID         NOT NULL DEFAULT gen_random_uuid(),
    code       VARCHAR(50)  NOT NULL,
    name_fr    VARCHAR(100) NOT NULL,
    name_en    VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_app_role PRIMARY KEY (id),
    CONSTRAINT uk_app_role_code UNIQUE (code),
    CONSTRAINT ck_app_role_code CHECK (code ~ '^[A-Z][A-Z0-9_]*$')
);

CREATE TABLE app_user (
    id            UUID         NOT NULL DEFAULT gen_random_uuid(),
    email         VARCHAR(254) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    full_name     VARCHAR(150) NOT NULL,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    last_login_at TIMESTAMPTZ,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_app_user PRIMARY KEY (id),
    CONSTRAINT uk_app_user_email UNIQUE (email),
    -- L'e-mail est normalisé en minuscules, ce qui rend l'unicité insensible à la casse.
    CONSTRAINT ck_app_user_email CHECK (email = lower(email) AND email LIKE '%_@_%'),
    CONSTRAINT ck_app_user_full_name CHECK (btrim(full_name) <> '')
);

CREATE TABLE app_user_role (
    user_id    UUID        NOT NULL,
    role_id    UUID        NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT pk_app_user_role PRIMARY KEY (user_id, role_id),
    CONSTRAINT fk_app_user_role_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE,
    CONSTRAINT fk_app_user_role_role FOREIGN KEY (role_id) REFERENCES app_role (id)
);

CREATE INDEX ix_app_user_role_role ON app_user_role (role_id);

-- Seule l'empreinte SHA-256 du jeton est conservée, jamais le jeton lui-même.
CREATE TABLE refresh_token (
    id         UUID        NOT NULL DEFAULT gen_random_uuid(),
    user_id    UUID        NOT NULL,
    -- Tous les jetons issus d'une même connexion partagent la même famille.
    family_id  UUID        NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT pk_refresh_token PRIMARY KEY (id),
    CONSTRAINT uk_refresh_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_refresh_token_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE
);

CREATE INDEX ix_refresh_token_family ON refresh_token (family_id);
CREATE INDEX ix_refresh_token_user_expiry ON refresh_token (user_id, expires_at);
