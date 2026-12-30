package bf.jobkibar.identity.application;

/** Comptes candidats par état. */
public record CandidateCounts(long total, long active, long unverified, long suspended) {
}
