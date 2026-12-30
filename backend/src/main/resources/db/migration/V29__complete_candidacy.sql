-- Suivi complété : heure et lieu de l'entretien, messages reçus de l'organisme. Les réponses se lisent et s'enregistrent toujours
-- avec leur candidature, et rien ne les cherche : un tableau JSON suffit.
ALTER TABLE candidacy
    ADD COLUMN interview_time  TIME,
    ADD COLUMN interview_place VARCHAR(300),
    ADD COLUMN replies         JSONB NOT NULL DEFAULT '[]';
