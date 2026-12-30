import { NOTICE_TYPES, NoticeType, OfferImport, Reference } from '../core/models';
import { TYPE_LABELS } from '../notices/labels';

/** Offre lue dans une liste collée. */
export interface ListedOffer {
  request: OfferImport;
  /** Empêchent l'import tant que la liste n'est pas corrigée. */
  problems: string[];
  /** Ce que l'administrateur devra compléter ou contrôler dans le brouillon. */
  warnings: string[];
}

type Field =
  | 'title'
  | 'organization'
  | 'country'
  | 'deadline'
  | 'locality'
  | 'type'
  | 'category'
  | 'education'
  | 'positions'
  | 'description'
  | 'application'
  | 'sources'
  | 'publication'
  | 'origin';

/** Libellés reconnus, sans majuscule ni accent. */
const LABELS: Record<Field, string[]> = {
  title: ['titre', "titre de l'offre"],
  organization: ['organisme', 'employeur'],
  country: ['pays'],
  deadline: ['date limite', 'date limite de candidature'],
  locality: ['localite', 'lieu'],
  type: ['type', "type d'opportunite", "type d'opportunites", 'type de contrat'],
  category: ['domaine', 'categorie'],
  education: ['niveau', "niveau d'etude", "niveau d'etudes"],
  positions: ['nombre de postes', 'nombre de poste', 'postes'],
  description: ['description', 'description en quelques lignes'],
  application: ['candidature', 'lien de candidature'],
  sources: ['source', 'sources'],
  publication: ['publication', 'date de publication', 'date de publication par la source'],
  origin: ["avis d'origine", "lien vers l'avis d'origine", "lien de l'avis d'origine"],
};
const FIELD_OF = new Map(
  Object.entries(LABELS).flatMap(([field, labels]) =>
    labels.map((label) => [label, field as Field] as const),
  ),
);

const HEADING = /^\s*(#{1,6})\s+(.+?)\s*#*$/;
const BOLD_HEADING = /^\s*\*\*\s*(\d+\s*[.)].+?)\*\*\s*$/;
const LABELLED =
  /^\s*(?:[-*•+]\s+)?(?:\*\*|__)?\s*([^:*_]{2,60}?)\s*(?:\*\*|__)?\s*:\s*(?:\*\*|__)?\s*(.*)$/;
const RULE = /^\s*(?:-{3,}|\*{3,}|_{3,}|`{3}.*)\s*$/;
const LINK = /\[([^\]]*)\]\(\s*<?((?:[^\s()<>]|\([^\s()]*\))+)>?[^)]*\)/g;
const ADDRESS = /https?:\/\/[^\s<>"'\])]+(?:\([^\s()]*\)[^\s<>"'\])]*)*/i;
const MONTHS = [
  'janvier',
  'fevrier',
  'mars',
  'avril',
  'mai',
  'juin',
  'juillet',
  'aout',
  'septembre',
  'octobre',
  'novembre',
  'decembre',
];
const DATE = new RegExp(
  `\\b(?:(\\d{4})-(\\d{2})-(\\d{2})|(\\d{1,2})/(\\d{1,2})/(\\d{4})|(\\d{1,2})(?:er)? (${MONTHS.join('|')}) (\\d{4}))\\b`,
  'g',
);
const COMMENT_LIMIT = 1000;

/** Lit une liste d'offres en Markdown ou en lignes « Libellé : valeur ». Une information douteuse reste vide. */
export function readOfferList(
  text: string,
  countries: Reference[],
  categories: Reference[],
  today: string,
): ListedOffer[] {
  const offers = split(text).map((fields) => toOffer(fields, countries, categories, today));
  offers.forEach((offer, index) => {
    const address = offer.request.sourceUrl;
    if (address && offers.slice(0, index).some(({ request }) => request.sourceUrl === address)) {
      offer.problems.push(
        'Une offre précédente a le même lien vers l’avis d’origine. Donnez le lien propre à celle-ci.',
      );
    }
  });
  return offers;
}

type Fields = Partial<Record<Field, string>>;

/** Un titre de section ou une ligne « Titre : » ouvre une offre. Une section sans aucun champ est ignorée. */
function split(text: string): Fields[] {
  const offers: Fields[] = [];
  let level = 0;
  let heading: string | undefined;
  let current: Fields | null = null;
  let field: Field | null = null;
  const append = (line: string) => {
    if (current && field) {
      current[field] += `\n${line}`;
    }
  };
  for (const line of text.replace(/[\u00a0\u202f]/g, ' ').split(/\r?\n/)) {
    const mark = HEADING.exec(line);
    const title = mark?.[2] ?? BOLD_HEADING.exec(line)?.[1];
    if (title) {
      const depth = mark?.[1].length ?? 6;
      field = null;
      // Un sous-titre à l'intérieur d'une offre ne la coupe pas.
      if (!current || depth <= level) {
        heading = title;
        level = depth;
        current = null;
      }
      continue;
    }
    if (RULE.test(line)) {
      field = null;
      continue;
    }
    const labelled = LABELLED.exec(line);
    const found = labelled && FIELD_OF.get(simplify(labelled[1]));
    if (found && (found === 'title' || current?.[found] === undefined)) {
      if (!current || (found === 'title' && Object.keys(current).some((key) => key !== 'title'))) {
        current = heading ? { title: heading } : {};
        heading = undefined;
        offers.push(current);
      }
      current[found] = labelled[2];
      field = found;
    } else if (!line.trim() && field !== 'description') {
      field = null;
    } else {
      append(line);
    }
  }
  return offers;
}

function toOffer(
  fields: Fields,
  countries: Reference[],
  categories: Reference[],
  today: string,
): ListedOffer {
  const problems: string[] = [];
  const warnings: string[] = [];
  /** Ce qui n'entre pas tel quel dans un champ de l'avis reste lisible dans son historique. */
  const kept: string[] = [];
  const value = (field: Field) => {
    const text = plain(fields[field] ?? '');
    return /^(non (precise|communique|indique|renseigne|mentionne)e?s?\.?|n\/?a|[-–—]|)$/.test(
      simplify(text),
    )
      ? null
      : text;
  };
  const keep = (label: string, text: string) => kept.push(`${label} : ${text}`);
  /** Garde le texte d'origine s'il dit plus que ce qui a été compris. */
  const understood = <T>(label: string, text: string, exact: string | null, result: T | null) => {
    if (result === null || simplify(text).replace(/\.$/, '') !== exact) {
      keep(label, text);
    }
    if (result === null) {
      warnings.push(`${label} à renseigner : la liste dit « ${text} ».`);
    }
    return result;
  };
  const short = (label: string, field: Field, limit: number) => {
    const text = value(field)?.replace(/\s+/g, ' ') ?? null;
    return text && text.length > limit ? understood<string>(label, text, null, null) : text;
  };
  const date = (label: string, field: Field) => {
    const text = value(field);
    if (!text) {
      return null;
    }
    const matches = [...simplify(text).matchAll(DATE)];
    const dates = new Set(matches.map(toIsoDate));
    const [only] = dates;
    return understood(label, text, matches[0]?.[0] ?? null, dates.size === 1 ? only : null);
  };
  const one = <T>(label: string, field: Field, choices: { name: string; result: T }[]) => {
    const text = value(field);
    if (!text) {
      return null;
    }
    const simple = simplify(text);
    const found = choices.filter(({ name }) => containsWords(simple, simplify(name)));
    return found.length === 1
      ? understood(label, text, simplify(found[0].name), found[0].result)
      : understood<T>(label, text, null, null);
  };

  const title = clean(fields.title ?? '').replace(/^(?:offre\s*)?\d+\s*[.):–-]\s*/i, '');
  if (!title) {
    problems.push('Le titre manque.');
  } else if (title.length > 300) {
    problems.push('Le titre dépasse 300 caractères.');
  }
  const sourceUrl = address(fields.origin);
  if (!sourceUrl) {
    problems.push(
      'Le lien vers l’avis d’origine manque. Ajoutez son adresse complète, commençant par https://.',
    );
  }

  const country = one(
    'Pays',
    'country',
    countries
      .filter(({ active }) => active)
      .map(({ nameFr, code }) => ({ name: nameFr, result: code })),
  );
  const deadline = date('Date limite', 'deadline');
  if (deadline && deadline < today) {
    problems.push('La date limite est déjà passée.');
  }
  const type = one<NoticeType>(
    'Type',
    'type',
    NOTICE_TYPES.map((code) => ({ name: TYPE_LABELS[code], result: code })),
  );
  const domains = categories
    .filter(({ active }) => active)
    .map(({ nameFr, code }) => ({ name: nameFr, result: code }));
  const cited = value('category');
  const near = cited ? domains.filter(({ name }) => namesPart(cited, name)) : [];
  let category: string | null;
  if (cited && near.length === 1) {
    category = near[0].result;
    if (simplify(cited) !== simplify(near[0].name)) {
      keep('Domaine', cited);
      warnings.push(`Domaine à vérifier : la liste dit « ${cited} ».`);
    }
  } else {
    category = one('Domaine', 'category', domains);
  }
  const positionsText = value('positions');
  const positions = positionsText && /^(\d{1,6})(?: postes?)?$/.exec(simplify(positionsText));
  const positionCount =
    positionsText &&
    understood(
      'Nombre de postes',
      positionsText,
      positions ? positions[0] : null,
      positions && Number(positions[1]) > 0 ? Number(positions[1]) : null,
    );
  const publicationDate = date('Date de publication', 'publication');
  const organizationName = short('Organisme', 'organization', 200);
  const educationLevel = short('Niveau d’étude', 'education', 150);
  const locality = short('Localité', 'locality', 150);
  const description = value('description');

  const application = value('application');
  const applicationUrl = address(fields.application);
  if (application && !isOnlyLink(fields.application!)) {
    keep('Candidature', application);
    if (!applicationUrl) {
      warnings.push(`Pas de lien de candidature : la liste dit « ${application} ».`);
    }
  }
  const sources = value('sources');
  if (sources) {
    keep('Sources', sources);
  }

  const absent = [
    !description && 'description',
    !organizationName && 'organisme',
    !value('country') && 'pays',
    !value('category') && 'domaine',
    !value('publication') && 'date de publication',
  ].filter(Boolean);
  if (absent.length) {
    warnings.push(`Absent de la liste, à compléter avant la validation : ${absent.join(', ')}.`);
  }
  const comment = kept.join('\n');
  return {
    request: {
      sourceUrl: sourceUrl ?? '',
      title,
      description,
      language: description ? 'FR' : null,
      organizationName,
      countryCode: country,
      categoryCode: category,
      publicationDate,
      type,
      deadline,
      positionCount: positionCount || null,
      educationLevel,
      locality,
      applicationUrl,
      comment:
        comment.length > COMMENT_LIMIT
          ? `${comment.slice(0, COMMENT_LIMIT - 1)}…`
          : comment || null,
    },
    problems,
    warnings,
  };
}

/** Sans majuscule ni accent, apostrophes et espaces unifiés. */
function simplify(text: string): string {
  return text
    .normalize('NFD')
    .replace(/\p{M}/gu, '')
    .replace(/[’`]/g, "'")
    .replace(/\s+/g, ' ')
    .trim()
    .toLowerCase();
}

/** Texte sans mise en forme Markdown ; l'adresse d'un lien suit son intitulé. */
function plain(markdown: string): string {
  return markdown
    .replace(LINK, (_link, label: string, target: string) =>
      label === target ? target : `${label} (${target})`,
    )
    .replace(/\*\*|__/g, '')
    .trim();
}

function clean(title: string): string {
  return plain(title).replace(/\s+/g, ' ');
}

function address(markdown = ''): string | null {
  for (const [, , target] of markdown.matchAll(LINK)) {
    if (/^https?:\/\//i.test(target)) {
      return target;
    }
  }
  return ADDRESS.exec(markdown)?.[0].replace(/[.,;:!?]+$/, '') ?? null;
}

function isOnlyLink(markdown: string): boolean {
  const link = address(markdown);
  return (
    !!link &&
    (markdown.trim().replace(/^<|>$/g, '') === link ||
      !markdown.replace(LINK, '').replace(/\.$/, '').trim())
  );
}

function containsWords(text: string, words: string): boolean {
  return ` ${text.replace(/[^a-z0-9]+/g, ' ')} `.includes(` ${words.replace(/[^a-z0-9]+/g, ' ')} `);
}

/** Vrai si tous les mots de `text` sont dans `name` : « Santé » désigne « Santé et action sociale ». */
function namesPart(text: string, name: string): boolean {
  const words = (value: string) => simplify(value).match(/[a-z0-9]{2,}/g) ?? [];
  const cited = words(text).filter(
    (word) => !['et', 'de', 'du', 'des', 'la', 'le', 'les'].includes(word),
  );
  const known = new Set(words(name));
  return cited.length > 0 && cited.every((word) => known.has(word));
}

/** Null si la date n'existe pas au calendrier. */
function toIsoDate(match: RegExpMatchArray): string | null {
  const [year, month, day] = match[1]
    ? [match[1], match[2], match[3]]
    : match[4]
      ? [match[6], match[5], match[4]]
      : [match[9], String(MONTHS.indexOf(match[8]) + 1), match[7]];
  const iso = `${year}-${month.padStart(2, '0')}-${day.padStart(2, '0')}`;
  const date = new Date(`${iso}T00:00:00Z`);
  return !Number.isNaN(date.getTime()) && date.toISOString().startsWith(iso) ? iso : null;
}

/**
 * Convertit en Markdown une réponse copiée à la souris, dont le texte brut a perdu l'adresse des liens.
 * Null si elle ne contient aucun lien web. Le contenu n'est jamais affiché ni exécuté.
 */
export function markdownFromHtml(html: string): string | null {
  const body = new DOMParser().parseFromString(html, 'text/html').body;
  if (!body.querySelector('a[href^="http"]')) {
    return null;
  }
  const read = (node: Node): string => {
    if (node.nodeType === Node.TEXT_NODE) {
      const text = node.textContent ?? '';
      return node.parentElement?.closest('pre') ? text : text.replace(/\s+/g, ' ');
    }
    if (!(node instanceof Element) || ['SCRIPT', 'STYLE'].includes(node.tagName)) {
      return '';
    }
    const content = [...node.childNodes].map(read).join('');
    const target = node.getAttribute('href');
    switch (node.tagName) {
      case 'A':
        return target && content.trim() ? `[${content.trim()}](${target})` : content;
      case 'BR':
        return '\n';
      case 'HR':
        return '\n---\n';
      case 'LI':
        return `\n- ${content.trim()}`;
      case 'H1':
      case 'H2':
      case 'H3':
      case 'H4':
      case 'H5':
      case 'H6':
        return `\n\n${'#'.repeat(Number(node.tagName[1]))} ${content.trim()}\n`;
      case 'P':
      case 'DIV':
      case 'PRE':
      case 'UL':
      case 'OL':
        return `\n${content}\n`;
      default:
        return content;
    }
  };
  return read(body)
    .replace(/[ \t]+\n/g, '\n')
    .replace(/\n{3,}/g, '\n\n')
    .trim();
}

/** Consigne à ajouter à la demande de collecte, pour une liste lue sans hésitation. */
export function formatInstructions(countries: Reference[], categories: Reference[]): string {
  const names = (references: Reference[]) =>
    references
      .filter(({ active }) => active)
      .map(({ nameFr }) => nameFr)
      .join(' | ');
  return `Donne la liste dans un seul bloc de code, sans tableau. Écris les adresses en entier. Pour chaque offre, reprends exactement ces lignes, dans cet ordre :

Titre : 
Organisme : nom officiel seulement, sans commentaire
Pays : un seul parmi ${names(countries)}. Si l'offre en concerne plusieurs, écris-les tous.
Date limite : JJ/MM/AAAA
Localité : 
Type : un seul parmi ${NOTICE_TYPES.map((type) => TYPE_LABELS[type]).join(' | ')}
Domaine : un seul, recopié tel quel, parmi ${names(categories)}
Niveau d'étude : 
Nombre de postes : un nombre
Description : quelques lignes rédigées avec tes propres mots, en français
Lien de candidature : https://...
Sources : 
Date de publication : JJ/MM/AAAA
Avis d'origine : https://... (page de l'employeur ou de l'organisme, propre à cette offre)

Laisse une ligne vide entre deux offres. Écris « Non précisé » si une information manque : n'invente rien.`;
}
