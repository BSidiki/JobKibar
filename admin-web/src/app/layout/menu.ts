import { Session } from '../core/session';
import { IconName } from '../shared/icon-paths';

export interface MenuLink {
  label: string;
  path: string;
  params?: Record<string, string>;
}

export interface MenuGroup {
  label: string;
  icon: IconName;
  /** Page ouverte directement ; un groupe sans page se déplie. */
  path?: string;
  links: MenuLink[];
}

/** Menu selon les droits de la personne. Seules les pages qui existent y figurent. */
export function menuFor(session: Session): MenuGroup[] {
  const recruitment = session.canManageNotices();
  const groups: (MenuGroup | false)[] = [
    !session.mustChangePassword() && {
      label: 'Tableau de bord',
      icon: 'home',
      path: '/tableau-de-bord',
      links: [],
    },
    recruitment && {
      label: 'Recrutements',
      icon: 'briefcase',
      links: [
        { label: 'Tous les avis', path: '/avis' },
        { label: 'En validation', path: '/avis', params: { status: 'A_VERIFIER' } },
        { label: 'Publiés', path: '/avis', params: { status: 'PUBLIE' } },
        { label: 'Expirés', path: '/avis', params: { status: 'EXPIRE' } },
        { label: 'Brouillons', path: '/avis', params: { status: 'BROUILLON' } },
      ],
    },
    recruitment && {
      label: 'Collecte & Référentiels',
      icon: 'database',
      links: [
        { label: 'Vue d’ensemble', path: '/collecte' },
        { label: 'Importer une liste', path: '/collecte/import' },
        { label: 'Avis détectés', path: '/collecte/avis' },
        { label: 'Vérification', path: '/collecte/verification' },
        { label: 'Sources officielles', path: '/sources' },
        { label: 'Organismes', path: '/organismes' },
        { label: 'Catégories', path: '/categories' },
        { label: 'Secteurs d’activité', path: '/secteurs' },
        { label: 'Détection des doublons', path: '/doublons' },
      ],
    },
    session.canManagePremium() && {
      label: 'Abonnements & Paiements',
      icon: 'credit-card',
      links: [
        { label: 'Tableau de bord commercial', path: '/commercial' },
        { label: 'Abonnements Premium', path: '/abonnements' },
        { label: 'Formules et tarifs', path: '/formules' },
        { label: 'Paiements Mobile Money', path: '/paiements' },
        { label: 'Dépôts à vérifier', path: '/depots' },
        { label: 'Numéros de dépôt', path: '/depots/numeros' },
      ],
    },
    session.canManageAdvertising() && {
      label: 'Publicités & Annonceurs',
      icon: 'speakerphone',
      links: [
        { label: 'Annonceurs', path: '/campagnes/annonceurs' },
        { label: 'Campagnes publicitaires', path: '/campagnes' },
        { label: 'Emplacements publicitaires', path: '/campagnes/emplacements' },
      ],
    },
    session.canManagePremium() && {
      label: 'Statistiques & Rapports',
      icon: 'chart-bar',
      path: '/statistiques',
      links: [],
    },
    (recruitment || session.canManageAccounts()) && {
      label: 'Utilisateurs & Sécurité',
      icon: 'user',
      links: [
        ...(session.canManageAccounts()
          ? [
              { label: 'Candidats (Utilisateurs)', path: '/candidats' },
              { label: 'Administrateurs', path: '/comptes' },
              { label: 'Rôles & Permissions', path: '/roles' },
            ]
          : []),
        ...(recruitment ? [{ label: 'Signalements', path: '/signalements' }] : []),
        ...(session.canManageAccounts()
          ? [
              { label: 'Paramètres généraux', path: '/parametres' },
              { label: 'Journal d’audit', path: '/journal' },
            ]
          : []),
      ],
    },
  ];
  return groups.filter((group) => !!group);
}

export interface MenuPosition {
  group: MenuGroup;
  link: MenuLink | null;
}

/** Entrée du menu qui correspond le mieux à cette adresse : filtres d'abord, puis adresse la plus précise. */
export function findInMenu(groups: MenuGroup[], url: string): MenuPosition | null {
  const { pathname, searchParams } = new URL(url, 'http://localhost');
  let best: (MenuPosition & { score: number }) | null = null;
  const consider = (group: MenuGroup, link: MenuLink | null, path: string) => {
    const params = Object.entries(link?.params ?? {});
    const matches =
      (pathname === path || pathname.startsWith(`${path}/`)) &&
      params.every(([name, value]) => pathname === path && searchParams.get(name) === value);
    const score = params.length * 1000 + path.length;
    if (matches && (!best || score > best.score)) {
      best = { group, link, score };
    }
  };
  for (const group of groups) {
    if (group.path) {
      consider(group, null, group.path);
    }
    group.links.forEach((link) => consider(group, link, link.path));
  }
  return best;
}
