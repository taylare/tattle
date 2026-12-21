'use strict';

const MAX_ALERTS = 20;
const MAX_FEED_ROWS = 12;
const PING_LIFETIME_MS = 2200;
const SVG_NAMESPACE = 'http://www.w3.org/2000/svg';

const RULE_NAMES = {
    IMPOSSIBLE_TRAVEL: 'Impossible travel',
    SPENDING_SPIKE: 'Spending spike',
    RAPID_REPEATS: 'Rapid repeats',
};
const VERDICTS = { CLEAR: 'Fine', WATCH: 'Unusual', ALERT: 'Alert' };

const byId = (id) => document.getElementById(id);
const prefersStillness = window.matchMedia('(prefers-reduced-motion: reduce)');

const state = {
    alerts: [],
    selectedId: null,
    // The alert that just arrived, so only it slides into the list
    arrivedId: null,
    // Once a visitor opens an alert themselves, new ones must not pull it away while they read
    visitorChose: false,
    liveConnection: null,
    statsTimer: null,
};

/* Small helpers */

function element(tag, text, attributes = {}) {
    const node = document.createElement(tag);
    // textContent, never innerHTML, so data can never turn into markup
    if (text !== undefined) {
        node.textContent = text;
    }
    Object.entries(attributes).forEach(([name, value]) => node.setAttribute(name, value));
    return node;
}

function svgElement(tag, attributes) {
    const node = document.createElementNS(SVG_NAMESPACE, tag);
    Object.entries(attributes).forEach(([name, value]) => node.setAttribute(name, value));
    return node;
}

const moneyFormat = new Intl.NumberFormat('en-AU', { style: 'currency', currency: 'AUD' });
const wholeMoneyFormat = new Intl.NumberFormat('en-AU', { style: 'currency', currency: 'AUD', maximumFractionDigits: 0 });
const timeFormat = new Intl.DateTimeFormat('en-AU', { hour: 'numeric', minute: '2-digit', second: '2-digit' });

const money = (cents) => moneyFormat.format(cents / 100);
const time = (instant) => timeFormat.format(new Date(instant));
const hasRule = (item, rule) => item.reasons.some((reason) => reason.rule === rule);

async function getJson(path, options) {
    const response = await fetch(path, options);
    const body = await response.json();
    if (!response.ok) {
        throw new Error(body.detail || 'Something went wrong. Please try again.');
    }
    return body;
}

/* Motion helpers */

/** Removes and re-adds a class, so a CSS animation can play again. */
function replay(node, className) {
    node.classList.remove(className);
    // Reading the width forces the browser to notice the class has gone
    void node.getBoundingClientRect().width;
    node.classList.add(className);
}

/** Counts from the number already showing to the new one, easing to a stop. */
function countTo(node, target, format = (value) => value.toLocaleString('en-AU'), durationMs = 700) {
    const from = Number(node.dataset.value || 0);
    node.dataset.value = target;
    cancelAnimationFrame(node.countFrame);
    if (from === target || prefersStillness.matches || document.hidden) {
        node.textContent = format(target);
        return;
    }
    const startedAt = performance.now();
    const step = (now) => {
        const progress = Math.min(1, Math.max(0, (now - startedAt) / durationMs));
        const eased = 1 - (1 - progress) ** 3;
        node.textContent = format(Math.round(from + (target - from) * eased));
        if (progress < 1) {
            node.countFrame = requestAnimationFrame(step);
        }
    };
    node.countFrame = requestAnimationFrame(step);
}

/** Changes the headline with a quick slide, only when the words are actually new. */
function setHeadline(text) {
    const headline = byId('headline');
    if (headline.textContent !== text) {
        headline.textContent = text;
        replay(headline, 'swap');
    }
}

/* Map */

const toMapPoint = (place) => ({ x: place.longitude + 180, y: 80 - place.latitude });

function pingMap(place, level) {
    const { x, y } = toMapPoint(place);
    const dot = svgElement('circle', { class: 'ping', cx: x, cy: y, r: level === 'ALERT' ? 2.4 : 1.5, 'data-level': level });
    const ring = svgElement('circle', { class: 'ping-ring', cx: x, cy: y, r: 3, 'data-level': level });
    byId('pings').append(ring, dot);
    setTimeout(() => {
        dot.remove();
        ring.remove();
    }, PING_LIFETIME_MS);
}

function drawRoute(alert) {
    byId('routes').replaceChildren();
    if (!hasRule(alert, 'IMPOSSIBLE_TRAVEL')) {
        return;
    }
    const from = toMapPoint(alert.lastSeen.place);
    const to = toMapPoint(alert.place);
    // Lift the curve in proportion to its length, but never off the top of the map
    const peak = Math.max(4, Math.min(from.y, to.y) - Math.abs(to.x - from.x) * 0.22);
    const path = `M${from.x} ${from.y} Q${(from.x + to.x) / 2} ${peak} ${to.x} ${to.y}`;
    const route = svgElement('path', { class: 'route', d: path, pathLength: 1 });
    byId('routes').append(
        route,
        svgElement('circle', { class: 'ping', cx: from.x, cy: from.y, r: 2.4, 'data-level': 'ALERT' }),
        svgElement('circle', { class: 'ping', cx: to.x, cy: to.y, r: 2.4, 'data-level': 'ALERT' }),
    );
    flyAlong(route);
}

/** Sends a little card along the route, to show the trip it would have had to make. */
function flyAlong(route) {
    if (prefersStillness.matches) {
        return;
    }
    const flyer = svgElement('g', { class: 'flyer' });
    flyer.append(
        svgElement('rect', { x: -5, y: -3.2, width: 10, height: 6.4, rx: 1.2 }),
        svgElement('rect', { class: 'stripe', x: -5, y: -1.7, width: 10, height: 1.5 }),
    );
    byId('routes').append(flyer);

    const length = route.getTotalLength();
    const flightMs = 1600;
    const startedAt = performance.now();
    const step = (now) => {
        // A newer route replaces this one, so the old flight simply stops
        if (!route.isConnected) {
            return;
        }
        const progress = Math.min(1, Math.max(0, (now - startedAt) / flightMs));
        const eased = progress < 0.5 ? 2 * progress ** 2 : 1 - (-2 * progress + 2) ** 2 / 2;
        const here = route.getPointAtLength(length * eased);
        flyer.setAttribute('transform', `translate(${here.x} ${here.y}) rotate(${Math.sin(progress * Math.PI * 4) * 12})`);
        if (progress < 1) {
            requestAnimationFrame(step);
        } else {
            flyer.remove();
        }
    };
    requestAnimationFrame(step);
}

/* Alerts */

function headlineFor(alert) {
    if (hasRule(alert, 'IMPOSSIBLE_TRAVEL')) {
        return `${alert.cardholder}'s card was just in ${alert.lastSeen.place.city} and ${alert.place.city}.`;
    }
    if (hasRule(alert, 'RAPID_REPEATS')) {
        return `Someone is trying out ${alert.cardholder}'s card, one tiny purchase at a time.`;
    }
    return `${alert.cardholder}'s card is acting strangely.`;
}

function renderAlertList() {
    byId('noAlerts').hidden = state.alerts.length > 0;
    byId('alertList').replaceChildren(...state.alerts.map((alert) => {
        const button = element('button', undefined, { type: 'button', 'aria-current': alert.id === state.selectedId });
        button.append(
            element('span', alert.riskScore, { class: 'points' }),
            element('b', `${alert.cardholder}, ${money(alert.amountCents)}`),
            element('time', time(alert.createdAt)),
            element('span', alert.reasons.map((reason) => RULE_NAMES[reason.rule]).join(' + '), { class: 'why' }),
        );
        button.addEventListener('click', () => {
            state.visitorChose = true;
            selectAlert(alert);
        });
        const item = element('li', undefined, alert.id === state.arrivedId ? { class: 'arrived' } : {});
        item.append(button);
        return item;
    }));
}

function selectAlert(alert) {
    const isDifferent = state.selectedId !== alert.id;
    state.selectedId = alert.id;
    renderAlertList();
    drawRoute(alert);

    byId('case').hidden = false;
    byId('caseTitle').textContent = `${money(alert.amountCents)} at ${alert.merchant}`;
    byId('caseMeta').textContent = `${alert.cardholder}, ${alert.cardId}, ${alert.place ? alert.place.city : 'online'}`;
    if (isDifferent) {
        byId('caseScore').dataset.value = 0;
        replay(byId('case'), 'opened');
    }
    countTo(byId('caseScore'), alert.riskScore, String);

    byId('scoreTrack').replaceChildren(...alert.reasons.map((reason) => {
        const bar = element('span', undefined, { 'data-rule': reason.rule });
        bar.style.width = `${reason.points}%`;
        bar.style.background = 'var(--rule-colour)';
        return bar;
    }));

    byId('caseReasons').replaceChildren(...alert.reasons.map((reason) => {
        const item = element('li', undefined, { 'data-rule': reason.rule });
        const swatch = element('i');
        swatch.style.background = 'var(--rule-colour)';
        item.append(swatch, element('b', RULE_NAMES[reason.rule]), element('span', `+${reason.points}`), element('p', reason.explanation));
        return item;
    }));

    byId('caseEvidence').replaceChildren(...evidenceFor(alert).map((entry) => {
        const item = element('li');
        item.append(element('time', time(entry.occurredAt)), element('span', `${entry.merchant}, ${entry.city}`), element('span', entry.amount));
        return item;
    }));
}

/** The earlier city can be older than the recent purchases, so it is added when it would be missing. */
function evidenceFor(alert) {
    const entries = alert.evidence.map((entry) => ({ ...entry, amount: money(entry.amountCents) }));
    const lastSeen = alert.lastSeen;
    if (hasRule(alert, 'IMPOSSIBLE_TRAVEL') && !entries.some((entry) => entry.occurredAt === lastSeen.at)) {
        entries.unshift({ occurredAt: lastSeen.at, merchant: 'Last seen', city: lastSeen.place.city, amount: '' });
    }
    return entries;
}

function receiveAlert(alert) {
    if (state.alerts.some((known) => known.id === alert.id)) {
        return;
    }
    state.alerts = [alert, ...state.alerts].slice(0, MAX_ALERTS);
    state.arrivedId = alert.id;
    // Not while a scenario is still being checked, or the headline would give away the ending
    if (!isRevealing()) {
        setHeadline(headlineFor(alert));
    }
    if (state.visitorChose) {
        renderAlertList();
    } else {
        selectAlert(alert);
    }
    // Forgotten straight away, so later redraws of the list stay still
    state.arrivedId = null;
    refreshStatsSoon();
}

/* Payments */

function feedRow(transaction, isFresh) {
    const row = element('tr', undefined, isFresh ? { class: 'fresh' } : {});
    const where = element('td', transaction.merchant);
    where.append(element('small', `, ${transaction.place ? transaction.place.city : 'online'}`));
    const verdict = element('td');
    verdict.append(element('span', VERDICTS[transaction.riskLevel], { class: 'verdict', 'data-level': transaction.riskLevel }));
    row.append(element('td', time(transaction.occurredAt)), element('td', transaction.cardholder), where,
        element('td', money(transaction.amountCents), { class: 'number' }), verdict);
    return row;
}

function receiveTransaction(transaction) {
    const feed = byId('feed');
    feed.prepend(feedRow(transaction, true));
    while (feed.rows.length > MAX_FEED_ROWS) {
        feed.lastElementChild.remove();
    }
    if (transaction.place) {
        pingMap(transaction.place, transaction.riskLevel);
    }
    refreshStatsSoon();
}

/* Totals */

/** Payments arrive in bursts, so the totals wait a moment and are fetched once for the lot. */
function refreshStatsSoon() {
    if (state.statsTimer) {
        return;
    }
    state.statsTimer = setTimeout(async () => {
        state.statsTimer = null;
        try {
            renderStats(await getJson('/api/stats'));
        } catch {
            // Totals are a nicety. The next payment will trigger another try
        }
    }, 4000);
}

function renderStats(stats) {
    countTo(byId('checked'), stats.checked);
    countTo(byId('watched'), stats.watched);
    countTo(byId('alerted'), stats.alerted);
    countTo(byId('alertedMoney'), stats.alertedCents, (cents) => wholeMoneyFormat.format(cents / 100));

    document.querySelectorAll('#ruleList [data-rule]').forEach((card) => {
        const fired = stats.rulesFired.find((entry) => entry.rule === card.dataset.rule);
        const count = fired ? fired.count : 0;
        card.querySelector('.fired').textContent = `Fired ${count} ${count === 1 ? 'time' : 'times'} in the last 24 hours`;
    });
}

/* Live connection */

function showConnection(name, label) {
    byId('connection').dataset.state = name;
    byId('connection').textContent = label;
}

async function connect() {
    if (state.liveConnection) {
        return;
    }
    // Opened before loading, so nothing saved in between can be missed
    const connection = new EventSource('/api/live');
    state.liveConnection = connection;
    connection.addEventListener('open', () => showConnection('live', 'Live'));
    connection.addEventListener('error', () => {
        const gaveUp = connection.readyState === EventSource.CLOSED;
        showConnection('waiting', gaveUp ? 'Too busy, try later' : 'Reconnecting');
    });
    connection.addEventListener('transaction', (event) => receiveTransaction(JSON.parse(event.data)));
    connection.addEventListener('alert', (event) => receiveAlert(JSON.parse(event.data)));

    try {
        const [alerts, transactions, stats] = await Promise.all(
            ['/api/alerts', '/api/transactions', '/api/stats'].map((path) => getJson(path)));
        const newerAlerts = state.alerts.filter((known) => !alerts.some((alert) => alert.id === known.id));
        state.alerts = [...newerAlerts, ...alerts].slice(0, MAX_ALERTS);
        byId('feed').replaceChildren(...transactions.slice(0, MAX_FEED_ROWS).map((item) => feedRow(item, false)));
        renderStats(stats);
        if (state.alerts.length > 0) {
            setHeadline(headlineFor(state.alerts[0]));
            if (!state.visitorChose) {
                selectAlert(state.alerts[0]);
            } else {
                renderAlertList();
            }
        }
    } catch (problem) {
        byId('outcome').textContent = problem.message;
    }
}

function disconnect() {
    state.liveConnection?.close();
    state.liveConnection = null;
    showConnection('paused', 'Paused');
}

/* Scenario buttons */

const scenarioButtons = [...document.querySelectorAll('[data-scenario]')];

async function playScenario(button) {
    scenarioButtons.forEach((other) => { other.disabled = true; });
    button.classList.add('busy');
    byId('outcome').textContent = '';
    const run = openReveal();
    try {
        // The visitor asked for this one, so let its alert open even if they were reading another
        state.visitorChose = false;
        const result = await getJson(`/api/scenarios/${button.dataset.scenario}`, { method: 'POST' });
        await playVerdict(run, result);
    } catch (problem) {
        closeReveal();
        byId('outcome').textContent = problem.message;
    } finally {
        button.classList.remove('busy');
        // The server pauses between scenarios, and the sequence takes at least that long
        scenarioButtons.forEach((other) => { other.disabled = false; });
    }
}

const isRevealing = () => !byId('reveal').hidden && byId('reveal').dataset.stage !== 'done';

/** Puts the visitor's own alert on screen and keeps it there, so a simulated one cannot replace it. */
function showResult(result) {
    // An alert shares its id with the transaction that raised it
    const alert = state.alerts.find((known) => known.id === result.id);
    if (alert) {
        state.visitorChose = true;
        setHeadline(headlineFor(alert));
        selectAlert(alert);
    }
}

/** Redraws the selected route once nothing is covering the map. */
function replayRoute() {
    const shown = state.alerts.find((alert) => alert.id === state.selectedId);
    if (shown) {
        drawRoute(shown);
    }
}

scenarioButtons.forEach((button) => button.addEventListener('click', () => playScenario(button)));

/* Start */

byId('land').setAttribute('d', LAND_DOTS);

// A hidden tab disconnects, which lets the server stop simulating when nobody is really watching
document.addEventListener('visibilitychange', () => (document.hidden ? disconnect() : connect()));
if (!document.hidden) {
    connect();
}

/* The mascot keeps an eye on the pointer */

const headerPupils = document.querySelector('.brand .pupils');

window.addEventListener('pointermove', (event) => {
    if (prefersStillness.matches) {
        return;
    }
    const box = headerPupils.ownerSVGElement.getBoundingClientRect();
    const angle = Math.atan2(event.clientY - box.top - box.height / 2, event.clientX - box.left - box.width / 2);
    headerPupils.style.transform = `translate(${Math.cos(angle) * 3}px, ${Math.sin(angle) * 3}px)`;
}, { passive: true });
