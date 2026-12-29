-- Documents PDF d'origine des avis. Le fichier est dans le stockage S3 ; la base garde ses métadonnées.

CREATE TABLE notice_document (
    id           UUID         NOT NULL DEFAULT gen_random_uuid(),
    notice_id    UUID         NOT NULL,
    kind         VARCHAR(20)  NOT NULL,
    -- Nom donné par l'administrateur, nettoyé. Il ne sert jamais à désigner l'objet stocké.
    file_name    VARCHAR(200) NOT NULL,
    content_type VARCHAR(100) NOT NULL,
    size_bytes   BIGINT       NOT NULL,
    sha256       CHAR(64)     NOT NULL,
    object_key   VARCHAR(200) NOT NULL,
    created_by   UUID         NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL DEFAULT now(),
    -- Un document retiré n'est plus servi, mais sa ligne et son fichier sont conservés.
    removed_by   UUID,
    removed_at   TIMESTAMPTZ,
    CONSTRAINT pk_notice_document PRIMARY KEY (id),
    CONSTRAINT uk_notice_document_object_key UNIQUE (object_key),
    CONSTRAINT fk_notice_document_notice FOREIGN KEY (notice_id) REFERENCES recruitment_notice (id),
    CONSTRAINT fk_notice_document_created_by FOREIGN KEY (created_by) REFERENCES app_user (id),
    CONSTRAINT fk_notice_document_removed_by FOREIGN KEY (removed_by) REFERENCES app_user (id),
    CONSTRAINT ck_notice_document_kind CHECK (kind IN ('AVIS_ORIGINAL', 'PIECE_JOINTE')),
    CONSTRAINT ck_notice_document_file_name CHECK (btrim(file_name) <> ''),
    CONSTRAINT ck_notice_document_content_type CHECK (content_type = 'application/pdf'),
    CONSTRAINT ck_notice_document_size CHECK (size_bytes > 0),
    CONSTRAINT ck_notice_document_sha256 CHECK (sha256 ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_notice_document_removed CHECK ((removed_by IS NULL) = (removed_at IS NULL))
);

-- Un même fichier n'est joint qu'une fois à un avis. Sert aussi à lister les documents d'un avis.
CREATE UNIQUE INDEX uk_notice_document_content ON notice_document (notice_id, sha256) WHERE removed_at IS NULL;
