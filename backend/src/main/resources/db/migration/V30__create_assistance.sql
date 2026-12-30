-- Aide à la rédaction par intelligence artificielle. Aucun texte n'est conservé : ni CV, ni lettre.

-- Accord du candidat pour l'envoi de ses textes à ce prestataire. Un autre prestataire demande un nouvel accord.
CREATE TABLE assistance_consent (
    user_id      UUID        NOT NULL,
    provider     VARCHAR(20) NOT NULL,
    -- Version du texte montré au candidat.
    text_version VARCHAR(50) NOT NULL,
    given_at     TIMESTAMPTZ NOT NULL,
    withdrawn_at TIMESTAMPTZ,
    CONSTRAINT pk_assistance_consent PRIMARY KEY (user_id),
    CONSTRAINT fk_assistance_consent_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE
);

-- Nombre d'utilisations par candidat, pour appliquer la limite mensuelle.
CREATE TABLE assistance_usage (
    user_id UUID        NOT NULL,
    feature VARCHAR(20) NOT NULL,
    -- Premier jour du mois, en temps universel.
    month   DATE        NOT NULL,
    used    INTEGER     NOT NULL,
    CONSTRAINT pk_assistance_usage PRIMARY KEY (user_id, feature, month),
    CONSTRAINT ck_assistance_usage_used CHECK (used >= 0),
    CONSTRAINT fk_assistance_usage_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE
);

-- Dépense totale du mois. Séparée des comptes : en supprimer un ne doit pas rouvrir le plafond.
CREATE TABLE assistance_spending (
    month       DATE   NOT NULL,
    calls       BIGINT NOT NULL,
    -- Millionièmes de dollar.
    cost_micros BIGINT NOT NULL,
    CONSTRAINT pk_assistance_spending PRIMARY KEY (month)
);
