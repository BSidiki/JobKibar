-- Préférences de notification : sortes d'offres à taire, et rythme des e-mails d'alerte.

ALTER TABLE alert_recipient
    -- Un tableau vide ne tait rien.
    ADD COLUMN muted_types     VARCHAR(20)[] NOT NULL DEFAULT '{}',
    -- IMMEDIATE : aussi souvent que l'abonnement le permet, donc chaque jour sans Premium.
    ADD COLUMN alert_frequency VARCHAR(20)   NOT NULL DEFAULT 'IMMEDIATE',
    ADD CONSTRAINT ck_alert_recipient_frequency
        CHECK (alert_frequency IN ('IMMEDIATE', 'QUOTIDIENNE', 'HEBDOMADAIRE'));
