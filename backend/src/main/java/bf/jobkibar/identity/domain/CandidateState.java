package bf.jobkibar.identity.domain;

/** État d'un compte candidat, vu par l'administration. Une suspension l'emporte sur une adresse à vérifier. */
public enum CandidateState {
    ACTIF, NON_VERIFIE, SUSPENDU
}
