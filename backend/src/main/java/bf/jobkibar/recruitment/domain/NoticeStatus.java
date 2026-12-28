package bf.jobkibar.recruitment.domain;

/** Statuts définis par {@code docs/specifications/MVP.md}. Seul {@link #PUBLIE} est visible du public. */
public enum NoticeStatus {
    BROUILLON, A_VERIFIER, VALIDE, PUBLIE, SUSPENDU, EXPIRE, ARCHIVE, REJETE;

    /** Un avis validé ou publié ne se modifie pas : il repasse en brouillon, puis par une nouvelle validation. */
    public boolean isEditable() {
        return this == BROUILLON || this == A_VERIFIER;
    }
}
