INSERT INTO country (code, name_fr, name_en) VALUES
    ('BF', 'Burkina Faso', 'Burkina Faso'),
    ('ML', 'Mali', 'Mali'),
    ('NE', 'Niger', 'Niger');

INSERT INTO app_role (code, name_fr, name_en) VALUES
    ('SUPER_ADMIN', 'Super administrateur', 'Super administrator'),
    ('ADMIN_RECRUITMENT', 'Administrateur recrutement', 'Recruitment administrator'),
    ('ADMIN_COMMERCIAL', 'Administrateur commercial', 'Commercial administrator');

-- Aucun compte n'est créé ici : le premier SUPER_ADMIN provient des variables d'environnement.
