'use strict';

/*
 * The "caught in the act" sequence: swipe the card, check each rule, then stamp the verdict.
 * It only presents what the server already decided.
 */

const CHECK_PAUSE_MS = 520;
const CONFETTI_COLOURS = ['#ea698b', '#d55d92', '#c05299', '#ac46a1', '#973aa8', '#ffffff'];

const reveal = {
    panel: document.getElementById('reveal'),
    status: document.getElementById('revealStatus'),
    score: document.getElementById('revealScore'),
    meter: document.getElementById('meterFill'),
    stamp: document.getElementById('stamp'),
    // Each run gets a number, so a newer one can tell an older one to stop
    run: 0,
};

const pause = (ms) => new Promise((resolve) => setTimeout(resolve, prefersStillness.matches ? 0 : ms));

function openReveal() {
    reveal.run += 1;
    reveal.panel.hidden = false;
    reveal.panel.dataset.stage = 'swiping';
    delete reveal.panel.dataset.verdict;
    reveal.status.textContent = 'Swiping the card...';
    reveal.stamp.textContent = '';
    reveal.meter.style.width = '0%';
    reveal.score.dataset.value = 0;
    reveal.score.textContent = '0';
    reveal.panel.querySelectorAll('.checks li').forEach((check) => {
        delete check.dataset.state;
        check.querySelector('b').textContent = '';
    });
    replay(reveal.panel, 'open');
    // On narrow screens the panel sits below the buttons, so bring it into view
    reveal.panel.scrollIntoView({ block: 'nearest', behavior: prefersStillness.matches ? 'auto' : 'smooth' });
    return reveal.run;
}

function closeReveal() {
    reveal.run += 1;
    reveal.panel.hidden = true;
}

async function playVerdict(run, result) {
    await pause(700);
    if (run !== reveal.run) {
        return;
    }
    reveal.panel.dataset.stage = 'checking';
    reveal.status.textContent = `Checking ${result.cardholder}'s card...`;

    let total = 0;
    for (const check of reveal.panel.querySelectorAll('.checks li')) {
        check.dataset.state = 'busy';
        await pause(CHECK_PAUSE_MS);
        if (run !== reveal.run) {
            return;
        }
        const reason = result.reasons.find((found) => found.rule === check.dataset.rule);
        check.dataset.state = reason ? 'fired' : 'passed';
        check.querySelector('b').textContent = reason ? `+${reason.points}` : 'Fine';
        if (reason) {
            total = Math.min(100, total + reason.points);
            reveal.meter.style.width = `${total}%`;
            countTo(reveal.score, total, String, 400);
        }
    }

    await pause(450);
    if (run !== reveal.run) {
        return;
    }
    const caught = result.riskLevel === 'ALERT';
    reveal.panel.dataset.stage = 'done';
    reveal.panel.dataset.verdict = caught ? 'caught' : 'cleared';
    reveal.stamp.textContent = caught ? 'Caught!' : 'Let it through';
    reveal.status.textContent = caught
        ? `${result.cardholder}'s card scored ${result.riskScore}. Tattle told on it.`
        : `It scored ${result.riskScore}. Odd, but people do buy sofas.`;
    if (caught) {
        showResult(result);
        burstConfetti(reveal.stamp);
    }
}

/** Throws paper from the middle of an element. The canvas removes itself when the last piece has gone. */
function burstConfetti(origin) {
    if (prefersStillness.matches) {
        return;
    }
    const canvas = document.createElement('canvas');
    canvas.className = 'confetti';
    canvas.width = window.innerWidth;
    canvas.height = window.innerHeight;
    document.body.append(canvas);

    const box = origin.getBoundingClientRect();
    const pieces = Array.from({ length: 130 }, () => {
        const angle = Math.random() * Math.PI * 2;
        const speed = 3 + Math.random() * 9;
        return {
            x: box.left + box.width / 2,
            y: box.top + box.height / 2,
            speedX: Math.cos(angle) * speed,
            speedY: Math.sin(angle) * speed - 5,
            size: 5 + Math.random() * 7,
            turn: Math.random() * Math.PI,
            spin: (Math.random() - 0.5) * 0.35,
            colour: CONFETTI_COLOURS[Math.floor(Math.random() * CONFETTI_COLOURS.length)],
        };
    });

    const context = canvas.getContext('2d');
    const lifetimeMs = 2200;
    const startedAt = performance.now();
    let previous = startedAt;

    const step = (now) => {
        const age = now - startedAt;
        // Measured in 60ths of a second, so fast and slow screens look the same
        const frames = Math.min(3, Math.max(0, (now - previous) / 16.7));
        previous = now;
        context.clearRect(0, 0, canvas.width, canvas.height);
        context.globalAlpha = Math.max(0, Math.min(1, (lifetimeMs - age) / 500));

        pieces.forEach((piece) => {
            piece.speedY += 0.28 * frames;
            piece.speedX *= 0.98 ** frames;
            piece.x += piece.speedX * frames;
            piece.y += piece.speedY * frames;
            piece.turn += piece.spin * frames;
            context.save();
            context.translate(piece.x, piece.y);
            context.rotate(piece.turn);
            context.fillStyle = piece.colour;
            context.fillRect(-piece.size / 2, -piece.size / 4, piece.size, piece.size / 2);
            context.restore();
        });

        if (age < lifetimeMs) {
            requestAnimationFrame(step);
        } else {
            canvas.remove();
        }
    };
    requestAnimationFrame(step);
}

document.getElementById('revealClose').addEventListener('click', () => {
    closeReveal();
    replayRoute();
});
document.getElementById('revealMore').addEventListener('click', () => {
    closeReveal();
    replayRoute();
    document.getElementById('alerts').scrollIntoView({ behavior: prefersStillness.matches ? 'auto' : 'smooth' });
});
document.addEventListener('keydown', (event) => {
    if (event.key === 'Escape' && !reveal.panel.hidden) {
        closeReveal();
        replayRoute();
    }
});
