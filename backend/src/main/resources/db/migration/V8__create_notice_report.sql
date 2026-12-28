-- Signalements d'informations incorrectes, envoyés sans compte depuis la consultation publique.

CREATE TABLE notice_report (
    id         UUID        NOT NULL DEFAULT gen_random_uuid(),
    -- Verrou optimiste : un signalement n'est traité qu'une fois.
    version    BIGINT      NOT NULL DEFAULT 0,
    notice_id  UUID        NOT NULL,
    reason     VARCHAR(20) NOT NULL,
    -- Texte libre du visiteur. Ni son adresse IP ni aucun identifiant ne sont conservés.
    message    VARCHAR(1000),
    status     VARCHAR(20) NOT NULL DEFAULT 'A_TRAITER',
    handled_by UUID,
    handled_at TIMESTAMPTZ,
    -- Note de l'administrateur.
    comment    VARCHAR(1000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT pk_notice_report PRIMARY KEY (id),
    CONSTRAINT fk_notice_report_notice FOREIGN KEY (notice_id) REFERENCES recruitment_notice (id),
    CONSTRAINT fk_notice_report_handled_by FOREIGN KEY (handled_by) REFERENCES app_user (id),
    CONSTRAINT ck_notice_report_reason CHECK (reason IN (
        'DATE_LIMITE', 'LIEN', 'CONTENU', 'OFFRE_CLOSE', 'FRAUDE', 'AUTRE')),
    CONSTRAINT ck_notice_report_message CHECK (reason <> 'AUTRE' OR message IS NOT NULL),
    CONSTRAINT ck_notice_report_status CHECK (status IN ('A_TRAITER', 'CORRIGE', 'SANS_SUITE')),
    CONSTRAINT ck_notice_report_handled CHECK (
        (status = 'A_TRAITER') = (handled_by IS NULL) AND (handled_by IS NULL) = (handled_at IS NULL))
);

CREATE INDEX ix_notice_report_status ON notice_report (status, created_at);
CREATE INDEX ix_notice_report_notice ON notice_report (notice_id, status);
