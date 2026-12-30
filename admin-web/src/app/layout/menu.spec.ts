import { Session } from '../core/session';
import { findInMenu, menuFor } from './menu';

const session = (rights: Partial<Record<keyof Session, boolean>>) =>
  new Proxy({} as Session, {
    get: (_target, name) => () => rights[name as keyof Session] ?? false,
  });

describe('Menu', () => {
  const all = menuFor(
    session({
      canManageNotices: true,
      canManagePremium: true,
      canManageAdvertising: true,
      canManageAccounts: true,
    }),
  );
  const at = (url: string) => findInMenu(all, url)?.link?.label;

  it('retrouve la page affichée, filtres compris', () => {
    expect(at('/avis')).toBe('Tous les avis');
    expect(at('/avis?status=PUBLIE&page=2')).toBe('Publiés');
    expect(at('/avis?status=REJETE')).toBe('Tous les avis');
    expect(at('/collecte')).toBe('Vue d’ensemble');
    expect(at('/collecte/avis?etape=nouveaux')).toBe('Avis détectés');
    expect(at('/collecte/import')).toBe('Importer une liste');
    expect(at('/avis/n1/modifier?status=PUBLIE')).toBe('Tous les avis');
    expect(at('/campagnes/annonceurs')).toBe('Annonceurs');
    expect(at('/campagnes/emplacements')).toBe('Emplacements publicitaires');
    expect(at('/abonnements?statut=EXPIRE')).toBe('Abonnements Premium');
    expect(findInMenu(all, '/statistiques?onglet=paiements')?.group.label).toBe(
      'Statistiques & Rapports',
    );
    expect(at('/campagnes/c1')).toBe('Campagnes publicitaires');
    expect(findInMenu(all, '/tableau-de-bord')?.group.label).toBe('Tableau de bord');
    expect(at('/comptes/u1')).toBe('Administrateurs');
    expect(at('/candidats?etat=SUSPENDU')).toBe('Candidats (Utilisateurs)');
    expect(at('/parametres')).toBe('Paramètres généraux');
    expect(findInMenu(all, '/mon-compte')).toBeNull();
  });

  it('ne montre à chaque rôle que ses pages', () => {
    const labels = (rights: Parameters<typeof session>[0]) =>
      menuFor(session(rights)).map((group) => group.label);
    expect(labels({ canManagePremium: true, canManageAdvertising: true })).toEqual([
      'Tableau de bord',
      'Abonnements & Paiements',
      'Publicités & Annonceurs',
      'Statistiques & Rapports',
    ]);
    const security = menuFor(session({ canManageNotices: true })).at(-1)!;
    expect(security.links.map((link) => link.label)).toEqual(['Signalements']);
    expect(labels({ mustChangePassword: true })).toEqual([]);
  });
});
