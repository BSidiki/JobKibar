'use strict';

// Achat de Premium : formule, connexion si nécessaire, moyen de paiement, puis confirmation. Cette page n'active rien :
// elle affiche ce que le serveur a vérifié auprès du prestataire.

const TEXTS = {
  fr: {
    other: 'English',
    back: 'Retour',
    alerts: 'Alertes prioritaires et personnalisées',
    searches: '30 recherches enregistrées, contre 10',
    applications: 'Suivi de vos candidatures',
    noAds: 'Aucune publicité',
    free: 'Alertes par e-mail jusqu’à six fois par jour au lieu d’une. La consultation des avis, la recherche et les documents restent gratuits pour tous.',
    offer: 'Passez à Premium',
    popular: 'Populaire',
    next: 'Continuer',
    choosePlan: 'Choisissez votre formule',
    closed: 'Premium n’est pas encore en vente.',
    active: (date) => `Vous êtes Premium jusqu’au ${date}. Un achat prolonge votre abonnement.`,
    signIn: 'Se connecter',
    signInInfo: 'Connectez-vous avec le compte créé dans l’application JobKibar : Premium s’ouvrira sur ce compte.',
    identifier: 'Adresse e-mail ou téléphone',
    password: 'Mot de passe',
    signOut: 'Se déconnecter',
    payment: 'Paiement',
    chooseMethod: 'Choisissez votre opérateur',
    plan: (name) => `(Formule : Premium – ${name})`,
    amount: 'Montant :',
    payNow: 'Payer maintenant',
    terms: 'Paiement unique, sans renouvellement automatique. Un achat fait pendant un abonnement le prolonge.',
    again: 'Revenir aux formules',
    seeSubscription: 'Voir mon abonnement',
    seeHistory: 'Voir l’historique',
    mySubscription: 'Mon abonnement',
    subscription: 'Mon abonnement',
    history: 'Historique',
    opened: (name) => `Votre abonnement Premium (${name}) est activé.`,
    extended: (name) => `Votre abonnement Premium est prolongé (${name}).`,
    isPremium: 'Vous êtes Premium',
    notPremium: 'Vous n’êtes pas Premium',
    validUntil: (date) => `Votre abonnement est valable jusqu’au ${date}. Il n’est pas renouvelé automatiquement.`,
    noSubscription: 'Aucun abonnement en cours sur ce compte.',
    extend: 'Prolonger mon abonnement',
    noPurchase: 'Aucun paiement sur ce compte.',
    more: 'Voir plus',
    reference: 'Référence',
    price: 'Montant',
    method: 'Opérateur',
    date: 'Date',
    period: 'Validité',
    statuses: { EN_ATTENTE: 'En attente', CONFIRME: 'Confirmé', ECHOUE: 'Échoué', EXPIRE: 'Abandonné' },
    invalidIdentifier: 'Indiquez une adresse e-mail ou un numéro de téléphone valide.',
    refused: 'Identifiant ou mot de passe incorrect.',
    expired: 'Votre session a expiré. Reconnectez-vous.',
    busy: 'Trop de tentatives. Réessayez plus tard.',
    changed: 'Cette formule vient de changer. Vérifiez son prix avant de continuer.',
    unavailable: 'Le service de paiement ne répond pas. Rien n’a été débité ; réessayez plus tard.',
    unknown: 'Ce paiement est introuvable sur ce compte.',
    failure: 'Le serveur ne répond pas. Vérifiez votre connexion et réessayez.',
    outcomes: {
      EN_ATTENTE: ['Paiement en attente', 'Cette page se met à jour toute seule dès la confirmation.'],
      LONG: ['Paiement toujours en attente', 'Premium s’ouvrira dès sa confirmation : ne payez pas une seconde fois.'],
      CONFIRME: ['Félicitations !', ''],
      ECHOUE: ['Le paiement n’a pas abouti', 'Votre abonnement n’a pas changé.'],
      EXPIRE: ['Paiement abandonné', 'Il n’a jamais été confirmé.'],
    },
  },
  en: {
    other: 'Français',
    back: 'Back',
    alerts: 'Priority, personalised alerts',
    searches: '30 saved searches instead of 10',
    applications: 'Full tracking of your applications',
    noAds: 'No advertising',
    free: 'Email alerts up to six times a day instead of once. Reading notices, searching and documents stay free for everyone.',
    offer: 'Go Premium',
    popular: 'Popular',
    next: 'Continue',
    choosePlan: 'Choose your plan',
    closed: 'Premium is not on sale yet.',
    active: (date) => `You are Premium until ${date}. A purchase extends your subscription.`,
    signIn: 'Sign in',
    signInInfo: 'Sign in with the account you created in the JobKibar app: Premium will open on that account.',
    identifier: 'E-mail address or phone number',
    password: 'Password',
    signOut: 'Sign out',
    payment: 'Payment',
    chooseMethod: 'Choose your operator',
    plan: (name) => `(Plan: Premium – ${name})`,
    amount: 'Amount:',
    payNow: 'Pay now',
    terms: 'One-time payment, no automatic renewal. Buying during a subscription extends it.',
    again: 'Back to plans',
    seeSubscription: 'See my subscription',
    seeHistory: 'See history',
    mySubscription: 'My subscription',
    subscription: 'My subscription',
    history: 'History',
    opened: (name) => `Your Premium subscription (${name}) is active.`,
    extended: (name) => `Your Premium subscription is extended (${name}).`,
    isPremium: 'You are Premium',
    notPremium: 'You are not Premium',
    validUntil: (date) => `Your subscription is valid until ${date}. It does not renew automatically.`,
    noSubscription: 'No current subscription on this account.',
    extend: 'Extend my subscription',
    noPurchase: 'No payment on this account.',
    more: 'See more',
    reference: 'Reference',
    price: 'Amount',
    method: 'Operator',
    date: 'Date',
    period: 'Validity',
    statuses: { EN_ATTENTE: 'Pending', CONFIRME: 'Confirmed', ECHOUE: 'Failed', EXPIRE: 'Abandoned' },
    invalidIdentifier: 'Enter a valid e-mail address or phone number.',
    refused: 'Incorrect sign-in details or password.',
    expired: 'Your session has expired. Sign in again.',
    busy: 'Too many attempts. Try again later.',
    changed: 'This plan has just changed. Check its price before continuing.',
    unavailable: 'The payment service is not responding. You have not been charged; try again later.',
    unknown: 'This payment cannot be found on this account.',
    failure: 'The server is not responding. Check your connection and try again.',
    outcomes: {
      EN_ATTENTE: ['Payment pending', 'This page updates by itself once it is confirmed.'],
      LONG: ['Payment still pending', 'Premium will open once it is confirmed: do not pay a second time.'],
      CONFIRME: ['Congratulations!', ''],
      ECHOUE: ['The payment did not go through', 'Your subscription has not changed.'],
      EXPIRE: ['Payment abandoned', 'It was never confirmed.'],
    },
  },
};

const METHOD_NAMES = { ORANGE_MONEY: 'Orange Money', MOOV_MONEY: 'Moov Money', CORIS_MONEY: 'Coris Money' };
const SESSION = 'jobkibar.premium.session';
const LANGUAGE = 'jobkibar.premium.language';
const POLL_DELAY = 3000;
const POLL_COUNT = 40;
/** Titre de chaque écran. La confirmation n'en a pas : son résultat en tient lieu. */
const TITLES = {
  offer: 'offer', 'sign-in': 'signIn', payment: 'payment', confirmation: null, subscription: 'subscription', history: 'history',
};
/** Formule que la maquette met en avant : trois mois. */
const POPULAR_DAYS = 90;

const element = (id) => document.getElementById(id);

let language = localStorage.getItem(LANGUAGE) === 'en' ? 'en' : 'fr';
let session = JSON.parse(sessionStorage.getItem(SESSION) ?? 'null');
let screen = null;
let plans = null;
let methods = [];
let chosenPlan = null;
let chosenMethod = null;
let premium = null;
let message = null;
let outcome = null;
/** Achat confirmé, montré au retour du prestataire. */
let receipt = null;
let purchases = [];
let nextPage = null;
/** Écran voulu, à ouvrir une fois connecté. */
let wanted = null;
/** Paiement à suivre au retour du prestataire. */
let paid = new URLSearchParams(location.search).get('paiement');

const text = () => TEXTS[language];
const unbroken = (value) => value.replace(/\s/g, '\u00a0');
const nameOf = (plan) => unbroken(language === 'en' ? plan.nameEn : plan.nameFr);
const boughtName = (purchase) => unbroken(language === 'en' ? purchase.planEn : purchase.planFr);
/** L'espace fine des milliers se voit à peine dans Montserrat : espace insécable ordinaire. */
const money = (amount) => unbroken(`${amount.toLocaleString(language)} FCFA`);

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
    receipt = null;
    purchases = [];
    nextPage = null;
  }
}

function show(next) {
  screen = next;
  message = null;
  render();
  scrollTo(0, 0);
}

/** `key` désigne un texte : le message suit un changement de langue. */
function complain(key) {
  message = key;
  render();
}

function explain(error, notFound = 'changed') {
  if (error.status === 401) {
    wanted = ['payment', 'subscription', 'history'].includes(screen) ? screen : null;
    setSession(null);
    show('sign-in');
    complain('expired');
  } else {
    complain({ 404: notFound, 409: 'changed', 429: 'busy', 503: 'unavailable' }[error.status] ?? 'failure');
  }
}

function render() {
  const words = text();
  document.documentElement.lang = language;
  document.querySelectorAll('[data-text]').forEach((node) => (node.textContent = words[node.dataset.text]));
  element('language').textContent = words.other;
  element('back').setAttribute('aria-label', words.back);
  Object.keys(TITLES).forEach((id) => (element(id).hidden = id !== screen));
  element('message').hidden = !message;
  element('message').className = 'error';
  element('message').textContent = message ? words[message] : '';
  element('back').hidden = !screen || screen === 'offer' || screen === 'confirmation';
  element('title').textContent = words[TITLES[screen ?? 'offer']] ?? '';
  element('title').hidden = !element('title').textContent;
  element('email').hidden = !session;
  element('email').textContent = session?.email ?? '';
  element('sign-out').hidden = !session;
  element('mine').hidden = !['offer', 'payment'].includes(screen);
  if (plans) {
    renderOffer(words);
    renderPayment();
  }
  renderOutcome(words);
  renderSubscription(words);
  renderHistory(words);
}

function longDate(date) {
  return new Date(date).toLocaleDateString(language, { dateStyle: 'long' });
}

function renderOffer(words) {
  element('status').hidden = !premium?.active;
  element('status').textContent = premium?.active ? words.active(longDate(premium.until)) : '';
  element('closed').hidden = plans.length > 0;
  element('choose').hidden = !plans.length;
  element('plans').replaceChildren(
    ...plans.map((plan) => {
      const name = part('name', `${nameOf(plan)} – `);
      name.append(part('price', money(plan.price)));
      const tag = plan.durationDays === POPULAR_DAYS ? [part('tag', words.popular)] : [];
      return option('plan', plan === chosenPlan, () => (chosenPlan = plan), name, ...tag);
    }),
  );
}

function renderPayment() {
  element('methods').replaceChildren(
    ...methods.map((method) => {
      const tile = part(`tile ${method}`, '');
      tile.innerHTML = '<svg aria-hidden="true"><use href="#i-phone"/></svg>';
      return option('method', method === chosenMethod, () => (chosenMethod = method), tile,
        part('name', METHOD_NAMES[method] ?? method));
    }),
  );
  element('plan').textContent = chosenPlan ? text().plan(nameOf(chosenPlan)) : '';
  element('amount').textContent = chosenPlan ? money(chosenPlan.price) : '';
}

function renderOutcome(words) {
  if (!outcome) {
    return;
  }
  const pending = outcome === 'EN_ATTENTE' || outcome === 'LONG';
  const confirmed = outcome === 'CONFIRME';
  const [title, details] = words.outcomes[outcome];
  element('outcome').className = pending ? 'pending' : confirmed ? '' : 'failed';
  element('outcome').querySelector('use').setAttribute('href', confirmed ? '#i-check' : '#i-close');
  element('outcome-title').textContent = title;
  element('outcome-text').textContent = receipt
    ? words[new Date(receipt.startsAt) > new Date() ? 'extended' : 'opened'](boughtName(receipt))
    : details;
  element('receipt').hidden = !receipt;
  element('receipt').replaceChildren(...(receipt ? [
    ...line(words.reference, receipt.reference),
    ...line(words.price, money(receipt.amount)),
    ...line(words.period, periodOf(receipt)),
  ] : []));
  element('done').hidden = !confirmed;
  element('again').hidden = pending || confirmed;
}

function renderSubscription(words) {
  const active = premium?.active;
  element('premium-title').textContent = active ? words.isPremium : words.notPremium;
  element('premium-text').textContent = active ? words.validUntil(longDate(premium.until)) : words.noSubscription;
  element('buy').textContent = active ? words.extend : words.offer;
}

function renderHistory(words) {
  element('no-purchase').hidden = purchases.length > 0;
  element('more').hidden = nextPage === null;
  element('purchases').replaceChildren(
    ...purchases.map((purchase) => {
      const item = document.createElement('li');
      const heading = document.createElement('h2');
      heading.textContent = `Premium – ${boughtName(purchase)}`;
      const lines = document.createElement('dl');
      lines.append(
        ...line(words.reference, purchase.reference),
        ...line(words.date, shortDate(purchase.createdAt)),
        ...line(words.price, money(purchase.amount)),
        ...(purchase.method ? line(words.method, METHOD_NAMES[purchase.method] ?? purchase.method) : []),
        ...(purchase.endsAt ? line(words.period, periodOf(purchase)) : []),
      );
      item.append(heading, part(`state ${purchase.status}`, words.statuses[purchase.status]), lines);
      return item;
    }),
  );
}

function shortDate(date) {
  return new Date(date).toLocaleDateString(language, { day: 'numeric', month: 'short', year: 'numeric' });
}

function periodOf(purchase) {
  return `${shortDate(purchase.startsAt)} – ${shortDate(purchase.endsAt)}`;
}

function line(label, value) {
  const term = document.createElement('dt');
  term.textContent = label;
  const detail = document.createElement('dd');
  detail.textContent = value;
  return [term, detail];
}

/**
 * E-mail ou numéro international, comme l'application (mobile/lib/data/phone.dart). Sans indicatif, un numéro est du
 * Burkina Faso.
 */
function accountOf(typed) {
  const value = typed.trim();
  if (/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(value)) {
    return { email: value };
  }
  const digits = value.replace(/[\s.\-()]/g, '').replace(/^00/, '+');
  const phone = /^\d{8}$/.test(digits) ? `+226${digits}` : digits;
  return /^\+(22[367]\d{8}|(?!22[367])[1-9]\d{7,14})$/.test(phone) ? { phone } : null;
}

function part(className, content) {
  const node = document.createElement('span');
  node.className = className;
  node.textContent = content;
  return node;
}

function option(group, checked, onChoose, ...parts) {
  const label = document.createElement('label');
  label.className = 'option';
  const input = document.createElement('input');
  input.type = 'radio';
  input.name = group;
  input.checked = checked;
  input.required = true;
  input.addEventListener('change', onChoose);
  label.append(input, ...parts);
  return label;
}

async function loadOffer() {
  const [page, accepted] = await Promise.all([
    call('public/premium/plans?size=100&sort=durationDays'),
    call('public/premium/payment-methods'),
  ]);
  plans = page.content;
  methods = accepted;
  chosenPlan = plans.find((plan) => plan.id === chosenPlan?.id) ?? null;
  chosenMethod = methods.includes(chosenMethod) ? chosenMethod : methods[0];
}

async function loadPremium() {
  premium = await call('candidate/premium', null, session.token);
}

/** Au retour de la page de paiement, attend la confirmation du serveur. */
async function follow() {
  outcome = 'EN_ATTENTE';
  show('confirmation');
  for (let count = 0; count < POLL_COUNT && session && paid; count++) {
    const purchase = await call(`candidate/premium/payments/${encodeURIComponent(paid)}`, null, session.token);
    if (purchase.status !== 'EN_ATTENTE') {
      forgetPayment();
      await loadPremium();
      outcome = purchase.status;
      receipt = outcome === 'CONFIRME' ? purchase : null;
      render();
      return;
    }
    await new Promise((resolve) => setTimeout(resolve, POLL_DELAY));
  }
  if (session && paid) {
    outcome = 'LONG';
    render();
  }
}

function forgetPayment() {
  paid = null;
  history.replaceState(null, '', location.pathname);
}

async function open() {
  try {
    await loadOffer();
    if (session) {
      await loadPremium();
    }
    if (!paid) {
      show('offer');
    } else if (session) {
      await follow();
    } else {
      show('sign-in');
    }
  } catch (error) {
    if (error.status !== 401) {
      if (paid && error.status === 404) {
        forgetPayment();
      }
      show('offer');
    }
    explain(error, 'unknown');
  }
}

element('offer').addEventListener('submit', (event) => {
  event.preventDefault();
  if (chosenPlan) {
    go('payment');
  }
});

element('sign-in').addEventListener('submit', async (event) => {
  event.preventDefault();
  const form = event.currentTarget;
  const button = form.querySelector('.primary');
  const { identifier, password } = Object.fromEntries(new FormData(form));
  const account = accountOf(identifier);
  if (!account) {
    complain('invalidIdentifier');
    return;
  }
  button.disabled = true;
  try {
    const opened = await call('auth/candidate/login', { ...account, password });
    setSession({ token: opened.accessToken, email: opened.user.email });
    form.reset();
    await loadPremium();
    if (paid) {
      follow().catch((error) => {
        forgetPayment();
        show('offer');
        explain(error, 'unknown');
      });
    } else {
      await go(wanted ?? 'offer');
    }
  } catch (error) {
    if (error.status === 401) {
      complain('refused');
    } else {
      explain(error);
    }
  } finally {
    button.disabled = false;
  }
});

element('payment').addEventListener('submit', async (event) => {
  event.preventDefault();
  const button = event.currentTarget.querySelector('.primary');
  button.disabled = true;
  try {
    const purchase = await call('candidate/premium/payments',
      { planId: chosenPlan.id, price: chosenPlan.price, method: chosenMethod }, session.token);
    location.assign(purchase.checkoutUrl);
  } catch (error) {
    if (error.status === 404 || error.status === 409) {
      // La formule a changé : montrer son nouveau prix avant tout nouvel essai.
      await loadOffer().catch(() => undefined);
      show('offer');
    }
    explain(error);
  } finally {
    button.disabled = false;
  }
});

function backToOffer() {
  forgetPayment();
  outcome = null;
  receipt = null;
  show('offer');
}

/** Ouvre un écran du compte, après la connexion si elle manque. */
async function go(next) {
  if (next === 'offer') {
    backToOffer();
    return;
  }
  if (!session) {
    wanted = next;
    show('sign-in');
    return;
  }
  wanted = null;
  try {
    if (next === 'subscription') {
      await loadPremium();
    } else if (next === 'history') {
      purchases = [];
      await loadPurchases(0);
    }
    show(next);
  } catch (error) {
    explain(error);
    if (!session) {
      wanted = next;
    }
  }
}

async function loadPurchases(page) {
  const { content, totalPages } = await call(`candidate/premium/payments?size=20&page=${page}`, null, session.token);
  purchases = [...purchases, ...content];
  nextPage = page + 1 < totalPages ? page + 1 : null;
}

document.querySelectorAll('[data-open]').forEach((button) =>
  button.addEventListener('click', () => go(button.dataset.open)));

element('more').addEventListener('click', async (event) => {
  const button = event.currentTarget;
  button.disabled = true;
  try {
    await loadPurchases(nextPage);
    render();
  } catch (error) {
    explain(error);
  } finally {
    button.disabled = false;
  }
});

element('back').addEventListener('click', () => go(screen === 'history' ? 'subscription' : 'offer'));

element('sign-out').addEventListener('click', () => {
  setSession(null);
  backToOffer();
});

element('language').addEventListener('click', () => {
  language = language === 'fr' ? 'en' : 'fr';
  localStorage.setItem(LANGUAGE, language);
  render();
});

render();
open();
