-- Revue des doublons : paires d'avis qu'un administrateur a comparées et jugées différentes.
CREATE TABLE notice_distinct_pair (
    -- Une paire n'a qu'une écriture : le plus petit identifiant d'abord.
    first_id   UUID        NOT NULL,
    second_id  UUID        NOT NULL,
    decided_by UUID        NOT NULL,
    decided_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT pk_notice_distinct_pair PRIMARY KEY (first_id, second_id),
    CONSTRAINT fk_distinct_pair_first FOREIGN KEY (first_id) REFERENCES recruitment_notice (id) ON DELETE CASCADE,
    CONSTRAINT fk_distinct_pair_second FOREIGN KEY (second_id) REFERENCES recruitment_notice (id) ON DELETE CASCADE,
    CONSTRAINT fk_distinct_pair_decided_by FOREIGN KEY (decided_by) REFERENCES app_user (id),
    CONSTRAINT ck_distinct_pair_order CHECK (first_id < second_id)
);

CREATE INDEX ix_distinct_pair_second ON notice_distinct_pair (second_id);

-- Rapproche les titres proches sans comparer chaque avis à tous les autres.
CREATE INDEX ix_notice_title_trgm ON recruitment_notice USING gin (normalize_search(title) gin_trgm_ops);
