'use strict';

/**
 * Upgrading Self – Life OS backend (Render)
 * Never Give Up. Keep Upgrading Yourself.
 *
 * Zero-dependency Node.js service so Render builds stay fast and reliable.
 *
 * Routes:
 *   GET  /              Landing page
 *   GET  /api/health    Health check (Render healthCheckPath)
 *   GET  /api/modules   Life OS pillars + modules
 *   GET  /api/quote     Daily motivation (en / bn / ur via ?lang=)
 *   POST /api/coach     AI Life Coach reply + Next Best Action
 *   POST /api/plan      Daily plan from pillar progress
 *
 * AI: if GEMINI_API_KEY is set in the Render dashboard, /api/coach uses
 * Gemini. Without a key it falls back to a built-in rule-based coach,
 * so the service always works. Secrets are never stored in this repo.
 */

const http = require('node:http');
const fs = require('node:fs');
const path = require('node:path');
const { createTelegramBot, telegramApiSender } = require('./telegram');

const PORT = process.env.PORT || 3000;
const HOST = '0.0.0.0'; // Render requires binding to 0.0.0.0
const GEMINI_API_KEY = process.env.GEMINI_API_KEY || '';
const GEMINI_MODEL = process.env.GEMINI_MODEL || 'gemini-2.0-flash';
// Telegram bot (set on Render, never commit): token from @BotFather.
const TELEGRAM_BOT_TOKEN = process.env.TELEGRAM_BOT_TOKEN || '';
const TELEGRAM_WEBHOOK_SECRET = process.env.TELEGRAM_WEBHOOK_SECRET || '';
// Render provides RENDER_EXTERNAL_URL automatically.
const PUBLIC_URL = (process.env.PUBLIC_URL || process.env.RENDER_EXTERNAL_URL || '').replace(/\/$/, '');
const MAX_BODY_BYTES = 64 * 1024;

const PILLARS = [
  { id: 'mind', name: 'Mind', action: 'Read or meditate for 15 minutes' },
  { id: 'discipline', name: 'Discipline', action: 'Finish your hardest task first, phone away' },
  { id: 'learning', name: 'Learning', action: 'Learn one new skill lesson for 30 minutes' },
  { id: 'career', name: 'Career', action: 'Practice one interview answer or update your portfolio' },
  { id: 'finance', name: 'Finance', action: 'Record today\'s expenses and save a small amount' },
  { id: 'fitness', name: 'Fitness', action: 'Do a 20-minute workout and drink a glass of water' },
  { id: 'health', name: 'Health', action: 'Walk for 15 minutes and plan an early bedtime' },
  { id: 'deen', name: 'Deen', action: 'Read a page of Quran and make dua' },
  { id: 'screenTime', name: 'Screen Time', action: 'Start a 45-minute focus session, notifications off' },
];

const MODULES = [
  'Command Dashboard', 'AI Life Coach', 'Learning Lab', 'Career & Earn',
  'Finance Vault', 'Fitness & Pose Cam', 'Self Defense & SOS',
  'Screen Control', 'AI Voice Coach', 'Islamic (Deen)', 'Analytics',
  'XP & Challenges',
];

const QUOTES = {
  en: [
    'Never Give Up. Keep Upgrading Yourself.',
    'Small progress every day beats waiting for motivation.',
    'Discipline is choosing what you want most over what you want now.',
    'Your future self is watching you right now through memories.',
    'One percent better today. That is the whole plan.',
  ],
  bn: [
    'কখনো হাল ছেড়ো না। নিজেকে আপগ্রেড করতে থাকো।',
    'প্রতিদিনের ছোট অগ্রগতিই বড় সাফল্য আনে।',
    'শৃঙ্খলাই হলো এখনকার আরামের বদলে ভবিষ্যতের স্বপ্ন বেছে নেওয়া।',
    'আজ মাত্র এক শতাংশ ভালো হও। এটাই পুরো পরিকল্পনা।',
  ],
  ur: [
    'کبھی ہار نہ مانو۔ خود کو بہتر بناتے رہو۔',
    'روز کی چھوٹی پیش رفت بڑی کامیابی لاتی ہے۔',
    'نظم و ضبط آج کی آسانی پر کل کے خواب کو چننا ہے۔',
    'آج صرف ایک فیصد بہتر بنو۔ یہی پورا منصوبہ ہے۔',
  ],
};

function sendJson(res, status, body) {
  const data = JSON.stringify(body);
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Content-Length': Buffer.byteLength(data),
    'Access-Control-Allow-Origin': '*',
    'Access-Control-Allow-Headers': 'Content-Type',
    'Access-Control-Allow-Methods': 'GET, POST, OPTIONS',
    'X-Content-Type-Options': 'nosniff',
  });
  res.end(data);
}

function readJsonBody(req) {
  return new Promise((resolve, reject) => {
    const chunks = [];
    let size = 0;
    req.on('data', (chunk) => {
      size += chunk.length;
      if (size > MAX_BODY_BYTES) {
        reject(new Error('Request body too large'));
        req.destroy();
        return;
      }
      chunks.push(chunk);
    });
    req.on('end', () => {
      if (!chunks.length) return resolve({});
      try {
        resolve(JSON.parse(Buffer.concat(chunks).toString('utf8')));
      } catch {
        reject(new Error('Invalid JSON body'));
      }
    });
    req.on('error', reject);
  });
}

/** Lowest-progress pillar = the Next Best Action. */
function nextBestAction(pillars) {
  const scores = pillars && typeof pillars === 'object' ? pillars : {};
  let weakest = PILLARS[2]; // Learning, a safe default
  let lowest = Infinity;
  for (const pillar of PILLARS) {
    const value = Number(scores[pillar.id]);
    if (Number.isFinite(value) && value < lowest) {
      lowest = value;
      weakest = pillar;
    }
  }
  return {
    pillar: weakest.id,
    pillarName: weakest.name,
    action: weakest.action,
    progress: Number.isFinite(lowest) ? lowest : null,
  };
}

function ruleBasedCoach(message, pillars, personality) {
  const next = nextBestAction(pillars);
  const tone = {
    strict: 'No excuses. ',
    friendly: 'You\'ve got this! ',
    calm: 'Take a breath. One step at a time. ',
  }[String(personality || 'friendly').toLowerCase()] || '';
  const heard = message ? `You said: "${String(message).slice(0, 200)}". ` : '';
  return {
    reply:
      `${tone}${heard}Your weakest pillar right now is ${next.pillarName}. ` +
      `Next best action: ${next.action}. Finish it, earn your XP, and keep your streak alive. ` +
      'Never Give Up. Keep Upgrading Yourself.',
    nextBestAction: next,
    source: 'built-in-coach',
  };
}

async function geminiCoach(message, pillars, personality, language) {
  const next = nextBestAction(pillars);
  const prompt = [
    'You are the AI Life Coach inside "Upgrading Self – Life OS", a personal',
    'mentor, teacher, planner and accountability partner.',
    `Personality: ${personality || 'Friendly'}. Reply language: ${language || 'English'}.`,
    'Be honest, motivating and practical. Give one clear next action.',
    'Never promise earnings or medical outcomes. Keep it under 150 words.',
    'End with: Never Give Up. Keep Upgrading Yourself.',
    `User pillar progress (0-100): ${JSON.stringify(pillars || {})}`,
    `Suggested weakest pillar: ${next.pillarName} — ${next.action}`,
    `User message: ${String(message || 'Give me today\'s plan.').slice(0, 1000)}`,
  ].join('\n');

  const url =
    `https://generativelanguage.googleapis.com/v1beta/models/${GEMINI_MODEL}:generateContent`;
  const response = await fetch(url, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'x-goog-api-key': GEMINI_API_KEY,
    },
    body: JSON.stringify({ contents: [{ parts: [{ text: prompt }] }] }),
    signal: AbortSignal.timeout(20000),
  });
  if (!response.ok) throw new Error(`Gemini API ${response.status}`);
  const data = await response.json();
  const text = data?.candidates?.[0]?.content?.parts
    ?.map((part) => part.text || '')
    .join('')
    .trim();
  if (!text) throw new Error('Empty Gemini response');
  return { reply: text, nextBestAction: next, source: 'gemini' };
}

function dailyPlan(pillars) {
  const scores = pillars && typeof pillars === 'object' ? pillars : {};
  const ranked = [...PILLARS].sort(
    (a, b) => (Number(scores[a.id]) || 0) - (Number(scores[b.id]) || 0),
  );
  const focus = ranked.slice(0, 3);
  return {
    date: new Date().toISOString().slice(0, 10),
    focusPillars: focus.map((p) => p.name),
    tasks: [
      { time: 'Morning', task: 'Morning motivation + review today\'s goals', xp: 10 },
      ...focus.map((p, i) => ({
        time: ['Morning', 'Afternoon', 'Evening'][i],
        task: p.action,
        pillar: p.name,
        xp: 25,
      })),
      { time: 'Night', task: 'Review progress, plan tomorrow, sleep on time', xp: 10 },
    ],
    tagline: 'Never Give Up. Keep Upgrading Yourself.',
  };
}

/** Coach used by both the API and the Telegram bot (Gemini if configured). */
async function coachReply(message, pillars, lang) {
  const language = { en: 'English', bn: 'Bangla', ur: 'Urdu' }[lang] || 'English';
  if (GEMINI_API_KEY) {
    try {
      return await geminiCoach(message, pillars, 'Friendly', language);
    } catch (error) {
      console.error('Gemini coach failed, using built-in coach:', error.message);
    }
  }
  return ruleBasedCoach(message, pillars, 'friendly');
}

const telegramSender = TELEGRAM_BOT_TOKEN ? telegramApiSender(TELEGRAM_BOT_TOKEN) : null;
const telegramBot = telegramSender
  ? createTelegramBot({
      sendMessage: telegramSender.sendMessage,
      answerCallback: telegramSender.answerCallback,
      coach: coachReply,
      dailyPlan,
      pillars: PILLARS,
      quotes: QUOTES,
      miniAppUrl: PUBLIC_URL ? `${PUBLIC_URL}/miniapp` : null,
    })
  : null;

const staticPage = (file) => {
  try {
    return fs.readFileSync(path.join(__dirname, 'public', file), 'utf8');
  } catch {
    return '<h1>Upgrading Self – Life OS</h1><p>Never Give Up. Keep Upgrading Yourself.</p>';
  }
};

function createServer() {
  return http.createServer(async (req, res) => {
    try {
      const url = new URL(req.url, `http://${req.headers.host || 'localhost'}`);

      if (req.method === 'OPTIONS') return sendJson(res, 204, {});

      if (
        req.method === 'GET' &&
        ['/', '/miniapp', '/app'].includes(url.pathname)
      ) {
        // '/' = landing page, '/miniapp' = Telegram Mini App
        const html = staticPage(url.pathname === '/' ? 'index.html' : 'miniapp.html');
        res.writeHead(200, {
          'Content-Type': 'text/html; charset=utf-8',
          'X-Content-Type-Options': 'nosniff',
        });
        return res.end(html);
      }

      if (req.method === 'GET' && url.pathname === '/api/health') {
        return sendJson(res, 200, {
          status: 'ok',
          service: 'upgrading-self',
          version: '1.0.0',
          ai: GEMINI_API_KEY ? 'gemini' : 'built-in-coach',
          telegramBot: telegramBot ? 'configured' : 'not-configured (set TELEGRAM_BOT_TOKEN)',
          time: new Date().toISOString(),
        });
      }

      if (req.method === 'GET' && url.pathname === '/api/modules') {
        return sendJson(res, 200, {
          app: 'Upgrading Self – Life OS',
          tagline: 'Never Give Up. Keep Upgrading Yourself.',
          pillars: PILLARS.map(({ id, name }) => ({ id, name })),
          modules: MODULES,
          languages: ['English', 'Bangla', 'Urdu'],
        });
      }

      if (req.method === 'GET' && url.pathname === '/api/quote') {
        const lang = ['en', 'bn', 'ur'].includes(url.searchParams.get('lang'))
          ? url.searchParams.get('lang')
          : 'en';
        const day = Math.floor(Date.now() / 86400000);
        const quotes = QUOTES[lang];
        return sendJson(res, 200, { lang, quote: quotes[day % quotes.length] });
      }

      if (req.method === 'POST' && url.pathname === '/api/coach') {
        const body = await readJsonBody(req);
        if (GEMINI_API_KEY) {
          try {
            return sendJson(res, 200, await geminiCoach(
              body.message, body.pillars, body.personality, body.language,
            ));
          } catch (error) {
            console.error('Gemini coach failed, using built-in coach:', error.message);
          }
        }
        return sendJson(res, 200, ruleBasedCoach(body.message, body.pillars, body.personality));
      }

      if (req.method === 'POST' && url.pathname === '/api/plan') {
        const body = await readJsonBody(req);
        return sendJson(res, 200, dailyPlan(body.pillars));
      }

      // Telegram webhook (Render). Telegram POSTs updates here.
      if (req.method === 'POST' && url.pathname === '/telegram/webhook') {
        if (!telegramBot) {
          return sendJson(res, 503, { error: 'Telegram bot not configured' });
        }
        if (
          TELEGRAM_WEBHOOK_SECRET &&
          req.headers['x-telegram-bot-api-secret-token'] !== TELEGRAM_WEBHOOK_SECRET
        ) {
          return sendJson(res, 401, { error: 'Invalid webhook secret' });
        }
        const update = await readJsonBody(req);
        // Answer Telegram fast; handle the update in the background.
        sendJson(res, 200, { ok: true });
        telegramBot.handleUpdate(update).catch((error) =>
          console.error('Telegram update failed:', error.message),
        );
        return;
      }

      return sendJson(res, 404, { error: 'Not found', path: url.pathname });
    } catch (error) {
      console.error(error);
      return sendJson(res, 400, { error: error.message || 'Bad request' });
    }
  });
}

if (require.main === module) {
  createServer().listen(PORT, HOST, async () => {
    console.log(`Upgrading Self server listening on ${HOST}:${PORT}`);
    console.log(`AI coach: ${GEMINI_API_KEY ? 'Gemini' : 'built-in (set GEMINI_API_KEY on Render)'}`);
    if (telegramSender && PUBLIC_URL) {
      try {
        await telegramSender.setWebhook(
          `${PUBLIC_URL}/telegram/webhook`,
          TELEGRAM_WEBHOOK_SECRET || undefined,
        );
        console.log(`Telegram webhook set: ${PUBLIC_URL}/telegram/webhook`);
      } catch (error) {
        console.error('Failed to set Telegram webhook:', error.message);
      }
    } else {
      console.log(
        'Telegram bot: ' +
          (telegramSender
            ? 'token set, but PUBLIC_URL/RENDER_EXTERNAL_URL missing — webhook not registered'
            : 'not configured (set TELEGRAM_BOT_TOKEN on Render)'),
      );
    }
  });
}

module.exports = { createServer, nextBestAction, dailyPlan, ruleBasedCoach };
