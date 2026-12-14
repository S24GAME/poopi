'use strict';

const test = require('node:test');
const assert = require('node:assert');
const { createServer, nextBestAction, dailyPlan } = require('../server');

async function withServer(fn) {
  const server = createServer();
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  const base = `http://127.0.0.1:${server.address().port}`;
  try {
    await fn(base);
  } finally {
    server.close();
  }
}

test('health endpoint', async () => {
  await withServer(async (base) => {
    const res = await fetch(`${base}/api/health`);
    assert.strictEqual(res.status, 200);
    const body = await res.json();
    assert.strictEqual(body.status, 'ok');
    assert.strictEqual(body.service, 'upgrading-self');
  });
});

test('coach returns next best action for weakest pillar', async () => {
  await withServer(async (base) => {
    const res = await fetch(`${base}/api/coach`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        message: 'I feel stuck',
        pillars: { learning: 80, fitness: 10, finance: 60 },
        personality: 'strict',
      }),
    });
    assert.strictEqual(res.status, 200);
    const body = await res.json();
    assert.strictEqual(body.nextBestAction.pillar, 'fitness');
    assert.match(body.reply, /Never Give Up/);
  });
});

test('nextBestAction + dailyPlan helpers', () => {
  assert.strictEqual(nextBestAction({ finance: 5, learning: 90 }).pillar, 'finance');
  const plan = dailyPlan({ mind: 10, discipline: 20, learning: 30 });
  assert.strictEqual(plan.focusPillars.length, 3);
  assert.ok(plan.tasks.length >= 5);
});

test('mini app page is served', async () => {
  await withServer(async (base) => {
    const res = await fetch(`${base}/miniapp`);
    assert.strictEqual(res.status, 200);
    const html = await res.text();
    assert.match(html, /telegram-web-app\.js/);
    assert.match(html, /Upgrading Self/);
  });
});
