import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';
import { authInterceptor } from './auth-interceptor';
import { Session } from './session';

const KEY = 'jobkibar.admin.session';
const URL = '/api/v1/admin/notices';
const REFRESH = '/api/v1/auth/refresh';

const tokens = (n: number, role = 'ADMIN_RECRUITMENT') => ({
  accessToken: `access-${n}`,
  refreshToken: `refresh-${n}`,
  user: { email: 'awa@exemple.test', fullName: 'Awa', roles: [role] },
});
const store = (n: number) => localStorage.setItem(KEY, JSON.stringify(tokens(n)));
/** Laisse s'exécuter les promesses du renouvellement. */
const settle = () => new Promise((resolve) => setTimeout(resolve));

describe('Session et jetons', () => {
  let backend: HttpTestingController;
  let http: HttpClient;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    backend = TestBed.inject(HttpTestingController);
    http = TestBed.inject(HttpClient);
  });

  afterEach(() => backend.verify());

  const unauthorized = { status: 401, statusText: 'Unauthorized' };

  it('conserve la session après connexion', async () => {
    const session = TestBed.inject(Session);
    const login = session.login('awa@exemple.test', 'secret');
    backend.expectOne('/api/v1/auth/login').flush(tokens(1));
    await login;
    expect(session.user()?.fullName).toBe('Awa');
    expect(session.canManageNotices()).toBe(true);
    expect(localStorage.getItem(KEY)).not.toContain('secret');
  });

  it('oublie à la fermeture du navigateur une session dont la personne ne veut pas', async () => {
    const session = TestBed.inject(Session);
    const login = session.login('awa@exemple.test', 'secret', false);
    backend.expectOne('/api/v1/auth/login').flush(tokens(1));
    await login;
    expect(session.user()?.fullName).toBe('Awa');

    // Le navigateur efface ce cookie en se fermant.
    document.cookie = 'jobkibar.admin.open=; path=/; max-age=0';
    window.dispatchEvent(new StorageEvent('storage', { key: KEY }));
    expect(session.user()).toBeNull();
  });

  it('refuse la gestion des avis au rôle commercial', () => {
    localStorage.setItem(KEY, JSON.stringify(tokens(1, 'ADMIN_COMMERCIAL')));
    expect(TestBed.inject(Session).canManageNotices()).toBe(false);
  });

  it('ignore une session enregistrée illisible', () => {
    localStorage.setItem(KEY, '{abîmé');
    expect(TestBed.inject(Session).user()).toBeNull();
  });

  it("n'envoie le jeton qu'aux routes d'administration", () => {
    store(1);
    http.get(URL).subscribe();
    http.get('/api/v1/public/countries').subscribe();
    expect(backend.expectOne(URL).request.headers.get('Authorization')).toBe('Bearer access-1');
    expect(backend.expectOne('/api/v1/public/countries').request.headers.has('Authorization')).toBe(
      false,
    );
  });

  it('ne renouvelle qu’une fois pour plusieurs requêtes refusées, puis les rejoue', async () => {
    store(1);
    const results = Promise.all([
      firstValueFrom(http.get(`${URL}/a`)),
      firstValueFrom(http.get(`${URL}/b`)),
    ]);
    backend.expectOne(`${URL}/a`).flush(null, unauthorized);
    backend.expectOne(`${URL}/b`).flush(null, unauthorized);
    await settle();
    const refresh = backend.expectOne(REFRESH);
    expect(refresh.request.body).toEqual({ refreshToken: 'refresh-1' });
    refresh.flush(tokens(2));
    await settle();
    for (const path of ['a', 'b']) {
      const replay = backend.expectOne(`${URL}/${path}`);
      expect(replay.request.headers.get('Authorization')).toBe('Bearer access-2');
      replay.flush(path);
    }
    expect(await results).toEqual(['a', 'b']);
  });

  it('reprend le jeton déjà renouvelé par un autre onglet', async () => {
    store(1);
    const result = firstValueFrom(http.get(URL));
    const first = backend.expectOne(URL);
    store(2);
    first.flush(null, unauthorized);
    await settle();
    const replay = backend.expectOne(URL);
    expect(replay.request.headers.get('Authorization')).toBe('Bearer access-2');
    replay.flush('ok');
    expect(await result).toBe('ok');
  });

  it('ferme la session si le renouvellement est refusé', async () => {
    store(1);
    const result = firstValueFrom(http.get(URL)).catch((error) => error.status);
    backend.expectOne(URL).flush(null, unauthorized);
    await settle();
    backend.expectOne(REFRESH).flush(null, unauthorized);
    expect(await result).toBe(401);
    expect(TestBed.inject(Session).user()).toBeNull();
  });

  it('garde la session si le serveur est injoignable', async () => {
    store(1);
    const result = firstValueFrom(http.get(URL)).catch((error) => error.status);
    backend.expectOne(URL).flush(null, unauthorized);
    await settle();
    backend.expectOne(REFRESH).error(new ProgressEvent('error'));
    expect(await result).toBe(0);
    expect(TestBed.inject(Session).user()).not.toBeNull();
  });

  it('ne rouvre pas la session si l’on se déconnecte pendant un renouvellement', async () => {
    store(1);
    const session = TestBed.inject(Session);
    const refresh = session.refresh('access-1');
    await settle();
    const pending = backend.expectOne(REFRESH);
    session.logout();
    expect(backend.expectOne('/api/v1/auth/logout').request.body).toEqual({
      refreshToken: 'refresh-1',
    });
    pending.flush(tokens(2));
    expect(await refresh).toBeNull();
    expect(session.user()).toBeNull();
    expect(localStorage.getItem(KEY)).toBeNull();
  });
});
