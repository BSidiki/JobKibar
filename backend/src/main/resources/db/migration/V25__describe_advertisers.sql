-- Type et pays d'un annonceur, facultatifs : ceux déjà enregistrés restent à compléter.
ALTER TABLE advertiser
    ADD COLUMN kind       VARCHAR(20),
    ADD COLUMN country_id UUID,
    ADD CONSTRAINT ck_advertiser_kind CHECK (kind IN ('ENTREPRISE', 'BANQUE', 'INSTITUTION', 'MINISTERE', 'ONG')),
    ADD CONSTRAINT fk_advertiser_country FOREIGN KEY (country_id) REFERENCES country (id);

-- Chiffres commerciaux d'une période.
CREATE INDEX ix_payment_created ON payment (created_at DESC);
CREATE INDEX ix_payment_confirmed ON payment (confirmed_at) WHERE confirmed_at IS NOT NULL;
CREATE INDEX ix_campaign_daily_stat_day ON campaign_daily_stat (day);
