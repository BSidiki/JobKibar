-- « 3 mois » et non « 3 Mois » : seules les formules de départ, si leur nom n'a pas été changé.
UPDATE premium_plan SET name_fr = lower(name_fr) WHERE name_fr IN ('1 Mois', '3 Mois', '6 Mois', '12 Mois');
UPDATE premium_plan SET name_en = lower(name_en) WHERE name_en IN ('1 Month', '3 Months', '6 Months', '12 Months');
