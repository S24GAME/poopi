'use strict';

const test = require('node:test');
const assert = require('node:assert');
const { createTelegramBot } = require('../telegram');

function makeBot() {
  const sent = [];
  const pillars = [
    { id: 'learning', name: 'Learning', action: 'Learn for 30 minutes' },
    { id: 'fitness', name: 'Fitness', action: 'Work out for 20 minutes' },
  ];
  const bot = createTelegramBot({
    sendMessage: async (chatId, text, keyboard) => sent.push({ chatId, text, keyboard }),
    answerCallback: async () => {},
    coach: async (message, userPillars) => {
      const weakest = pillars.reduce((a, b) =>
        (userPillars[a.id] || 0) <= (userPillars[b.id] || 0) ? a : b,
      );
      return {
        reply: `Coach heard: ${message}`,
        nextBestAction: { pillar: weakest.id, pillarName: weakest.name, action: weakest.action },
      };
    },
    dailyPlan: () => ({ tasks: [{ time: 'Morning', task: 'Plan', xp: 10 }] }),
    pillars,
    quotes: { en: ['Keep going'], bn: ['এগিয়ে যাও'], ur: ['آگے بڑھو'] },
  });
  return { bot, sent };
}

const msg = (text) => ({ message: { chat: { id: 42 }, text } });

test('/start sends welcome with buttons', async () => {
  const { bot, sent } = makeBot();
  await bot.handleUpdate(msg('/start'));
  assert.strictEqual(sent.length, 1);
  assert.match(sent[0].text, /Upgrading Self/);
  assert.ok(sent[0].keyboard.inline_keyboard.length >= 2);
});

test('/dashboard, /done adds XP, /lang switches to Bangla', async () => {
  const { bot, sent } = makeBot();
  await bot.handleUpdate(msg('/dashboard'));
  assert.match(sent.at(-1).text, /Learning:/);

  await bot.handleUpdate(msg('/done'));
  assert.match(sent.at(-1).text, /\+25 XP/);
  assert.strictEqual(bot._users.get(42).xp, 25);

  await bot.handleUpdate({
    callback_query: { id: '1', data: 'lang:bn', message: { chat: { id: 42 } } },
  });
  assert.strictEqual(bot._users.get(42).lang, 'bn');
  assert.match(sent.at(-1).text, /বাংলা/);
});

test('plain message goes to AI coach', async () => {
  const { bot, sent } = makeBot();
  await bot.handleUpdate(msg('I feel lazy today'));
  assert.match(sent.at(-1).text, /Coach heard: I feel lazy today/);
  assert.match(sent.at(-1).text, /Next Best Action/);
});
