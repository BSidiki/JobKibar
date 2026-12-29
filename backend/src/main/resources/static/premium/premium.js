'use strict';

// Achat de Premium. Cette page n'active rien : elle affiche ce que le serveur a vérifié auprès du prestataire.

const TEXTS = {
  fr: {
    other: 'English',
    title: 'JobKibar Premium',
    intro: 'Avec Premium, sur votre compte JobKibar :',
    noAds: 'aucune publicité dans l’application ;',
    searches: '30 recherches enregistrées au lieu de 10 ;',
    alerts: 'des alertes par e-mail plusieurs fois par jour au lieu d’une.',
    free: 'La consultation des avis, la recherche et les documents restent gratuits pour tous.',
    signIn: 'Se connecter',
    signInInfo: 'Utilisez le compte créé dans l’application JobKibar.',
    email: 'Adresse e-mail',
    password: 'Mot de passe',
    signInAction: 'Se connecter',
    signOut: 'Se déconnecter',
    terms: 'Paiement unique par Mobile Money. Aucun renouvellement automatique. Un achat fait pendant un abonnement le prolonge.',
    inactive: 'Vous n’avez pas d’abonnement en cours.',
    active: (date) => `Vous êtes Premium jusqu’au ${date}.`,
    closed: 'Premium n’est pas encore en vente.',
    days: (count) => `${count} ${count > 1 ? 'jours' : 'jour'}`,
    buy: 'Acheter',
    buyPlan: (name) => `Acheter ${name}`,
    refused: 'Adresse e-mail ou mot de passe incorrect.',
    expired: 'Votre session a expiré. Reconnectez-vous.',
    busy: 'Trop de tentatives. Réessayez plus tard.',
    changed: 'Cette formule vient de changer. Vérifiez son prix avant de continuer.',
    unavailable: 'Le service de paiement ne répond pas. Rien n’a été débité ; réessayez plus tard.',
    failure: 'Le serveur ne répond pas. Vérifiez votre connexion et réessayez.',
    EN_ATTENTE: 'Paiement en attente de confirmation. Cette page se met à jour toute seule.',
    waiting: 'Paiement toujours en attente. Premium s’ouvrira dès sa confirmation : ne payez pas une seconde fois.',
    CONFIRME: 'Paiement confirmé. Merci !',
    ECHOUE: 'Le paiement n’a pas abouti.',
    EXPIRE: 'Ce paiement a été abandonné faute de confirmation.',
  },
  en: {
    other: 'Français',
    title: 'JobKibar Premium',
    intro: 'With Premium, on your JobKibar account:',
    noAds: 'no advertising in the app;',
    searches: '30 saved searches instead of 10;',
    alerts: 'e-mail alerts several times a day instead of once.',
    free: 'Reading notices, searching and documents stay free for everyone.',
    signIn: 'Sign in',
    signInInfo: 'Use the account you created in the JobKibar app.',
    email: 'E-mail address',
    password: 'Password',
    signInAction: 'Sign in',
    signOut: 'Sign out',
    terms: 'One-time Mobile Money payment. No automatic renewal. Buying during a subscription extends it.',
    inactive: 'You have no current subscription.',
    active: (date) => `You are Premium until ${date}.`,
    closed: 'Premium is not on sale yet.',
    days: (count) => `${count} ${count > 1 ? 'days' : 'day'}`,
    buy: 'Buy',
    buyPlan: (name) => `Buy ${name}`,
    refused: 'Incorrect e-mail address or password.',
    expired: 'Your session has expired. Sign in again.',
    busy: 'Too many attempts. Try again later.',
    changed: 'This plan has just changed. Check its price before continuing.',
    unavailable: 'The payment service is not responding. You have not been charged; try again later.',
    failure: 'The server is not responding. Check your connection and try again.',
    EN_ATTENTE: 'Payment awaiting confirmation. This page updates by itself.',
    waiting: 'Payment still pending. Premium will open once it is confirmed: do not pay a second time.',
    CONFIRME: 'Payment confirmed. Thank you!',
    ECHOUE: 'The payment did not go through.',
    EXPIRE: 'This payment was abandoned because it was never confirmed.',
  },
};

const SESSION = 'jobkibar.premium.session';
const LANGUAGE = 'jobkibar.premium.language';
const POLL_DELAY = 3000;
const POLL_COUNT = 40;

const element = (id) => document.getElementById(id);
const signInForm = element('sign-in');

let language = localStorage.getItem(LANGUAGE) === 'en' ? 'en' : 'fr';
let session = JSON.parse(sessionStorage.getItem(SESSION) ?? 'null');
let plans = [];
let premium = null;
let message = null;

const text = () => TEXTS[language];
const reference = () => new URLSearchParams(location.search).get('paiement');

class ApiError extends Error {
  constructor(status) {
    super(`HTTP ${status}`);
    this.status = status;
  }
}

async function call(path, body, token) {
  const response = await fetch(`/api/v1/${path}`, {
    method: body ? 'POST' : 'GET',
    headers: {
      ...(body && { 'Content-Type': 'application/json' }),
      ...(token && { Authorization: `Bearer ${token}` }),
    },
    body: body && JSON.stringify(body),
  });
  if (!response.ok) {
    throw new ApiError(response.status);
  }
  return response.json();
}

function setSession(value) {
  session = value;
  if (value) {
    sessionStorage.setItem(SESSION, JSON.stringify(value));
  } else {
    sessionStorage.removeItem(SESSION);
    premium = null;
  }
}

/** `key` désigne un texte : le message suit un changement de langue. */
function say(key, error = false) {
  message = key && { key, error };
  render();
}

function explain(error) {
  if (error.status === 401) {
    setSession(null);
    say('expired', true);
  } else {
    say({ 404: 'changed', 409: 'changed', 429: 'busy', 503: 'unavailable' }[error.status] ?? 'failure', true);
  }
}

function render() {
  const words = text();
  document.documentElement.lang = language;
  document.querySelectorAll('[data-text]').forEach((node) => (node.textContent = words[node.dataset.text]));
  element('language').textContent = words.other;
  element('message').hidden = !message;
  element('message').className = message?.error ? 'error' : '';
  element('message').textContent = message ? words[message.key] : '';
  signInForm.hidden = !!session;
  element('account').hidden = !session || !premium;
  if (!session || !premium) {
    return;
  }
  element('email').textContent = session.email;
  const until = premium.until && new Date(premium.until).toLocaleDateString(language, { dateStyle: 'long' });
  element('status').textContent = premium.active ? words.active(until) : words.inactive;
  element('terms').hidden = !plans.length;
  element('plans').replaceChildren(...(plans.length ? plans.map(planCard) : [words.closed]));
}

function planCard(plan) {
  const words = text();
  const name = language === 'en' ? plan.nameEn : plan.nameFr;
  const card = document.createElement('div');
  card.className = 'plan';
  const description = document.createElement('div');
  const title = document.createElement('strong');
  title.textContent = name;
  const details = document.createElement('span');
  details.textContent = `${plan.price.toLocaleString(language)} FCFA · ${words.days(plan.durationDays)}`;
  description.append(title, details);
  const button = document.createElement('button');
  button.type = 'button';
  button.textContent = words.buy;
  button.setAttribute('aria-label', words.buyPlan(name));
  button.addEventListener('click', () => buy(plan, button));
  card.append(description, button);
  return card;
}

async function load() {
  const [status, page] = await Promise.all([
    call('candidate/premium', null, session.token),
    call('public/premium/plans?size=100'),
  ]);
  premium = status;
  plans = page.content;
  render();
}

async function buy(plan, button) {
  button.disabled = true;
  try {
    const purchase = await call(
      'candidate/premium/payments', { planId: plan.id, price: plan.price }, session.token);
    location.assign(purchase.checkoutUrl);
  } catch (error) {
    explain(error);
    if (session) {
      load().catch(() => undefined);
    }
  }
}

/** Au retour de la page de paiement, attend la confirmation du serveur. */
async function follow(paid) {
  for (let count = 0; count < POLL_COUNT && session; count++) {
    const { status } = await call(`candidate/premium/payments/${encodeURIComponent(paid)}`, null, session.token);
    if (status !== 'EN_ATTENTE') {
      history.replaceState(null, '', location.pathname);
      await load();
      say(status, status !== 'CONFIRME');
      return;
    }
    say(status);
    await new Promise((resolve) => setTimeout(resolve, POLL_DELAY));
  }
  if (session) {
    say('waiting');
  }
}

async function open() {
  try {
    await load();
    const paid = reference();
    if (paid) {
      await follow(paid);
    }
  } catch (error) {
    explain(error);
  }
}

signInForm.addEventListener('submit', async (event) => {
  event.preventDefault();
  const button = signInForm.querySelector('button');
  const { email, password } = Object.fromEntries(new FormData(signInForm));
  button.disabled = true;
  try {
    const opened = await call('auth/candidate/login', { email, password });
    setSession({ token: opened.accessToken, email: opened.user.email });
    signInForm.reset();
    say(null);
    await open();
  } catch (error) {
    if (error.status === 401) {
      say('refused', true);
    } else {
      explain(error);
    }
  } finally {
    button.disabled = false;
  }
});

element('sign-out').addEventListener('click', () => {
  setSession(null);
  say(null);
});

element('language').addEventListener('click', () => {
  language = language === 'fr' ? 'en' : 'fr';
  localStorage.setItem(LANGUAGE, language);
  render();
});

render();
if (session) {
  open();
}
