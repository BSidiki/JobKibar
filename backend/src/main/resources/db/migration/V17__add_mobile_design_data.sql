-- Informations demandées par les maquettes de l'application : bourses, secteur d'activité, nouveautés des alertes.
-- Le prénom facultatif d'un candidat est enregistré dans app_user.full_name, déjà facultatif pour lui.

ALTER TABLE recruitment_notice
    DROP CONSTRAINT ck_notice_type,
    ADD CONSTRAINT ck_notice_type CHECK (
        notice_type IN ('CDI', 'CDD', 'STAGE', 'CONCOURS', 'CONSULTANCE', 'BOURSE'));

-- NULL : secteur non renseigné. Aucun secteur n'est supposé pour les organismes déjà enregistrés.
ALTER TABLE organization
    ADD COLUMN sector VARCHAR(30),
    ADD CONSTRAINT ck_organization_sector CHECK (sector IN (
        'ADMINISTRATION', 'ENTREPRISE_PUBLIQUE', 'ENTREPRISE_PRIVEE', 'ONG', 'ORGANISATION_INTERNATIONALE'));

CREATE INDEX ix_organization_sector ON organization (sector);

ALTER TABLE saved_search
    ADD COLUMN sectors VARCHAR(30)[] NOT NULL DEFAULT '{}';

-- Dernière ouverture des nouveautés dans l'application. NULL : jamais.
ALTER TABLE alert_recipient
    ADD COLUMN news_seen_at TIMESTAMPTZ;
