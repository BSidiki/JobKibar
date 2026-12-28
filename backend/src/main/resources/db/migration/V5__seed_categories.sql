-- Catégories validées le 2026-12-28. Une catégorie déjà créée à la main avec le même code est conservée.
INSERT INTO category (code, name_fr, name_en) VALUES
    ('ADMINISTRATION', 'Administration publique et secrétariat', 'Public administration and office support'),
    ('COMPTABILITE_FINANCE', 'Comptabilité, finance et audit', 'Accounting, finance and audit'),
    ('BANQUE_ASSURANCE', 'Banque, assurance et microfinance', 'Banking, insurance and microfinance'),
    ('RH_DROIT', 'Ressources humaines et droit', 'Human resources and law'),
    ('INFORMATIQUE_TELECOMS', 'Informatique et télécommunications', 'IT and telecommunications'),
    ('SANTE_SOCIAL', 'Santé et action sociale', 'Health and social work'),
    ('EDUCATION_FORMATION', 'Éducation et formation', 'Education and training'),
    ('ONG_DEVELOPPEMENT', 'ONG, humanitaire et développement', 'NGOs, humanitarian aid and development'),
    ('AGRICULTURE_ENVIRONNEMENT', 'Agriculture, élevage et environnement', 'Agriculture, livestock and environment'),
    ('MINES_ENERGIE_INDUSTRIE', 'Mines, énergie et industrie', 'Mining, energy and industry'),
    ('BTP_ARCHITECTURE', 'BTP, génie civil et architecture', 'Construction, civil engineering and architecture'),
    ('TRANSPORT_LOGISTIQUE', 'Transport, logistique et achats', 'Transport, logistics and procurement'),
    ('COMMERCE_MARKETING', 'Commerce, vente et marketing', 'Trade, sales and marketing'),
    ('COMMUNICATION_CULTURE', 'Communication, médias et culture', 'Communication, media and culture'),
    ('HOTELLERIE_SERVICES', 'Hôtellerie, restauration et services', 'Hospitality, catering and services'),
    ('SECURITE_AUTRES', 'Sécurité, défense et autres métiers', 'Security, defence and other occupations')
ON CONFLICT (code) DO NOTHING;
