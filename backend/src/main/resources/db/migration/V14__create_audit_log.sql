-- Journal des actions sensibles.

-- Actions qui n'ont pas déjà leur propre historique : référentiels et connexions à l'administration.
CREATE TABLE audit_event (
    id            UUID         NOT NULL DEFAULT gen_random_uuid(),
    subject_type  VARCHAR(20)  NOT NULL,
    subject_id    UUID         NOT NULL,
    -- Nom au moment de l'action.
    subject_label VARCHAR(300) NOT NULL,
    action        VARCHAR(30)  NOT NULL,
    -- Valeurs enregistrées ou changements effectués, en clair. Jamais de mot de passe ni de clé.
    detail        TEXT,
    actor_id      UUID         NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL,
    CONSTRAINT pk_audit_event PRIMARY KEY (id),
    CONSTRAINT fk_audit_event_actor FOREIGN KEY (actor_id) REFERENCES app_user (id)
);

CREATE INDEX ix_audit_event_created ON audit_event (created_at);

-- Lecture commune de tous les historiques, sans recopier ce qu'ils contiennent déjà.
CREATE VIEW audit_log AS
SELECT entry.id, entry.subject_type, entry.subject_id, entry.subject_label, entry.action, entry.from_status,
       entry.to_status, entry.detail, entry.actor_id, actor.full_name AS actor_name, entry.created_at
FROM (
    SELECT id, subject_type, subject_id, subject_label, action,
           NULL::VARCHAR AS from_status, NULL::VARCHAR AS to_status, detail, actor_id, created_at
    FROM audit_event
    UNION ALL
    SELECT event.id, 'NOTICE', event.notice_id, notice.title, event.action,
           event.from_status, event.to_status, event.comment, event.actor_id, event.created_at
    FROM recruitment_notice_event event
    JOIN recruitment_notice notice ON notice.id = event.notice_id
    UNION ALL
    SELECT event.id, 'ACCOUNT', event.user_id, account.full_name, event.action,
           NULL, NULL, event.detail, event.actor_id, event.created_at
    FROM app_user_event event
    JOIN app_user account ON account.id = event.user_id
    UNION ALL
    -- Un signalement traité ne change plus. Son sujet est l'avis concerné.
    SELECT report.id, 'REPORT', report.notice_id, notice.title, report.status,
           NULL, NULL, report.comment, report.handled_by, report.handled_at
    FROM notice_report report
    JOIN recruitment_notice notice ON notice.id = report.notice_id
    WHERE report.handled_at IS NOT NULL
) entry
LEFT JOIN app_user actor ON actor.id = entry.actor_id;
