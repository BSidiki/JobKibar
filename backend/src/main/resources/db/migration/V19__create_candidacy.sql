-- Suivi des candidatures, avantage Premium. Le titre et l'organisme sont copiés : la personne doit pouvoir relire à quoi
-- elle a postulé, même quand l'avis n'est plus public.

CREATE TABLE candidacy (
    id                UUID         NOT NULL,
    user_id           UUID         NOT NULL,
    notice_id         UUID         NOT NULL,
    title             VARCHAR(300) NOT NULL,
    organization_name VARCHAR(200) NOT NULL,
    status            VARCHAR(20)  NOT NULL,
    sent_on           DATE,
    interview_on      DATE,
    answered_on       DATE,
    note              VARCHAR(1000),
    created_at        TIMESTAMPTZ  NOT NULL,
    updated_at        TIMESTAMPTZ  NOT NULL,
    CONSTRAINT pk_candidacy PRIMARY KEY (id),
    CONSTRAINT uk_candidacy UNIQUE (user_id, notice_id),
    CONSTRAINT fk_candidacy_user FOREIGN KEY (user_id) REFERENCES app_user (id) ON DELETE CASCADE,
    CONSTRAINT fk_candidacy_notice FOREIGN KEY (notice_id) REFERENCES recruitment_notice (id) ON DELETE CASCADE,
    CONSTRAINT ck_candidacy_status CHECK (status IN ('A_ENVOYER', 'ENVOYEE', 'ENTRETIEN', 'ACCEPTEE', 'REFUSEE'))
);

CREATE INDEX ix_candidacy_notice ON candidacy (notice_id);
