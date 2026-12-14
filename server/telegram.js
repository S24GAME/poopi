'use strict';

/**
 * Upgrading Self – Telegram Bot (hosted on Render, webhook mode)
 *
 * Setup:
 *   1. Create a bot with @BotFather on Telegram, copy the token.
 *   2. On Render, set TELEGRAM_BOT_TOKEN (never commit it, never share it in chat).
 *   3. Deploy. On startup the server registers the webhook automatically
 *      using RENDER_EXTERNAL_URL (provided by Render) + /telegram/webhook.
 *
 * Commands: /start /dashboard /coach /plan /quote /done /lang /help
 * Any normal message is treated as a message to the AI Life Coach.
 *
 * Note: user progress is kept in memory for now, so it resets when the
 * Render service restarts. Add a database (e.g. Render Postgres / Firestore)
 * for permanent progress — see README roadmap.
 */

const TEXT = {
  en: {
    welcome:
      '🌟 *Upgrading Self – Life OS*\n' +
      '_Never Give Up. Keep Upgrading Yourself._\n\n' +
      'I am your AI mentor, coach, teacher, planner and accountability partner.\n\n' +
      'Use the buttons below, or just message me anything.',
    dashboard: '📊 *Your Life Dashboard*',
    xp: 'XP', level: 'Level', streak: 'Streak', days: 'days',
    overall: 'Overall Life Progress',
    nextAction: '🎯 Next Best Action',
    done: '✅ Done! +25 XP. Keep going!',
    quote: '💬 Daily Motivation',
    plan: '🗓 *Today\'s Plan*',
    langSet: 'Language set to English 🇬🇧',
    help:
      '🤖 *Commands*\n' +
      '/dashboard – pillar progress, XP, level, streak\n' +
      '/coach <message> – talk to your AI Life Coach\n' +
      '/plan – today\'s plan\n' +
      '/quote – daily motivation\n' +
      '/done – complete your Next Best Action (+25 XP)\n' +
      '/lang – English / বাংলা / اردو\n' +
      '/help – this menu\n\n' +
      'Or simply send any message and I will coach you.',
    buttons: { dashboard: '📊 Dashboard', coach: '🧠 AI Coach', plan: '🗓 Today\'s Plan', quote: '💬 Quote', done: '✅ Done (+25 XP)', lang: '🌐 Language' },
  },
  bn: {
    welcome:
      '🌟 *Upgrading Self – Life OS*\n' +
      '_কখনো হাল ছেড়ো না। নিজেকে আপগ্রেড করতে থাকো।_\n\n' +
      'আমি তোমার AI মেন্টর, কোচ, শিক্ষক, প্ল্যানার ও accountability partner।\n\n' +
      'নিচের বাটন ব্যবহার করো, অথবা আমাকে যেকোনো মেসেজ পাঠাও।',
    dashboard: '📊 *তোমার Life Dashboard*',
    xp: 'XP', level: 'Level', streak: 'Streak', days: 'দিন',
    overall: 'সার্বিক Life Progress',
    nextAction: '🎯 পরবর্তী সেরা কাজ',
    done: '✅ সম্পন্ন! +25 XP। এগিয়ে যাও!',
    quote: '💬 আজকের অনুপ্রেরণা',
    plan: '🗓 *আজকের প্ল্যান*',
    langSet: 'ভাষা বাংলা করা হয়েছে 🇧🇩',
    help:
      '🤖 *কমান্ডসমূহ*\n' +
      '/dashboard – pillar progress, XP, level, streak\n' +
      '/coach <মেসেজ> – AI Life Coach-এর সাথে কথা বলো\n' +
      '/plan – আজকের প্ল্যান\n' +
      '/quote – আজকের অনুপ্রেরণা\n' +
      '/done – পরবর্তী কাজ সম্পন্ন করো (+25 XP)\n' +
      '/lang – English / বাংলা / اردو\n' +
      '/help – এই মেনু\n\n' +
      'অথবা যেকোনো মেসেজ পাঠালেই আমি কোচিং করব।',
    buttons: { dashboard: '📊 Dashboard', coach: '🧠 AI Coach', plan: '🗓 আজকের প্ল্যান', quote: '💬 Quote', done: '✅ Done (+25 XP)', lang: '🌐 ভাষা' },
  },
  ur: {
    welcome:
      '🌟 *Upgrading Self – Life OS*\n' +
      '_کبھی ہار نہ مانو۔ خود کو بہتر بناتے رہو۔_\n\n' +
      'میں آپ کا AI مینٹور، کوچ، استاد، پلانر اور accountability partner ہوں۔\n\n' +
      'نیچے والے بٹن استعمال کریں، یا مجھے کوئی بھی پیغام بھیجیں۔',
    dashboard: '📊 *آپ کا Life Dashboard*',
    xp: 'XP', level: 'Level', streak: 'Streak', days: 'دن',
    overall: 'مجموعی Life Progress',
    nextAction: '🎯 اگلا بہترین قدم',
    done: '✅ مکمل! +25 XP۔ آگے بڑھتے رہیں!',
    quote: '💬 آج کی ترغیب',
    plan: '🗓 *آج کا منصوبہ*',
    langSet: 'زبان اردو کر دی گئی ہے 🇵🇰',
    help:
      '🤖 *کمانڈز*\n' +
      '/dashboard – pillar progress, XP, level, streak\n' +
      '/coach <پیغام> – AI Life Coach سے بات کریں\n' +
      '/plan – آج کا منصوبہ\n' +
      '/quote – آج کی ترغیب\n' +
      '/done – اگلا قدم مکمل کریں (+25 XP)\n' +
      '/lang – English / বাংলা / اردو\n' +
      '/help – یہ مینو\n\n' +
      'یا کوئی بھی پیغام بھیجیں، میں کوچنگ کروں گا۔',
    buttons: { dashboard: '📊 Dashboard', coach: '🧠 AI Coach', plan: '🗓 آج کا منصوبہ', quote: '💬 Quote', done: '✅ Done (+25 XP)', lang: '🌐 زبان' },
  },
};

function progressBar(value) {
  const filled = Math.round(Math.max(0, Math.min(100, value)) / 10);
  return '█'.repeat(filled) + '░'.repeat(10 - filled);
}

/**
 * @param {object} deps
 * @param {(chatId:number, text:string, keyboard?:object)=>Promise<void>} deps.sendMessage
 * @param {(callbackId:string)=>Promise<void>} [deps.answerCallback]
 * @param {(message:string, pillars:object, lang:string)=>Promise<{reply:string, nextBestAction:object}>} deps.coach
 * @param {(pillars:object)=>object} deps.dailyPlan
 * @param {Array<{id:string,name:string,action:string}>} deps.pillars
 * @param {object} deps.quotes  {en:[], bn:[], ur:[]}
 */
function createTelegramBot(deps) {
  const users = new Map(); // chatId -> {lang, pillars, xp, streak, lastActiveDay}

  function getUser(chatId) {
    if (!users.has(chatId)) {
      const pillars = {};
      for (const p of deps.pillars) pillars[p.id] = 30;
      users.set(chatId, { lang: 'en', pillars, xp: 0, streak: 0, lastActiveDay: null });
    }
    return users.get(chatId);
  }

  function mainKeyboard(lang) {
    const b = TEXT[lang].buttons;
    const rows = [];
    // Telegram Mini App button (needs the public Render URL)
    if (deps.miniAppUrl) {
      rows.push([{ text: '🚀 Open Mini App', web_app: { url: deps.miniAppUrl } }]);
    }
    rows.push(
      [{ text: b.dashboard, callback_data: 'dashboard' }, { text: b.plan, callback_data: 'plan' }],
      [{ text: b.coach, callback_data: 'coach' }, { text: b.quote, callback_data: 'quote' }],
      [{ text: b.done, callback_data: 'done' }, { text: b.lang, callback_data: 'lang' }],
    );
    return { inline_keyboard: rows };
  }

  function langKeyboard() {
    return {
      inline_keyboard: [[
        { text: '🇬🇧 English', callback_data: 'lang:en' },
        { text: '🇧🇩 বাংলা', callback_data: 'lang:bn' },
        { text: '🇵🇰 اردو', callback_data: 'lang:ur' },
      ]],
    };
  }

  function dashboardText(user) {
    const t = TEXT[user.lang];
    const values = deps.pillars.map((p) => user.pillars[p.id] || 0);
    const overall = Math.round(values.reduce((a, b) => a + b, 0) / values.length);
    const level = Math.floor(user.xp / 500) + 1;
    const lines = deps.pillars.map(
      (p) => `${p.name}: ${progressBar(user.pillars[p.id] || 0)} ${user.pillars[p.id] || 0}%`,
    );
    return (
      `${t.dashboard}\n\n${lines.join('\n')}\n\n` +
      `${t.overall}: ${overall}%\n` +
      `⭐ ${t.xp}: ${user.xp} · 🏆 ${t.level}: ${level} · 🔥 ${t.streak}: ${user.streak} ${t.days}`
    );
  }

  function touchStreak(user) {
    const today = new Date().toISOString().slice(0, 10);
    if (user.lastActiveDay === today) return;
    const yesterday = new Date(Date.now() - 86400000).toISOString().slice(0, 10);
    user.streak = user.lastActiveDay === yesterday ? user.streak + 1 : 1;
    user.lastActiveDay = today;
  }

  async function completeNextAction(chatId, user) {
    const { nextBestAction } = await deps.coach('', user.pillars, user.lang);
    const id = nextBestAction.pillar;
    user.pillars[id] = Math.min(100, (user.pillars[id] || 0) + 5);
    user.xp += 25;
    touchStreak(user);
    await deps.sendMessage(
      chatId,
      `${TEXT[user.lang].done}\n${nextBestAction.pillarName}: ${user.pillars[id]}%`,
      mainKeyboard(user.lang),
    );
  }

  async function handleCommand(chatId, user, command, arg) {
    const t = TEXT[user.lang];
    switch (command) {
      case '/start':
        touchStreak(user);
        return deps.sendMessage(chatId, t.welcome, mainKeyboard(user.lang));
      case '/help':
        return deps.sendMessage(chatId, t.help, mainKeyboard(user.lang));
      case '/dashboard':
        return deps.sendMessage(chatId, dashboardText(user), mainKeyboard(user.lang));
      case '/plan': {
        const plan = deps.dailyPlan(user.pillars);
        const tasks = plan.tasks.map((task) => `• ${task.time}: ${task.task} (+${task.xp} XP)`);
        return deps.sendMessage(chatId, `${t.plan}\n\n${tasks.join('\n')}`, mainKeyboard(user.lang));
      }
      case '/quote': {
        const quotes = deps.quotes[user.lang] || deps.quotes.en;
        const day = Math.floor(Date.now() / 86400000);
        return deps.sendMessage(chatId, `${t.quote}\n\n${quotes[day % quotes.length]}`, mainKeyboard(user.lang));
      }
      case '/done':
        return completeNextAction(chatId, user);
      case '/lang':
        return deps.sendMessage(chatId, '🌐 English / বাংলা / اردو', langKeyboard());
      case '/coach':
      default: {
        const message = command === '/coach' ? (arg || 'Give me today\'s guidance.') : `${command} ${arg}`.trim();
        const result = await deps.coach(message, user.pillars, user.lang);
        touchStreak(user);
        return deps.sendMessage(
          chatId,
          `${result.reply}\n\n${t.nextAction}: ${result.nextBestAction.action}`,
          mainKeyboard(user.lang),
        );
      }
    }
  }

  async function handleUpdate(update) {
    if (!update || typeof update !== 'object') return;

    if (update.callback_query) {
      const { id, data, message } = update.callback_query;
      const chatId = message?.chat?.id;
      if (!chatId) return;
      if (deps.answerCallback) await deps.answerCallback(id).catch(() => {});
      const user = getUser(chatId);
      if (data && data.startsWith('lang:')) {
        const lang = data.slice(5);
        if (TEXT[lang]) {
          user.lang = lang;
          return deps.sendMessage(chatId, TEXT[lang].langSet, mainKeyboard(lang));
        }
        return;
      }
      const command = { dashboard: '/dashboard', plan: '/plan', quote: '/quote', done: '/done', lang: '/lang', coach: '/coach' }[data];
      if (command) return handleCommand(chatId, user, command, '');
      return;
    }

    const message = update.message;
    if (!message?.chat?.id || typeof message.text !== 'string') return;
    const chatId = message.chat.id;
    const user = getUser(chatId);
    const text = message.text.trim();
    if (text.startsWith('/')) {
      const [rawCommand, ...rest] = text.split(/\s+/);
      const command = rawCommand.split('@')[0].toLowerCase(); // strip @BotName in groups
      return handleCommand(chatId, user, command, rest.join(' '));
    }
    // Any normal message -> AI Life Coach
    return handleCommand(chatId, user, '/coach', text);
  }

  return { handleUpdate, _users: users };
}

/** Real Telegram API sender (used in production; tests inject a fake). */
function telegramApiSender(token) {
  const base = `https://api.telegram.org/bot${token}`;
  async function call(method, payload) {
    const response = await fetch(`${base}/${method}`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(payload),
      signal: AbortSignal.timeout(15000),
    });
    if (!response.ok) {
      throw new Error(`Telegram ${method} failed: ${response.status}`);
    }
    return response.json();
  }
  return {
    sendMessage: (chatId, text, keyboard) =>
      call('sendMessage', {
        chat_id: chatId,
        text,
        parse_mode: 'Markdown',
        ...(keyboard ? { reply_markup: keyboard } : {}),
      }),
    answerCallback: (callbackId) => call('answerCallbackQuery', { callback_query_id: callbackId }),
    setWebhook: (url, secret) =>
      call('setWebhook', {
        url,
        ...(secret ? { secret_token: secret } : {}),
        allowed_updates: ['message', 'callback_query'],
      }),
  };
}

module.exports = { createTelegramBot, telegramApiSender, progressBar };
