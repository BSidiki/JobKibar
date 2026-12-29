import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Service, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { TokenResponse, User } from './models';

const STORAGE_KEY = 'jobkibar.admin.session';
/** Cookie sans date de fin : le navigateur l'oublie en se fermant. */
const OPEN_COOKIE = 'jobkibar.admin.open';
const LOCK_NAME = 'jobkibar.admin.refresh';
const NOTICE_ROLES = ['SUPER_ADMIN', 'ADMIN_RECRUITMENT'];
const PREMIUM_ROLES = ['SUPER_ADMIN', 'ADMIN_COMMERCIAL'];
const ADVERTISING_ROLES = ['SUPER_ADMIN', 'ADMIN_COMMERCIAL'];
const ACCOUNT_ROLES = ['SUPER_ADMIN'];

/**
 * Session de l'administrateur, partagée entre les onglets par localStorage.
 *
 * Un jeton de renouvellement ne sert qu'une fois et sa réutilisation ferme la session : un verrou commun
 * à tous les onglets garantit donc un seul renouvellement à la fois.
 */
@Service()
export class Session {
  private readonly http = inject(HttpClient);
  private readonly tokens = signal(read());

  readonly user = computed<User | null>(() => this.tokens()?.user ?? null);
  readonly accessToken = computed(() => this.tokens()?.accessToken ?? null);
  /** Confort d'affichage seulement : c'est le backend qui contrôle les droits. */
  readonly canManageNotices = computed(() => this.hasRole(NOTICE_ROLES));
  readonly canManagePremium = computed(() => this.hasRole(PREMIUM_ROLES));
  readonly canManageAdvertising = computed(() => this.hasRole(ADVERTISING_ROLES));
  readonly canManageAccounts = computed(() => this.hasRole(ACCOUNT_ROLES));
  readonly mustChangePassword = computed(() => this.user()?.mustChangePassword ?? false);

  constructor() {
    // Connexion, déconnexion ou renouvellement dans un autre onglet (clé nulle : stockage vidé).
    window.addEventListener('storage', (event) => {
      if (event.key === STORAGE_KEY || event.key === null) {
        this.tokens.set(read());
      }
    });
  }

  /** Sans `remember`, la session se termine à la fermeture du navigateur. */
  async login(email: string, password: string, remember = true): Promise<void> {
    const response = await firstValueFrom(
      this.http.post<TokenResponse>('/api/v1/auth/login', { email, password }),
    );
    this.save(response, remember);
  }

  /** L'API ferme toutes les sessions du compte et rend de nouveaux jetons pour celle-ci. */
  async changePassword(currentPassword: string, newPassword: string): Promise<void> {
    const response = await firstValueFrom(
      this.http.post<TokenResponse>('/api/v1/account/password', { currentPassword, newPassword }),
    );
    this.save(response);
  }

  /** Ferme la session ici tout de suite, puis la révoque sur le serveur si celui-ci est joignable. */
  logout(): void {
    const refreshToken = read()?.refreshToken;
    this.save(null);
    if (refreshToken) {
      this.http.post('/api/v1/auth/logout', { refreshToken }).subscribe({ error: () => undefined });
    }
  }

  /**
   * Remplace un jeton d'accès refusé. Renvoie null si la session est terminée ; une panne réseau est
   * propagée sans fermer la session.
   */
  refresh(rejectedToken: string): Promise<string | null> {
    return exclusively(async () => {
      const current = read();
      if (current?.accessToken !== rejectedToken) {
        // Déjà renouvelé, ou fermé, pendant l'attente du verrou.
        this.tokens.set(current);
        return current?.accessToken ?? null;
      }
      try {
        const response = await firstValueFrom(
          this.http.post<TokenResponse>('/api/v1/auth/refresh', {
            refreshToken: current.refreshToken,
          }),
        );
        if (read()?.refreshToken !== current.refreshToken) {
          return null; // Déconnexion pendant l'appel : ne pas rouvrir la session.
        }
        this.save(response);
        return response.accessToken;
      } catch (error) {
        if (error instanceof HttpErrorResponse && error.status === 401) {
          if (read()?.refreshToken === current.refreshToken) {
            this.save(null);
          }
          return null;
        }
        throw error;
      }
    });
  }

  private hasRole(allowed: string[]): boolean {
    const user = this.user();
    return !!user && !user.mustChangePassword && user.roles.some((role) => allowed.includes(role));
  }

  /** Un renouvellement garde le choix fait à la connexion. */
  private save(response: TokenResponse | null, remember = read()?.remember ?? true): void {
    if (response) {
      const { accessToken, refreshToken, user } = response;
      if (!remember) {
        document.cookie = `${OPEN_COOKIE}=1; path=/; SameSite=Strict`;
      }
      localStorage.setItem(
        STORAGE_KEY,
        JSON.stringify({ accessToken, refreshToken, user, remember }),
      );
    } else {
      localStorage.removeItem(STORAGE_KEY);
    }
    this.tokens.set(read());
  }
}

interface StoredSession extends TokenResponse {
  /** Absent d'une session ouverte avant l'ajout de ce choix : elle est conservée. */
  remember?: boolean;
}

function read(): StoredSession | null {
  try {
    const stored = JSON.parse(localStorage.getItem(STORAGE_KEY) ?? 'null') as StoredSession | null;
    if (stored?.remember === false && !document.cookie.includes(`${OPEN_COOKIE}=1`)) {
      return null;
    }
    return stored?.accessToken && stored.refreshToken && Array.isArray(stored.user?.roles)
      ? stored
      : null;
  } catch {
    return null;
  }
}

let pending: Promise<unknown> = Promise.resolve();

/** Web Locks n'existe qu'en HTTPS ou sur localhost ; ailleurs, l'exclusion se limite à l'onglet. */
function exclusively<T>(task: () => Promise<T>): Promise<T> {
  if (navigator.locks) {
    return navigator.locks.request(LOCK_NAME, task) as Promise<T>;
  }
  const result = pending.then(task);
  pending = result.catch(() => undefined);
  return result;
}
