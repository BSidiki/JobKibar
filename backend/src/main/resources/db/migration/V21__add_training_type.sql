-- Formations, annoncées à part sur l'accueil et dans les filtres de l'application.
ALTER TABLE recruitment_notice
    DROP CONSTRAINT ck_notice_type,
    ADD CONSTRAINT ck_notice_type CHECK (
        notice_type IN ('CDI', 'CDD', 'STAGE', 'CONCOURS', 'CONSULTANCE', 'BOURSE', 'FORMATION'));
