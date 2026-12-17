'use strict';

const API_URL = 'https://topschool-ai.onrender.com/api/chat';
const DONE_KEY = 'topschool_done';
const CHAT_KEY = 'topschool_chat';

// [id, nomi, tavsifi, daraja, davomiyligi]
const LESSONS = [
  ['smm', 'SMM', 'Ijtimoiy tarmoqlarda sahifa yuritish', 'Boshlang‘ich', '45 daqiqa'],
  ['target', 'Targeting', 'Reklamani kerakli auditoriyaga ko‘rsatish', 'O‘rta', '50 daqiqa'],
  ['finance', 'Moliyaviy savodxonlik', 'Daromad va xarajatni boshqarish', 'Boshlang‘ich', '40 daqiqa'],
  ['accounting', 'Buxgalteriya', 'Hisob yuritish asoslari', 'O‘rta', '60 daqiqa'],
  ['computer', 'Kompyuter savodxonligi', 'Kompyuterda ishlash asoslari', 'Boshlang‘ich', '40 daqiqa'],
  ['ai', 'Sun’iy intellekt', 'AI vositalaridan foydalanish', 'Boshlang‘ich', '45 daqiqa'],
  ['design', 'Grafik dizayn', 'Rang, shrift va kompozitsiya', 'Boshlang‘ich', '55 daqiqa'],
  ['writing', 'Maqola va tezis yozish', 'Ilmiy matn tuzilishi', 'O‘rta', '45 daqiqa'],
  ['sales', 'Sotuv strategiyalari', 'Mijoz bilan muloqot va sotuv', 'O‘rta', '50 daqiqa'],
  ['java', 'Java dasturlash', 'Java tili asoslari', 'Boshlang‘ich', '60 daqiqa'],
  ['bot', 'Telegram bot yaratish', 'Birinchi botingizni yozish', 'O‘rta', '60 daqiqa']
];

/* ---------- Yordamchi funksiyalar ---------- */
const $ = (id) => document.getElementById(id);

function showError(text) {
  const box = $('errorBox');
  if (!box) return;
  box.textContent = text;
  box.hidden = false;
}

function load(key) {
  try {
    const value = JSON.parse(localStorage.getItem(key));
    return Array.isArray(value) ? value : [];
  } catch (e) {
    return [];
  }
}

function save(key, value) {
  try {
    localStorage.setItem(key, JSON.stringify(value));
  } catch (e) {
    showError('Brauzer ma’lumotni saqlashga ruxsat bermadi.');
  }
}

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text) node.textContent = text;
  return node;
}

/* ---------- Sahifalar ---------- */
function showPage() {
  const name = location.hash.slice(1);
  const page = ['home', 'lessons', 'chat'].includes(name) ? name : 'home';
  document.querySelectorAll('.page').forEach((s) => s.classList.toggle('active', s.id === page));
  document.querySelectorAll('[data-link]').forEach((a) => a.classList.toggle('active', a.dataset.link === page));
  window.scrollTo(0, 0);
}

/* ---------- Darslar ---------- */
let done = load(DONE_KEY);

function renderStats() {
  const count = LESSONS.filter((l) => done.includes(l[0])).length;
  const percent = Math.round((count / LESSONS.length) * 100);
  $('statTotal').textContent = LESSONS.length;
  $('statDone').textContent = count;
  $('statPercent').textContent = percent + '%';
  $('progressBar').style.width = percent + '%';
}

function renderLessons() {
  const list = $('lessonList');
  list.textContent = '';
  LESSONS.forEach(([id, title, desc, level, time]) => {
    const isDone = done.includes(id);
    const card = el('article', 'card lesson' + (isDone ? ' done' : ''));
    const button = el('button', 'btn', isDone ? '✓ Bajarildi' : 'Bajarildi deb belgilash');
    button.type = 'button';
    button.addEventListener('click', () => {
      done = isDone ? done.filter((x) => x !== id) : [...done, id];
      save(DONE_KEY, done);
      renderLessons();
      renderStats();
    });
    card.append(el('h3', '', title), el('p', '', desc), el('p', 'meta', level + ' · ' + time), button);
    list.append(card);
  });
}

/* ---------- AI chat ---------- */
let history = load(CHAT_KEY).filter((m) => m && typeof m.text === 'string');
let controller = null;

// ``` ichidagi qism kod bloki bo‘lib chiqadi. innerHTML ishlatilmaydi (xavfsizlik uchun)
function messageNode(role, text) {
  const node = el('div', 'msg ' + role);
  text.split('```').forEach((part, i) => {
    if (!part.trim()) return;
    node.append(el(i % 2 ? 'pre' : 'div', '', part.trim()));
  });
  return node;
}

function addMessage(role, text, store = true) {
  const box = $('messages');
  box.append(messageNode(role, text));
  box.scrollTop = box.scrollHeight;
  if (store) {
    history.push({ role, text });
    history = history.slice(-100);
    save(CHAT_KEY, history);
  }
}

// Backend javobi qaysi maydonda kelishiga qarab matnni topadi
function extractReply(raw) {
  try {
    const data = JSON.parse(raw);
    const reply = typeof data === 'string' ? data :
      data.reply || data.response || data.answer || data.text ||
      data.choices?.[0]?.message?.content || data.message;
    return typeof reply === 'string' ? reply : '';
  } catch (e) {
    return raw.trim().startsWith('<') ? '' : raw.trim();
  }
}

async function sendMessage(text) {
  addMessage('user', text);
  $('sendBtn').disabled = true;
  $('status').textContent = 'Javob tayyorlanmoqda...';

  const current = new AbortController();
  controller = current;
  let timedOut = false;
  const slow = setTimeout(() => {
    $('status').textContent = 'Server uyg‘onmoqda, bu 1 daqiqagacha cho‘zilishi mumkin...';
  }, 8000);
  const limit = setTimeout(() => { timedOut = true; current.abort(); }, 90000);

  try {
    const response = await fetch(API_URL, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ message: text, prompt: text }),
      signal: current.signal
    });
    if (!response.ok) throw new Error('Server xatosi: ' + response.status);
    const reply = extractReply(await response.text());
    if (!reply) throw new Error('Serverdan tushunarsiz javob keldi.');
    addMessage('bot', reply);
  } catch (error) {
    if (timedOut) {
      addMessage('error', 'Server 90 soniyada javob bermadi. Birozdan keyin qayta urinib ko‘ring.', false);
    } else if (error.name === 'TypeError') {
      addMessage('error', 'Serverga ulanib bo‘lmadi. Internet yoki serverdagi CORS sozlamasini tekshiring.', false);
    } else if (error.name !== 'AbortError') {
      addMessage('error', error.message, false);
    }
  } finally {
    clearTimeout(slow);
    clearTimeout(limit);
    controller = null;
    $('sendBtn').disabled = false;
    $('status').textContent = '';
  }
}

function initChat() {
  history.forEach((m) => addMessage(m.role === 'user' ? 'user' : 'bot', m.text, false));

  $('chatForm').addEventListener('submit', (event) => {
    event.preventDefault();
    const text = $('chatInput').value.trim();
    if (!text || controller) return;
    $('chatInput').value = '';
    sendMessage(text);
  });

  // Enter yuboradi, Shift+Enter yangi qator
  $('chatInput').addEventListener('keydown', (event) => {
    if (event.key === 'Enter' && !event.shiftKey && !event.isComposing) {
      event.preventDefault();
      $('chatForm').requestSubmit();
    }
  });

  $('clearBtn').addEventListener('click', () => {
    if (controller) controller.abort();
    history = [];
    save(CHAT_KEY, history);
    $('messages').textContent = '';
  });
}

/* ---------- Ishga tushirish ---------- */
function init() {
  const required = ['statTotal', 'statDone', 'statPercent', 'progressBar', 'lessonList',
    'messages', 'status', 'chatForm', 'chatInput', 'sendBtn', 'clearBtn'];
  const missing = required.filter((id) => !$(id));
  if (missing.length) {
    showError('Sahifada element topilmadi: ' + missing.join(', '));
    return;
  }
  window.addEventListener('hashchange', showPage);
  showPage();
  renderLessons();
  renderStats();
  initChat();
}

try {
  init();
} catch (error) {
  console.error(error);
  showError('Xatolik yuz berdi. Sahifani yangilab ko‘ring.');
}
