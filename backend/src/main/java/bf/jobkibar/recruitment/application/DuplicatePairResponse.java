package bf.jobkibar.recruitment.application;

/**
 * Deux avis à comparer par un administrateur.
 *
 * @param samePage même page d'origine
 * @param likeness ressemblance des titres, en pourcentage
 */
public record DuplicatePairResponse(boolean samePage, int likeness, NoticeResponse first, NoticeResponse second) {
}
