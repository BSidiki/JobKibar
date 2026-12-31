'use strict';

// Achat de Premium : formule, connexion si nécessaire, moyen de paiement, puis confirmation. Un paiement se fait en ligne chez
// un prestataire, ou par un dépôt que la personne déclare ici. Cette page n'active rien : elle affiche ce que le serveur sait.

const TEXTS = {
  fr: {
    other: 'English',
    back: 'Retour',
    cv: 'CV professionnels dans l’application, en français et en anglais',
    cvReview: 'Votre CV relu et amélioré, proposition par proposition',
    letters: 'Lettres de motivation préparées pour chaque offre, dans l’application',
    practice: 'Entretiens simulés, avec un bilan de vos réponses',
    alerts: 'Alertes prioritaires et personnalisées',
    searches: '30 recherches enregistrées, contre 10',
    applications: 'Suivi de vos candidatures',
    interviews: 'Fiches d’entretien par métier',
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
    country: 'Pays du compte Mobile Money :',
    simulated: (name) => `${name} (en ligne)`,
    byHand: 'Vous payez depuis votre téléphone, puis vous envoyez ici la preuve du paiement. Nous la vérifions sous 24 heures et Premium s’ouvre.',
    seeNumber: 'Continuer',
    deposit: (method) => `Paiement ${method}`,
    withCode: (name) => `Pour payer votre abonnement Premium (${name}), lancez le code ci-dessous sur votre téléphone :`,
    withNumber: (name, method) => `Pour payer votre abonnement Premium (${name}), envoyez ce montant exact à ce numéro avec ${method} :`,
    copyCode: 'Copier le code',
    copyNumber: 'Copier le numéro',
    copied: 'Copié',
    codeSteps: (method) => ['Lancez le code sur votre téléphone', `Suivez les instructions de ${method}`, 'Validez avec votre code secret', 'Revenez ici pour envoyer la preuve'],
    numberSteps: (method) => [`Ouvrez l’application ${method}`, 'Envoyez le montant exact au numéro ci-dessus', 'Validez avec votre code secret', 'Revenez ici pour envoyer la preuve'],
    holder: (name) => `Avant de valider, vérifiez que l’opérateur affiche le nom «\u00a0${name}\u00a0». Les frais d’envoi sont à votre charge.`,
    paidIt: 'J’ai payé, envoyer la preuve',
    later: 'Vous pouvez fermer cette page et revenir plus tard par «\u00a0Mon abonnement\u00a0», puis «\u00a0Voir l’historique\u00a0». Sans preuve de paiement, la demande est annulée après 7 jours.',
    proofTitle: 'Confirmation du paiement',
    paidQuestion: 'Paiement effectué ?',
    senderPhone: (method) => `Numéro ${method} *`,
    transactionId: 'Référence / N° de transaction *',
    transactionHint: 'Elle est dans le SMS ou le reçu de l’opérateur.',
    proof: 'Capture d’écran du paiement *',
    proofHint: 'L’image est effacée de JobKibar dès que votre demande est traitée.',
    removeProof: 'Retirer l’image',
    declare: 'Envoyer pour validation',
    request: 'Demande d’abonnement',
    sendId: 'Reprendre mon paiement',
    correct: 'Corriger ma demande',
    followRequest: 'Suivre ma demande',
    state: 'Statut',
    refusal: (reason) => `Demande rejetée : ${reason}`,
    transaction: 'Transaction',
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
    statuses: { A_VERIFIER: 'En attente de validation', REFUSE: 'Rejetée, à corriger', EN_ATTENTE: 'En attente', CONFIRME: 'Confirmé', ECHOUE: 'Échoué', EXPIRE: 'Abandonné' },
    invalidIdentifier: 'Indiquez une adresse e-mail ou un numéro de téléphone valide.',
    refused: 'Identifiant ou mot de passe incorrect.',
    expired: 'Votre session a expiré. Reconnectez-vous.',
    busy: 'Trop de tentatives. Réessayez plus tard.',
    changed: 'Cette formule vient de changer. Vérifiez son prix avant de continuer.',
    unavailable: 'Le service de paiement ne répond pas. Rien n’a été débité ; réessayez plus tard.',
    unknown: 'Ce paiement est introuvable sur ce compte.',
    usedTransaction: 'Cette déclaration est refusée : la transaction a déjà été envoyée, ou la demande est close. Vérifiez l’identifiant et votre historique.',
    invalidDeposit: 'Vérifiez l’identifiant : 6 à 40 lettres et chiffres, tels que l’opérateur les a donnés.',
    invalidPhone: 'Indiquez un numéro de téléphone valide.',
    invalidProof: 'Cette image est illisible ou trop lourde. Choisissez-en une autre.',
    failure: 'Le serveur ne répond pas. Vérifiez votre connexion et réessayez.',
    outcomes: {
      EN_ATTENTE: ['Paiement en attente', 'Cette page se met à jour toute seule dès la confirmation.'],
      LONG: ['Paiement toujours en attente', 'Premium s’ouvrira dès sa confirmation : ne payez pas une seconde fois.'],
      A_VERIFIER: ['En attente de validation', 'Nous vérifions votre paiement sous 24 heures. Cette page se met à jour toute seule dès la validation. Ne payez pas une seconde fois.'],
      CONFIRME: ['Félicitations !', ''],
      ECHOUE: ['Le paiement n’a pas abouti', 'Votre abonnement n’a pas changé.'],
      EXPIRE: ['Paiement abandonné', 'Il n’a jamais été confirmé.'],
    },
  },
  en: {
    other: 'Français',
    back: 'Back',
    cv: 'Professional CVs in the app, in French and English',
    cvReview: 'Your CV reviewed and improved, one suggestion at a time',
    letters: 'Cover letters prepared for each notice, in the app',
    practice: 'Practice interviews, with feedback on your answers',
    alerts: 'Priority, personalised alerts',
    searches: '30 saved searches instead of 10',
    applications: 'Full tracking of your applications',
    interviews: 'Interview guides by occupation',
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
    country: 'Mobile Money account country:',
    simulated: (name) => `${name} (online)`,
    byHand: 'You pay from your phone, then send the proof of payment here. We check it within 24 hours and Premium opens.',
    seeNumber: 'Continue',
    deposit: (method) => `${method} payment`,
    withCode: (name) => `To pay for your Premium subscription (${name}), dial the code below on your phone:`,
    withNumber: (name, method) => `To pay for your Premium subscription (${name}), send this exact amount to this number with ${method}:`,
    copyCode: 'Copy the code',
    copyNumber: 'Copy the number',
    copied: 'Copied',
    codeSteps: (method) => ['Dial the code on your phone', `Follow the ${method} instructions`, 'Confirm with your secret code', 'Come back here to send the proof'],
    numberSteps: (method) => [`Open the ${method} app`, 'Send the exact amount to the number above', 'Confirm with your secret code', 'Come back here to send the proof'],
    holder: (name) => `Before you confirm, check that the operator shows the name “${name}”. Sending fees are at your expense.`,
    paidIt: 'I have paid, send the proof',
    later: 'You can close this page and come back later through “My subscription”, then “See history”. Without proof of payment, the request is cancelled after 7 days.',
    proofTitle: 'Payment confirmation',
    paidQuestion: 'Payment made?',
    senderPhone: (method) => `${method} number *`,
    transactionId: 'Reference / Transaction no. *',
    transactionHint: 'It is in the operator’s text message or receipt.',
    proof: 'Payment screenshot *',
    proofHint: 'JobKibar erases the image as soon as your request has been handled.',
    removeProof: 'Remove the image',
    declare: 'Send for approval',
    request: 'Subscription request',
    sendId: 'Resume my payment',
    correct: 'Correct my request',
    followRequest: 'Follow my request',
    state: 'Status',
    refusal: (reason) => `Request rejected: ${reason}`,
    transaction: 'Transaction',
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
    statuses: { A_VERIFIER: 'Awaiting approval', REFUSE: 'Rejected, to be corrected', EN_ATTENTE: 'Pending', CONFIRME: 'Confirmed', ECHOUE: 'Failed', EXPIRE: 'Abandoned' },
    invalidIdentifier: 'Enter a valid e-mail address or phone number.',
    refused: 'Incorrect sign-in details or password.',
    expired: 'Your session has expired. Sign in again.',
    busy: 'Too many attempts. Try again later.',
    changed: 'This plan has just changed. Check its price before continuing.',
    unavailable: 'The payment service is not responding. You have not been charged; try again later.',
    unknown: 'This payment cannot be found on this account.',
    usedTransaction: 'This was refused: the transaction has already been sent, or the request is closed. Check the ID and your history.',
    invalidDeposit: 'Check the ID: 6 to 40 letters and digits, as given by the operator.',
    invalidPhone: 'Enter a valid phone number.',
    invalidProof: 'This image cannot be read or is too large. Choose another one.',
    failure: 'The server is not responding. Check your connection and try again.',
    outcomes: {
      EN_ATTENTE: ['Payment pending', 'This page updates by itself once it is confirmed.'],
      LONG: ['Payment still pending', 'Premium will open once it is confirmed: do not pay a second time.'],
      A_VERIFIER: ['Awaiting approval', 'We check your payment within 24 hours. This page updates by itself once it is approved. Do not pay a second time.'],
      CONFIRME: ['Congratulations!', ''],
      ECHOUE: ['The payment did not go through', 'Your subscription has not changed.'],
      EXPIRE: ['Payment abandoned', 'It was never confirmed.'],
    },
  },
};

const METHOD_NAMES = { ORANGE_MONEY: 'Orange Money', MOOV_MONEY: 'Moov Money', CORIS_MONEY: 'Coris Money', WAVE: 'Wave' };
const SESSION = 'jobkibar.premium.session';
const LANGUAGE = 'jobkibar.premium.language';
const COUNTRY = 'jobkibar.premium.country';
/** La capture reste lisible à cette taille, et passe la limite d'un envoi. */
const PROOF_SIDE = 1600;
const PROOF_BYTES = 900000;
const POLL_DELAY = 3000;
const POLL_COUNT = 40;
/** Un administrateur valide à la main : inutile de demander plus souvent. */
const REQUEST_DELAY = 20000;
/** Titre de chaque écran. La confirmation n'en a pas : son résultat en tient lieu. */
const TITLES = {
  offer: 'offer', 'sign-in': 'signIn', payment: 'payment', deposit: 'deposit', proof: 'proofTitle', confirmation: null, subscription: 'subscription', history: 'history',
};
/** Formule que la maquette met en avant : trois mois. */
const POPULAR_DAYS = 90;

const element = (id) => document.getElementById(id);

let language = localStorage.getItem(LANGUAGE) === 'en' ? 'en' : 'fr';
let session = JSON.parse(sessionStorage.getItem(SESSION) ?? 'null');
let screen = null;
let plans = null;
/** Moyens en ligne, puis dépôts possibles dans tous les pays : { method, accountId, countryCode }. */
let methods = [];
let country = localStorage.getItem(COUNTRY);
/** Achat dont on fait ou corrige le dépôt. */
let ordered = null;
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

const methodName = (purchase) => METHOD_NAMES[purchase.method] ?? purchase.method;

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
      ...(body && !(body instanceof FormData) && { 'Content-Type': 'application/json' }),
      ...(token && { Authorization: `Bearer ${token}` }),
    },
    body: body instanceof FormData ? body : body && JSON.stringify(body),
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
    outcome = null;
    purchases = [];
    nextPage = null;
    ordered = null;
    resetProof();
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
    wanted = { payment: 'payment', subscription: 'subscription', history: 'history', deposit: 'history', proof: 'history', confirmation: 'history' }[screen] ?? null;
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
  const title = screen === 'confirmation' && outcome === 'A_VERIFIER' ? words.request : words[TITLES[screen ?? 'offer']] ?? '';
  element('title').textContent = typeof title === 'function' ? title(methodName(ordered)) : title;
  element('title').hidden = !element('title').textContent;
  element('email').hidden = !session;
  element('email').textContent = session?.email ?? '';
  element('sign-out').hidden = !session;
  element('mine').hidden = !['offer', 'payment'].includes(screen);
  if (plans) {
    renderOffer(words);
    renderPayment(words);
  }
  renderDeposit(words);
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

/** Moyens montrés : ceux en ligne, et les dépôts du pays choisi. */
const shownMethods = () => methods.filter((item) => !item.accountId || item.countryCode === country);

function renderPayment(words) {
  const countries = [...new Map(methods.filter((item) => item.accountId).map((item) => [item.countryCode, item])).values()];
  element('country-field').hidden = countries.length < 2;
  element('country').replaceChildren(...countries.map((item) => {
    const choice = document.createElement('option');
    choice.value = item.countryCode;
    choice.textContent = language === 'en' ? item.countryEn : item.countryFr;
    choice.selected = item.countryCode === country;
    return choice;
  }));
  const both = countries.length > 0 && methods.some((item) => !item.accountId);
  element('methods').replaceChildren(
    ...shownMethods().map((item) => {
      const tile = part(`tile ${item.method}`, '');
      tile.innerHTML = '<svg aria-hidden="true"><use href="#i-phone"/></svg>';
      const name = METHOD_NAMES[item.method] ?? item.method;
      return option('method', item === chosenMethod, () => {
        chosenMethod = item;
        renderPayButton(text());
      }, tile, part('name', both && !item.accountId ? words.simulated(name) : name));
    }),
  );
  element('plan').textContent = chosenPlan ? words.plan(nameOf(chosenPlan)) : '';
  element('amount').textContent = chosenPlan ? money(chosenPlan.price) : '';
  renderPayButton(words);
}

function renderPayButton(words) {
  const byHand = Boolean(chosenMethod?.accountId);
  element('by-hand').hidden = !byHand;
  element('pay').textContent = byHand ? words.seeNumber : words.payNow;
}

function renderDeposit(words) {
  if (!ordered) {
    return;
  }
  const { deposit } = ordered;
  element('refusal').hidden = !deposit.refusalReason;
  element('refusal').textContent = deposit.refusalReason ? words.refusal(deposit.refusalReason) : '';
  const method = methodName(ordered);
  const summary = `${boughtName(ordered)} – ${money(ordered.amount)}`;
  element('deposit-to').textContent = deposit.ussdCode ? words.withCode(summary) : words.withNumber(summary, method);
  element('code').textContent = deposit.ussdCode ?? deposit.accountNumber;
  element('copy').textContent = deposit.ussdCode ? words.copyCode : words.copyNumber;
  element('deposit-lines').replaceChildren(
    ...line(words.price, money(ordered.amount)),
    ...line(words.reference, ordered.reference),
  );
  element('steps').replaceChildren(...words[deposit.ussdCode ? 'codeSteps' : 'numberSteps'](method).map((step) => {
    const item = document.createElement('li');
    item.textContent = step;
    return item;
  }));
  element('holder').textContent = words.holder(deposit.accountHolder);
  element('proof-for').textContent = words.plan(summary);
  element('sender-label').textContent = words.senderPhone(method);
  element('remove-proof').setAttribute('aria-label', words.removeProof);
}

function renderOutcome(words) {
  if (!outcome) {
    return;
  }
  const pending = outcome === 'EN_ATTENTE' || outcome === 'LONG';
  const confirmed = outcome === 'CONFIRME';
  const sent = outcome === 'A_VERIFIER';
  const [title, details] = words.outcomes[outcome];
  element('outcome').className = pending ? 'pending' : sent ? 'sent' : confirmed ? '' : 'failed';
  element('outcome').querySelector('use').setAttribute('href', sent ? '#i-hourglass' : confirmed ? '#i-check' : '#i-close');
  element('outcome-title').textContent = title;
  element('outcome-text').textContent = receipt
    ? words[new Date(receipt.startsAt) > new Date() ? 'extended' : 'opened'](boughtName(receipt))
    : details;
  element('receipt').hidden = !receipt && !sent;
  element('receipt').replaceChildren(...(receipt ? [
    ...line(words.reference, receipt.reference),
    ...line(words.price, money(receipt.amount)),
    ...line(words.period, periodOf(receipt)),
  ] : sent ? [
    ...line(words.reference, ordered.reference),
    ...line(words.method, methodName(ordered)),
    ...line(words.price, money(ordered.amount)),
    ...line(words.state, words.statuses.A_VERIFIER),
  ] : []));
  element('done').hidden = !confirmed && !sent;
  element('again').hidden = pending || confirmed || sent;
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
      const { deposit } = purchase;
      const state = ['A_VERIFIER', 'REFUSE'].includes(deposit?.status) ? deposit.status : purchase.status;
      item.append(heading, part(`state ${state}`, words.statuses[state]), lines);
      if (deposit?.transactionId) {
        lines.append(...line(words.transaction, deposit.transactionId));
      }
      if (deposit?.refusalReason) {
        item.append(part('error', words.refusal(deposit.refusalReason)));
      }
      if (deposit?.status === 'REFUSE' || (deposit?.status === 'ATTENDU' && purchase.status === 'EN_ATTENTE')) {
        const button = document.createElement('button');
        button.type = 'button';
        button.className = 'secondary';
        button.textContent = deposit.status === 'REFUSE' ? words.correct : words.sendId;
        button.addEventListener('click', () => (deposit.status === 'REFUSE' ? openProof(purchase) : openDeposit(purchase)));
        item.append(button);
      }
      if (deposit?.status === 'A_VERIFIER') {
        const button = document.createElement('button');
        button.type = 'button';
        button.className = 'secondary';
        button.textContent = words.followRequest;
        button.addEventListener('click', () => followRequest(purchase));
        item.append(button);
      }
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
  // Aides par intelligence artificielle annoncées seulement si ce serveur les propose ; un échec ne ferme pas la vente.
  call('public/assistance').then((offer) => {
    element('letters').hidden = !offer.letters;
    element('cv-review').hidden = !offer.cv;
    element('practice').hidden = !offer.interviews;
  }).catch(() => {});
  const [page, online, deposits] = await Promise.all([
    call('public/premium/plans?size=100&sort=durationDays'),
    call('public/premium/payment-methods'),
    call('public/premium/deposits'),
  ]);
  plans = page.content;
  methods = [...deposits, ...online.map((method) => ({ method }))];
  if (!deposits.some((item) => item.countryCode === country)) {
    country = deposits[0]?.countryCode ?? null;
  }
  chosenPlan = plans.find((plan) => plan.id === chosenPlan?.id) ?? null;
  chosenMethod = shownMethods().find((item) =>
    item.method === chosenMethod?.method && item.accountId === chosenMethod?.accountId) ?? shownMethods()[0];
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
    const order = { planId: chosenPlan.id, price: chosenPlan.price };
    if (chosenMethod.accountId) {
      openDeposit(await call('candidate/premium/deposits', { ...order, accountId: chosenMethod.accountId }, session.token));
    } else {
      const purchase = await call('candidate/premium/payments', { ...order, method: chosenMethod.method }, session.token);
      location.assign(purchase.checkoutUrl);
    }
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

element('country').addEventListener('change', (event) => {
  country = event.currentTarget.value;
  localStorage.setItem(COUNTRY, country);
  chosenMethod = shownMethods().find((item) => item.accountId) ?? shownMethods()[0];
  render();
});

function openDeposit(purchase) {
  ordered = purchase;
  resetProof();
  show('deposit');
}

function openProof(purchase) {
  ordered = purchase;
  resetProof();
  element('proof').elements.transactionId.value = purchase.deposit.transactionId ?? '';
  show('proof');
}

element('to-proof').addEventListener('click', () => show('proof'));

function resetProof() {
  element('proof').reset();
  showPreview();
}

/**
 * Montre la capture choisie, pour qu'une mauvaise image se voie avant l'envoi. En `data:`, car la politique de sécurité du
 * serveur refuse les adresses `blob:`.
 */
function showPreview() {
  const [file] = element('proof').elements.proof.files;
  element('preview').hidden = true;
  if (!file) {
    return;
  }
  const reader = new FileReader();
  reader.addEventListener('load', () => {
    if (element('proof').elements.proof.files[0] === file) {
      element('preview').querySelector('img').src = reader.result;
      element('preview').hidden = false;
    }
  });
  reader.readAsDataURL(file);
}

element('proof').elements.proof.addEventListener('change', showPreview);

element('remove-proof').addEventListener('click', () => {
  element('proof').elements.proof.value = '';
  showPreview();
});

/** Montre une demande envoyée, jusqu'à la décision d'un administrateur ou au départ de la personne. */
async function followRequest(purchase) {
  ordered = purchase;
  receipt = null;
  outcome = 'A_VERIFIER';
  show('confirmation');
  const waiting = () => session && screen === 'confirmation' && outcome === 'A_VERIFIER' && ordered === purchase;
  while (waiting()) {
    await new Promise((resolve) => setTimeout(resolve, REQUEST_DELAY));
    if (!waiting() || document.hidden) {
      continue;
    }
    try {
      const current = await call(`candidate/premium/payments/${encodeURIComponent(purchase.reference)}`, null, session.token);
      if (!waiting()) {
        return;
      }
      if (current.deposit.status === 'REFUSE') {
        openProof(current);
      } else if (current.status !== 'EN_ATTENTE') {
        await loadPremium();
        outcome = current.status;
        receipt = outcome === 'CONFIRME' ? current : null;
        render();
      }
    } catch (error) {
      // Une coupure passe à l'essai suivant ; une session expirée demande de se reconnecter.
      if (error.status === 401 && waiting()) {
        explain(error);
      }
    }
  }
}

element('copy').addEventListener('click', async (event) => {
  const button = event.currentTarget;
  const { ussdCode, accountNumber } = ordered.deposit;
  const copied = ussdCode ?? accountNumber.replace(/\s/g, '');
  try {
    await navigator.clipboard.writeText(copied);
  } catch {
    // Sans HTTPS, comme pendant un essai local, le navigateur n'ouvre pas son presse-papiers moderne.
    const field = document.createElement('textarea');
    field.value = copied;
    document.body.append(field);
    field.select();
    document.execCommand('copy');
    field.remove();
  }
  button.textContent = text().copied;
  setTimeout(render, 2000);
});

/** Réduit la capture et la convertit en JPEG, ce qui retire aussi la position et l'appareil enregistrés dans une photo. */
async function shrink(file) {
  const image = await createImageBitmap(file);
  const scale = Math.min(1, PROOF_SIDE / Math.max(image.width, image.height));
  const canvas = document.createElement('canvas');
  canvas.width = Math.round(image.width * scale);
  canvas.height = Math.round(image.height * scale);
  const context = canvas.getContext('2d');
  context.fillStyle = '#fff';
  context.fillRect(0, 0, canvas.width, canvas.height);
  context.drawImage(image, 0, 0, canvas.width, canvas.height);
  for (const quality of [0.8, 0.5, 0.3]) {
    const blob = await new Promise((resolve) => canvas.toBlob(resolve, 'image/jpeg', quality));
    if (blob && blob.size <= PROOF_BYTES) {
      return blob;
    }
  }
  throw new Error('Image trop lourde');
}

element('proof').addEventListener('submit', async (event) => {
  event.preventDefault();
  const form = event.currentTarget;
  const button = form.querySelector('.primary');
  const { senderPhone, transactionId, proof } = form.elements;
  const { phone } = accountOf(senderPhone.value) ?? {};
  if (!phone) {
    complain('invalidPhone');
    return;
  }
  const body = new FormData();
  body.append('senderPhone', phone);
  body.append('transactionId', transactionId.value);
  button.disabled = true;
  try {
    try {
      body.append('proof', await shrink(proof.files[0]), 'capture.jpg');
    } catch {
      complain('invalidProof');
      return;
    }
    const sent = await call(`candidate/premium/deposits/${encodeURIComponent(ordered.reference)}/declaration`, body, session.token);
    resetProof();
    followRequest(sent);
  } catch (error) {
    if (error.status === 400 || error.status === 409) {
      complain(error.status === 400 ? 'invalidDeposit' : 'usedTransaction');
    } else {
      explain(error, 'unknown');
    }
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

element('back').addEventListener('click', () => {
  if (screen === 'proof' && ordered.deposit.status === 'ATTENDU') {
    show('deposit');
  } else {
    go({ history: 'subscription', deposit: 'history', proof: 'history' }[screen] ?? 'offer');
  }
});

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
