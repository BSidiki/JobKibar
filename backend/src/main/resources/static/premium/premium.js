'use strict';

// Achat de Premium : formule, connexion si nécessaire, moyen de paiement, puis confirmation. Cette page n'active rien :
// elle affiche ce que le serveur a vérifié auprès du prestataire.

const TEXTS = {
  fr: {
    other: 'English',
    back: 'Retour',
    tagline: 'Plus d’opportunités, plus d’avantages !',
    alerts: 'Alertes prioritaires et personnalisées',
    searches: '30 recherches enregistrées, contre 10',
    applications: 'Suivi complet de vos candidatures',
    noAds: 'Aucune publicité',
    free: 'Alertes par e-mail jusqu’à six fois par jour au lieu d’une. La consultation des avis, la recherche et les documents restent gratuits pour tous. Réductions calculées par rapport à la formule la plus courte.',
    choosePlan: 'Choisissez votre formule',
    pay: 'Payer avec Mobile Money',
    secureInstant: 'Paiement sécurisé et instantané',
    closed: 'Premium n’est pas encore en vente.',
    active: (date) => `Vous êtes Premium jusqu’au ${date}. Un achat prolonge votre abonnement.`,
    stepPlan: 'Formule',
    stepPayment: 'Paiement',
    stepConfirmation: 'Confirmation',
    signIn: 'Se connecter',
    signInInfo: 'Connectez-vous avec le compte créé dans l’application JobKibar : Premium s’ouvrira sur ce compte.',
    email: 'Adresse e-mail',
    password: 'Mot de passe',
    signOut: 'Se déconnecter',
    paymentTitle: 'Paiement – Premium',
    chooseMethod: 'Choisissez votre moyen de paiement',
    details: 'Détails du paiement',
    plan: 'Formule :',
    amount: 'Montant :',
    payNow: 'Payer maintenant',
    secure: 'Transaction sécurisée',
    terms: 'Paiement unique, sans renouvellement automatique. Un achat fait pendant un abonnement le prolonge.',
    again: 'Revenir aux formules',
    refused: 'Adresse e-mail ou mot de passe incorrect.',
    expired: 'Votre session a expiré. Reconnectez-vous.',
    busy: 'Trop de tentatives. Réessayez plus tard.',
    changed: 'Cette formule vient de changer. Vérifiez son prix avant de continuer.',
    unavailable: 'Le service de paiement ne répond pas. Rien n’a été débité ; réessayez plus tard.',
    unknown: 'Ce paiement est introuvable sur ce compte.',
    failure: 'Le serveur ne répond pas. Vérifiez votre connexion et réessayez.',
    outcomes: {
      EN_ATTENTE: ['Paiement en attente', 'Cette page se met à jour toute seule dès la confirmation.'],
      LONG: ['Paiement toujours en attente', 'Premium s’ouvrira dès sa confirmation : ne payez pas une seconde fois.'],
      CONFIRME: ['Paiement confirmé. Merci !', ''],
      ECHOUE: ['Le paiement n’a pas abouti', 'Votre abonnement n’a pas changé.'],
      EXPIRE: ['Paiement abandonné', 'Il n’a jamais été confirmé.'],
    },
    until: (date) => `Vous êtes Premium jusqu’au ${date}.`,
  },
  en: {
    other: 'Français',
    back: 'Back',
    tagline: 'More opportunities, more benefits!',
    alerts: 'Priority, personalised alerts',
    searches: '30 saved searches instead of 10',
    applications: 'Full tracking of your applications',
    noAds: 'No advertising',
    free: 'Email alerts up to six times a day instead of once. Reading notices, searching and documents stay free for everyone. Discounts are worked out against the shortest plan.',
    choosePlan: 'Choose your plan',
    pay: 'Pay with Mobile Money',
    secureInstant: 'Secure, instant payment',
    closed: 'Premium is not on sale yet.',
    active: (date) => `You are Premium until ${date}. A purchase extends your subscription.`,
    stepPlan: 'Plan',
    stepPayment: 'Payment',
    stepConfirmation: 'Confirmation',
    signIn: 'Sign in',
    signInInfo: 'Sign in with the account you created in the JobKibar app: Premium will open on that account.',
    email: 'E-mail address',
    password: 'Password',
    signOut: 'Sign out',
    paymentTitle: 'Payment – Premium',
    chooseMethod: 'Choose how to pay',
    details: 'Payment details',
    plan: 'Plan:',
    amount: 'Amount:',
    payNow: 'Pay now',
    secure: 'Secure transaction',
    terms: 'One-time payment, no automatic renewal. Buying during a subscription extends it.',
    again: 'Back to plans',
    refused: 'Incorrect e-mail address or password.',
    expired: 'Your session has expired. Sign in again.',
    busy: 'Too many attempts. Try again later.',
    changed: 'This plan has just changed. Check its price before continuing.',
    unavailable: 'The payment service is not responding. You have not been charged; try again later.',
    unknown: 'This payment cannot be found on this account.',
    failure: 'The server is not responding. Check your connection and try again.',
    outcomes: {
      EN_ATTENTE: ['Payment pending', 'This page updates by itself once it is confirmed.'],
      LONG: ['Payment still pending', 'Premium will open once it is confirmed: do not pay a second time.'],
      CONFIRME: ['Payment confirmed. Thank you!', ''],
      ECHOUE: ['The payment did not go through', 'Your subscription has not changed.'],
      EXPIRE: ['Payment abandoned', 'It was never confirmed.'],
    },
    until: (date) => `You are Premium until ${date}.`,
  },
};

const METHOD_NAMES = { ORANGE_MONEY: 'Orange Money', MOOV_MONEY: 'Moov Money', CORIS_MONEY: 'Coris Money' };
const SESSION = 'jobkibar.premium.session';
const LANGUAGE = 'jobkibar.premium.language';
const POLL_DELAY = 3000;
const POLL_COUNT = 40;
const SCREENS = ['offer', 'sign-in', 'payment', 'confirmation'];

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
/** Paiement à suivre au retour du prestataire. */
let paid = new URLSearchParams(location.search).get('paiement');

const text = () => TEXTS[language];
const nameOf = (plan) => (language === 'en' ? plan.nameEn : plan.nameFr);
/** L'espace fine des milliers se voit à peine dans Montserrat : espace insécable ordinaire. */
const money = (amount) => `${amount.toLocaleString(language).replace(/\s/g, '\u00a0')}\u00a0FCFA`;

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
  SCREENS.forEach((id) => (element(id).hidden = id !== screen));
  element('message').hidden = !message;
  element('message').className = 'error';
  element('message').textContent = message ? words[message] : '';
  const offer = screen === 'offer' || !screen;
  element('back').hidden = offer;
  element('title').hidden = offer;
  element('title').textContent = screen === 'sign-in' ? words.signIn : words.paymentTitle;
  renderSteps(offer);
  element('account').hidden = !session;
  element('email').textContent = session?.email ?? '';
  if (plans) {
    renderOffer(words);
    renderPayment();
  }
  renderOutcome(words);
}

function renderSteps(offer) {
  element('steps').hidden = offer;
  const current = screen === 'confirmation' ? 2 : 1;
  const over = outcome === 'CONFIRME' && screen === 'confirmation';
  [...element('steps').children].forEach((step, index) => {
    step.classList.toggle('done', index < current || over);
    step.toggleAttribute('aria-current', index === current && !over);
  });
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
      const parts = [part('price', money(plan.price))];
      const discount = discountOf(plan);
      if (discount > 0) {
        parts.push(part('discount', `-${discount} %`));
      }
      return option('plan', plan === chosenPlan, () => (chosenPlan = plan), part('name', nameOf(plan)), ...parts);
    }),
  );
}

/** Réduction par rapport à la formule la plus courte, achetée autant de fois. Arrondie en dessous. */
function discountOf(plan) {
  const [shortest] = plans;
  const full = (shortest.price * plan.durationDays) / shortest.durationDays;
  return Math.floor(100 * (1 - plan.price / full) + 1e-9);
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
  element('plan').textContent = chosenPlan ? `JobKibar Premium (${nameOf(chosenPlan)})` : '';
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
  element('outcome-text').textContent = confirmed && premium?.active ? words.until(longDate(premium.until)) : details;
  element('again').hidden = pending;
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
  chosenPlan = plans.find((plan) => plan.id === chosenPlan?.id) ?? plans[0] ?? null;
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
    const { status } = await call(`candidate/premium/payments/${encodeURIComponent(paid)}`, null, session.token);
    if (status !== 'EN_ATTENTE') {
      forgetPayment();
      await loadPremium();
      outcome = status;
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
    show(session ? 'payment' : 'sign-in');
  }
});

element('sign-in').addEventListener('submit', async (event) => {
  event.preventDefault();
  const form = event.currentTarget;
  const button = form.querySelector('.primary');
  const { email, password } = Object.fromEntries(new FormData(form));
  button.disabled = true;
  try {
    const opened = await call('auth/candidate/login', { email, password });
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
      show(chosenPlan ? 'payment' : 'offer');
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
  show('offer');
}

element('back').addEventListener('click', backToOffer);
element('again').addEventListener('click', backToOffer);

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
