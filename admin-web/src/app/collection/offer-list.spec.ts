import { Reference } from '../core/models';
import { formatInstructions, markdownFromHtml, readOfferList } from './offer-list';

const reference = (code: string, nameFr: string) =>
  ({ id: code, code, nameFr, nameEn: nameFr, active: true }) as Reference;
const COUNTRIES = [
  reference('BF', 'Burkina Faso'),
  reference('ML', 'Mali'),
  reference('NE', 'Niger'),
];
const CATEGORIES = [
  reference('SANTE_SOCIAL', 'Santé et action sociale'),
  reference('COMPTABILITE_FINANCE', 'Comptabilité, finance et audit'),
];
const read = (text: string) => readOfferList(text, COUNTRIES, CATEGORIES, '2026-12-30');

const MARKDOWN = `# Offres du 30 décembre 2026

Voici les offres retenues.

## 1. Bourses de la BID
- **Organisme :** Banque islamique de développement
- **Pays :** Burkina Faso, Mali et Niger
- **Date limite :** 8 janvier 2027
- **Type :** Bourse
- **Candidature :** [portail](https://bid.test/portail)
- **Avis d'origine :** [page BID](https://bid.test/bourses)

## 2. Responsable Administration, projet Liptako (H/F)
- **Organisme :** ALIMA (ONG médicale)
- **Pays :** Burkina Faso
- **Date limite :** 12 janvier 2027 selon ReliefWeb. L'offre peut fermer plus tôt.
- **Localité :** Dori
- **Type :** CDD de 6 mois, renouvelable
- **Domaine :** administration, finances, ressources humaines
- **Niveau d’étude :** diplôme supérieur souhaité
- **Nombre de postes :** non précisé
- **Description :** Gérer l'administration.
  Suivre le **budget**.
- **Candidature :** [formulaire ALIMA](https://alima.test/postuler?id=2)
- **Sources :** ALIMA, [ReliefWeb](https://reliefweb.test/job/2)
- **Publication :** 22 décembre 2026
- **Avis d'origine :** [page ALIMA](https://alima.test/poste_(2))

---
Note : deux offres ont été écartées.`;

describe('Lecture d’une liste d’offres', () => {
  it('lit la réponse en Markdown sans rien supposer', () => {
    const offers = read(MARKDOWN);
    expect(offers).toHaveLength(2);
    expect(offers[1].problems).toEqual([]);
    expect(offers[1].request).toEqual({
      sourceUrl: 'https://alima.test/poste_(2)',
      title: 'Responsable Administration, projet Liptako (H/F)',
      description: "Gérer l'administration.\n  Suivre le budget.",
      language: 'FR',
      organizationName: 'ALIMA (ONG médicale)',
      countryCode: 'BF',
      categoryCode: null,
      publicationDate: '2026-12-22',
      type: 'CDD',
      deadline: '2027-01-12',
      positionCount: null,
      educationLevel: 'diplôme supérieur souhaité',
      locality: 'Dori',
      applicationUrl: 'https://alima.test/postuler?id=2',
      comment: [
        "Date limite : 12 janvier 2027 selon ReliefWeb. L'offre peut fermer plus tôt.",
        'Type : CDD de 6 mois, renouvelable',
        'Domaine : administration, finances, ressources humaines',
        'Sources : ALIMA, ReliefWeb (https://reliefweb.test/job/2)',
      ].join('\n'),
    });
    expect(offers[1].warnings).toEqual([
      'Domaine à renseigner : la liste dit « administration, finances, ressources humaines ».',
    ]);
  });

  it('laisse vide un pays multiple et le garde dans l’historique', () => {
    const [offer] = read(MARKDOWN);
    expect(offer.request.type).toBe('BOURSE');
    expect(offer.request.countryCode).toBeNull();
    expect(offer.request.comment).toContain('Pays : Burkina Faso, Mali et Niger');
    expect(offer.warnings.join(' ')).toContain('Pays à renseigner');
    expect(offer.warnings.join(' ')).toContain('description, domaine, date de publication');
  });

  it('reconnaît un domaine abrégé s’il n’en désigne qu’un, et demande de le vérifier', () => {
    const offer = (domain: string) =>
      read(`Titre : Médecin\nDomaine : ${domain}\nAvis d'origine : https://a.test/1`)[0];
    const short = offer('Santé');
    expect(short.request.categoryCode).toBe('SANTE_SOCIAL');
    expect(short.request.comment).toContain('Domaine : Santé');
    expect(short.warnings).toContain('Domaine à vérifier : la liste dit « Santé ».');
    expect(offer('Santé et action sociale').warnings.join(' ')).not.toContain('Domaine à');
    expect(offer('Et').request.categoryCode).toBeNull();
    expect(offer('Santé animale').request.categoryCode).toBeNull();
  });

  it('lit le format conseillé, plusieurs paragraphes compris', () => {
    const offers = read(`\`\`\`
Titre : Infirmier
Organisme : Clinique d'essai
Pays : Niger
Date limite : 15/01/2027
Type : CDI
Domaine : Santé et action sociale
Nombre de postes : 25
Description : Premier paragraphe.

Second paragraphe : soins.
Lien de candidature : https://clinique.test/postuler
Date de publication : 2026-12-20
Avis d'origine : https://clinique.test/avis/1

Titre : Comptable
Domaine : Comptabilité, finance et audit
Avis d'origine : https://clinique.test/avis/2.
\`\`\``);
    expect(offers.map(({ request }) => request.title)).toEqual(['Infirmier', 'Comptable']);
    expect(offers[0]).toMatchObject({
      problems: [],
      warnings: [],
      request: {
        countryCode: 'NE',
        deadline: '2027-01-15',
        type: 'CDI',
        categoryCode: 'SANTE_SOCIAL',
        positionCount: 25,
        description: 'Premier paragraphe.\n\nSecond paragraphe : soins.',
        publicationDate: '2026-12-20',
        applicationUrl: 'https://clinique.test/postuler',
        comment: null,
      },
    });
    expect(offers[1].request.sourceUrl).toBe('https://clinique.test/avis/2');
    expect(offers[1].request.categoryCode).toBe('COMPTABILITE_FINANCE');
  });

  it('refuse une offre close, sans avis d’origine ou répétée', () => {
    const offers = read(`## Close
Date limite : 29 décembre 2026
Avis d'origine : https://a.test/1
## Sans lien
Avis d'origine : page de l'employeur
## Répétée
Avis d'origine : https://a.test/1`);
    expect(offers.map(({ problems }) => problems.length)).toEqual([1, 1, 1]);
    expect(offers[0].problems[0]).toContain('déjà passée');
    expect(offers[1].problems[0]).toContain('avis d’origine manque');
    expect(offers[2].problems[0]).toContain('même lien');
  });

  it.each([
    ['Date limite : 31/02/2027', 'deadline'],
    ['Date limite : 8 janvier 2027 au Mali, 9 janvier 2027 au Niger', 'deadline'],
    ['Type : CDD ou CDI', 'type'],
    ['Pays : Nigeria', 'countryCode'],
    ['Nombre de postes : 2 à 3', 'positionCount'],
  ])('ne tranche pas « %s »', (line, field) => {
    const [offer] = read(`Titre : Essai\n${line}\nAvis d'origine : https://a.test/1`);
    expect(offer.request[field as 'type']).toBeNull();
    expect(offer.request.comment).toBe(line);
  });

  it('retrouve les liens d’une réponse copiée à la souris', () => {
    const html = `<h2>1. Infirmier</h2><ul><li><strong>Pays :</strong> Mali</li>
      <li><p><strong>Avis d'origine :</strong> <a href="https://a.test/1">page</a></p></li></ul>`;
    const [offer] = read(markdownFromHtml(html)!);
    expect(offer.request).toMatchObject({
      title: 'Infirmier',
      countryCode: 'ML',
      sourceUrl: 'https://a.test/1',
    });
    expect(markdownFromHtml('<p>Sans lien</p>')).toBeNull();
  });

  it('donne une consigne avec les catégories actives', () => {
    const inactive = { ...reference('X', 'Retirée'), active: false };
    const text = formatInstructions(COUNTRIES, [...CATEGORIES, inactive]);
    expect(text).toContain('Santé et action sociale | Comptabilité, finance et audit');
    expect(text).not.toContain('Retirée');
  });
});
