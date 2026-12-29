-- Traduction d'un avis dans l'autre langue. Elle s'ajoute à l'original, qui n'est jamais modifié.

-- Empreinte du texte original. Une traduction n'est servie que si elle correspond encore à ce texte.
-- Même calcul que RecruitmentNotice.originalFingerprint().
CREATE FUNCTION notice_fingerprint(language TEXT, title TEXT, description TEXT) RETURNS TEXT
    LANGUAGE sql IMMUTABLE STRICT PARALLEL SAFE
AS $$ SELECT md5(language || E'\n' || title || E'\n' || description) $$;

CREATE TABLE notice_translation (
    id                   UUID         NOT NULL DEFAULT gen_random_uuid(),
    version              BIGINT       NOT NULL DEFAULT 0,
    notice_id            UUID         NOT NULL,
    language             VARCHAR(2)   NOT NULL,
    title                VARCHAR(300) NOT NULL,
    description          TEXT         NOT NULL,
    -- Texte original à partir duquel la traduction a été faite.
    original_fingerprint VARCHAR(32)  NOT NULL,
    -- NULL : traduction pas encore relue, donc invisible du public.
    verified_by          UUID,
    verified_at          TIMESTAMPTZ,
    search_text          TEXT GENERATED ALWAYS AS (normalize_search(title || ' ' || description)) STORED,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT pk_notice_translation PRIMARY KEY (id),
    -- Deux langues seulement : un avis a au plus une traduction.
    CONSTRAINT uk_notice_translation_notice UNIQUE (notice_id),
    CONSTRAINT fk_notice_translation_notice FOREIGN KEY (notice_id) REFERENCES recruitment_notice (id),
    CONSTRAINT fk_notice_translation_verified_by FOREIGN KEY (verified_by) REFERENCES app_user (id),
    CONSTRAINT ck_notice_translation_language CHECK (language IN ('FR', 'EN')),
    CONSTRAINT ck_notice_translation_text CHECK (btrim(title) <> '' AND btrim(description) <> ''),
    CONSTRAINT ck_notice_translation_verified CHECK ((verified_by IS NULL) = (verified_at IS NULL))
);

-- Texte de recherche de la traduction visible du public, ou NULL s'il n'y en a pas.
CREATE FUNCTION notice_translation_search_text(searched_notice UUID) RETURNS TEXT
    LANGUAGE sql STABLE STRICT PARALLEL SAFE
AS $$
    SELECT translation.search_text
    FROM public.notice_translation translation
    JOIN public.recruitment_notice notice ON notice.id = translation.notice_id
    WHERE translation.notice_id = searched_notice
      AND translation.verified_at IS NOT NULL
      AND translation.original_fingerprint =
          public.notice_fingerprint(notice.language, notice.title, notice.description)
$$;
