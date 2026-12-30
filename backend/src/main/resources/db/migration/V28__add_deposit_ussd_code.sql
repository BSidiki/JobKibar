-- Code USSD à composer pour déposer. Il dépend de l'opérateur et du pays ; {montant} y est remplacé par le prix.
ALTER TABLE deposit_account
    ADD COLUMN ussd_code VARCHAR(60),
    ADD CONSTRAINT ck_deposit_account_ussd CHECK (ussd_code ~ '^[*#][0-9*#]*([{]montant[}][0-9*#]*)?#$');

-- Copie du code montré, montant compris.
ALTER TABLE deposit ADD COLUMN ussd_code VARCHAR(60);
