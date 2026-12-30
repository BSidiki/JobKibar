package bf.jobkibar.payment.domain;

public enum DepositStatus {
    /** Le numéro a été montré ; la personne n'a encore rien déclaré. */
    ATTENDU,
    A_VERIFIER,
    VALIDE,
    /** L'administrateur n'a pas retrouvé ce dépôt. La personne peut corriger sa déclaration. */
    REFUSE
}
