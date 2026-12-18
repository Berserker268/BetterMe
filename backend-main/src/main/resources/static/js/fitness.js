(() => {
  'use strict';
  const $ = (id) => document.getElementById(id);
  const csrfToken = document.querySelector('meta[name="csrf-token"]')?.content;
  const csrfHeader = document.querySelector('meta[name="csrf-header"]')?.content;
  const tz = (() => { try { return Intl.DateTimeFormat().resolvedOptions().timeZone || ''; } catch (e) { return ''; } })();
  const PREFS_KEY = 'betterme.fitness.prefs';
  const MAX_ENTRIES = 30;

  // ---------- small helpers (all text goes through textContent, never innerHTML) ----------
  function el(tag, cls, text) {
    const n = document.createElement(tag);
    if (cls) n.className = cls;
    if (text !== undefined && text !== null) n.textContent = text;
    return n;
  }
  const icon = (name) => el('i', 'bi bi-' + name);
  const pad = (n) => String(n).padStart(2, '0');
  const fmtClock = (ms) => { const s = Math.max(0, Math.ceil(ms / 1000)); return pad(Math.floor(s / 60)) + ':' + pad(s % 60); };
  const todayLocal = () => { const d = new Date(); return d.getFullYear() + '-' + pad(d.getMonth() + 1) + '-' + pad(d.getDate()); };
  const intOr = (value, fallback) => { const n = parseInt(value, 10); return Number.isFinite(n) ? n : fallback; };

  function loadPrefs() { try { return JSON.parse(localStorage.getItem(PREFS_KEY) || '{}') || {}; } catch (e) { return {}; } }
  function savePrefs(p) { try { localStorage.setItem(PREFS_KEY, JSON.stringify(p)); } catch (e) { /* ignore */ } }

  async function api(path, options = {}) {
    const headers = { Accept: 'application/json', ...(options.headers || {}) };
    if (options.body) headers['Content-Type'] = 'application/json';
    if (options.method && options.method !== 'GET' && csrfToken && csrfHeader) headers[csrfHeader] = csrfToken;
    const res = await fetch(path, { credentials: 'same-origin', ...options, headers });
    if (res.redirected || !(res.headers.get('content-type') || '').includes('json')) {
      window.location.reload(); // session expired -> login page
      throw new Error('Please sign in again.');
    }
    const body = await res.json();
    if (!res.ok) throw new Error(body.message || 'Something went wrong. Please try again.');
    return body;
  }

  let noticeTimer = 0;
  function notice(text, isError) {
    const box = $('fitNotice');
    box.textContent = text || '';
    box.hidden = !text;
    box.classList.toggle('is-error', !!isError);
    clearTimeout(noticeTimer);
    if (text) noticeTimer = setTimeout(() => { box.hidden = true; }, isError ? 8000 : 4500);
  }

  function showError(id, text) { const p = $(id); p.textContent = text || ''; p.hidden = !text; }

  // ---------- tabs ----------
  const loadedTabs = {};
  function showTab(name) {
    for (const b of document.querySelectorAll('.fit-tab')) {
      const on = b.dataset.tab === name;
      b.classList.toggle('is-active', on);
      b.setAttribute('aria-selected', String(on));
      b.tabIndex = on ? 0 : -1;
    }
    for (const p of document.querySelectorAll('.fit-panel')) p.hidden = p.id !== 'tab-' + name;
    if (loadedTabs[name]) return;
    loadedTabs[name] = true;
    if (name === 'exercises') loadExercises(0);
    if (name === 'routines') { loadStarters(); loadRoutines(); }
    if (name === 'log') { initLogForm(); loadStats(); loadHistory(true); }
  }

  // ====================================================== WEATHER
  function renderWeather(w) {
    const box = $('wxBody');
    box.replaceChildren();
    if (!w.available) { box.append(el('p', 'fit-warn', w.message)); return; }
    const head = el('div', 'fit-wx-head');
    const left = el('div');
    left.append(el('div', 'fit-wx-place', w.place + (w.country ? ', ' + w.country : '')),
      el('div', 'fit-wx-meta', w.conditions + (w.day ? '' : ' (night)')));
    head.append(left, el('div', 'fit-wx-temp', Math.round(w.temperature) + '\u00b0C'));
    const meta = el('p', 'fit-wx-meta',
      'Feels like ' + Math.round(w.feelsLike) + '\u00b0C \u00b7 Wind ' + Math.round(w.windKmh) + ' km/h \u00b7 ' +
      'Rain now ' + w.precipitationMm + ' mm \u00b7 Rain chance soon ' + w.rainChance + '%');
    const a = w.advice;
    const verdict = el('div', 'fit-verdict is-' + a.verdict.toLowerCase());
    const label = { INDOOR: 'Indoor', EITHER: 'Indoor or outdoor', OUTDOOR: 'Outdoor' }[a.verdict] || '';
    verdict.append(el('h3', null, label + ': ' + a.headline));
    const why = el('ul');
    for (const r of a.reasons) why.append(el('li', null, r));
    verdict.append(why);
    const chips = el('div', 'fit-chips');
    for (const idea of a.ideas) chips.append(el('span', 'fit-chip', idea));
    verdict.append(chips);
    box.append(head, meta, verdict);
  }

  async function loadWeather(coords) {
    const params = new URLSearchParams();
    const city = $('wxCity').value.trim();
    if (coords) { params.set('lat', coords.lat); params.set('lon', coords.lon); }
    else if (city) params.set('city', city);
    $('wxBody').replaceChildren(el('p', 'fit-state', 'Checking the weather...'));
    try {
      renderWeather(await api('/fitness/api/weather?' + params));
      if (!coords && city) savePrefs({ ...loadPrefs(), city });
    } catch (e) {
      $('wxBody').replaceChildren(el('p', 'fit-warn', e.message));
    }
  }

  // ====================================================== TIMER
  const T = { mode: 'stopwatch', running: false, startedAt: 0, before: 0, target: 0, work: 0, rest: 0, rounds: 0,
    lastKey: '', timerId: 0, ctx: null, label: '' };
  const elapsed = () => T.before + (T.running ? Date.now() - T.startedAt : 0);
  const totalMs = () => {
    if (T.mode === 'countdown') return T.target;
    if (T.mode === 'interval') return Math.max(0, T.rounds * T.work + (T.rounds - 1) * T.rest);
    return 0;
  };

  function beep(freq, ms) {
    try {
      if (!T.ctx) T.ctx = new (window.AudioContext || window.webkitAudioContext)();
      const osc = T.ctx.createOscillator();
      const gain = T.ctx.createGain();
      osc.frequency.value = freq;
      gain.gain.value = 0.15;
      osc.connect(gain);
      gain.connect(T.ctx.destination);
      osc.start();
      osc.stop(T.ctx.currentTime + ms / 1000);
    } catch (e) { /* sound is optional */ }
  }

  function readTimerConfig() {
    T.mode = $('tmMode').value;
    if (T.mode === 'countdown') {
      T.target = (intOr($('tmMinutes').value, 0) * 60 + intOr($('tmSeconds').value, 0)) * 1000;
      if (T.target <= 0) { showError('tmError', 'Set a time greater than zero.'); return false; }
    } else if (T.mode === 'interval') {
      T.work = intOr($('tmWork').value, 0) * 1000;
      T.rest = intOr($('tmRest').value, 0) * 1000;
      T.rounds = intOr($('tmRounds').value, 0);
      if (T.work < 5000 || T.rounds < 1 || T.rest < 0) { showError('tmError', 'Work must be at least 5 seconds, with at least 1 round.'); return false; }
    }
    showError('tmError', '');
    return true;
  }

  function renderTimer() {
    const e = elapsed();
    const clock = document.querySelector('.fit-clock');
    let text = fmtClock(e), phase = 'Ready', info = '', rest = false;
    if (T.mode === 'stopwatch') {
      text = fmtClock(e);
      phase = T.running ? 'Running' : (e > 0 ? 'Paused' : 'Ready');
    } else if (T.mode === 'countdown') {
      text = fmtClock(T.target ? T.target - e : (intOr($('tmMinutes').value, 0) * 60 + intOr($('tmSeconds').value, 0)) * 1000);
      phase = T.label || (T.running ? 'Counting down' : (e > 0 ? (e >= T.target ? 'Done' : 'Paused') : 'Ready'));
    } else {
      const cycle = T.work + T.rest;
      if (e <= 0 && !T.running) {
        text = fmtClock(intOr($('tmWork').value, 0) * 1000);
        info = intOr($('tmRounds').value, 0) + ' rounds';
      } else if (e >= totalMs()) {
        text = '00:00'; phase = 'Done'; info = 'Finished ' + T.rounds + ' rounds';
      } else {
        const idx = Math.floor(e / cycle);
        const within = e - idx * cycle;
        const working = within < T.work;
        rest = !working;
        text = fmtClock((working ? T.work : cycle) - within);
        phase = working ? 'Work' : 'Rest';
        info = 'Round ' + (idx + 1) + ' of ' + T.rounds;
      }
    }
    $('tmDisplay').textContent = text;
    $('tmPhase').textContent = phase;
    $('tmRoundInfo').textContent = info;
    clock.classList.toggle('is-rest', rest);
    $('tmStart').textContent = T.running ? 'Pause' : (e > 0 && e < (totalMs() || Infinity) ? 'Resume' : 'Start');
    $('tmUseInLog').hidden = T.running || e < 1000;
    document.title = T.running ? text + ' - BetterMe' : 'Fitness - BetterMe';
  }

  function tick() {
    const e = elapsed();
    if (T.mode === 'interval' && T.running) {
      const cycle = T.work + T.rest;
      const idx = Math.floor(e / cycle);
      const key = idx + (e - idx * cycle < T.work ? 'w' : 'r');
      if (key !== T.lastKey) { if (T.lastKey) beep(key.endsWith('w') ? 880 : 520, 180); T.lastKey = key; }
    }
    const total = totalMs();
    if (T.running && total > 0 && e >= total) { finishTimer(total); return; }
    renderTimer();
  }

  function finishTimer(total) {
    T.before = total; T.running = false;
    clearInterval(T.timerId);
    beep(988, 220); setTimeout(() => beep(988, 220), 300); setTimeout(() => beep(1175, 450), 600);
    notice('Timer finished.');
    renderTimer();
  }

  function startOrPause() {
    if (T.running) {
      T.before = elapsed(); T.running = false; clearInterval(T.timerId); renderTimer(); return;
    }
    if (T.before >= totalMs() && totalMs() > 0) T.before = 0; // a finished timer starts over
    if (T.before === 0 && !readTimerConfig()) return;
    if (!T.ctx) { try { T.ctx = new (window.AudioContext || window.webkitAudioContext)(); } catch (e) { /* no sound */ } }
    T.running = true; T.startedAt = Date.now();
    clearInterval(T.timerId);
    T.timerId = setInterval(tick, 200);
    tick();
  }

  function resetTimer() {
    T.running = false; T.before = 0; T.target = 0; T.lastKey = ''; T.label = '';
    clearInterval(T.timerId);
    showError('tmError', '');
    renderTimer();
  }

  function startRest(seconds, label) {
    resetTimer();
    $('tmMode').value = 'countdown';
    applyModeVisibility();
    $('tmMinutes').value = Math.floor(seconds / 60);
    $('tmSeconds').value = seconds % 60;
    T.label = label || '';
    startOrPause();
  }

  function applyModeVisibility() {
    const mode = $('tmMode').value;
    $('tmCountdownCfg').hidden = mode !== 'countdown';
    $('tmIntervalCfg').hidden = mode !== 'interval';
    T.mode = mode;
  }

  function useTimerInLog() {
    const minutes = Math.max(1, Math.round(elapsed() / 60000));
    showTab('log');
    $('lgMinutes').value = minutes;
    $('lgTitle2').focus();
  }

  // ====================================================== ACTIVE ROUTINE
  let active = null; // { name, startedAt, items: [{..., done}] }

  function renderActive() {
    const card = $('activeCard');
    card.hidden = !active;
    if (!active) return;
    $('activeName').textContent = active.name;
    const list = $('activeList');
    list.replaceChildren();
    active.items.forEach((item, i) => {
      const li = el('li', item.done ? 'is-done' : '');
      const check = el('button', 'fit-check');
      check.type = 'button';
      check.setAttribute('aria-pressed', String(item.done));
      check.setAttribute('aria-label', 'Mark ' + item.name + (item.done ? ' not done' : ' done'));
      if (item.done) check.append(icon('check-lg'));
      check.addEventListener('click', () => { item.done = !item.done; renderActive(); });
      const name = el('div', 'fit-a-name', item.name);
      name.append(el('span', 'fit-a-meta', item.sets + ' \u00d7 ' + item.reps + ' \u00b7 rest ' + item.restSeconds + 's'));
      const rest = el('button', 'fit-secondary', 'Rest');
      rest.type = 'button';
      rest.disabled = !(item.restSeconds > 0);
      rest.addEventListener('click', () => startRest(item.restSeconds, 'Rest'));
      li.append(check, name, rest);
      list.append(li);
    });
  }

  function startRoutine(routine) {
    active = { name: routine.name, startedAt: Date.now(), items: routine.items.map((i) => ({ ...i, done: false })) };
    showTab('today');
    renderActive();
    $('activeCard').scrollIntoView({ behavior: 'smooth', block: 'start' });
    notice('Routine started. Tap Rest after each set to run the timer.');
  }

  function finishRoutine() {
    if (!active) return;
    const minutes = Math.max(1, Math.round((Date.now() - active.startedAt) / 60000));
    const finished = active;
    active = null;
    renderActive();
    showTab('log');
    initLogForm();
    $('lgTitle2').value = finished.name;
    $('lgMinutes').value = minutes;
    $('lgEntries').replaceChildren();
    for (const i of finished.items.filter((x) => x.done)) addEntryRow({ wgerId: i.wgerId, name: i.name, sets: i.sets, reps: i.reps });
    notice('Check the details, then save your workout.');
  }

  // ====================================================== EXERCISES (wger)
  let exPage = 0;
  let filtersFilled = false;

  function fillSelect(select, options) {
    const keep = select.value;
    select.replaceChildren(new Option('All', ''));
    for (const o of options) select.append(new Option(o.name, String(o.id)));
    select.value = keep;
  }

  async function loadExercises(page) {
    exPage = Math.max(0, page);
    const params = new URLSearchParams({ page: exPage });
    if ($('exQuery').value.trim()) params.set('q', $('exQuery').value.trim());
    if ($('exCategory').value) params.set('category', $('exCategory').value);
    if ($('exEquipment').value) params.set('equipment', $('exEquipment').value);
    const state = $('exState');
    state.hidden = false;
    state.textContent = 'Loading exercises...';
    try {
      const res = await api('/fitness/api/catalog?' + params);
      const list = $('exList');
      list.replaceChildren();
      if (!res.available) { state.className = 'fit-warn'; state.textContent = res.message; renderPager(res); return; }
      state.className = 'fit-state';
      if (!filtersFilled) { fillSelect($('exCategory'), res.categories); fillSelect($('exEquipment'), res.equipment); filtersFilled = true; }
      state.hidden = res.items.length > 0;
      state.textContent = res.items.length ? '' : 'No exercises match. Try a different search or filter.';
      for (const ex of res.items) list.append(exerciseCard(ex));
      renderPager(res);
    } catch (e) { state.className = 'fit-warn'; state.textContent = e.message; }
  }

  function renderPager(res) {
    $('exPrev').disabled = exPage === 0;
    $('exNext').disabled = !res.hasNext;
    $('exPageInfo').textContent = res.total ? res.total + ' exercises \u00b7 page ' + (exPage + 1) : '';
  }

  function exerciseCard(ex) {
    const card = el('article', 'fit-exercise');
    if (ex.imageUrl) {
      const img = el('img');
      img.src = ex.imageUrl; img.alt = ''; img.loading = 'lazy'; img.referrerPolicy = 'no-referrer';
      card.append(img);
    }
    card.append(el('h3', null, ex.name));
    const bits = [];
    if (ex.category) bits.push(ex.category.name);
    if (ex.equipment.length) bits.push(ex.equipment.map((e) => e.name).join(', '));
    if (ex.muscles.length) bits.push(ex.muscles.join(', '));
    if (bits.length) card.append(el('div', 'fit-exercise-meta', bits.join(' \u00b7 ')));
    if (ex.description) {
      const text = el('p', 'fit-exercise-text', ex.description);
      card.append(text);
      if (ex.description.length > 140) {
        const more = el('button', 'fit-text-button', 'Show more');
        more.type = 'button';
        more.addEventListener('click', () => { const open = text.classList.toggle('is-open'); more.textContent = open ? 'Show less' : 'Show more'; });
        card.append(more);
      }
    }
    const add = el('button', 'fit-secondary');
    add.type = 'button';
    add.append(icon('plus-lg'), ' Add to routine');
    add.addEventListener('click', () => {
      if (builder.length >= 30) { notice('A routine can have up to 30 exercises.', true); return; }
      builder.push({ wgerId: ex.id, name: ex.name, sets: 3, reps: 10, restSeconds: 60 });
      renderBuilder();
      notice(ex.name + ' added. Open the Routines tab to save it.');
    });
    card.append(add);
    return card;
  }

  // ====================================================== ROUTINES
  let builder = [];

  function renderBuilder() {
    const list = $('rbList');
    list.replaceChildren();
    $('rbEmpty').hidden = builder.length > 0;
    builder.forEach((item, i) => {
      const li = el('li');
      li.append(el('span', 'fit-b-name', item.name));
      for (const [key, label, min, max] of [['sets', 'Sets', 1, 20], ['reps', 'Reps', 1, 500], ['restSeconds', 'Rest s', 0, 600]]) {
        const wrap = el('label', null, label);
        const input = el('input');
        input.type = 'number'; input.min = min; input.max = max; input.value = item[key];
        input.addEventListener('input', () => { item[key] = intOr(input.value, item[key]); });
        wrap.append(input);
        li.append(wrap);
      }
      const remove = el('button', 'fit-icon');
      remove.type = 'button';
      remove.setAttribute('aria-label', 'Remove ' + item.name);
      remove.append(icon('x-lg'));
      remove.addEventListener('click', () => { builder.splice(i, 1); renderBuilder(); });
      li.append(remove);
      list.append(li);
    });
  }

  async function loadStarters() {
    try {
      const starters = await api('/fitness/api/starters');
      const box = $('starterList');
      box.replaceChildren();
      for (const s of starters) {
        const b = el('button', 'fit-chip', s.name);
        b.type = 'button'; b.title = s.description;
        b.addEventListener('click', async () => {
          try {
            const draft = await api('/fitness/api/starters/' + encodeURIComponent(s.key));
            if (!draft.items.length) { notice('The library had no matching exercises right now.', true); return; }
            builder = draft.items.map((i) => ({ ...i }));
            $('rbName').value = draft.name;
            renderBuilder();
            notice('Template loaded. Adjust it, then save.');
          } catch (e) { notice(e.message, true); }
        });
        box.append(b);
      }
    } catch (e) { $('starterList').replaceChildren(el('span', 'fit-hint', 'Templates are unavailable right now.')); }
  }

  async function saveRoutine() {
    showError('rbError', '');
    const name = $('rbName').value.trim();
    if (!name) { showError('rbError', 'Give the routine a name.'); return; }
    if (!builder.length) { showError('rbError', 'Add at least one exercise.'); return; }
    try {
      await api('/fitness/api/routines', { method: 'POST', body: JSON.stringify({ name, items: builder }) });
      builder = []; $('rbName').value = '';
      renderBuilder();
      notice('Routine saved.');
      loadRoutines();
    } catch (e) { showError('rbError', e.message); }
  }

  async function loadRoutines() {
    const box = $('routineList');
    try {
      const routines = await api('/fitness/api/routines');
      box.replaceChildren();
      if (!routines.length) { box.append(el('p', 'fit-state', 'No saved routines yet. Build one on the left.')); return; }
      for (const r of routines) {
        const wrap = el('div', 'fit-routine');
        wrap.append(el('h3', null, r.name));
        const ul = el('ul');
        for (const i of r.items) ul.append(el('li', null, i.name + ' \u2013 ' + i.sets + ' \u00d7 ' + i.reps));
        wrap.append(ul);
        const buttons = el('div', 'fit-timer-buttons');
        const start = el('button', 'fit-primary', 'Start');
        start.type = 'button';
        start.addEventListener('click', () => startRoutine(r));
        const edit = el('button', 'fit-secondary', 'Edit copy');
        edit.type = 'button';
        edit.addEventListener('click', () => { builder = r.items.map((i) => ({ ...i })); $('rbName').value = r.name + ' (copy)'; renderBuilder(); notice('Loaded into the builder. Save it under a new name.'); });
        const del = el('button', 'fit-secondary', 'Delete');
        del.type = 'button';
        del.addEventListener('click', async () => {
          if (!window.confirm('Delete "' + r.name + '"?')) return;
          try { await api('/fitness/api/routines/' + r.id, { method: 'DELETE' }); notice('Routine deleted.'); loadRoutines(); }
          catch (e) { notice(e.message, true); }
        });
        buttons.append(start, edit, del);
        wrap.append(buttons);
        box.append(wrap);
      }
    } catch (e) { box.replaceChildren(el('p', 'fit-warn', e.message)); }
  }

  // ====================================================== LOG
  let logReady = false;
  function initLogForm() {
    if (logReady) return;
    logReady = true;
    $('lgDate').value = todayLocal();
    $('lgDate').max = todayLocal();
  }

  function addEntryRow(data = {}) {
    const box = $('lgEntries');
    if (box.children.length >= MAX_ENTRIES) { notice('A workout can list up to 30 exercises.', true); return; }
    const row = el('div', 'fit-entry-row');
    if (data.wgerId) row.dataset.wgerId = data.wgerId;
    const make = (placeholder, type, value, extra) => {
      const input = el('input');
      input.type = type; input.placeholder = placeholder; input.setAttribute('aria-label', placeholder);
      if (value !== undefined && value !== null) input.value = value;
      Object.assign(input, extra || {});
      return input;
    };
    const remove = el('button', 'fit-icon');
    remove.type = 'button'; remove.setAttribute('aria-label', 'Remove exercise'); remove.append(icon('x-lg'));
    remove.addEventListener('click', () => row.remove());
    row.append(make('Exercise', 'text', data.name, { maxLength: 120 }), make('Sets', 'number', data.sets, { min: 1, max: 50 }),
      make('Reps', 'number', data.reps, { min: 1, max: 500 }), make('kg', 'number', data.weightKg, { min: 0, max: 1000, step: '0.5' }), remove);
    box.append(row);
  }

  function collectEntries() {
    const out = [];
    for (const row of $('lgEntries').children) {
      const [name, sets, reps, kg] = row.querySelectorAll('input');
      if (!name.value.trim()) continue;
      out.push({ wgerId: row.dataset.wgerId ? Number(row.dataset.wgerId) : null, name: name.value.trim(),
        sets: intOr(sets.value, 1), reps: intOr(reps.value, 1), weightKg: kg.value === '' ? null : Number(kg.value) });
    }
    return out;
  }

  async function submitLog(ev) {
    ev.preventDefault();
    showError('lgError', '');
    const minutes = intOr($('lgMinutes').value, 0);
    if (minutes < 1) { showError('lgError', 'Enter how many minutes you trained (at least 1).'); return; }
    const button = $('lgSubmit');
    button.disabled = true;
    try {
      await api('/fitness/api/workouts', { method: 'POST', body: JSON.stringify({
        title: $('lgTitle2').value, date: $('lgDate').value, durationSeconds: minutes * 60,
        notes: $('lgNotes').value, entries: collectEntries(), tz }) });
      $('lgForm').reset();
      $('lgEntries').replaceChildren();
      $('lgDate').value = todayLocal();
      resetTimer();
      notice('Workout saved.');
      loadStats(); loadHistory(true);
    } catch (e) { showError('lgError', e.message); }
    finally { button.disabled = false; }
  }

  async function loadStats() {
    try {
      const s = await api('/fitness/api/stats' + (tz ? '?tz=' + encodeURIComponent(tz) : ''));
      const bars = $('stBars');
      bars.replaceChildren();
      const max = Math.max(1, ...s.week.map((d) => d.minutes));
      for (const d of s.week) {
        const col = el('div', 'fit-bar' + (d.today ? ' is-today' : ''));
        col.setAttribute('role', 'img');
        col.setAttribute('aria-label', d.label + ': ' + d.workouts + ' workouts, ' + d.minutes + ' minutes');
        col.append(el('span', 'fit-bar-min', d.minutes ? String(d.minutes) : ''));
        const fill = el('span', 'fit-bar-fill' + (d.minutes ? ' on' : ''));
        fill.style.height = d.minutes ? (0.5 + (d.minutes / max) * 4.5).toFixed(2) + 'rem' : '0.35rem';
        col.append(fill, el('span', 'fit-bar-label', d.label));
        bars.append(col);
      }
      $('stEmpty').hidden = s.hasAnyWorkouts;
      $('stWeek').textContent = s.weekWorkouts + (s.weekWorkouts === 1 ? ' workout' : ' workouts') + ' \u00b7 ' + s.weekMinutes + ' min';
      $('stMonth').textContent = s.monthWorkouts + ' \u00b7 ' + s.monthMinutes + ' min';
      $('stStreak').textContent = s.streak === 0 ? 'None yet' : s.streak + (s.streakCapped ? '+' : '') + (s.streak === 1 ? ' day' : ' days');
    } catch (e) { notice(e.message, true); }
  }

  let hsPage = 0;
  async function loadHistory(reset) {
    if (reset) hsPage = 0;
    const box = $('hsList');
    try {
      const res = await api('/fitness/api/workouts?page=' + hsPage);
      if (reset) box.replaceChildren();
      if (reset && !res.items.length) { box.append(el('p', 'fit-state', 'No workouts logged yet. Save your first one above.')); }
      for (const w of res.items) box.append(workoutCard(w));
      $('hsMore').hidden = !res.hasNext;
      hsPage = res.page + 1;
    } catch (e) { box.replaceChildren(el('p', 'fit-warn', e.message)); }
  }

  function workoutCard(w) {
    const card = el('article', 'fit-workout');
    const left = el('div');
    left.append(el('h3', null, w.title), el('div', 'fit-workout-meta', w.date + ' \u00b7 ' + Math.round(w.durationSeconds / 60) + ' min'));
    const del = el('button', 'fit-icon');
    del.type = 'button'; del.setAttribute('aria-label', 'Delete workout ' + w.title); del.append(icon('trash'));
    del.addEventListener('click', async () => {
      if (!window.confirm('Delete this workout?')) return;
      try { await api('/fitness/api/workouts/' + w.id, { method: 'DELETE' }); notice('Workout deleted.'); loadStats(); loadHistory(true); }
      catch (e) { notice(e.message, true); }
    });
    card.append(left, del);
    if (w.entries.length) {
      const ul = el('ul');
      for (const e of w.entries) ul.append(el('li', null, e.name + ' \u2013 ' + e.sets + ' \u00d7 ' + e.reps + (e.weightKg != null ? ' @ ' + e.weightKg + ' kg' : '')));
      card.append(ul);
    }
    if (w.notes) card.append(el('p', null, w.notes));
    return card;
  }

  // ====================================================== wiring
  const tabButtons = Array.from(document.querySelectorAll('.fit-tab'));
  for (const b of tabButtons) {
    b.addEventListener('click', () => showTab(b.dataset.tab));
    b.addEventListener('keydown', event => {
      const index = tabButtons.indexOf(b);
      let next;
      if (event.key === 'ArrowRight') next = (index + 1) % tabButtons.length;
      else if (event.key === 'ArrowLeft') next = (index + tabButtons.length - 1) % tabButtons.length;
      else if (event.key === 'Home') next = 0;
      else if (event.key === 'End') next = tabButtons.length - 1;
      else return;
      event.preventDefault();
      showTab(tabButtons[next].dataset.tab); tabButtons[next].focus();
    });
  }
  document.querySelectorAll('[data-fit-shortcut]').forEach(button => {
    button.addEventListener('click', () => {
      const name = button.dataset.fitShortcut;
      showTab(name); document.getElementById('fit-tab-' + name)?.focus();
    });
  });

  $('wxForm').addEventListener('submit', (ev) => { ev.preventDefault(); loadWeather(null); });
  $('wxLocate').addEventListener('click', () => {
    if (!navigator.geolocation) { notice('Your browser can\'t share a location. Type a city instead.', true); return; }
    navigator.geolocation.getCurrentPosition(
      (pos) => loadWeather({ lat: pos.coords.latitude.toFixed(3), lon: pos.coords.longitude.toFixed(3) }),
      () => notice('Location permission was denied. Type a city instead.', true), { timeout: 8000 });
  });

  $('tmMode').addEventListener('change', () => { resetTimer(); applyModeVisibility(); renderTimer(); });
  $('tmStart').addEventListener('click', startOrPause);
  $('tmReset').addEventListener('click', resetTimer);
  $('tmUseInLog').addEventListener('click', useTimerInLog);
  for (const id of ['tmMinutes', 'tmSeconds', 'tmWork', 'tmRest', 'tmRounds']) $(id).addEventListener('input', () => { if (!T.running && T.before === 0) renderTimer(); });

  $('activeFinish').addEventListener('click', finishRoutine);
  $('activeCancel').addEventListener('click', () => { active = null; renderActive(); });

  $('exForm').addEventListener('submit', (ev) => { ev.preventDefault(); loadExercises(0); });
  $('exCategory').addEventListener('change', () => loadExercises(0));
  $('exEquipment').addEventListener('change', () => loadExercises(0));
  $('exPrev').addEventListener('click', () => loadExercises(exPage - 1));
  $('exNext').addEventListener('click', () => loadExercises(exPage + 1));

  $('rbSave').addEventListener('click', saveRoutine);
  $('rbClear').addEventListener('click', () => { builder = []; $('rbName').value = ''; showError('rbError', ''); renderBuilder(); });

  $('lgForm').addEventListener('submit', submitLog);
  $('lgAddRow').addEventListener('click', () => addEntryRow());
  $('hsMore').addEventListener('click', () => loadHistory(false));

  const prefs = loadPrefs();
  if (prefs.city) $('wxCity').value = prefs.city;
  applyModeVisibility();
  renderTimer();
  renderBuilder();
  loadWeather(null);
  loadedTabs.today = true;
})();
